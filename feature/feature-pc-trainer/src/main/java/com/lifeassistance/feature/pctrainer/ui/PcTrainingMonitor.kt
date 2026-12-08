package com.lifeassistance.feature.pctrainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.feature.pctrainer.data.ExerciseKind
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import com.lifeassistance.feature.pctrainer.training.TrainingPhase

internal val TrainingPreviewWidth = 111.dp
internal val TrainingPreviewHeight = 123.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PcTrainingMonitor(
    training: PcTrainingSession,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    floating: Boolean = false,
    interactive: Boolean = true,
) {
    val current by training.state.collectAsStateWithLifecycle()
    val session = current ?: return
    val progress = session.progress
    val exercise = session.stage.exercises[progress.exerciseIdx]
    val phase = progress.phase
    val completed = phase == TrainingPhase.COMPLETED
    val canPause = !completed && !session.isHeadsetDisconnected && !session.isStopConfirmationOpen
    val palette = MaterialTheme.colorScheme
    val ink = if (floating) Color(0xFFF1F5F9) else palette.onSurface
    val secondaryInk = if (floating) Color(0xFFC8D7E5) else palette.onSurfaceVariant
    val ringColor = when {
        session.isBlocked && !completed -> secondaryInk
        phase == TrainingPhase.RELAX -> Color(0xFF38BDF8)
        phase == TrainingPhase.INTER_SET_REST -> Color(0xFFE6A93F)
        else -> palette.primary
    }
    val stageLabel = when {
        completed -> "待打卡"
        session.isHeadsetDisconnected -> "耳机断开"
        session.isBlocked -> "已暂停"
        phase == TrainingPhase.INTRO_GREETING || phase == TrainingPhase.INTRO_COUNTDOWN -> "准备"
        phase == TrainingPhase.CONTRACT -> if (exercise.kind == ExerciseKind.REVERSE_RELAX) "轻吸" else "收紧"
        phase == TrainingPhase.RELAX -> "放松"
        else -> "休息"
    }
    val totalMs = progress.phaseTotalMs.coerceAtLeast(1)
    val fraction = when (phase) {
        TrainingPhase.COMPLETED -> 1f
        TrainingPhase.INTRO_COUNTDOWN -> (progress.introStep - 1 + progress.remainingMs.toFloat() / totalMs) / 3f
        else -> progress.remainingMs.toFloat() / totalMs
    }.coerceIn(0f, 1f)
    val seconds = if (phase == TrainingPhase.INTRO_COUNTDOWN) progress.introStep else (progress.remainingMs + 999) / 1_000
    val shape = RoundedCornerShape(if (floating) 12.dp else 18.dp)
    val bounds = if (floating) Modifier.size(TrainingPreviewWidth * 0.6f, TrainingPreviewHeight * 0.6f)
        else Modifier.fillMaxWidth().height(152.dp)
    val compactText = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))

    Box(
        modifier.then(bounds).clip(shape)
            .border(1.dp, ringColor.copy(alpha = 0.42f), shape)
            .clickable(enabled = interactive, onClickLabel = if (completed) "填写训练体感" else "展开训练", role = Role.Button, onClick = onExpand),
    ) {
        val glass = if (floating) Color(0xFF142436).copy(alpha = 0.86f) else palette.surface.copy(alpha = 0.66f)
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(listOf(glass.copy(alpha = glass.alpha * 0.8f), glass)),
            ),
        )
        Canvas(Modifier.matchParentSize().blur(10.dp)) {
            drawRect(Brush.radialGradient(
                listOf(ringColor.copy(alpha = if (floating) 0.27f else 0.32f), Color.Transparent),
                center = Offset(size.width * 0.22f, size.height * 0.20f),
                radius = size.maxDimension * 0.82f,
            ))
            drawRect(Brush.radialGradient(
                listOf(Color(0x3038BDF8), Color.Transparent),
                center = Offset(size.width, size.height),
                radius = size.maxDimension * 0.75f,
            ))
        }
        if (floating && !session.isBlocked && !completed) {
            PelvicFloor3DWebView(
                page = PelvicFloorPage.TRAINING,
                isMale = session.plan.audience != ProfileGender.FEMALE,
                resetTrigger = 0,
                mini = true,
                interactive = false,
                modifier = Modifier.align(Alignment.Center).size(55.dp, 32.dp).clip(RoundedCornerShape(8.dp)),
            )
        }

        Column(
            modifier = Modifier.matchParentSize().padding(if (floating) 4.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (floating) 1.dp else 4.dp),
        ) {
            Text(
                text = if (completed) "训练已完成" else exercise.name,
                modifier = Modifier.fillMaxWidth().basicMarquee(),
                style = compactText,
                color = ink,
                fontSize = if (floating) 9.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val ringSize = if (floating) 30.dp else 68.dp
                Canvas(Modifier.size(ringSize).background(if (floating) Color(0xAA090E1E) else Color.Transparent, CircleShape)) {
                    val stroke = Stroke(if (floating) 1.5.dp.toPx() else 3.dp.toPx(), cap = StrokeCap.Round)
                    val inset = stroke.width / 2
                    val origin = Offset(inset, inset)
                    val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
                    drawArc(ringColor.copy(alpha = 0.24f), -90f, 360f, false, origin, arcSize, style = stroke)
                    drawArc(ringColor, -90f, 360f * fraction, false, origin, arcSize, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (completed) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = ringColor, modifier = Modifier.size(if (floating) 12.dp else 26.dp))
                    } else {
                        Text(seconds.toString(), color = ink, style = compactText, fontSize = if (floating) 12.sp else 25.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(stageLabel, color = secondaryInk, style = compactText, fontSize = if (floating) 7.sp else 10.sp, maxLines = 1)
                }
            }
            Row(
                Modifier.fillMaxWidth().height(if (floating) 20.dp else 34.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val sets = "${progress.currentSet}/${exercise.sets} 组"
                val reps = "${progress.currentRep}/${exercise.reps} 次"
                if (floating) {
                    Column {
                        Text(sets, color = ink, style = compactText, fontSize = 8.sp, maxLines = 1)
                        Text(reps, color = ink, style = compactText, fontSize = 8.sp, maxLines = 1)
                    }
                } else {
                    Text("$sets  $reps", color = ink, style = compactText, fontSize = 10.sp, maxLines = 1)
                }
                if (canPause) {
                    val pauseShape = RoundedCornerShape(if (floating) 6.dp else 10.dp)
                    Box(
                        modifier = Modifier.size(if (floating) 23.dp else 36.dp, if (floating) 20.dp else 34.dp)
                            .clip(pauseShape)
                            .background(if (floating) Color(0xFF26374B) else palette.surfaceVariant)
                            .clickable(enabled = interactive, role = Role.Button, onClick = training::togglePause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (session.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (session.isPaused) "继续训练" else "暂停训练",
                            tint = ink,
                            modifier = Modifier.size(if (floating) 13.dp else 18.dp),
                        )
                    }
                }
            }
        }
    }
}
