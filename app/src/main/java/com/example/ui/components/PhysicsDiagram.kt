package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PhysicsDiagram(
    diagramType: String,
    modifier: Modifier = Modifier,
) {
    val labelText = diagramCaption(diagramType)
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val danger = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Physics diagram: $labelText" },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Architecture,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            ) {
                when (diagramType) {
                    "capacitor_bridge" -> drawCapacitorBridge(ink, primary, accent)
                    "incline_30" -> drawIncline30(ink, primary, accent, tertiary)
                    "book_on_desk" -> drawBookOnDesk(ink, primary, accent, tertiary, danger)
                    "fx_graph_1" -> drawFxGraph(ink, gridColor, primary, accent)
                    "two_charges_p" -> drawTwoChargesP(ink, primary, danger, accent)
                    "three_forces_eq" -> drawThreeForcesEq(ink, primary, danger, accent)
                    "circuit_series_parallel" -> drawCircuitSeriesParallel(ink, primary, tertiary)
                    "sine_wave_graph" -> drawSineWaveGraph(ink, gridColor, primary, accent)
                    "equal_charges_regions" -> drawEqualChargesRegions(ink, primary, accent)
                    "force_equilibrium_pq" -> drawForceEquilibriumPQ(ink, primary, danger, accent)
                    "transformer" -> drawTransformer(ink, primary, accent, tertiary)
                    "three_parallel_wires" -> drawThreeParallelWires(ink, primary, accent, danger)
                    "four_mass_wheel" -> drawFourMassWheel(ink, primary, tertiary)
                    "torque_bar" -> drawTorqueBar(ink, primary, danger, accent)
                    "pulley_incline" -> drawPulleyIncline(ink, primary, accent, tertiary)
                    "flywheel_load" -> drawFlywheelLoad(ink, primary, tertiary, danger)
                    "vt_graph_1" -> drawVtGraph(ink, gridColor, primary, accent)
                    "elliptical_orbit" -> drawEllipticalOrbit(ink, primary, tertiary, accent)
                    "logic_gate_circuit" -> drawLogicGateCircuit(ink, primary, accent)
                    else -> drawFallbackSchematic(ink, primary, gridColor)
                }
            }
        }
    }
}

private fun diagramCaption(type: String): String = when (type) {
    "capacitor_bridge" -> "Capacitor Network (C₁–C₆, each 1 μF)"
    "incline_30" -> "Smooth Inclined Plane (30°, L = 10 m)"
    "book_on_desk" -> "Book Resting on a Horizontal Desk"
    "fx_graph_1" -> "Force vs. Position Graph Fₓ(N) vs x(m)"
    "two_charges_p" -> "Two Point Charges & Field Point P"
    "three_forces_eq" -> "Three Concurrent Forces in Equilibrium"
    "circuit_series_parallel" -> "Series-Parallel Resistor Circuit (12 V)"
    "sine_wave_graph" -> "Transverse Wave Displacement vs Distance"
    "equal_charges_regions" -> "Two Equal Positive Charges (Regions I, II, III)"
    "force_equilibrium_pq" -> "Force Vectors 4 N, P, and Q at Equilibrium"
    "transformer" -> "Iron-Core Step-Down Transformer"
    "three_parallel_wires" -> "Three Long Parallel Current-Carrying Wires"
    "four_mass_wheel" -> "Wheel with Four Equal 3 kg Rim Masses"
    "torque_bar" -> "Forces Acting on a Uniform Bar About Axis A"
    "pulley_incline" -> "Two Blocks Connected Over a Frictionless Pulley"
    "flywheel_load" -> "Flywheel & Hanging 2.0 kg Mass"
    "vt_graph_1" -> "Velocity-Time Graph of Motion"
    "elliptical_orbit" -> "Elliptical Planetary Orbit Around Star X"
    "logic_gate_circuit" -> "Combined Logic Gate Schematic"
    else -> "Schematic Figure"
}

private fun DrawScope.labelPaint(color: Color, sizePx: Float = 26f, bold: Boolean = false): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = sizePx
        textAlign = Paint.Align.CENTER
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

private fun DrawScope.drawLabel(
    text: String,
    x: Float,
    y: Float,
    color: Color,
    sizePx: Float = 26f,
    bold: Boolean = false,
) {
    drawContext.canvas.nativeCanvas.drawText(text, x, y, labelPaint(color, sizePx, bold))
}

