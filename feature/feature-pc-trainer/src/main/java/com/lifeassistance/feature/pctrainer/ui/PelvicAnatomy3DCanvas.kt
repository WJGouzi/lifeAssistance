package com.lifeassistance.feature.pctrainer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

private data class P3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: P3) = P3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: P3) = P3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = P3(x * s, y * s, z * s)
    fun dot(o: P3) = x * o.x + y * o.y + z * o.z
    fun cross(o: P3) = P3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun norm(): P3 {
        val l = hypot(hypot(x, y), z).coerceAtLeast(1e-5f)
        return P3(x / l, y / l, z / l)
    }
}

private data class P2(val x: Float, val y: Float, val depth: Float)

private class AnatomyCamera(
    val eye: P3,
    target: P3,
    fovRad: Float,
    val w: Float,
    val h: Float,
) {
    private val fwd = (target - eye).norm()
    private val right = fwd.cross(P3(0f, 1f, 0f)).norm()
    private val up = right.cross(fwd).norm()
    private val f = 1f / tan(fovRad * 0.5f)
    private val aspect = (w / h.coerceAtLeast(1f)).coerceAtLeast(0.5f)

    fun project(p: P3): P2 {
        val rel = p - eye
        val cz = rel.dot(fwd).coerceAtLeast(0.35f)
        val cx = rel.dot(right)
        val cy = rel.dot(up)
        val sx = ((cx * (f / aspect)) / cz * 0.5f + 0.5f) * w
        val sy = (0.5f - (cy * f) / cz * 0.5f) * h
        return P2(sx, sy, cz)
    }
}

private data class LabelCallout(
    val text: String,
    val anchor: P3,
    val relX: Float,
    val relY: Float,
    val isPc: Boolean = false,
    val isCalm: Boolean = false,
)

/**
 * Biologically accurate, recognizable 3D Extruded Sagittal Pelvic Anatomy Animation.
 * - Matches anatomy_male_medical.png's sleek dark glowing medical aesthetic for BOTH Male & Female.
 * - Uses true 3D perspective camera projection with multi-layer extruded anatomical cutaway volumes
 *   (back slice, side walls, muscular cavity walls, luminous front cutaway rim, and 3D deforming PC hammock).
 * - Supports 1-finger 3D tilt/orbit rotation + smooth idle 3D parallax sway.
 */
