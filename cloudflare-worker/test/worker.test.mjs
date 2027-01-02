import assert from "node:assert/strict";
import test from "node:test";

// Lightweight Node test verifying Worker helper logic directly via dynamic TS strip (Node 26+).
const mod = await import("../src/index.ts");
const { evaluateRateLimits, parseReleaseMetadata, extractSha256FromRelease, selectCompatibleAsset } = mod;

test("enforces 4 checks per rolling hour", () => {
  const t0 = Date.UTC(2027, 0, 2, 10, 0, 0);
  let timestamps = [];
  for (let i = 0; i < 4; i++) {
    const res = evaluateRateLimits(timestamps, t0 + i * 5 * 60_000);
    assert.equal(res.allowed, true);
    timestamps = res.prunedTimestamps;
  }

  const fifth = evaluateRateLimits(timestamps, t0 + 30 * 60_000);
  assert.equal(fifth.allowed, false);
  assert.equal(fifth.reason, "hourly_limit");

  const afterHour = evaluateRateLimits(timestamps, t0 + 60 * 60_000);
  assert.equal(afterHour.allowed, true);
});

test("enforces 20 checks per UTC calendar day", () => {
  const base = Date.UTC(2027, 0, 2, 0, 0, 0);
  const timestamps = Array.from({ length: 20 }, (_, i) => base + i * 35 * 60_000);
  const blocked = evaluateRateLimits(timestamps, base + 15 * 60 * 60_000);
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.reason, "daily_limit");
  assert.equal(blocked.dailyRemaining, 0);

  const nextDay = evaluateRateLimits(timestamps, Date.UTC(2027, 0, 3, 0, 1, 0));
  assert.equal(nextDay.allowed, true);
  assert.equal(nextDay.dailyRemaining, 19);
});

test("ignores prereleases, drafts, and debug/wrong-variant APKs", () => {
  const owner = "Vishvjeetdahiya";
  const repo = "nekobeat";
  const releases = [
    {
      tag_name: "v1.3.0-beta.1",
      draft: false,
      prerelease: true,
      published_at: "2027-01-02T12:00:00Z",
      body: "build 180",
      assets: [
        {
          name: "nekobeat-v1.3.0-beta.1-universal-foss.apk",
          size: 100,
          browser_download_url: `https://github.com/${owner}/${repo}/releases/download/v1.3.0-beta.1/nekobeat-v1.3.0-beta.1-universal-foss.apk`,
        },
      ],
    },
    {
      tag_name: "v1.2.0",
      draft: false,
      prerelease: false,
      published_at: "2027-01-01T12:00:00Z",
      body: "build 176\nSHA-256: `0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef`",
      assets: [
        {
          name: "nekobeat-v1.2.0-universal-gms.apk",
          size: 200,
          browser_download_url: `https://github.com/${owner}/${repo}/releases/download/v1.2.0/nekobeat-v1.2.0-universal-gms.apk`,
        },
        {
          name: "nekobeat-v1.2.0-universal-foss.apk",
          size: 194000000,
          browser_download_url: `https://github.com/${owner}/${repo}/releases/download/v1.2.0/nekobeat-v1.2.0-universal-foss.apk`,
        },
      ],
    },
  ];
  const parsed = parseReleaseMetadata(releases, "universal-foss", "stable", owner, repo);
  assert.ok(parsed);
  assert.equal(parsed.tagName, "v1.2.0");
  assert.equal(parsed.versionName, "1.2.0");
  assert.equal(parsed.versionCode, 176);
  assert.equal(parsed.assetName, "nekobeat-v1.2.0-universal-foss.apk");
  assert.equal(
    parsed.sha256,
    "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
  );
  assert.equal(selectCompatibleAsset(releases[1], "universal-foss", owner, repo)?.name, "nekobeat-v1.2.0-universal-foss.apk");
  assert.equal(extractSha256FromRelease(releases[1], releases[1].assets[1]), "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
});
