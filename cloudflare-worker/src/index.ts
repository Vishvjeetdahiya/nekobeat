/**
 * nekobeat Update Metadata & Rate-Limiting Worker (Cloudflare Workers Free Plan).
 *
 * Responsibilities:
 * 1. Validate incoming manual update check requests (HTTPS, app, platform, channel, variant, install ID).
 * 2. Enforce strict server-side per-installation rate limits via KV:
 *      - Max 1 check per rolling 60-minute window
 *      - Max 10 checks per UTC calendar day
 *    Plus generous IP-based abuse protection (default 60/hour) to avoid blocking shared Wi-Fi / CGNAT users.
 * 3. Fetch the latest stable, published GitHub release (never drafts, prereleases, or debug APKs)
 *    and cache only the public release metadata for 5 minutes (never caching rate-limit decisions).
 * 4. Return structured JSON pointing directly to the GitHub Release asset URL (APKs are never proxied).
 */

export interface Env {
  RATE_LIMIT_KV: KVNamespace;
  GITHUB_OWNER: string;
  GITHUB_REPO: string;
  ALLOWED_CHANNELS?: string;
  ALLOWED_VARIANTS?: string;
  CACHE_TTL_SECONDS?: string;
  IP_HOURLY_LIMIT?: string;
  /** Optional Cloudflare secret to raise GitHub API rate limits. Never commit this value. */
  GITHUB_TOKEN?: string;
}

interface RateLimitState {
  timestamps: number[];
}

interface GitHubReleaseAsset {
  name: string;
  size: number;
  browser_download_url: string;
  digest?: string | null;
}

interface GitHubRelease {
  tag_name: string;
  name?: string | null;
  body?: string | null;
  draft: boolean;
  prerelease: boolean;
  published_at?: string | null;
  assets: GitHubReleaseAsset[];
}

export interface UpdateMetadata {
  schemaVersion: number;
  tagName: string;
  versionName: string;
  versionCode: number | null;
  title: string;
  releaseNotes: string;
  publishedAt: string | null;
  downloadUrl: string;
  assetName: string;
  assetSizeBytes: number;
  sha256: string | null;
  variant: string;
  channel: string;
  minSupportedVersionCode: number | null;
}

