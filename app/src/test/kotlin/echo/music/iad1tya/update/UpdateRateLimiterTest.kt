package echo.music.iad1tya.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRateLimiterTest {
  @Test
  fun enforcesFourChecksPerRollingHour() {
    val t0 = 1_798_900_000_000L
    var timestamps = emptyList<Long>()
    repeat(4) { i ->
      val res = UpdateRateLimiter.evaluate(timestamps, t0 + i * 5 * 60_000L)
      assertTrue(res.allowed)
      timestamps = res.prunedTimestamps
    }

    val fifth = UpdateRateLimiter.evaluate(timestamps, t0 + 30 * 60_000L)
    assertFalse(fifth.allowed)
    assertEquals("hourly_limit", fifth.reason)

    val afterHour = UpdateRateLimiter.evaluate(timestamps, t0 + 60 * 60_000L)
    assertTrue(afterHour.allowed)
  }

  @Test
  fun enforcesTwentyChecksPerUtcDay() {
    val dayStart = 1_798_848_000_000L // 2027-01-02T00:00:00Z
    val twenty = List(20) { i -> dayStart + i * 35 * 60_000L }
    val blocked = UpdateRateLimiter.evaluate(twenty, dayStart + 15 * 60 * 60_000L)
    assertFalse(blocked.allowed)
    assertEquals("daily_limit", blocked.reason)
    assertEquals(0, blocked.dailyRemaining)

    val nextDay = UpdateRateLimiter.evaluate(twenty, dayStart + 24 * 60 * 60_000L + 60_000L)
    assertTrue(nextDay.allowed)
    assertEquals(19, nextDay.dailyRemaining)
  }

  @Test
  fun clampsFutureTimestampsOnBackwardClockJump() {
    val now = 1_798_900_000_000L
    val futureList = List(4) { now + 5 * 60 * 60_000L }
    val decision = UpdateRateLimiter.evaluate(futureList, now)
    assertFalse(decision.allowed)
    assertEquals("hourly_limit", decision.reason)
  }

  @Test
  fun rejectsUntrustedDownloadUrls() {
    assertTrue(
      UpdateVerifier.isTrustedDownloadUrl(
        "https://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.2.0/nekobeat-v1.2.0-universal-foss.apk",
      ),
    )
    assertFalse(
      UpdateVerifier.isTrustedDownloadUrl(
        "http://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.2.0/nekobeat-v1.2.0-universal-foss.apk",
      ),
    )
    assertFalse(
      UpdateVerifier.isTrustedDownloadUrl(
        "https://evil.example.com/nekobeat-v1.2.0-universal-foss.apk",
      ),
    )
    assertFalse(
      UpdateVerifier.isTrustedDownloadUrl(
        "https://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.2.0/nekobeat-debug.apk",
      ),
    )
  }
}