private fun DrawScope.drawArrow(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float = 4f,
    headSize: Float = 14f,
) {
    drawLine(color, start, end, strokeWidth, StrokeCap.Round)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = kotlin.math.hypot(dx, dy)
    if (len < 1f) return
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux
    val p1 = Offset(end.x - ux * headSize + px * (headSize * 0.55f), end.y - uy * headSize + py * (headSize * 0.55f))
    val p2 = Offset(end.x - ux * headSize - px * (headSize * 0.55f), end.y - uy * headSize - py * (headSize * 0.55f))
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawCapacitorH(cx: Float, cy: Float, color: Color, plateH: Float = 28f, gap: Float = 9f) {
    drawLine(color, Offset(cx - gap / 2, cy - plateH / 2), Offset(cx - gap / 2, cy + plateH / 2), 4.5f, StrokeCap.Round)
    drawLine(color, Offset(cx + gap / 2, cy - plateH / 2), Offset(cx + gap / 2, cy + plateH / 2), 4.5f, StrokeCap.Round)
}

private fun DrawScope.drawCapacitorV(cx: Float, cy: Float, color: Color, plateW: Float = 28f, gap: Float = 9f) {
    drawLine(color, Offset(cx - plateW / 2, cy - gap / 2), Offset(cx + plateW / 2, cy - gap / 2), 4.5f, StrokeCap.Round)
    drawLine(color, Offset(cx - plateW / 2, cy + gap / 2), Offset(cx + plateW / 2, cy + gap / 2), 4.5f, StrokeCap.Round)
}

private fun DrawScope.drawCapacitorBridge(ink: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val yMid = h * 0.5f
    val xA = w * 0.10f
    val xSplit = w * 0.28f
    val xJoin = w * 0.72f
    val xB = w * 0.90f
    val yTop = h * 0.24f
    val yBot = h * 0.74f

    // Terminals
    drawLine(ink, Offset(xA, yMid), Offset(xSplit, yMid), 3.5f)
    drawLine(ink, Offset(xJoin, yMid), Offset(xB, yMid), 3.5f)
    drawCircle(primary, 6f, Offset(xA, yMid))
    drawCircle(primary, 6f, Offset(xB, yMid))
    drawLabel("a", xA - 18f, yMid + 8f, primary, 26f, true)
    drawLabel("b", xB + 18f, yMid + 8f, primary, 26f, true)

    // Top branch (C1 vertical + C2, C3 parallel)
    drawLine(ink, Offset(xSplit, yMid), Offset(xSplit, yTop), 3.5f)
    drawLine(ink, Offset(xSplit, yTop), Offset(w * 0.40f, yTop), 3.5f)
    drawCapacitorH(w * 0.42f, yTop, primary)
    drawLabel("C₁", w * 0.42f, yTop + 34f, ink, 22f)
    drawLine(ink, Offset(w * 0.44f, yTop), Offset(w * 0.52f, yTop), 3.5f)
    // Parallel pair C2 / C3
    drawLine(ink, Offset(w * 0.52f, yTop - 22f), Offset(w * 0.52f, yTop + 22f), 3f)
    drawLine(ink, Offset(w * 0.64f, yTop - 22f), Offset(w * 0.64f, yTop + 22f), 3f)
    drawLine(ink, Offset(w * 0.52f, yTop - 22f), Offset(w * 0.56f, yTop - 22f), 3f)
    drawLine(ink, Offset(w * 0.60f, yTop - 22f), Offset(w * 0.64f, yTop - 22f), 3f)
    drawCapacitorH(w * 0.58f, yTop - 22f, accent, 20f, 7f)
    drawLabel("C₂", w * 0.58f, yTop - 36f, ink, 20f)
    drawLine(ink, Offset(w * 0.52f, yTop + 22f), Offset(w * 0.56f, yTop + 22f), 3f)
    drawLine(ink, Offset(w * 0.60f, yTop + 22f), Offset(w * 0.64f, yTop + 22f), 3f)
    drawCapacitorH(w * 0.58f, yTop + 22f, accent, 20f, 7f)
    drawLabel("C₃", w * 0.58f, yTop + 44f, ink, 20f)
    drawLine(ink, Offset(w * 0.64f, yTop), Offset(xJoin, yTop), 3.5f)
    drawLine(ink, Offset(xJoin, yTop), Offset(xJoin, yMid), 3.5f)

    // Bottom branch (C4, C5 parallel + C6 series)
    drawLine(ink, Offset(xSplit, yMid), Offset(xSplit, yBot), 3.5f)
    drawLine(ink, Offset(xSplit, yBot), Offset(w * 0.36f, yBot), 3.5f)
    drawLine(ink, Offset(w * 0.36f, yBot - 22f), Offset(w * 0.36f, yBot + 22f), 3f)
    drawLine(ink, Offset(w * 0.48f, yBot - 22f), Offset(w * 0.48f, yBot + 22f), 3f)
    drawLine(ink, Offset(w * 0.36f, yBot - 22f), Offset(w * 0.40f, yBot - 22f), 3f)
    drawLine(ink, Offset(w * 0.44f, yBot - 22f), Offset(w * 0.48f, yBot - 22f), 3f)
    drawCapacitorH(w * 0.42f, yBot - 22f, accent, 20f, 7f)
    drawLabel("C₄", w * 0.42f, yBot - 36f, ink, 20f)
    drawLine(ink, Offset(w * 0.36f, yBot + 22f), Offset(w * 0.40f, yBot + 22f), 3f)
    drawLine(ink, Offset(w * 0.44f, yBot + 22f), Offset(w * 0.48f, yBot + 22f), 3f)
    drawCapacitorH(w * 0.42f, yBot + 22f, accent, 20f, 7f)
    drawLabel("C₅", w * 0.42f, yBot + 44f, ink, 20f)
    drawLine(ink, Offset(w * 0.48f, yBot), Offset(w * 0.56f, yBot), 3.5f)
    drawCapacitorH(w * 0.58f, yBot, primary)
    drawLabel("C₆", w * 0.58f, yBot + 34f, ink, 22f)
    drawLine(ink, Offset(w * 0.60f, yBot), Offset(xJoin, yBot), 3.5f)
    drawLine(ink, Offset(xJoin, yBot), Offset(xJoin, yMid), 3.5f)
}

private fun DrawScope.drawIncline30(ink: Color, primary: Color, accent: Color, tertiary: Color) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.82f
    val xLeft = w * 0.16f
    val xRight = w * 0.82f
    val yTop = h * 0.22f

    val tri = Path().apply {
        moveTo(xLeft, baseY)
        lineTo(xRight, baseY)
        lineTo(xRight, yTop)
        close()
    }
    drawPath(tri, accent.copy(alpha = 0.14f))
    drawPath(tri, ink, style = Stroke(4f))

    // Right angle mark
    drawLine(ink, Offset(xRight - 18f, baseY), Offset(xRight - 18f, baseY - 18f), 2.5f)
    drawLine(ink, Offset(xRight - 18f, baseY - 18f), Offset(xRight, baseY - 18f), 2.5f)

    // Angle arc
    drawArc(
        color = tertiary,
        startAngle = -28f,
        sweepAngle = 28f,
        useCenter = false,
        topLeft = Offset(xLeft - 50f, baseY - 50f),
        size = Size(100f, 100f),
        style = Stroke(3.5f),
    )
    drawLabel("30°", xLeft + 74f, baseY - 12f, tertiary, 24f, true)

    // Block near top of slope
    val bx = xRight - 66f
    val by = yTop + 34f
    val angle = Math.toDegrees(kotlin.math.atan2((yTop - baseY).toDouble(), (xRight - xLeft).toDouble())).toFloat()
    drawContext.canvas.nativeCanvas.apply {
        save()
        translate(bx, by)
        rotate(angle)
        drawRect(-26f, -34f, 26f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary.toArgb() })
        restore()
    }
    drawLabel("10 kg", bx - 22f, by - 46f, primary, 22f, true)
    drawLabel("L = 10 m", (xLeft + xRight) / 2f - 48f, (baseY + yTop) / 2f - 18f, ink, 24f, true)
    drawLabel("h", xRight + 22f, (baseY + yTop) / 2f + 6f, ink, 24f, true)
}

