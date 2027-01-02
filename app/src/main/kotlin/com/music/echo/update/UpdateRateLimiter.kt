package echo.music.iad1tya.update

import java.time.Instant
import java.time.ZoneOffset

data class LocalRateLimitDecision(
  val allowed: Boolean,
  val reason: String,
  val retryAfterMs: Long,
  val resetAtMs: Long,
  val prunedTimestamps: List<Long>,
  val dailyRemaining: Int,
)

/**
 * Local client-side rate limiter enforcing:
 * - 1 check per rolling 60-minute window
 * - 10 checks per UTC calendar day
 * Also honors any active server-provided cooldown timestamp across app restarts.
 */
object UpdateRateLimiter {
  const val HOUR_MS = 60L * 60L * 1000L
  const val MAX_PER_HOUR = 4
  const val MAX_PER_DAY = 20
  private const val CLOCK_SKEW_TOLERANCE_MS = 5_000L

  fun utcDayKey(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneOffset.UTC).toLocalDate().toString()

  fun nextUtcMidnightMs(epochMs: Long): Long =
    Instant.ofEpochMilli(epochMs)
      .atZone(ZoneOffset.UTC)
      .toLocalDate()
      .plusDays(1)
      .atStartOfDay(ZoneOffset.UTC)
      .toInstant()
      .toEpochMilli()

  fun parseTimestamps(serialized: String): List<Long> =
    serialized
      .split(",")
      .mapNotNull { it.trim().toLongOrNull() }
      .filter { it > 0L }

  fun serializeTimestamps(timestamps: List<Long>): String = timestamps.joinToString(",")

  fun evaluate(
    previousTimestamps: List<Long>,
    nowMs: Long,
    serverBlockedUntilMs: Long = 0L,
  ): LocalRateLimitDecision {
    val todayUtc = utcDayKey(nowMs)
    val hourAgo = nowMs - HOUR_MS

    // Guard against backward device clock changes: clamp any clearly-future timestamp safely.
    val normalized =
      previousTimestamps
        .filter { it > 0L }
        .map { ts -> if (ts > nowMs + CLOCK_SKEW_TOLERANCE_MS) nowMs else ts }
        .filter { ts -> ts > hourAgo || utcDayKey(ts) == todayUtc }
        .sorted()

    val inToday = normalized.filter { utcDayKey(it) == todayUtc }
    val inLastHour = normalized.filter { it > hourAgo }

    if (serverBlockedUntilMs > nowMs && serverBlockedUntilMs <= nowMs + 25 * HOUR_MS) {
      val remaining = (serverBlockedUntilMs - nowMs).coerceAtLeast(1_000L)
      return LocalRateLimitDecision(
        allowed = false,
        reason = "server_cooldown",
        retryAfterMs = remaining,
        resetAtMs = serverBlockedUntilMs,
        prunedTimestamps = normalized,
        dailyRemaining = (MAX_PER_DAY - inToday.size).coerceAtLeast(0),
      )
    }

    if (inToday.size >= MAX_PER_DAY) {
      val resetAt = nextUtcMidnightMs(nowMs)
      return LocalRateLimitDecision(
        allowed = false,
        reason = "daily_limit",
        retryAfterMs = (resetAt - nowMs).coerceAtLeast(1_000L),
        resetAtMs = resetAt,
        prunedTimestamps = normalized,
        dailyRemaining = 0,
      )
    }

    if (inLastHour.size >= MAX_PER_HOUR) {
      val resetAt = inLastHour.first() + HOUR_MS
      return LocalRateLimitDecision(
        allowed = false,
        reason = "hourly_limit",
        retryAfterMs = (resetAt - nowMs).coerceAtLeast(1_000L),
        resetAtMs = resetAt,
        prunedTimestamps = normalized,
        dailyRemaining = (MAX_PER_DAY - inToday.size).coerceAtLeast(0),
      )
    }

    val updated = normalized + nowMs
    val updatedTodayCount = updated.count { utcDayKey(it) == todayUtc }
    return LocalRateLimitDecision(
      allowed = true,
      reason = "ok",
      retryAfterMs = HOUR_MS,
      resetAtMs = nowMs + HOUR_MS,
      prunedTimestamps = updated,
      dailyRemaining = (MAX_PER_DAY - updatedTodayCount).coerceAtLeast(0),
    )
  }

  fun formatCooldown(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
      hours > 0L -> "${hours}h ${minutes}m"
      minutes > 0L -> "${minutes}m ${seconds}s"
      else -> "${seconds}s"
    }
  }
}
