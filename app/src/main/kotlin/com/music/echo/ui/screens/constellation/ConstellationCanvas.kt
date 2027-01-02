package echo.music.iad1tya.ui.screens.constellation

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class AmbientDust(
  val normX: Float,
  val normY: Float,
  val radiusDp: Float,
  val baseAlpha: Float,
  val driftAmpDp: Float,
  val speed: Float,
  val phase: Float,
)

/**
 * Premium cinematic Canvas renderer for the rolling-window Lyric Constellation.
 *
 * All text layouts and ambient dust coordinates are cached outside [onDraw] so frames stay smooth
 * at 60/90/120 Hz. Atmospheric motion is driven by [effectivePositionMs], so pausing playback
 * naturally pauses visual motion and saves battery.
 */
@Composable
fun ConstellationCanvas(
  nodes: List<ConstellationNode>,
  connections: List<ConstellationConnection>,
  textLayouts: List<TextLayoutResult>,
  visibleCount: Int,
  effectivePositionMs: Long,
  prefs: ConstellationPreferences,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val strokeWidthPx =
    remember(prefs.lineThicknessDp, density) { with(density) { prefs.lineThicknessDp.dp.toPx() } }
  val enterDriftPx = remember(density) { with(density) { 12.dp.toPx() } }
  val exitDriftPx = remember(density) { with(density) { 9.dp.toPx() } }
  val exitMoteSpreadPx = remember(density) { with(density) { 26.dp.toPx() } }
  val oneDpPx = remember(density) { with(density) { 1.dp.toPx() } }
  val dashedEffect =
    remember(strokeWidthPx) {
      PathEffect.dashPathEffect(floatArrayOf(strokeWidthPx * 4.5f, strokeWidthPx * 4f), 0f)
    }
  val reusablePath = remember { Path() }
  val reusableSegment = remember { Path() }
  val pathMeasure = remember { PathMeasure() }

  // Lightweight, pre-seeded distant cosmic dust (decoration only; words remain the stars).
  val ambientDust =
    remember {
      val rng = Random(20261230L)
      List(28) {
        AmbientDust(
          normX = rng.nextFloat(),
          normY = rng.nextFloat(),
          radiusDp = 0.65f + rng.nextFloat() * 1.15f,
          baseAlpha = 0.04f + rng.nextFloat() * 0.08f,
          driftAmpDp = 4f + rng.nextFloat() * 10f,
          speed = 0.14f + rng.nextFloat() * 0.22f,
          phase = rng.nextFloat() * (Math.PI * 2.0).toFloat(),
        )
      }
    }

  val speed = prefs.animationSpeed.coerceIn(0.5f, 2.0f)
  val wordEnterMs = max(240f, prefs.wordFadeDurationMs / speed)
  val wordExitMs = max(340f, (prefs.wordFadeDurationMs * 1.2f) / speed)
  val lineDrawMs = max(240f, prefs.lineDrawDurationMs / speed)
  val windowSize = prefs.maxVisibleWords.coerceIn(3, 6)
  val timeSec = effectivePositionMs / 1000f

  val clampedVisible = visibleCount.coerceIn(0, min(nodes.size, textLayouts.size))
  val activeIndex = clampedVisible - 1

  Canvas(modifier = modifier) {
    // 0. Subtle ambient cosmic dust drifting gently in the deep AMOLED dark.
    if (prefs.ambientParticles) {
      for (p in ambientDust) {
        val t = timeSec * p.speed + p.phase
        val x = p.normX * size.width + sin(t) * p.driftAmpDp * oneDpPx
        val y = p.normY * size.height + cos(t * 0.8f) * p.driftAmpDp * 0.6f * oneDpPx
        val twinkle = 0.55f + 0.45f * sin(t * 1.9f + p.phase)
        val alpha = (p.baseAlpha * twinkle).coerceIn(0.01f, 0.14f)
        drawCircle(
          color = Color.White.copy(alpha = alpha),
          radius = p.radiusDp * oneDpPx,
          center = Offset(x, y),
        )
      }
    }

    if (clampedVisible == 0) return@Canvas

    val drawStartIndex = (clampedVisible - windowSize - 2).coerceAtLeast(0)

    fun exitProgressOf(nodeIndex: Int): Float {
      val pushOutIndex = nodeIndex + windowSize
      if (pushOutIndex >= clampedVisible) return 0f
      val pushOutTime = nodes[pushOutIndex].word.startMs
      val elapsed = (effectivePositionMs - pushOutTime).coerceAtLeast(0L).toFloat()
      return easeInOutCubic((elapsed / wordExitMs).coerceIn(0f, 1f))
    }

    fun driftYOf(enter: Float, exit: Float): Float =
      enterDriftPx * (1f - enter) - exitDriftPx * exit

    // 1. Faint atmospheric nebula halo softly following the active constellation center.
    if (prefs.glowIntensity > 0.01f) {
      var sumX = 0f
      var sumY = 0f
      var weightSum = 0f
      for (i in max(0, clampedVisible - windowSize) until clampedVisible) {
        val w = if (i == activeIndex) 1.8f else 1f
        sumX += nodes[i].centerX * w
        sumY += nodes[i].centerY * w
        weightSum += w
      }
      if (weightSum > 0f) {
        val haloCenter = Offset(sumX / weightSum, sumY / weightSum)
        val haloRadius = min(size.width, size.height) * 0.62f
        val pulse = 0.85f + 0.15f * sin(timeSec * 0.7f)
        val haloAlpha = (0.048f * prefs.glowIntensity * pulse).coerceIn(0f, 0.07f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = haloAlpha), Color.Transparent),
              center = haloCenter,
              radius = max(120f, haloRadius),
            ),
          radius = max(120f, haloRadius),
          center = haloCenter,
        )
      }
    }

    // 2. Connecting lines with subtle gradient, breathing opacity, travelling spark, and smooth retraction.
    val firstConn = max(0, drawStartIndex)
    val lastConn = min(connections.size, clampedVisible - 1)
    for (connIndex in firstConn until lastConn) {
      val conn = connections[connIndex]
      val fromNode = nodes[conn.fromIndex]
      val toNode = nodes[conn.toIndex]

      val fromEnter =
        easeOutQuint(((effectivePositionMs - fromNode.word.startMs).coerceAtLeast(0L) / wordEnterMs).coerceIn(0f, 1f))
      val toEnter =
        easeOutQuint(((effectivePositionMs - toNode.word.startMs).coerceAtLeast(0L) / wordEnterMs).coerceIn(0f, 1f))
      val lineRaw = ((effectivePositionMs - toNode.word.startMs).coerceAtLeast(0L) / lineDrawMs).coerceIn(0f, 1f)
      val lineEnter = easeOutCubic(lineRaw)

      val fromExit = exitProgressOf(conn.fromIndex)
      val toExit = exitProgressOf(conn.toIndex)
      val visibility = (1f - max(fromExit, toExit)).coerceIn(0f, 1f)
      if (lineEnter <= 0.002f || visibility <= 0.002f) continue

      val isNewestLine = conn.toIndex == activeIndex
      val ageInWindow = (activeIndex - conn.toIndex).coerceAtLeast(0)
      val recencyFactor = (1f - ageInWindow * 0.14f).coerceAtLeast(0.42f)
      val breathe = 0.90f + 0.10f * sin(timeSec * 1.15f + connIndex * 0.9f)
      val baseAlpha =
        if (isNewestLine && prefs.highlightCurrentWord) {
          (prefs.lineOpacity * (1.45f + 0.35f * prefs.connectionIllumination)).coerceAtMost(0.76f)
        } else {
          prefs.lineOpacity * recencyFactor * breathe
        }
      val alpha = (baseAlpha * visibility * min(1f, lineEnter * 1.35f)).coerceIn(0f, 1f)
      if (alpha <= 0.002f) continue

      val fy = conn.startY + driftYOf(fromEnter, fromExit)
      val ty = conn.endY + driftYOf(toEnter, toExit)
      val dx = conn.endX - conn.startX
      val dy = ty - fy
      val dist = hypot(dx, dy)
      if (dist < 1f) continue

      val ux = dx / dist
      val uy = dy / dist
      val startInset = min(dist * 0.24f, min(fromNode.widthPx, fromNode.heightPx) * 0.44f)
      val endInset = min(dist * 0.24f, min(toNode.widthPx, toNode.heightPx) * 0.44f)
      val sx = conn.startX + ux * startInset
      val sy = fy + uy * startInset
      val ex = conn.endX - ux * endInset
      val ey = ty - uy * endInset

      val drawStartFrac = fromExit.coerceIn(0f, 1f)
      val drawEndFrac = lineEnter.coerceIn(0f, 1f)
      if (drawEndFrac <= drawStartFrac + 0.002f) continue

      val curSx = sx + (ex - sx) * drawStartFrac
      val curSy = sy + (ey - sy) * drawStartFrac
      val curEx = sx + (ex - sx) * drawEndFrac
      val curEy = sy + (ey - sy) * drawEndFrac

      val lineBrush =
        Brush.linearGradient(
          colors =
            listOf(
              Color.White.copy(alpha = alpha * 0.48f),
              Color.White.copy(alpha = alpha),
            ),
          start = Offset(curSx, curSy),
          end = Offset(curEx, curEy),
        )

      when (prefs.lineStyle) {
        ConstellationLineStyle.STRAIGHT -> {
          drawLine(
            brush = lineBrush,
            start = Offset(curSx, curSy),
            end = Offset(curEx, curEy),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round,
          )
        }
        ConstellationLineStyle.DASHED -> {
          drawLine(
            brush = lineBrush,
            start = Offset(curSx, curSy),
            end = Offset(curEx, curEy),
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round,
            pathEffect = dashedEffect,
          )
        }
        ConstellationLineStyle.CURVED -> {
          val midX = (sx + ex) * 0.5f
          val midY = (sy + ey) * 0.5f
          val bow = min(dist * 0.14f, 44f) * if (conn.toIndex % 2 == 0) 1f else -1f
          val ctrlX = midX - uy * bow
          val ctrlY = midY + ux * bow

          reusablePath.reset()
          reusablePath.moveTo(sx, sy)
          reusablePath.quadraticTo(ctrlX, ctrlY, ex, ey)

          if (drawStartFrac <= 0.001f && drawEndFrac >= 0.999f) {
            drawPath(
              path = reusablePath,
              brush = lineBrush,
              style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
            )
          } else {
            pathMeasure.setPath(reusablePath, false)
            val totalLen = pathMeasure.length
            reusableSegment.reset()
            pathMeasure.getSegment(totalLen * drawStartFrac, totalLen * drawEndFrac, reusableSegment, true)
            drawPath(
              path = reusableSegment,
              brush = lineBrush,
              style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
            )
          }
        }
      }

      // Travelling luminous spark gliding along the leading edge of a newly drawn connection.
      if (prefs.connectionIllumination > 0.02f && lineRaw in 0.02f..0.98f && fromExit < 0.05f) {
        val sparkPos =
          if (prefs.lineStyle == ConstellationLineStyle.CURVED) {
            val midX = (sx + ex) * 0.5f
            val midY = (sy + ey) * 0.5f
            val bow = min(dist * 0.14f, 44f) * if (conn.toIndex % 2 == 0) 1f else -1f
            val ctrlX = midX - uy * bow
            val ctrlY = midY + ux * bow
            val t = lineEnter
            val inv = 1f - t
            Offset(
              inv * inv * sx + 2f * inv * t * ctrlX + t * t * ex,
              inv * inv * sy + 2f * inv * t * ctrlY + t * t * ey,
            )
          } else {
            Offset(curEx, curEy)
          }
        val sparkEnvelope = sin(lineRaw * Math.PI.toFloat()).coerceIn(0f, 1f)
        val sparkRadius = 11f * oneDpPx * (0.7f + 0.5f * prefs.connectionIllumination)
        val sparkAlpha = (0.55f * prefs.connectionIllumination * sparkEnvelope * visibility).coerceIn(0f, 0.7f)
        if (sparkAlpha > 0.01f) {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = sparkAlpha), Color.Transparent),
                center = sparkPos,
                radius = sparkRadius,
              ),
            radius = sparkRadius,
            center = sparkPos,
          )
        }
      }
    }

    // 3. Soft expanding bloom halo around the active word node.
    if (prefs.highlightCurrentWord && prefs.glowIntensity > 0.01f && activeIndex >= 0) {
      val activeNode = nodes[activeIndex]
      val ageMs = (effectivePositionMs - activeNode.word.startMs).coerceAtLeast(0L).toFloat()
      val enterRaw = (ageMs / wordEnterMs).coerceIn(0f, 1f)
      val enter = easeOutQuint(enterRaw)
      val exit = exitProgressOf(activeIndex)
      val visibility = (1f - exit).coerceIn(0f, 1f)
      val y = activeNode.centerY + driftYOf(enter, exit)

      // Gentle initial bloom settles calmly as the word stays on screen.
      val bloomBurst = sin(min(1f, ageMs / (wordEnterMs * 1.4f)) * Math.PI.toFloat()).coerceIn(0f, 1f)
      val baseRadius = max(activeNode.widthPx, activeNode.heightPx) * (0.85f + prefs.glowIntensity * 0.55f)
      val radius = baseRadius * (1f + 0.28f * bloomBurst)
      val glowAlpha = ((0.18f + 0.14f * bloomBurst) * prefs.glowIntensity * enter * visibility).coerceIn(0f, 0.36f)
      if (glowAlpha > 0.002f) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = glowAlpha), Color.Transparent),
              center = Offset(activeNode.centerX, y),
              radius = max(16f, radius),
            ),
          radius = max(16f, radius),
          center = Offset(activeNode.centerX, y),
        )
      }
    }

    // 4. Word star nodes with independent enter/exit choreography, subtle sweep, and exit dispersion.
    for (i in drawStartIndex until clampedVisible) {
      val node = nodes[i]
      val layout = textLayouts[i]
      val ageMs = (effectivePositionMs - node.word.startMs).coerceAtLeast(0L).toFloat()
      val enterRaw = (ageMs / wordEnterMs).coerceIn(0f, 1f)
      val enter = easeOutQuint(enterRaw)
      val exit = exitProgressOf(i)
      val visibility = (enter * (1f - exit)).coerceIn(0f, 1f)
      if (visibility <= 0.002f && exit <= 0.002f) continue

      val isActive = i == activeIndex && prefs.highlightCurrentWord
      val ageInWindow = (activeIndex - i).coerceAtLeast(0)
      val recencyAlpha =
        if (isActive) 1f
        else (prefs.wordOpacity * (1f - ageInWindow * 0.12f)).coerceAtLeast(prefs.wordOpacity * 0.48f)
      val bgMultiplier = if (node.word.isBackground) 0.72f else 1f
      val alpha = (recencyAlpha * visibility * bgMultiplier).coerceIn(0f, 1f)

      val centerY = node.centerY + driftYOf(enter, exit)

      if (alpha > 0.002f) {
        val enterScale = 0.88f + 0.12f * enter
        val exitScale = 1.0f - 0.10f * exit
        // Subtle initial emphasis settles gently without bouncing.
        val settlePulse = if (isActive) 1.05f - 0.02f * enter else 1.0f
        val totalScale = enterScale * exitScale * settlePulse
        val topLeftX = node.centerX - node.widthPx * 0.5f
        val topLeftY = centerY - node.heightPx * 0.5f

        withTransform({
          scale(
            scaleX = totalScale,
            scaleY = totalScale,
            pivot = Offset(node.centerX, centerY),
          )
        }) {
          drawText(
            textLayoutResult = layout,
            color = Color.White.copy(alpha = alpha),
            topLeft = Offset(topLeftX, topLeftY),
          )

          // Soft luminous sweep passing gently across a newly arriving word.
          if (enterRaw in 0.05f..0.95f && exit < 0.05f && prefs.glowIntensity > 0.05f) {
            val sweepX = topLeftX + node.widthPx * (-0.2f + 1.4f * enterRaw)
            val sweepAlpha =
              sin(enterRaw * Math.PI.toFloat()) * 0.22f * prefs.glowIntensity
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(Color.White.copy(alpha = sweepAlpha), Color.Transparent),
                  center = Offset(sweepX, centerY),
                  radius = max(14f, node.heightPx * 1.15f),
                ),
              radius = max(14f, node.heightPx * 1.15f),
              center = Offset(sweepX, centerY),
            )
          }
        }
      }

      // Extremely subtle dispersion motes dissolving away as an old word leaves the window.
      if (prefs.ambientParticles && exit in 0.05f..0.95f) {
        val moteAlpha = sin(exit * Math.PI.toFloat()) * 0.22f
        if (moteAlpha > 0.01f) {
          for (m in 0 until 3) {
            val angle = (i * 1.9f + m * 2.1f)
            val dist = exit * exitMoteSpreadPx * (0.65f + 0.35f * m)
            val mx = node.centerX + cos(angle) * dist + ((m - 1) * node.widthPx * 0.24f)
            val my = centerY + sin(angle) * dist * 0.65f - exit * 10f * oneDpPx
            drawCircle(
              color = Color.White.copy(alpha = moteAlpha),
              radius = (0.9f + 0.3f * (1f - exit)) * oneDpPx,
              center = Offset(mx, my),
            )
          }
        }
      }
    }
  }
}

private fun easeOutCubic(t: Float): Float {
  val inv = 1f - t
  return 1f - inv * inv * inv
}

private fun easeOutQuint(t: Float): Float {
  val inv = 1f - t
  return 1f - inv * inv * inv * inv * inv
}

private fun easeInOutCubic(t: Float): Float =
  if (t < 0.5f) 4f * t * t * t else 1f - ((-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f)) / 2f