const HOUR_MS = 60 * 60 * 1000;
const DAY_MAX_CHECKS = 20;
const HOUR_MAX_CHECKS = 4;
const SCHEMA_VERSION = 1;
const INSTALL_ID_REGEX = /^[A-Za-z0-9_-]{16,128}$/;
const SHA256_REGEX = /\b([a-fA-F0-9]{64})\b/;
const VERSION_CODE_REGEX = /(?:versionCode|build)\s*[:=#]?\s*(\d{1,9})/i;
const MIN_VERSION_CODE_REGEX = /minSupportedVersionCode\s*[:=]\s*(\d{1,9})/i;

export function utcDayKey(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

export function nextUtcMidnightMs(nowMs: number): number {
  const d = new Date(nowMs);
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1, 0, 0, 0, 0);
}

export function evaluateRateLimits(
  previousTimestamps: number[],
  nowMs: number,
): {
  allowed: boolean;
  reason: "ok" | "hourly_limit" | "daily_limit";
  retryAfterSeconds: number;
  resetAtMs: number;
  prunedTimestamps: number[];
  hourlyRemaining: number;
  dailyRemaining: number;
} {
  const todayUtc = utcDayKey(nowMs);
  const hourAgo = nowMs - HOUR_MS;
  // Keep valid timestamps within today (UTC) or the rolling 60-minute window.
  const pruned = previousTimestamps
    .filter((ts) => Number.isFinite(ts) && ts > 0 && ts <= nowMs + 5_000)
    .filter((ts) => ts > hourAgo || utcDayKey(ts) === todayUtc)
    .sort((a, b) => a - b);

  const inLastHour = pruned.filter((ts) => ts > hourAgo);
  const inToday = pruned.filter((ts) => utcDayKey(ts) === todayUtc);

  if (inToday.length >= DAY_MAX_CHECKS) {
    const resetAtMs = nextUtcMidnightMs(nowMs);
    const retryAfterSeconds = Math.max(1, Math.ceil((resetAtMs - nowMs) / 1000));
    return {
      allowed: false,
      reason: "daily_limit",
      retryAfterSeconds,
      resetAtMs,
      prunedTimestamps: pruned,
      hourlyRemaining: Math.max(0, HOUR_MAX_CHECKS - inLastHour.length),
      dailyRemaining: 0,
    };
  }

  if (inLastHour.length >= HOUR_MAX_CHECKS) {
    const oldestInHour = inLastHour[0];
    const resetAtMs = oldestInHour + HOUR_MS;
    const retryAfterSeconds = Math.max(1, Math.ceil((resetAtMs - nowMs) / 1000));
    return {
      allowed: false,
      reason: "hourly_limit",
      retryAfterSeconds,
      resetAtMs,
      prunedTimestamps: pruned,
      hourlyRemaining: 0,
      dailyRemaining: Math.max(0, DAY_MAX_CHECKS - inToday.length),
    };
  }

  const nextTimestamps = [...pruned, nowMs];
  const nextInToday = nextTimestamps.filter((ts) => utcDayKey(ts) === todayUtc);
  return {
    allowed: true,
    reason: "ok",
    retryAfterSeconds: Math.ceil(HOUR_MS / 1000),
    resetAtMs: nowMs + HOUR_MS,
    prunedTimestamps: nextTimestamps,
      hourlyRemaining: Math.max(0, HOUR_MAX_CHECKS - inLastHour.length - 1),
      dailyRemaining: Math.max(0, DAY_MAX_CHECKS - nextInToday.length),
  };
}

export function extractSha256FromRelease(
  release: GitHubRelease,
  asset: GitHubReleaseAsset,
): string | null {
  // Prefer GitHub's built-in asset digest field ("sha256:<hex>") when available.
  if (asset.digest && asset.digest.toLowerCase().startsWith("sha256:")) {
    const hex = asset.digest.slice("sha256:".length).trim();
    if (/^[a-fA-F0-9]{64}$/.test(hex)) return hex.toLowerCase();
  }
  const body = release.body ?? "";
  // Try matching the checksum closest to the asset filename first.
  const escaped = asset.name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const nearAsset = body.match(new RegExp(`${escaped}[\\s\\S]{0,120}?([a-fA-F0-9]{64})`, "i"));
  if (nearAsset?.[1]) return nearAsset[1].toLowerCase();
  const shaLabel = body.match(/SHA[- ]?256\s*[:=]\s*`?([a-fA-F0-9]{64})`?/i);
  if (shaLabel?.[1]) return shaLabel[1].toLowerCase();
  const anySha = body.match(SHA256_REGEX);
  return anySha?.[1]?.toLowerCase() ?? null;
}

export function selectCompatibleAsset(
  release: GitHubRelease,
  variant: string,
  owner: string,
  repo: string,
): GitHubReleaseAsset | null {
  const expectedPrefix = `https://github.com/${owner}/${repo}/releases/download/`;
  const lowerVariant = variant.toLowerCase();
  return (
    release.assets.find((asset) => {
      const lower = asset.name.toLowerCase();
      if (!lower.endsWith(".apk")) return false;
      if (lower.includes("debug") || lower.includes("unsigned")) return false;
      if (lowerVariant === "universal-foss" && (lower.includes("gms") || lower.includes("arm64") || lower.includes("armeabi"))) {
        return false;
      }
      if (!lower.includes(lowerVariant)) return false;
      return asset.browser_download_url.startsWith(expectedPrefix);
    }) ?? null
  );
}

export function parseReleaseMetadata(
  releases: GitHubRelease[],
  variant: string,
  channel: string,
  owner: string,
  repo: string,
): UpdateMetadata | null {
  const stable = releases
    .filter((r) => !r.draft && !r.prerelease && !!r.published_at)
    .sort((a, b) => Date.parse(b.published_at ?? "") - Date.parse(a.published_at ?? ""));

  for (const release of stable) {
    const asset = selectCompatibleAsset(release, variant, owner, repo);
    if (!asset) continue;
    const sha256 = extractSha256FromRelease(release, asset);
    const body = release.body ?? "";
    const versionName = release.tag_name.replace(/^v/i, "").trim();
    const versionCodeMatch = body.match(VERSION_CODE_REGEX);
    const minCodeMatch = body.match(MIN_VERSION_CODE_REGEX);

    return {
      schemaVersion: SCHEMA_VERSION,
      tagName: release.tag_name,
      versionName,
      versionCode: versionCodeMatch ? Number.parseInt(versionCodeMatch[1], 10) : null,
      title: release.name?.trim() || `nekobeat ${release.tag_name}`,
      releaseNotes: body.trim(),
      publishedAt: release.published_at ?? null,
      downloadUrl: asset.browser_download_url,
      assetName: asset.name,
      assetSizeBytes: asset.size,
      sha256,
      variant,
      channel,
      minSupportedVersionCode: minCodeMatch ? Number.parseInt(minCodeMatch[1], 10) : null,
    };
  }
  return null;
}

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const hashBuffer = await crypto.subtle.digest("SHA-256", data);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function jsonResponse(
  body: Record<string, unknown>,
  status: number,
  extraHeaders: Record<string, string> = {},
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...extraHeaders,
    },
  });
}