private fun DrawScope.drawBookOnDesk(ink: Color, primary: Color, accent: Color, tertiary: Color, danger: Color) {
    val w = size.width
    val h = size.height
    val deskY = h * 0.56f

    // Desk legs
    drawLine(ink, Offset(w * 0.24f, deskY + 14f), Offset(w * 0.24f, h * 0.90f), 8f, StrokeCap.Round)
    drawLine(ink, Offset(w * 0.76f, deskY + 14f), Offset(w * 0.76f, h * 0.90f), 8f, StrokeCap.Round)
    // Desk top
    drawRoundRect(tertiary.copy(alpha = 0.75f), Offset(w * 0.16f, deskY), Size(w * 0.68f, 18f), CornerRadius(6f))
    drawLabel("Desk", w * 0.27f, deskY + 42f, ink, 22f)

    // Book
    val bw = w * 0.30f
    val bh = 32f
    val bx = (w - bw) / 2f
    drawRoundRect(primary, Offset(bx, deskY - bh), Size(bw, bh), CornerRadius(6f))
    drawLabel("Book", w / 2f, deskY - bh / 2f + 8f, Color.White, 22f, true)

    // Normal force up
    drawArrow(Offset(w / 2f - 28f, deskY - bh - 4f), Offset(w / 2f - 28f, h * 0.14f), accent, 5f)
    drawLabel("N (up)", w / 2f - 90f, h * 0.20f, accent, 22f, true)

    // Weight down
    drawArrow(Offset(w / 2f + 28f, deskY - bh / 2f), Offset(w / 2f + 28f, h * 0.86f), danger, 5f)
    drawLabel("W = mg", w / 2f + 98f, h * 0.76f, danger, 22f, true)
}

