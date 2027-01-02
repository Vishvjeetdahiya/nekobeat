package echo.music.iad1tya.ui.screens.constellation

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Deterministic, collision-avoiding placement engine that turns words into independently
 * positioned stars across the available canvas area.
 *
 * Because every position is derived from a stable per-track seed and previous nodes:
 * - Already placed words never jump or shift when new words arrive.
 * - Seeking backward removes future words cleanly.
 * - Seeking forward or rotating reconstructs the same harmonious constellation.
 */
object ConstellationLayoutEngine {
  private const val CANDIDATE_COUNT = 28
  private const val TWO_PI = Math.PI * 2.0

  data class CanvasBounds(
    val widthPx: Float,
    val heightPx: Float,
    val padLeftPx: Float,
    val padTopPx: Float,
    val padRightPx: Float,
    val padBottomPx: Float,
  ) {
    val usableLeft: Float get() = padLeftPx
    val usableTop: Float get() = padTopPx
    val usableRight: Float get() = max(padLeftPx + 1f, widthPx - padRightPx)
    val usableBottom: Float get() = max(padTopPx + 1f, heightPx - padBottomPx)
    val usableWidth: Float get() = max(1f, usableRight - usableLeft)
    val usableHeight: Float get() = max(1f, usableBottom - usableTop)
  }