@Composable
fun PelvicAnatomy3DCanvas(
    isMale: Boolean,
    selectedTab: Int,
    trialRunning: Boolean,
    resetTrigger: Int,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    var userYaw by remember(resetTrigger) { mutableFloatStateOf(0.24f) }
    var userPitch by remember(resetTrigger) { mutableFloatStateOf(0.10f) }
    var lastDragMs by remember { mutableLongStateOf(0L) }

    val infinite = rememberInfiniteTransition(label = "bio_3d_anatomy")
    val cycleAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cycleAngle",
    )
    val swayAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "swayAngle",
    )

    val phase = if (trialRunning) 1f else (0.5f - 0.5f * cos(cycleAngle))
    val isLifting = phase >= 0.48f

    val idle = (System.currentTimeMillis() - lastDragMs) > 2500L
    val autoYaw = if (idle) sin(swayAngle) * 0.24f else 0f
    val yaw = (userYaw + autoYaw).coerceIn(-0.78f, 0.78f)
    val pitch = userPitch.coerceIn(-0.36f, 0.42f)

    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF132230), Color(0xFF0C141D), Color(0xFF070C12)),
                )
            )
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    userYaw = (userYaw + drag.x * 0.0075f).coerceIn(-0.75f, 0.75f)
                    userPitch = (userPitch + drag.y * 0.0065f).coerceIn(-0.34f, 0.40f)
                    lastDragMs = System.currentTimeMillis()
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val dist = 4.25f
            val eye = P3(
                x = sin(yaw) * cos(pitch) * dist,
                y = sin(pitch) * dist + 0.02f,
                z = cos(yaw) * cos(pitch) * dist,
            )
            val cam = AnatomyCamera(
                eye = eye,
                target = P3(0.02f, -0.08f, 0f),
                fovRad = (36f * PI / 180.0).toFloat(),
                w = w,
                h = h,
            )

            val lift = phase * 0.13f

            // 1. Subtle 3D perspective floor reference plane
            drawFloorGrid(cam)

            // 2. Human Pelvis & Lower Torso Sagittal Cutaway Silhouette (layered back + front for crisp 3D depth)
            drawPelvisBodySilhouette(cam, isMale)

            // 3. Skeletal Landmarks: Segmented Sacrum/Coccyx Vertebrae + Pubic Symphysis (3D extruded)
            drawSacrumAndPubicBone(cam)

            // 4. Tab 1: Calm Stationary Abdominal Wall & Gluteal Zones (Anti-compensation visual)
            if (selectedTab == 1) {
                drawExtrudedOrgan(
                    cam = cam,
                    outline = listOf(
                        Pair(-1.10f, 1.05f), Pair(-1.26f, 0.72f), Pair(-1.28f, 0.25f),
                        Pair(-1.12f, -0.02f), Pair(-0.98f, 0.22f), Pair(-0.98f, 0.85f),
                    ),
                    zFront = 0.16f, zBack = -0.16f,
                    fillColor = Color(0x2838BDF8), sideColor = Color(0x220284C7),
                    strokeColor = Color(0x9938BDF8), strokeWidth = 1.6.dp.toPx(),
                )
                drawExtrudedOrgan(
                    cam = cam,
                    outline = listOf(
                        Pair(1.18f, 0.35f), Pair(1.44f, 0.02f), Pair(1.46f, -0.52f),
                        Pair(1.22f, -0.82f), Pair(1.04f, -0.45f), Pair(1.06f, 0.08f),
                    ),
                    zFront = 0.16f, zBack = -0.16f,
                    fillColor = Color(0x2838BDF8), sideColor = Color(0x220284C7),
                    strokeColor = Color(0x9938BDF8), strokeWidth = 1.6.dp.toPx(),
                )
            }

            // 5. Tab 2: Animated 3D Diaphragm Dome synced IN-PHASE with PC muscle
            if (selectedTab == 2) {
                drawDiaphragm3D(cam, phase)
            }

            // 6. Posterior Organ: Anatomically Accurate Rectum & Anal Canal (cutaway with lumen + haustra curve)
            drawRectumCutaway3D(cam, lift)

            // 7. Anterior Organ: Anatomically Accurate Hollow Bladder (outer detrusor wall + inner cavity!)
            drawBladderCutaway3D(cam, lift, isMale)

            // 8. Gender-Specific Biologically Accurate 3D Cutaway Organs (unified dark medical style!)
            if (isMale) {
                drawMaleOrgansCutaway3D(cam, lift)
            } else {
                drawFemaleOrgansCutaway3D(cam, lift, phase)
            }

            // 9. HERO: 3D Extruded Bioluminescent PC Muscle Hammock (pubic bone -> under organs -> coccyx)
            drawPcMuscleHammock3D(cam, phase, cycleAngle)

            // 10. Animated 3D Upward Glowing Force Arrows beneath the PC Hammock
            draw3DForceArrows(cam, phase, isLifting, cycleAngle)

            // 11. Crisp 3D-Projected Anatomical Callout Labels & Leader Lines
            drawAnatomicalLabels(cam, textMeasurer, isMale, selectedTab, phase, lift)
        }

        // Top-right 3D badge
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xB80F1722),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 10.dp),
        ) {
            Text(
                text = "3D 医学解剖 · 拖拽旋转",
                fontSize = 10.sp,
                color = Color(0xFFD0DCEB),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        // Bottom dynamic contraction/relaxation status pill
        val pillBg = if (selectedTab == 1 || isLifting) Color(0xF010B981) else Color(0xEC38BDF8)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = pillBg,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = when (selectedTab) {
                    0 -> if (isLifting) "▲ PC 肌悬吊带：向内向上提拉 ▲" else "▼ PC 肌悬吊带：彻底下沉放松 ▼"
                    1 -> "✓ 小腹与臀部静止松软 · 仅深层盆底提拉"
                    else -> if (isLifting) "呼气上提 · 横膈膜与盆底同步升起" else "吸气下沉 · 横膈膜与盆底同步舒展"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF04140E),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

// ---- Smooth Catmull-Rom Sampling for Organic Biological Curves ----
private fun sampleClosedSpline(pts: List<Pair<Float, Float>>, stepsPerSeg: Int = 5): List<Pair<Float, Float>> {
    val n = pts.size
    val out = ArrayList<Pair<Float, Float>>(n * stepsPerSeg)
    for (i in 0 until n) {
        val p0 = pts[(i - 1 + n) % n]
        val p1 = pts[i]
        val p2 = pts[(i + 1) % n]
        val p3 = pts[(i + 2) % n]
        for (s in 0 until stepsPerSeg) {
            val t = s.toFloat() / stepsPerSeg
            val t2 = t * t
            val t3 = t2 * t
            val x = 0.5f * (
                (2f * p1.first) +
                    (-p0.first + p2.first) * t +
                    (2f * p0.first - 5f * p1.first + 4f * p2.first - p3.first) * t2 +
                    (-p0.first + 3f * p1.first - 3f * p2.first + p3.first) * t3
                )
            val y = 0.5f * (
                (2f * p1.second) +
                    (-p0.second + p2.second) * t +
                    (2f * p0.second - 5f * p1.second + 4f * p2.second - p3.second) * t2 +
                    (-p0.second + 3f * p1.second - 3f * p2.second + p3.second) * t3
                )
            out.add(Pair(x, y))
        }
    }
    return out
}

private fun DrawScope.drawExtrudedOrgan(
    cam: AnatomyCamera,
    outline: List<Pair<Float, Float>>,
    zFront: Float,
    zBack: Float,
    fillColor: Color,
    sideColor: Color,
    strokeColor: Color,
    strokeWidth: Float,
    smooth: Boolean = true,
) {
    val pts = if (smooth) sampleClosedSpline(outline, 4) else outline
    val front2d = pts.map { cam.project(P3(it.first, it.second, zFront)) }
    val back2d = pts.map { cam.project(P3(it.first, it.second, zBack)) }

    // 1. Back cutaway face (gives true 3D volume depth)
    val backPath = Path().apply {
        back2d.forEachIndexed { idx, p -> if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    drawPath(backPath, color = sideColor.copy(alpha = (sideColor.alpha * 0.7f).coerceIn(0f, 1f)), style = Fill)
    drawPath(backPath, color = strokeColor.copy(alpha = 0.25f), style = Stroke(width = strokeWidth * 0.7f))

    // 2. Extruded 3D side-wall ribbon connecting front & back cross-section faces
    val quad = Path()
    for (i in pts.indices) {
        val next = (i + 1) % pts.size
        quad.reset()
        quad.moveTo(front2d[i].x, front2d[i].y)
        quad.lineTo(front2d[next].x, front2d[next].y)
        quad.lineTo(back2d[next].x, back2d[next].y)
        quad.lineTo(back2d[i].x, back2d[i].y)
        quad.close()
        drawPath(quad, color = sideColor, style = Fill)
    }

    // 3. Front medical cutaway face + crisp luminous anatomical outline
    val frontPath = Path().apply {
        front2d.forEachIndexed { idx, p -> if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    drawPath(frontPath, color = fillColor, style = Fill)
    drawPath(
        frontPath,
        color = strokeColor,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawFloorGrid(cam: AnatomyCamera) {
    val y = -1.38f
    val c = Color(0xFF38BDF8).copy(alpha = 0.10f)
    for (x in listOf(-1.4f, -0.7f, 0f, 0.7f, 1.4f)) {
        val a = cam.project(P3(x, y, -0.9f))
        val b = cam.project(P3(x, y, 0.9f))
        drawLine(c, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 1f)
    }
    for (z in listOf(-0.9f, -0.45f, 0f, 0.45f, 0.9f)) {
        val a = cam.project(P3(-1.4f, y, z))
        val b = cam.project(P3(1.4f, y, z))
        drawLine(c, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 1f)
    }
}

private fun DrawScope.drawPelvisBodySilhouette(cam: AnatomyCamera, isMale: Boolean) {
    // Recognizable sagittal lower-abdomen / perineum / gluteal body contour matching anatomy_male_medical.png
    val contour = if (isMale) {
        listOf(
            Pair(-1.02f, 1.15f), Pair(-0.96f, 0.55f), Pair(-0.88f, 0.05f),
            Pair(-1.14f, -0.18f), Pair(-1.26f, -0.58f), Pair(-1.22f, -1.04f),
            Pair(-1.04f, -1.04f), Pair(-0.96f, -0.62f), Pair(-0.88f, -0.75f),
            Pair(-0.92f, -1.10f), Pair(-0.66f, -1.16f), Pair(-0.52f, -0.86f),
            Pair(-0.34f, -0.62f), Pair(0.18f, -0.66f), Pair(0.56f, -0.62f),
            Pair(0.84f, -0.72f), Pair(1.16f, -0.45f), Pair(1.26f, 0.25f),
            Pair(1.12f, 1.15f),
        )
    } else {
        listOf(
            Pair(-1.02f, 1.15f), Pair(-0.96f, 0.55f), Pair(-0.88f, -0.08f),
            Pair(-0.74f, -0.58f), Pair(-0.56f, -0.78f), Pair(-0.22f, -0.78f),
            Pair(0.24f, -0.74f), Pair(0.58f, -0.68f), Pair(0.86f, -0.76f),
            Pair(1.18f, -0.46f), Pair(1.28f, 0.25f), Pair(1.14f, 1.15f),
        )
    }
    listOf(-0.22f to 0.22f, 0.22f to 0.45f).forEach { (z, alpha) ->
        val path = Path()
        contour.forEachIndexed { idx, (x, y) ->
            val p = cam.project(P3(x, y, z))
            if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(
            path,
            color = Color(0xFF64748B).copy(alpha = alpha),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun DrawScope.drawSacrumAndPubicBone(cam: AnatomyCamera) {
    // Pubic symphysis (oval anatomical bone anterior to bladder)
    drawExtrudedOrgan(
        cam = cam,
        outline = listOf(
            Pair(-0.78f, 0.14f), Pair(-0.62f, 0.02f), Pair(-0.58f, -0.22f),
            Pair(-0.72f, -0.34f), Pair(-0.84f, -0.18f),
        ),
        zFront = 0.12f, zBack = -0.12f,
        fillColor = Color(0x66475569), sideColor = Color(0x44334155),
        strokeColor = Color(0xAA94A3B8), strokeWidth = 1.6.dp.toPx(),
    )

    // Segmented Sacrum & Coccyx vertebrae (5 curved vertebral segments)
    val segs = listOf(
        listOf(Pair(0.96f, 0.96f), Pair(1.10f, 0.94f), Pair(1.12f, 0.68f), Pair(0.98f, 0.70f)),
        listOf(Pair(0.98f, 0.64f), Pair(1.12f, 0.62f), Pair(1.10f, 0.38f), Pair(0.97f, 0.40f)),
        listOf(Pair(0.97f, 0.34f), Pair(1.09f, 0.32f), Pair(1.04f, 0.10f), Pair(0.93f, 0.13f)),
        listOf(Pair(0.92f, 0.07f), Pair(1.02f, 0.04f), Pair(0.95f, -0.14f), Pair(0.86f, -0.10f)),
        listOf(Pair(0.85f, -0.15f), Pair(0.93f, -0.18f), Pair(0.84f, -0.32f), Pair(0.77f, -0.27f)),
    )
    segs.forEach { poly ->
        drawExtrudedOrgan(
            cam = cam, outline = poly, zFront = 0.11f, zBack = -0.11f,
            fillColor = Color(0x5A475569), sideColor = Color(0x40334155),
            strokeColor = Color(0x9994A3B8), strokeWidth = 1.3.dp.toPx(),
            smooth = false,
        )
    }
}

private fun DrawScope.drawBladderCutaway3D(cam: AnatomyCamera, lift: Float, isMale: Boolean) {
    val bx = if (isMale) 0f else -0.08f
    val by = lift
    // Outer muscular bladder wall
    val outer = listOf(
        Pair(-0.56f + bx, 0.46f + by),
        Pair(-0.28f + bx, 0.74f + by),
        Pair(0.14f + bx, 0.68f + by),
        Pair(0.30f + bx, 0.38f + by),
        Pair(0.08f + bx, 0.14f + by),
        Pair(-0.24f + bx, 0.10f + by),
        Pair(-0.52f + bx, 0.22f + by),
    )
    drawExtrudedOrgan(
        cam = cam, outline = outer, zFront = 0.18f, zBack = -0.18f,
        fillColor = Color(0x441E3A5F), sideColor = Color(0x30162E4D),
        strokeColor = Color(0xCC64748B), strokeWidth = 2.0.dp.toPx(),
    )
    // Inner dark cavity (lumen) — makes bladder instantly recognizable as a medical cross-section!
    val inner = listOf(
        Pair(-0.46f + bx, 0.44f + by),
        Pair(-0.24f + bx, 0.64f + by),
        Pair(0.08f + bx, 0.59f + by),
        Pair(0.20f + bx, 0.37f + by),
        Pair(0.02f + bx, 0.20f + by),
        Pair(-0.22f + bx, 0.18f + by),
        Pair(-0.43f + bx, 0.27f + by),
    )
    drawExtrudedOrgan(
        cam = cam, outline = inner, zFront = 0.19f, zBack = 0.02f,
        fillColor = Color(0xAA0C1724), sideColor = Color(0x440A121C),
        strokeColor = Color(0xAA38BDF8), strokeWidth = 1.4.dp.toPx(),
    )
}

private fun DrawScope.drawRectumCutaway3D(cam: AnatomyCamera, lift: Float) {
    // Recognizable curved posterior rectum + narrowing anal canal with anorectal angle responding to PC lift!
    val kink = lift * 0.65f
    val rectum = listOf(
        Pair(0.56f, 0.96f),
        Pair(0.78f, 0.92f),
        Pair(0.84f, 0.52f),
        Pair(0.82f, 0.12f),
        Pair(0.68f - kink * 0.5f, -0.24f + lift * 0.3f),
        Pair(0.64f - kink * 0.3f, -0.58f + lift * 0.2f),
        Pair(0.70f, -0.76f),
        Pair(0.54f, -0.78f),
        Pair(0.48f - kink * 0.4f, -0.52f + lift * 0.25f),
        Pair(0.46f - kink * 0.6f, -0.18f + lift * 0.3f),
        Pair(0.56f, 0.20f),
        Pair(0.54f, 0.60f),
    )
    drawExtrudedOrgan(
        cam = cam, outline = rectum, zFront = 0.15f, zBack = -0.15f,
        fillColor = Color(0x501E293B), sideColor = Color(0x34151F2E),
        strokeColor = Color(0xBB64748B), strokeWidth = 1.9.dp.toPx(),
    )
    // Inner rectal lumen line
    val lumenPts = listOf(
        Pair(0.66f, 0.90f), Pair(0.69f, 0.46f), Pair(0.66f, 0.08f),
        Pair(0.56f - kink * 0.5f, -0.24f + lift * 0.3f),
        Pair(0.56f - kink * 0.3f, -0.56f + lift * 0.2f),
        Pair(0.62f, -0.75f),
    )
    val lp = Path()
    lumenPts.forEachIndexed { i, (x, y) ->
        val p = cam.project(P3(x, y, 0.16f))
        if (i == 0) lp.moveTo(p.x, p.y) else lp.lineTo(p.x, p.y)
    }
    drawPath(lp, color = Color(0x5594A3B8), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawMaleOrgansCutaway3D(cam: AnatomyCamera, lift: Float) {
    // 1. Seminal Vesicle (posterior to bladder neck)
    drawExtrudedOrgan(
        cam = cam,
        outline = listOf(
            Pair(0.08f, 0.16f + lift), Pair(0.32f, 0.30f + lift),
            Pair(0.36f, 0.18f + lift), Pair(0.14f, 0.06f + lift),
        ),
        zFront = 0.12f, zBack = -0.12f,
        fillColor = Color(0x55334155), sideColor = Color(0x38233044),
        strokeColor = Color(0x9994A3B8), strokeWidth = 1.4.dp.toPx(),
    )

    // 2. Prostate Gland (chestnut-shaped directly beneath bladder neck, enclosing urethra)
    drawExtrudedOrgan(
        cam = cam,
        outline = listOf(
            Pair(-0.22f, 0.12f + lift),
            Pair(0.06f, 0.12f + lift),
            Pair(0.14f, -0.06f + lift),
            Pair(0.02f, -0.24f + lift),
            Pair(-0.20f, -0.22f + lift),
            Pair(-0.28f, -0.04f + lift),
        ),
        zFront = 0.16f, zBack = -0.16f,
        fillColor = Color(0x66244462), sideColor = Color(0x441B344D),
        strokeColor = Color(0xCC7DD3FC), strokeWidth = 1.8.dp.toPx(),
    )

    // 3. Testis & Scrotal Cutaway (subtly elevates on PC contraction)
    drawExtrudedOrgan(
        cam = cam,
        outline = listOf(
            Pair(-0.74f, -0.68f + lift * 0.55f),
            Pair(-0.56f, -0.76f + lift * 0.55f),
            Pair(-0.54f, -1.00f + lift * 0.55f),
            Pair(-0.70f, -1.10f + lift * 0.55f),
            Pair(-0.84f, -0.98f + lift * 0.55f),
            Pair(-0.84f, -0.76f + lift * 0.55f),
        ),
        zFront = 0.14f, zBack = -0.14f,
        fillColor = Color(0x441E293B), sideColor = Color(0x2E151E2B),
        strokeColor = Color(0xAA64748B), strokeWidth = 1.6.dp.toPx(),
    )

    // 4. Male Urethra Canal (continuous luminous cyan curve through prostate -> corpus -> tip)
    val urethra = listOf(
        P3(-0.08f, 0.18f + lift, 0.17f),
        P3(-0.06f, -0.06f + lift, 0.17f),
        P3(-0.10f, -0.32f + lift * 0.65f, 0.17f),
        P3(-0.34f, -0.44f + lift * 0.35f, 0.17f),
        P3(-0.78f, -0.36f, 0.17f),
        P3(-1.08f, -0.50f, 0.17f),
        P3(-1.14f, -0.98f, 0.17f),
    )
    val upath = Path()
    urethra.forEachIndexed { idx, p3 ->
        val p = cam.project(p3)
        if (idx == 0) upath.moveTo(p.x, p.y) else upath.lineTo(p.x, p.y)
    }
    drawPath(upath, color = Color(0x4438BDF8), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(upath, color = Color(0xEE7DD3FC), style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawFemaleOrgansCutaway3D(cam: AnatomyCamera, lift: Float, phase: Float) {
    // 1. Anteverted Uterus (pear-shaped thick muscular wall + glowing endometrial cavity — 100% dark medical style!)
    val uterusOuter = listOf(
        Pair(-0.14f, 0.72f + lift),
        Pair(0.18f, 0.90f + lift),
        Pair(0.44f, 0.76f + lift),
        Pair(0.46f, 0.44f + lift),
        Pair(0.32f, 0.14f + lift),
        Pair(0.14f, 0.10f + lift),
        Pair(0.10f, 0.34f + lift),
        Pair(-0.12f, 0.50f + lift),
    )
    drawExtrudedOrgan(
        cam = cam, outline = uterusOuter, zFront = 0.17f, zBack = -0.17f,
        fillColor = Color(0x55274066), sideColor = Color(0x381D314F),
        strokeColor = Color(0xCC7DD3FC), strokeWidth = 2.0.dp.toPx(),
    )
    // Inner uterine endometrial cavity
    val uterusCavity = listOf(
        Pair(0.02f, 0.66f + lift),
        Pair(0.22f, 0.76f + lift),
        Pair(0.32f, 0.60f + lift),
        Pair(0.24f, 0.22f + lift),
        Pair(0.18f, 0.24f + lift),
        Pair(0.20f, 0.52f + lift),
    )
    drawExtrudedOrgan(
        cam = cam, outline = uterusCavity, zFront = 0.18f, zBack = 0.04f,
        fillColor = Color(0xAA0C1724), sideColor = Color(0x440A121C),
        strokeColor = Color(0x9938BDF8), strokeWidth = 1.3.dp.toPx(),
    )

    // 2. Vaginal Canal (angled muscular tube passing through pelvic floor hiatus — visibly supported & gently narrowed!)
    val narrow = phase * 0.035f
    val vagina = listOf(
        Pair(0.12f, 0.16f + lift * 0.85f),
        Pair(0.32f, 0.14f + lift * 0.85f),
        Pair(0.20f - narrow, -0.26f + lift * 0.55f),
        Pair(0.08f - narrow, -0.72f + lift * 0.2f),
        Pair(-0.08f + narrow, -0.72f + lift * 0.2f),
        Pair(0.02f + narrow, -0.26f + lift * 0.55f),
    )
    drawExtrudedOrgan(
        cam = cam, outline = vagina, zFront = 0.15f, zBack = -0.15f,
        fillColor = Color(0x48164E63), sideColor = Color(0x300E3746),
        strokeColor = Color(0xCC5EEAD4), strokeWidth = 1.8.dp.toPx(),
    )

    // 3. Female Urethra (short anterior luminous cyan canal from bladder neck downward)
    val urethra = listOf(
        P3(-0.24f, 0.12f + lift, 0.17f),
        P3(-0.30f, -0.22f + lift * 0.5f, 0.17f),
        P3(-0.36f, -0.68f, 0.17f),
    )
    val upath = Path()
    urethra.forEachIndexed { idx, p3 ->
        val p = cam.project(p3)
        if (idx == 0) upath.moveTo(p.x, p.y) else upath.lineTo(p.x, p.y)
    }
    drawPath(upath, color = Color(0x4438BDF8), style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
    drawPath(upath, color = Color(0xEE7DD3FC), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.drawPcMuscleHammock3D(cam: AnatomyCamera, phase: Float, cycleAngle: Float) {
    // Anatomically accurate Pubococcygeus (PC) Muscle Sling spanning from Pubic Symphysis (-0.72, -0.30)
    // cradling under urethra/prostate/vagina & rectum up to Coccyx (0.86, -0.22)!
    val segs = 22
    fun slingCenter(t: Float): Pair<Float, Float> {
        val x = -0.72f + t * 1.58f
        val arch = sin(t * PI.toFloat()).coerceAtLeast(0f)
        val baseY = -0.32f - 0.28f * arch + 0.10f * t
        val liftY = 0.25f * phase * arch.pow(0.85f)
        return Pair(x, baseY + liftY)
    }

    val zLayers = listOf(-0.22f, -0.08f, 0.08f, 0.22f)
    val ribbonThick = 0.085f + 0.025f * phase

    // Draw back-to-front 3D hammock ribbon layers with glowing emerald muscle fibers!
    zLayers.forEachIndexed { layerIdx, z ->
        val topPts = ArrayList<P2>(segs + 1)
        val botPts = ArrayList<P2>(segs + 1)
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val (cx, cy) = slingCenter(t)
            val bowl = 0.07f * (z / 0.22f) * (z / 0.22f) * (1f - 0.35f * phase)
            val halfT = ribbonThick * (0.55f + 0.45f * sin(t * PI.toFloat()))
            topPts.add(cam.project(P3(cx, cy + halfT + bowl, z)))
            botPts.add(cam.project(P3(cx, cy - halfT + bowl, z)))
        }
        val poly = Path().apply {
            topPts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            for (i in segs downTo 0) lineTo(botPts[i].x, botPts[i].y)
            close()
        }
        val layerAlpha = (0.20f + 0.14f * layerIdx) * (0.72f + 0.28f * phase)
        drawPath(
            poly,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF059669).copy(alpha = layerAlpha),
                    Color(0xFF34D399).copy(alpha = (layerAlpha * 1.35f).coerceAtMost(0.92f)),
                    Color(0xFF10B981).copy(alpha = layerAlpha),
                ),
            ),
        )
    }

    // Bright glowing striated muscle fibers on the front cutaway plane
    for (fiber in -1..1) {
        val fp = Path()
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val (cx, cy) = slingCenter(t)
            val offset = fiber * 0.036f * sin(t * PI.toFloat())
            val p = cam.project(P3(cx, cy + offset, 0.23f))
            if (i == 0) fp.moveTo(p.x, p.y) else fp.lineTo(p.x, p.y)
        }
        val pulse = 0.55f + 0.45f * phase
        if (fiber == 0) {
            drawPath(fp, color = Color(0xFF34D399).copy(alpha = pulse * 0.45f), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
            drawPath(fp, color = Color(0xFF6EE7B7).copy(alpha = pulse), style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
        } else {
            drawPath(fp, color = Color(0xFF34D399).copy(alpha = pulse * 0.7f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawDiaphragm3D(cam: AnatomyCamera, phase: Float) {
    // 3D Diaphragm Dome above pelvic cavity moving in-phase with PC hammock
    val segs = 16
    listOf(-0.20f, 0f, 0.20f).forEachIndexed { idx, z ->
        val pth = Path()
        for (i in 0..segs) {
            val uf = (i.toFloat() / segs) * 2f - 1f
            val dome = (1f - uf * uf * 0.85f).coerceAtLeast(0f)
            val y = 1.02f + dome * (0.16f + 0.22f * phase) - (1f - phase) * 0.12f
            val p = cam.project(P3(uf * 0.96f, y, z))
            if (i == 0) pth.moveTo(p.x, p.y) else pth.lineTo(p.x, p.y)
        }
        drawPath(
            pth,
            color = Color(0xFF38BDF8).copy(alpha = if (idx == 1) 0.85f else 0.35f),
            style = Stroke(width = if (idx == 1) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.draw3DForceArrows(cam: AnatomyCamera, phase: Float, isLifting: Boolean, cycleAngle: Float) {
    val col = if (isLifting) Color(0xFF34D399) else Color(0xFF38BDF8)
    val alpha = 0.55f + 0.43f * phase
    listOf(-0.18f to 0.14f, 0.32f to 0.18f).forEachIndexed { idx, (ax, az) ->
        val bob = sin(cycleAngle + idx * 0.8f) * 0.025f
        val y0 = -1.04f + phase * 0.24f + bob
        val y1 = y0 + 0.34f
        val base = cam.project(P3(ax, y0, az))
        val tip = cam.project(P3(ax, y1, az))
        val wl = cam.project(P3(ax - 0.10f, y1 - 0.11f, az))
        val wr = cam.project(P3(ax + 0.10f, y1 - 0.11f, az))

        drawLine(col.copy(alpha = alpha * 0.32f), Offset(base.x, base.y), Offset(tip.x, tip.y), strokeWidth = 10.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col.copy(alpha = alpha), Offset(base.x, base.y), Offset(tip.x, tip.y), strokeWidth = 3.4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col.copy(alpha = alpha), Offset(tip.x, tip.y), Offset(wl.x, wl.y), strokeWidth = 3.4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(col.copy(alpha = alpha), Offset(tip.x, tip.y), Offset(wr.x, wr.y), strokeWidth = 3.4.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawAnatomicalLabels(
    cam: AnatomyCamera,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    isMale: Boolean,
    selectedTab: Int,
    phase: Float,
    lift: Float,
) {
    val w = size.width
    val h = size.height
    val specs = if (isMale) {
        mutableListOf(
            LabelCallout("膀胱", P3(-0.18f, 0.44f, 0.19f), relX = -0.84f, relY = 0.46f),
            LabelCallout("前列腺", P3(-0.08f, -0.05f, 0.17f), relX = -0.82f, relY = 0.12f),
            LabelCallout("尿道", P3(-0.96f, -0.44f, 0.17f), relX = -0.86f, relY = -0.32f),
            LabelCallout("肛门", P3(0.62f, -0.68f, 0.16f), relX = 0.84f, relY = -0.44f),
            LabelCallout("PC 肌悬吊带 ▲", P3(0.08f, -0.52f, 0.23f), relX = 0.44f, relY = -0.78f, isPc = true),
        )
    } else {
        mutableListOf(
            LabelCallout("子宫", P3(0.24f, 0.62f, 0.18f), relX = 0.78f, relY = 0.56f),
            LabelCallout("膀胱", P3(-0.24f, 0.44f, 0.19f), relX = -0.84f, relY = 0.46f),
            LabelCallout("尿道", P3(-0.32f, -0.36f, 0.17f), relX = -0.86f, relY = -0.28f),
            LabelCallout("阴道", P3(0.10f, -0.28f, 0.16f), relX = 0.84f, relY = -0.06f),
            LabelCallout("肛门", P3(0.62f, -0.68f, 0.16f), relX = 0.84f, relY = -0.44f),
            LabelCallout("PC 肌悬吊带 ▲", P3(0.06f, -0.52f, 0.23f), relX = 0.40f, relY = -0.78f, isPc = true),
        )
    }
    if (selectedTab == 1) {
        specs.add(LabelCallout("小腹松软 ✓", P3(-1.12f, 0.54f, 0.16f), relX = -0.66f, relY = 0.78f, isCalm = true))
        specs.add(LabelCallout("臀部松软 ✓", P3(1.30f, -0.14f, 0.16f), relX = 0.74f, relY = 0.22f, isCalm = true))
    } else if (selectedTab == 2) {
        specs.add(LabelCallout("横膈膜 · 同步升降", P3(0f, 1.12f, 0.1f), relX = 0f, relY = 0.82f, isCalm = true))
    }

    for (spec in specs) {
        val dy = if (spec.isPc) phase * 0.22f else lift * 0.65f
        val proj = cam.project(P3(spec.anchor.x, spec.anchor.y + dy, spec.anchor.z))
        val lx = (w * 0.5f + spec.relX * w * 0.42f).coerceIn(50.dp.toPx(), w - 50.dp.toPx())
        val ly = (h * 0.5f - spec.relY * h * 0.41f).coerceIn(22.dp.toPx(), h - 40.dp.toPx())

        val lineColor = if (spec.isPc) Color(0xFF34D399) else Color(0xFF38BDF8)
        drawLine(lineColor.copy(alpha = 0.80f), Offset(proj.x, proj.y), Offset(lx, ly), strokeWidth = 1.3.dp.toPx())
        drawCircle(lineColor, radius = 3.dp.toPx(), center = Offset(proj.x, proj.y))

        val measured = textMeasurer.measure(
            text = spec.text,
            style = TextStyle(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (spec.isPc) Color(0xFF6EE7B7) else Color(0xFFE2F1FF),
            ),
        )
        val padH = 6.dp.toPx()
        val padV = 2.5.dp.toPx()
        val boxW = measured.size.width + padH * 2
        val boxH = measured.size.height + padV * 2
        val left = (lx - boxW * 0.5f).coerceIn(4.dp.toPx(), w - boxW - 4.dp.toPx())
        val top = (ly - boxH * 0.5f).coerceIn(4.dp.toPx(), h - boxH - 36.dp.toPx())

        drawRoundRect(
            color = if (spec.isPc) Color(0xCC06281E) else Color(0xBD0B121A),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(999f, 999f),
        )
        drawRoundRect(
            color = lineColor.copy(alpha = if (spec.isPc) 0.65f else 0.34f),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(999f, 999f),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawText(measured, topLeft = Offset(left + padH, top + padV))
    }
}