private fun DrawScope.drawFxGraph(ink: Color, grid: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val padL = w * 0.16f
    val padR = w * 0.08f
    val padT = h * 0.14f
    val padB = h * 0.16f
    val plotW = w - padL - padR
    val plotH = h - padT - padB
    // y goes from -4 to 8 (span 12), zero at y=0
    val xAt = { xVal: Float -> padL + (xVal / 12f) * plotW }
    val yAt = { fVal: Float -> padT + ((8f - fVal) / 12f) * plotH }

    // Grid
    for (xv in 0..12 step 2) {
        drawLine(grid, Offset(xAt(xv.toFloat()), padT), Offset(xAt(xv.toFloat()), padT + plotH), 1.5f)
        drawLabel("$xv", xAt(xv.toFloat()), yAt(0f) + 28f, ink, 19f)
    }
    for (fv in listOf(-4, -2, 0, 2, 4, 6)) {
        drawLine(grid, Offset(padL, yAt(fv.toFloat())), Offset(padL + plotW, yAt(fv.toFloat())), 1.5f)
        drawLabel("$fv", padL - 22f, yAt(fv.toFloat()) + 7f, ink, 19f)
    }

    // Axes
    drawArrow(Offset(padL, yAt(0f)), Offset(padL + plotW + 14f, yAt(0f)), ink, 3.5f, 10f)
    drawArrow(Offset(padL, padT + plotH), Offset(padL, padT - 12f), ink, 3.5f, 10f)
    drawLabel("Fₓ(N)", padL - 8f, padT - 18f, primary, 21f, true)
    drawLabel("x(m)", padL + plotW - 4f, yAt(0f) - 10f, primary, 21f, true)

    // Shaded area + piecewise curve: (0,0)-(4,6)-(8,0)-(10,-3)-(12,0)
    val fill = Path().apply {
        moveTo(xAt(0f), yAt(0f))
        lineTo(xAt(4f), yAt(6f))
        lineTo(xAt(8f), yAt(0f))
        close()
    }
    drawPath(fill, accent.copy(alpha = 0.22f))

    val curve = Path().apply {
        moveTo(xAt(0f), yAt(0f))
        lineTo(xAt(4f), yAt(6f))
        lineTo(xAt(8f), yAt(0f))
        lineTo(xAt(10f), yAt(-3f))
        lineTo(xAt(12f), yAt(0f))
    }
    drawPath(curve, primary, style = Stroke(5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawTwoChargesP(ink: Color, primary: Color, danger: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val cy = h * 0.46f
    val x1 = w * 0.18f
    val x2 = w * 0.58f
    val xp = w * 0.84f

    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    drawLine(ink, Offset(x1, cy), Offset(xp, cy), 3.5f, pathEffect = dash)

    // Charge 1 (+)
    drawCircle(danger, 22f, Offset(x1, cy))
    drawLabel("+", x1, cy + 9f, Color.White, 30f, true)
    drawLabel("+1.0 μC", x1, cy + 52f, danger, 22f, true)

    // Charge 2 (-)
    drawCircle(primary, 22f, Offset(x2, cy))
    drawLabel("−", x2, cy + 8f, Color.White, 30f, true)
    drawLabel("−3.0 μC", x2, cy + 52f, primary, 22f, true)

    // Point P
    drawCircle(accent, 9f, Offset(xp, cy))
    drawLabel("P", xp, cy - 22f, accent, 26f, true)

    // Distances
    drawLabel("2.0 m", (x1 + x2) / 2f, cy - 18f, ink, 22f, true)
    drawLabel("1.0 m", (x2 + xp) / 2f, cy - 18f, ink, 22f, true)
}

private fun DrawScope.drawThreeForcesEq(ink: Color, primary: Color, danger: Color, accent: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.48f
    drawArrow(Offset(cx, cy), Offset(cx - 110f, cy - 68f), primary, 5f)
    drawLabel("F₁", cx - 126f, cy - 72f, primary, 26f, true)

    drawArrow(Offset(cx, cy), Offset(cx + 12f, cy + 92f), danger, 5f)
    drawLabel("F₂", cx + 38f, cy + 94f, danger, 26f, true)

    drawArrow(Offset(cx, cy), Offset(cx + 120f, cy + 20f), accent, 5f)
    drawLabel("F₃", cx + 144f, cy + 26f, accent, 26f, true)

    drawCircle(ink, 8f, Offset(cx, cy))
    drawLabel("O", cx + 18f, cy - 14f, ink, 22f, true)
}

private fun DrawScope.drawResistorH(cx: Float, cy: Float, color: Color, width: Float = 54f, amp: Float = 10f) {
    val start = cx - width / 2f
    val seg = width / 6f
    val path = Path().apply {
        moveTo(start, cy)
        lineTo(start + seg * 0.5f, cy - amp)
        lineTo(start + seg * 1.5f, cy + amp)
        lineTo(start + seg * 2.5f, cy - amp)
        lineTo(start + seg * 3.5f, cy + amp)
        lineTo(start + seg * 4.5f, cy - amp)
        lineTo(start + seg * 5.5f, cy + amp)
        lineTo(start + width, cy)
    }
    drawPath(path, color, style = Stroke(3.8f, cap = StrokeCap.Round))
}

private fun DrawScope.drawCircuitSeriesParallel(ink: Color, primary: Color, tertiary: Color) {
    val w = size.width
    val h = size.height
    val xL = w * 0.14f
    val xR = w * 0.86f
    val yTop = h * 0.24f
    val yBot = h * 0.78f
    val xParL = w * 0.44f
    val xParR = w * 0.76f
    val yMid1 = h * 0.30f
    val yMid2 = h * 0.62f

    // Left vertical + top wire to 2 ohm
    drawLine(ink, Offset(xL, yBot), Offset(xL, yTop), 3.5f)
    drawLine(ink, Offset(xL, yTop), Offset(w * 0.24f, yTop), 3.5f)
    drawResistorH(w * 0.29f, yTop, primary, 52f, 10f)
    drawLabel("2 Ω", w * 0.29f, yTop - 20f, primary, 22f, true)
    drawLine(ink, Offset(w * 0.34f, yTop), Offset(xParL, yTop), 3.5f)

    // Parallel block (12 ohm top, 6 ohm bottom)
    drawLine(ink, Offset(xParL, yTop), Offset(xParL, yMid2), 3.5f)
    drawLine(ink, Offset(xParR, yTop), Offset(xParR, yMid2), 3.5f)
    drawLine(ink, Offset(xParL, yTop), Offset(w * 0.55f, yTop), 3.5f)
    drawResistorH(w * 0.60f, yTop, tertiary, 54f, 10f)
    drawLabel("12 Ω", w * 0.60f, yTop - 20f, tertiary, 22f, true)
    drawLine(ink, Offset(w * 0.65f, yTop), Offset(xParR, yTop), 3.5f)

    drawLine(ink, Offset(xParL, yMid2), Offset(w * 0.55f, yMid2), 3.5f)
    drawResistorH(w * 0.60f, yMid2, primary, 54f, 10f)
    drawLabel("6 Ω", w * 0.60f, yMid2 - 18f, primary, 22f, true)
    drawLine(ink, Offset(w * 0.65f, yMid2), Offset(xParR, yMid2), 3.5f)

    // Right return + battery
    drawLine(ink, Offset(xParR, yMid1), Offset(xR, yMid1), 3.5f)
    drawLine(ink, Offset(xR, yMid1), Offset(xR, yBot), 3.5f)
    drawLine(ink, Offset(xR, yBot), Offset(w * 0.53f, yBot), 3.5f)
    drawLine(ink, Offset(xL, yBot), Offset(w * 0.47f, yBot), 3.5f)
    // Battery symbol
    drawLine(primary, Offset(w * 0.47f, yBot - 16f), Offset(w * 0.47f, yBot + 16f), 6f)
    drawLine(primary, Offset(w * 0.53f, yBot - 28f), Offset(w * 0.53f, yBot + 28f), 3.5f)
    drawLabel("12 V", w * 0.50f, yBot + 42f, primary, 23f, true)
}

private fun DrawScope.drawSineWaveGraph(ink: Color, grid: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val padL = w * 0.14f
    val padR = w * 0.08f
    val plotW = w - padL - padR
    val yMid = h * 0.52f
    val ampPx = h * 0.32f

    // Gridlines
    for (i in 0..4) {
        val x = padL + plotW * (i / 4f)
        drawLine(grid, Offset(x, h * 0.14f), Offset(x, h * 0.90f), 1.5f)
        drawLabel("${i * 5}", x, yMid + ampPx + 24f, ink, 19f)
    }
    drawLine(grid, Offset(padL, yMid - ampPx), Offset(padL + plotW, yMid - ampPx), 1.5f)
    drawLine(grid, Offset(padL, yMid + ampPx), Offset(padL + plotW, yMid + ampPx), 1.5f)
    drawLabel("+5", padL - 22f, yMid - ampPx + 7f, ink, 19f)
    drawLabel("0", padL - 18f, yMid + 7f, ink, 19f)
    drawLabel("−5", padL - 22f, yMid + ampPx + 7f, ink, 19f)

    // Axes
    drawArrow(Offset(padL, yMid), Offset(padL + plotW + 14f, yMid), ink, 3.2f, 10f)
    drawArrow(Offset(padL, h * 0.90f), Offset(padL, h * 0.10f), ink, 3.2f, 10f)
    drawLabel("cm", padL + plotW + 22f, yMid - 12f, accent, 18f)

    // Wave: 2.25 cycles over 20 cm
    val wavePath = Path()
    val steps = 120
    for (s in 0..steps) {
        val t = s.toFloat() / steps
        val x = padL + t * plotW
        val y = yMid - sin(t * 2.25 * 2.0 * PI).toFloat() * ampPx
        if (s == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
    }
    drawPath(wavePath, primary, style = Stroke(4.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawEqualChargesRegions(ink: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val cy = h * 0.56f
    val x1 = w * 0.34f
    val x2 = w * 0.66f
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    drawLine(ink, Offset(w * 0.10f, cy), Offset(w * 0.90f, cy), 3.5f, pathEffect = dash)

    drawCircle(primary, 24f, Offset(x1, cy))
    drawLabel("+P", x1, cy + 8f, Color.White, 24f, true)
    drawCircle(primary, 24f, Offset(x2, cy))
    drawLabel("+P", x2, cy + 8f, Color.White, 24f, true)

    drawLabel("I", w * 0.20f, cy - 30f, accent, 28f, true)
    drawLabel("II", w * 0.50f, cy - 30f, accent, 28f, true)
    drawLabel("III", w * 0.80f, cy - 30f, accent, 28f, true)
}

private fun DrawScope.drawForceEquilibriumPQ(ink: Color, primary: Color, danger: Color, accent: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.55f
    // Axes
    drawArrow(Offset(cx - 160f, cy), Offset(cx + 160f, cy), ink.copy(alpha = 0.5f), 2.5f, 10f)
    drawArrow(Offset(cx, cy + 100f), Offset(cx, cy - 110f), ink.copy(alpha = 0.5f), 2.5f, 10f)
    drawLabel("x", cx + 174f, cy + 6f, ink, 22f)
    drawLabel("y", cx + 16f, cy - 106f, ink, 22f)

    // 4N at 45 deg above -x
    drawArrow(Offset(cx, cy), Offset(cx - 95f, cy - 95f), danger, 5f)
    drawLabel("4 N", cx - 120f, cy - 94f, danger, 24f, true)
    drawLabel("45°", cx - 64f, cy - 14f, danger, 20f)

    // P at 30 deg above +x
    drawArrow(Offset(cx, cy), Offset(cx + 115f, cy - 66f), primary, 5f)
    drawLabel("P N", cx + 138f, cy - 64f, primary, 24f, true)
    drawLabel("30°", cx + 66f, cy - 12f, primary, 20f)

    // Q straight down
    drawArrow(Offset(cx, cy), Offset(cx, cy + 86f), accent, 5f)
    drawLabel("Q N", cx + 38f, cy + 82f, accent, 24f, true)
}

private fun DrawScope.drawTransformer(ink: Color, primary: Color, accent: Color, tertiary: Color) {
    val w = size.width
    val h = size.height
    val coreX = w * 0.36f
    val coreW = w * 0.28f
    val coreY = h * 0.22f
    val coreH = h * 0.56f

    // Iron core frame
    drawRect(ink.copy(alpha = 0.14f), Offset(coreX, coreY), Size(coreW, coreH))
    drawRect(ink, Offset(coreX, coreY), Size(coreW, coreH), style = Stroke(4f))
    drawRect(Color.White.copy(alpha = 0.5f), Offset(coreX + 26f, coreY + 26f), Size(coreW - 52f, coreH - 52f))
    drawRect(ink, Offset(coreX + 26f, coreY + 26f), Size(coreW - 52f, coreH - 52f), style = Stroke(3f))

    // Primary coil windings (many)
    for (i in 0..5) {
        val y = coreY + 18f + i * 16f
        drawLine(primary, Offset(coreX - 18f, y), Offset(coreX + 24f, y), 4.5f, StrokeCap.Round)
    }
    drawLabel("Nₚ = 8000", coreX - 78f, h * 0.50f, primary, 21f, true)
    drawLabel("Vₚ = 240 V", coreX - 78f, h * 0.68f, ink, 20f)

    // Secondary coil windings (few)
    for (i in 0..2) {
        val y = coreY + 32f + i * 24f
        drawLine(accent, Offset(coreX + coreW - 24f, y), Offset(coreX + coreW + 18f, y), 4.5f, StrokeCap.Round)
    }
    drawLabel("Nₛ = 200", coreX + coreW + 76f, h * 0.50f, accent, 21f, true)
    drawLabel("Iron Core", w / 2f, coreY - 12f, tertiary, 21f, true)
}

private fun DrawScope.drawThreeParallelWires(ink: Color, primary: Color, accent: Color, danger: Color) {
    val w = size.width
    val h = size.height
    val xA = w * 0.30f
    val xB = w * 0.54f
    val xC = w * 0.78f
    val yTop = h * 0.16f
    val yBot = h * 0.80f

    listOf(Triple(xA, "A", primary), Triple(xB, "B", accent), Triple(xC, "C", danger)).forEach { (x, name, col) ->
        drawArrow(Offset(x, yBot), Offset(x, yTop), col, 5f)
        drawLabel("I", x - 18f, yTop + 26f, col, 22f, true)
        drawLabel(name, x, yBot + 28f, ink, 24f, true)
    }
    drawLabel("a", (xA + xB) / 2f, h * 0.52f, ink, 22f, true)
    drawLabel("a", (xB + xC) / 2f, h * 0.52f, ink, 22f, true)
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    drawLine(ink, Offset(xA, h * 0.56f), Offset(xC, h * 0.56f), 2.5f, pathEffect = dash)
    drawLabel("• P (a)", w * 0.14f, h * 0.52f, primary, 20f, true)
}

private fun DrawScope.drawFourMassWheel(ink: Color, primary: Color, tertiary: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.50f
    val r = size.height * 0.36f
    drawCircle(ink, r, Offset(cx, cy), style = Stroke(4f))
    drawLine(ink, Offset(cx - r, cy), Offset(cx + r, cy), 3f)
    drawLine(ink, Offset(cx, cy - r), Offset(cx, cy + r), 3f)
    drawCircle(tertiary, 7f, Offset(cx, cy))

    val pts = listOf(
        Offset(cx, cy - r) to "3 kg",
        Offset(cx, cy + r) to "3 kg",
        Offset(cx - r, cy) to "3 kg",
        Offset(cx + r, cy) to "3 kg",
    )
    pts.forEachIndexed { idx, (pt, lbl) ->
        drawCircle(primary, 13f, pt)
        val ox = when (idx) {
            2 -> -38f
            3 -> 38f
            else -> 38f
        }
        val oy = if (idx == 0) 6f else 8f
        drawLabel(lbl, pt.x + ox, pt.y + oy, primary, 21f, true)
    }
    drawLabel("r = 0.75 m", cx + 62f, cy - 12f, tertiary, 19f, true)
}

private fun DrawScope.drawTorqueBar(ink: Color, primary: Color, danger: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val xA = w * 0.22f
    val xB = w * 0.80f
    val yBar = h * 0.48f
    val xMid = w * 0.46f

    drawRoundRect(ink.copy(alpha = 0.75f), Offset(xA, yBar - 7f), Size(xB - xA, 14f), CornerRadius(5f))
    drawCircle(accent, 9f, Offset(xA, yBar))
    drawLabel("A", xA - 20f, yBar + 8f, accent, 24f, true)
    drawLabel("B", xB + 22f, yBar + 8f, ink, 24f, true)

    drawArrow(Offset(xMid, yBar + 7f), Offset(xMid, h * 0.82f), danger, 5f)
    drawLabel("40 N", xMid, h * 0.94f, danger, 22f, true)
    drawLabel("20 cm", (xA + xMid) / 2f, yBar - 18f, primary, 20f, true)

    drawArrow(Offset(xB, yBar - 7f), Offset(xB, h * 0.16f), primary, 5f)
    drawLabel("50 N", xB, h * 0.12f, primary, 22f, true)
    drawLabel("25 cm", (xMid + xB) / 2f, yBar + 28f, ink, 20f, true)
}

private fun DrawScope.drawPulleyIncline(ink: Color, primary: Color, accent: Color, tertiary: Color) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.84f
    val xL = w * 0.18f
    val xTop = w * 0.62f

    // Incline wedge
    val wedge = Path().apply {
        moveTo(xL, baseY)
        lineTo(xTop, baseY)
        lineTo(xTop, h * 0.24f)
        close()
    }
    drawPath(wedge, accent.copy(alpha = 0.16f))
    drawPath(wedge, ink, style = Stroke(3.8f))

    // Pulley at top corner
    val pc = Offset(xTop + 6f, h * 0.20f)
    drawCircle(tertiary, 16f, pc)
    drawCircle(ink, 16f, pc, style = Stroke(3f))

    // Strings
    drawLine(ink, Offset(xL + 90f, h * 0.56f), Offset(pc.x - 10f, pc.y - 10f), 3f)
    drawLine(ink, Offset(pc.x + 16f, pc.y), Offset(pc.x + 16f, h * 0.54f), 3f)

    // Block on incline
    drawRect(primary, Offset(xL + 66f, h * 0.50f), Size(44f, 34f))
    drawLabel("m₁", xL + 88f, h * 0.45f, primary, 22f, true)

    // Hanging block
    drawRect(tertiary, Offset(pc.x - 4f, h * 0.54f), Size(40f, 40f))
    drawLabel("m₂", pc.x + 56f, h * 0.68f, tertiary, 22f, true)
    drawLabel("θ", xL + 44f, baseY - 10f, ink, 22f, true)
}

private fun DrawScope.drawFlywheelLoad(ink: Color, primary: Color, tertiary: Color, danger: Color) {
    val cx = size.width * 0.44f
    val cy = size.height * 0.42f
    val r = size.height * 0.28f
    drawCircle(primary.copy(alpha = 0.15f), r, Offset(cx, cy))
    drawCircle(primary, r, Offset(cx, cy), style = Stroke(5f))
    drawCircle(ink, 6f, Offset(cx, cy))
    drawLine(ink, Offset(cx, cy), Offset(cx - r, cy), 3f)
    drawLabel("50 cm", cx - r * 0.5f, cy - 10f, ink, 19f, true)

    // Rope & mass
    val rx = cx + r
    drawLine(ink, Offset(rx, cy), Offset(rx, size.height * 0.72f), 3.5f)
    drawRoundRect(tertiary, Offset(rx - 22f, size.height * 0.72f), Size(44f, 34f), CornerRadius(6f))
    drawLabel("2.0 kg", rx + 58f, size.height * 0.84f, danger, 22f, true)
}

private fun DrawScope.drawVtGraph(ink: Color, grid: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val padL = w * 0.14f
    val padR = w * 0.08f
    val padT = h * 0.14f
    val padB = h * 0.18f
    val plotW = w - padL - padR
    val plotH = h - padT - padB
    val xAt = { t: Float -> padL + (t / 14f) * plotW }
    val yAt = { v: Float -> padT + ((12f - v) / 12f) * plotH }

    for (t in 0..14 step 2) {
        drawLine(grid, Offset(xAt(t.toFloat()), padT), Offset(xAt(t.toFloat()), padT + plotH), 1.5f)
        drawLabel("$t", xAt(t.toFloat()), padT + plotH + 24f, ink, 18f)
    }
    for (v in 0..12 step 4) {
        drawLine(grid, Offset(padL, yAt(v.toFloat())), Offset(padL + plotW, yAt(v.toFloat())), 1.5f)
        drawLabel("$v", padL - 22f, yAt(v.toFloat()) + 7f, ink, 18f)
    }
    drawArrow(Offset(padL, padT + plotH), Offset(padL + plotW + 12f, padT + plotH), ink, 3.2f, 10f)
    drawArrow(Offset(padL, padT + plotH), Offset(padL, padT - 12f), ink, 3.2f, 10f)
    drawLabel("v(m/s)", padL + 8f, padT - 16f, primary, 20f, true)
    drawLabel("t(s)", padL + plotW + 2f, padT + plotH - 8f, accent, 20f, true)

    val p = Path().apply {
        moveTo(xAt(0f), yAt(0f))
        lineTo(xAt(2f), yAt(6f))
        lineTo(xAt(4f), yAt(6f))
        lineTo(xAt(6f), yAt(10f))
        lineTo(xAt(10f), yAt(10f))
        lineTo(xAt(14f), yAt(0f))
    }
    drawPath(p, primary, style = Stroke(5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawEllipticalOrbit(ink: Color, primary: Color, tertiary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.50f
    val cy = h * 0.50f
    val rx = w * 0.34f
    val ry = h * 0.30f

    drawOval(primary, Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f), style = Stroke(4f))
    // Star at left focus
    val fx = cx - rx * 0.52f
    drawCircle(tertiary, 16f, Offset(fx, cy))
    drawLabel("X", fx, cy + 36f, tertiary, 24f, true)

    // Key points
    drawCircle(accent, 8f, Offset(cx - rx, cy))
    drawLabel("W", cx - rx - 24f, cy + 7f, accent, 23f, true)
    drawCircle(ink, 7f, Offset(cx + rx, cy))
    drawLabel("S", cx + rx + 22f, cy + 7f, ink, 23f, true)
    drawCircle(ink, 7f, Offset(cx, cy - ry))
    drawLabel("Q", cx, cy - ry - 14f, ink, 22f, true)
    drawCircle(ink, 7f, Offset(cx + rx * 0.5f, cy + ry * 0.86f))
    drawLabel("T", cx + rx * 0.5f + 18f, cy + ry * 0.86f + 22f, ink, 22f, true)
}

private fun DrawScope.drawLogicGateCircuit(ink: Color, primary: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val yA = h * 0.30f
    val yB = h * 0.52f
    val yC = h * 0.74f

    drawLabel("A", w * 0.10f, yA + 8f, ink, 24f, true)
    drawLabel("B", w * 0.10f, yB + 8f, ink, 24f, true)
    drawLine(ink, Offset(w * 0.16f, yA), Offset(w * 0.34f, yA), 3.5f)
    drawLine(ink, Offset(w * 0.16f, yB), Offset(w * 0.34f, yB), 3.5f)

    // OR gate body
    drawRoundRect(primary.copy(alpha = 0.2f), Offset(w * 0.34f, h * 0.20f), Size(w * 0.18f, h * 0.40f), CornerRadius(32f))
    drawRoundRect(primary, Offset(w * 0.34f, h * 0.20f), Size(w * 0.18f, h * 0.40f), CornerRadius(32f), Stroke(3.5f))
    drawLabel("NOR", w * 0.43f, h * 0.43f, primary, 20f, true)
    drawCircle(primary, 7f, Offset(w * 0.535f, h * 0.40f), style = Stroke(3f))

    // Inverter on B -> C
    drawLine(ink, Offset(w * 0.24f, yB), Offset(w * 0.24f, yC), 3f)
    drawLine(ink, Offset(w * 0.24f, yC), Offset(w * 0.38f, yC), 3f)
    val inv = Path().apply {
        moveTo(w * 0.38f, yC - 16f)
        lineTo(w * 0.46f, yC)
        lineTo(w * 0.38f, yC + 16f)
        close()
    }
    drawPath(inv, accent, style = Stroke(3.5f))
    drawCircle(accent, 6f, Offset(w * 0.475f, yC), style = Stroke(3f))
    drawLabel("C", w * 0.53f, yC + 24f, ink, 20f, true)

    // Final NAND gate -> E
    drawLine(ink, Offset(w * 0.55f, h * 0.40f), Offset(w * 0.64f, h * 0.40f), 3.5f)
    drawLabel("D", w * 0.59f, h * 0.32f, primary, 20f, true)
    drawLine(ink, Offset(w * 0.49f, yC), Offset(w * 0.64f, yC), 3.5f)
    drawRoundRect(accent.copy(alpha = 0.2f), Offset(w * 0.64f, h * 0.32f), Size(w * 0.16f, h * 0.48f), CornerRadius(26f))
    drawRoundRect(accent, Offset(w * 0.64f, h * 0.32f), Size(w * 0.16f, h * 0.48f), CornerRadius(26f), Stroke(3.5f))
    drawLabel("NAND", w * 0.72f, h * 0.59f, accent, 18f, true)
    drawCircle(accent, 7f, Offset(w * 0.815f, h * 0.56f), style = Stroke(3f))
    drawLine(ink, Offset(w * 0.83f, h * 0.56f), Offset(w * 0.90f, h * 0.56f), 3.5f)
    drawLabel("E", w * 0.94f, h * 0.58f, ink, 24f, true)
}

private fun DrawScope.drawFallbackSchematic(ink: Color, primary: Color, grid: Color) {
    val w = size.width
    val h = size.height
    drawLine(grid, Offset(w * 0.15f, h * 0.80f), Offset(w * 0.85f, h * 0.80f), 3f)
    drawLine(grid, Offset(w * 0.15f, h * 0.20f), Offset(w * 0.15f, h * 0.80f), 3f)
    drawArrow(Offset(w * 0.22f, h * 0.72f), Offset(w * 0.76f, h * 0.30f), primary, 5f)
    drawLabel("Schematic Reference", w * 0.5f, h * 0.52f, ink, 24f, true)
}