  /**
   * Computes all node positions for [words] given pre-measured dimensions [sizes].
   * Keeps every word inside [bounds], avoids overlaps, and creates a balanced chain.
   */
  fun layout(
    words: List<ConstellationWord>,
    sizes: List<Pair<Float, Float>>,
    bounds: CanvasBounds,
    prefs: ConstellationPreferences,
    minSpacingPx: Float,
    trackSeed: Long,
  ): List<ConstellationNode> {
    if (words.isEmpty() || sizes.size != words.size || bounds.widthPx <= 1f || bounds.heightPx <= 1f) {
      return emptyList()
    }

    val nodes = ArrayList<ConstellationNode>(words.size)
    val diag = hypot(bounds.usableWidth, bounds.usableHeight)
    val (preferredMinDist, preferredMaxDist) =
      when (prefs.distribution) {
        ConstellationDistribution.BALANCED -> diag * 0.14f to diag * 0.42f
        ConstellationDistribution.SPREAD -> diag * 0.24f to diag * 0.62f
        ConstellationDistribution.CLUSTERED -> diag * 0.09f to diag * 0.28f
      }
    val preferredMidDist = (preferredMinDist + preferredMaxDist) * 0.5f

    words.forEachIndexed { index, word ->
      val (w, h) = sizes[index]
      val halfW = w * 0.5f
      val halfH = h * 0.5f
      val minX = min(bounds.usableRight - halfW, bounds.usableLeft + halfW)
      val maxX = max(minX, bounds.usableRight - halfW)
      val minY = min(bounds.usableBottom - halfH, bounds.usableTop + halfH)
      val maxY = max(minY, bounds.usableBottom - halfH)

      val rng = Random(trackSeed xor (index.toLong() * -7046029254386353131L))
      val prev = nodes.lastOrNull()

      var bestX = (minX + maxX) * 0.5f
      var bestY = (minY + maxY) * 0.5f
      var bestScore = Float.NEGATIVE_INFINITY

      val recentWindowStart = max(0, nodes.size - 16)
      // Golden-angle drift keeps non-random placement graceful and evenly distributed.
      val goldenAngle = index * 2.399963229728653

      for (attempt in 0 until CANDIDATE_COUNT) {
        val cx: Float
        val cy: Float
        if (prev == null) {
          // Place the opening word away from dead center so the constellation has breathing room.
          val angle = goldenAngle + (rng.nextDouble() - 0.5) * 1.4
          val radius = diag * (0.12f + rng.nextFloat() * 0.18f)
          cx = ((minX + maxX) * 0.5f + cos(angle).toFloat() * radius).coerceIn(minX, maxX)
          cy = ((minY + maxY) * 0.5f + sin(angle).toFloat() * radius * 0.75f).coerceIn(minY, maxY)
        } else {
          val usePolar = rng.nextFloat() > prefs.positionRandomness * 0.55f
          if (usePolar) {
            val angle =
              if (attempt % 2 == 0) rng.nextDouble() * TWO_PI
              else goldenAngle + (rng.nextDouble() - 0.5) * 2.2 * prefs.positionRandomness
            val r =
              preferredMinDist +
                rng.nextFloat() * (preferredMaxDist - preferredMinDist).coerceAtLeast(1f)
            cx = (prev.centerX + cos(angle).toFloat() * r).coerceIn(minX, maxX)
            cy = (prev.centerY + sin(angle).toFloat() * r).coerceIn(minY, maxY)
          } else {
            cx = minX + rng.nextFloat() * (maxX - minX).coerceAtLeast(0f)
            cy = minY + rng.nextFloat() * (maxY - minY).coerceAtLeast(0f)
          }
        }

        // Check overlap against the rolling visible + fading window so new words always have
        // clean breathing room without being crowded by long-departed lyrics.
        var overlapPenalty = 0f
        var minClearance = diag
        val windowCheckCount = max(prefs.maxVisibleWords + 4, 8)
        val checkStart = max(0, nodes.size - windowCheckCount)
        for (j in checkStart until nodes.size) {
          val other = nodes[j]
          val dx = abs(cx - other.centerX)
          val dy = abs(cy - other.centerY)
          val reqX = halfW + other.widthPx * 0.5f + minSpacingPx
          val reqY = halfH + other.heightPx * 0.5f + minSpacingPx
          if (dx < reqX && dy < reqY) {
            val overlapX = reqX - dx
            val overlapY = reqY - dy
            val ageFactor = 0.4f + 0.6f * ((j + 1f) / nodes.size)
            overlapPenalty += (overlapX * overlapY) * ageFactor
          } else {
            val edgeGap = hypot(max(0f, dx - reqX), max(0f, dy - reqY))
            if (edgeGap < minClearance) minClearance = edgeGap
          }
        }

        // Reward balanced step distance from the immediate predecessor.
        val stepScore =
          if (prev == null) 0f
          else {
            val d = hypot(cx - prev.centerX, cy - prev.centerY)
            val diff = abs(d - preferredMidDist)
            -diff * 0.55f + if (d < preferredMinDist * 0.6f) -120f else 0f
          }

        // Subtle bias toward spreading across quadrants rather than clustering in the center.
        val distFromCenter =
          hypot(cx - (minX + maxX) * 0.5f, cy - (minY + maxY) * 0.5f) / max(1f, diag)
        val spreadScore = distFromCenter * 45f * (0.4f + prefs.positionRandomness * 0.6f)

        val clearanceScore = min(minClearance, diag * 0.22f) * 0.4f
        val score = -overlapPenalty * 0.35f + stepScore + spreadScore + clearanceScore

        if (score > bestScore) {
          bestScore = score
          bestX = cx
          bestY = cy
          // Fast accept on clean, well-balanced candidate.
          if (overlapPenalty == 0f && attempt >= 10 && prev != null) {
            val d = hypot(cx - prev.centerX, cy - prev.centerY)
            if (d in preferredMinDist..preferredMaxDist) break
          }
        }
      }

      nodes.add(
        ConstellationNode(
          word = word,
          centerX = bestX,
          centerY = bestY,
          widthPx = w,
          heightPx = h,
        ),
      )
    }

    return nodes
  }

  /** Builds sequential chain connections (word i-1 -> word i). */
  fun buildConnections(nodes: List<ConstellationNode>): List<ConstellationConnection> {
    if (nodes.size < 2) return emptyList()
    val connections = ArrayList<ConstellationConnection>(nodes.size - 1)
    for (i in 1 until nodes.size) {
      val from = nodes[i - 1]
      val to = nodes[i]
      connections.add(
        ConstellationConnection(
          fromIndex = i - 1,
          toIndex = i,
          startX = from.centerX,
          startY = from.centerY,
          endX = to.centerX,
          endY = to.centerY,
        ),
      )
    }
    return connections
  }
}