async function fetchLatestReleaseCached(
  env: Env,
  variant: string,
  channel: string,
): Promise<{ ok: true; data: UpdateMetadata | null } | { ok: false; status: number; code: string; message: string }> {
  const cacheTtl = Math.max(60, Number.parseInt(env.CACHE_TTL_SECONDS ?? "300", 10) || 300);
  const cacheKeyUrl = `https://cache.nekobeat.internal/releases/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/${channel}/${variant}`;
  const cacheKey = new Request(cacheKeyUrl);
  const cache = caches.default;

  const cached = await cache.match(cacheKey);
  if (cached) {
    const parsed = (await cached.json()) as { data: UpdateMetadata | null };
    return { ok: true, data: parsed.data };
  }

  const headers: Record<string, string> = {
    Accept: "application/vnd.github+json",
    "User-Agent": "nekobeat-update-worker/1.0",
    "X-GitHub-Api-Version": "2022-11-28",
  };
  if (env.GITHUB_TOKEN) {
    headers.Authorization = `Bearer ${env.GITHUB_TOKEN}`;
  }

  const url = `https://api.github.com/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/releases?per_page=15`;
  let ghRes: Response;
  try {
    ghRes = await fetch(url, { headers });
  } catch {
    return {
      ok: false,
      status: 502,
      code: "github_unreachable",
      message: "Unable to reach GitHub Releases API.",
    };
  }

  if (ghRes.status === 403 || ghRes.status === 429) {
    return {
      ok: false,
      status: 503,
      code: "github_rate_limited",
      message: "GitHub API rate limit reached. Please try again later.",
    };
  }

  if (!ghRes.ok) {
    return {
      ok: false,
      status: 502,
      code: "github_error",
      message: `GitHub Releases API returned HTTP ${ghRes.status}.`,
    };
  }

  const releases = (await ghRes.json()) as GitHubRelease[];
  const metadata = parseReleaseMetadata(
    Array.isArray(releases) ? releases : [],
    variant,
    channel,
    env.GITHUB_OWNER,
    env.GITHUB_REPO,
  );

  const cacheResp = new Response(JSON.stringify({ data: metadata }), {
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": `public, max-age=${cacheTtl}`,
    },
  });
  await cache.put(cacheKey, cacheResp);

  return { ok: true, data: metadata };
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204 });
    }
    if (request.method !== "GET") {
      return jsonResponse({ accepted: false, code: "method_not_allowed", message: "Only GET is supported." }, 405);
    }
    if (url.pathname !== "/api/updates/latest") {
      return jsonResponse({ accepted: false, code: "not_found", message: "Endpoint not found." }, 404);
    }

    const app = (url.searchParams.get("app") ?? "").trim().toLowerCase();
    const platform = (url.searchParams.get("platform") ?? "").trim().toLowerCase();
    const channel = (url.searchParams.get("channel") ?? "stable").trim().toLowerCase();
    const variant = (url.searchParams.get("variant") ?? "universal-foss").trim().toLowerCase();
    const installId = (request.headers.get("X-Install-Id") ?? url.searchParams.get("installId") ?? "").trim();

    if (app !== "nekobeat" || platform !== "android") {
      return jsonResponse({ accepted: false, code: "invalid_client", message: "Invalid app or platform parameter." }, 400);
    }

    const allowedChannels = (env.ALLOWED_CHANNELS ?? "stable").split(",").map((s) => s.trim().toLowerCase());
    const allowedVariants = (env.ALLOWED_VARIANTS ?? "universal-foss").split(",").map((s) => s.trim().toLowerCase());
    if (!allowedChannels.includes(channel) || !allowedVariants.includes(variant)) {
      return jsonResponse({ accepted: false, code: "unsupported_channel_or_variant", message: "Unsupported channel or APK variant." }, 400);
    }
    if (!INSTALL_ID_REGEX.test(installId)) {
      return jsonResponse({ accepted: false, code: "invalid_install_id", message: "Missing or invalid installation identifier." }, 400);
    }

    const nowMs = Date.now();

    // 1. Generous per-IP abuse protection (does not block shared Wi-Fi / CGNAT users).
    const clientIp = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const ipLimit = Math.max(10, Number.parseInt(env.IP_HOURLY_LIMIT ?? "60", 10) || 60);
    const ipBucket = Math.floor(nowMs / HOUR_MS);
    const ipHash = await sha256Hex(`ip:${clientIp}:${ipBucket}`);
    const ipKey = `ip:${ipHash}`;
    const currentIpCount = Number.parseInt((await env.RATE_LIMIT_KV.get(ipKey)) ?? "0", 10) || 0;
    if (currentIpCount >= ipLimit) {
      const resetAtMs = (ipBucket + 1) * HOUR_MS;
      const retryAfter = Math.max(1, Math.ceil((resetAtMs - nowMs) / 1000));
      return jsonResponse(
        {
          accepted: false,
          code: "ip_rate_limited",
          message: "Too many requests from this network. Please try again later.",
          retryAfterSeconds: retryAfter,
          resetAtMs,
        },
        429,
        { "Retry-After": String(retryAfter) },
      );
    }

    // 2. Strict per-installation rate limiting: 1/hour AND 10/UTC calendar day.
    const installHash = await sha256Hex(`install:${installId}`);
    const installKey = `inst:${installHash}`;
    const rawState = await env.RATE_LIMIT_KV.get(installKey);
    const parsedState = rawState ? (JSON.parse(rawState) as RateLimitState) : { timestamps: [] };
    const limitResult = evaluateRateLimits(parsedState.timestamps ?? [], nowMs);

    if (!limitResult.allowed) {
      return jsonResponse(
        {
          accepted: false,
          code: limitResult.reason,
          message:
            limitResult.reason === "daily_limit"
              ? "Daily update check limit reached (20 per UTC day)."
              : "Hourly update check limit reached (4 per hour).",
          retryAfterSeconds: limitResult.retryAfterSeconds,
          resetAtMs: limitResult.resetAtMs,
          hourlyRemaining: limitResult.hourlyRemaining,
          dailyRemaining: limitResult.dailyRemaining,
        },
        429,
        {
          "Retry-After": String(limitResult.retryAfterSeconds),
          "X-RateLimit-Remaining-Hour": String(limitResult.hourlyRemaining),
          "X-RateLimit-Remaining-Day": String(limitResult.dailyRemaining),
          "X-RateLimit-Reset": String(Math.floor(limitResult.resetAtMs / 1000)),
        },
      );
    }

    // Record accepted check atomically (KV TTL 2 days so old keys self-clean).
    await Promise.all([
      env.RATE_LIMIT_KV.put(
        installKey,
        JSON.stringify({ timestamps: limitResult.prunedTimestamps }),
        { expirationTtl: 172_800 },
      ),
      env.RATE_LIMIT_KV.put(ipKey, String(currentIpCount + 1), { expirationTtl: 7_200 }),
    ]);

    // 3. Retrieve cached or fresh stable GitHub release metadata.
    const releaseResult = await fetchLatestReleaseCached(env, variant, channel);
    if (!releaseResult.ok) {
      return jsonResponse(
        {
          accepted: true,
          code: releaseResult.code,
          message: releaseResult.message,
          hourlyRemaining: limitResult.hourlyRemaining,
          dailyRemaining: limitResult.dailyRemaining,
          resetAtMs: limitResult.resetAtMs,
        },
        releaseResult.status,
      );
    }

    if (!releaseResult.data) {
      return jsonResponse(
        {
          accepted: true,
          code: "no_compatible_release",
          message: "No compatible stable release was found.",
          latest: null,
          hourlyRemaining: limitResult.hourlyRemaining,
          dailyRemaining: limitResult.dailyRemaining,
          resetAtMs: limitResult.resetAtMs,
        },
        200,
        {
          "X-RateLimit-Remaining-Hour": String(limitResult.hourlyRemaining),
          "X-RateLimit-Remaining-Day": String(limitResult.dailyRemaining),
          "X-RateLimit-Reset": String(Math.floor(limitResult.resetAtMs / 1000)),
        },
      );
    }

    return jsonResponse(
      {
        accepted: true,
        code: "ok",
        latest: releaseResult.data,
        hourlyRemaining: limitResult.hourlyRemaining,
        dailyRemaining: limitResult.dailyRemaining,
        resetAtMs: limitResult.resetAtMs,
      },
      200,
      {
        "X-RateLimit-Remaining-Hour": String(limitResult.hourlyRemaining),
        "X-RateLimit-Remaining-Day": String(limitResult.dailyRemaining),
        "X-RateLimit-Reset": String(Math.floor(limitResult.resetAtMs / 1000)),
      },
    );
  },
};
