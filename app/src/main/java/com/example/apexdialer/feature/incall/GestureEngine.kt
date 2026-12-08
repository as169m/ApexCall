package com.example.apexdialer.feature.incall

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apexdialer.core.database.entities.GestureConfigurationEntity
import com.example.apexdialer.core.designsystem.ApexColors
import com.example.apexdialer.core.designsystem.parseHexColor
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class GestureStyleType(val key: String, val displayName: String, val subtitle: String) {
    VERTICAL_DRAG("VERTICAL_DRAG", "Vertical Drag", "Swipe up to answer, swipe down to decline"),
    DUAL_VERTICAL_SLIDERS("DUAL_VERTICAL_SLIDERS", "Dual Vertical Sliders", "Slide green up to answer, red up to decline"),
    HORIZONTAL_SLIDER("HORIZONTAL_SLIDER", "Horizontal Slider", "Swipe right to answer, left to decline"),
    IPHONE_SLIDER("IPHONE_SLIDER", "Slide to Answer", "Full-width slide track with decline button"),
    CLASSIC_BUTTONS("CLASSIC_BUTTONS", "Classic Buttons", "Large tactile green answer and red decline buttons"),
    CIRCULAR_DRAG("CIRCULAR_DRAG", "Circular Drag", "Pull center handset toward Answer or Decline rings"),
    MINIMAL_GESTURE("MINIMAL_GESTURE", "Minimal Gesture", "Edge-to-edge minimal horizontal gesture bar"),
    ACCESSIBILITY_MODE("ACCESSIBILITY_MODE", "Accessibility Mode", "Extra-large labeled buttons, TalkBack ready, no drag");

    companion object {
        fun fromKey(key: String?): GestureStyleType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: VERTICAL_DRAG
    }
}

enum class VerticalGestureOutcome { NONE, ANSWER, DECLINE }

/**
 * Deterministic, unit-testable gesture state machine preventing accidental triggers and duplicate actions.
 */
object GestureEngineMath {
    fun evaluateVerticalRelease(
        offsetY: Float,
        maxTravelPx: Float,
        velocityY: Float,
        activationThreshold: Float,
        velocityThresholdPx: Float,
        invertDirection: Boolean,
        isCallStillRinging: Boolean,
        alreadyTriggered: Boolean
    ): VerticalGestureOutcome {
        if (!isCallStillRinging || alreadyTriggered || maxTravelPx <= 0f) {
            return VerticalGestureOutcome.NONE
        }
        val normalized = (offsetY / maxTravelPx).coerceIn(-1f, 1f)
        val effectiveNorm = if (invertDirection) -normalized else normalized
        val effectiveVel = if (invertDirection) -velocityY else velocityY

        // Accidental touch guard: require meaningful displacement before velocity counts
        val minDisplacementForVelocity = 0.28f

        val answerReached = effectiveNorm <= -activationThreshold ||
            (effectiveNorm <= -minDisplacementForVelocity && effectiveVel <= -velocityThresholdPx)
        val declineReached = effectiveNorm >= activationThreshold ||
            (effectiveNorm >= minDisplacementForVelocity && effectiveVel >= velocityThresholdPx)

        return when {
            answerReached -> VerticalGestureOutcome.ANSWER
            declineReached -> VerticalGestureOutcome.DECLINE
            else -> VerticalGestureOutcome.NONE
        }
    }

    fun evaluateHorizontalRelease(
        offsetX: Float,
        maxTravelPx: Float,
        velocityX: Float,
        activationThreshold: Float,
        velocityThresholdPx: Float,
        isCallStillRinging: Boolean,
        alreadyTriggered: Boolean
    ): VerticalGestureOutcome {
        if (!isCallStillRinging || alreadyTriggered || maxTravelPx <= 0f) {
            return VerticalGestureOutcome.NONE
        }
        val norm = (offsetX / maxTravelPx).coerceIn(-1f, 1f)
        return when {
            norm >= activationThreshold || (norm >= 0.30f && velocityX >= velocityThresholdPx) -> VerticalGestureOutcome.ANSWER
            norm <= -activationThreshold || (norm <= -0.30f && velocityX <= -velocityThresholdPx) -> VerticalGestureOutcome.DECLINE
            else -> VerticalGestureOutcome.NONE
        }
    }
}

@Composable
fun IncomingCallGestureControl(
    config: GestureConfigurationEntity,
    isCallRinging: Boolean,
    reducedMotion: Boolean = false,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = GestureStyleType.fromKey(config.style)
    val answerColor = parseHexColor(config.answerColorHex, ApexColors.AnswerGreen)
    val declineColor = parseHexColor(config.declineColorHex, ApexColors.DeclineRed)

    // One-time action lock per incoming call state
    var triggered by remember(isCallRinging, style) { mutableStateOf(false) }

    val triggerOnce: (Boolean) -> Unit = { answer ->
        if (isCallRinging && !triggered) {
            triggered = true
            if (answer) onAnswer() else onDecline()
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            GestureStyleType.VERTICAL_DRAG -> VerticalDragControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                reducedMotion = reducedMotion,
                onTrigger = triggerOnce
            )
            GestureStyleType.DUAL_VERTICAL_SLIDERS -> DualVerticalSlidersControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                onTrigger = triggerOnce
            )
            GestureStyleType.HORIZONTAL_SLIDER -> HorizontalSliderControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                onTrigger = triggerOnce
            )
            GestureStyleType.IPHONE_SLIDER -> SlideToAnswerControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                onTrigger = triggerOnce
            )
            GestureStyleType.CLASSIC_BUTTONS -> ClassicButtonsControl(
                answerColor = answerColor,
                declineColor = declineColor,
                sizeDp = config.sliderSizeDp.coerceIn(64f, 84f),
                onTrigger = triggerOnce
            )
            GestureStyleType.CIRCULAR_DRAG -> CircularDragControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                onTrigger = triggerOnce
            )
            GestureStyleType.MINIMAL_GESTURE -> MinimalGestureBarControl(
                config = config,
                answerColor = answerColor,
                declineColor = declineColor,
                isCallRinging = isCallRinging,
                triggered = triggered,
                onTrigger = triggerOnce
            )
            GestureStyleType.ACCESSIBILITY_MODE -> AccessibilityCallButtons(
                answerColor = answerColor,
                declineColor = declineColor,
                onTrigger = triggerOnce
            )
        }
    }
}

@Composable
private fun VerticalDragControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    reducedMotion: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val travelDp = 96.dp
    val maxTravelPx = with(density) { travelDp.toPx() }
    val offsetY = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "vertical_pulse")
    val guideOffset by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else 8f,
        animationSpec = infiniteRepeatable(
            animation = tween((900 / config.animationSpeed.coerceIn(0.5f, 1.5f)).roundToInt()),
            repeatMode = RepeatMode.Reverse
        ),
        label = "guide_offset"
    )

    val norm = (offsetY.value / maxTravelPx).coerceIn(-1f, 1f)
    val effectiveNorm = if (config.invertDirection) -norm else norm
    val answerProgress = (-effectiveNorm).coerceIn(0f, 1f)
    val declineProgress = effectiveNorm.coerceIn(0f, 1f)

    val handleColor = when {
        answerProgress > 0.05f -> lerp(Color.White, answerColor, answerProgress)
        declineProgress > 0.05f -> lerp(Color.White, declineColor, declineProgress)
        else -> Color.White
    }
    val topTargetColor = if (config.invertDirection) declineColor else answerColor
    val bottomTargetColor = if (config.invertDirection) answerColor else declineColor
    val topLabel = if (config.invertDirection) config.declineHintText else config.answerHintText
    val bottomLabel = if (config.invertDirection) config.answerHintText else config.declineHintText

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("vertical_drag_gesture_container")
    ) {
        // Top target zone (Answer by default)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(1f + answerProgress * 0.16f)
        ) {
            Surface(
                shape = CircleShape,
                color = topTargetColor.copy(alpha = 0.22f + answerProgress * 0.55f),
                border = BorderStroke(1.5.dp, topTargetColor.copy(alpha = 0.7f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (config.invertDirection) Icons.Rounded.CallEnd else Icons.Rounded.Call,
                        contentDescription = topLabel,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = topLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = topTargetColor.copy(alpha = 0.75f),
                modifier = Modifier
                    .offset(y = (-guideOffset).dp)
                    .size(20.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        // Central Draggable Circular Phone Control
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .size(config.sliderSizeDp.coerceIn(60f, 88f).dp)
                .clip(CircleShape)
                .background(handleColor)
                .testTag("vertical_drag_handle")
                .semantics {
                    contentDescription = "Draggable call handle. Swipe up to answer or swipe down to decline."
                }
                .pointerInput(isCallRinging, triggered, config) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                            crossedThreshold = false
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val next = (offsetY.value + dragAmount).coerceIn(-maxTravelPx, maxTravelPx)
                            scope.launch { offsetY.snapTo(next) }
                            val progress = abs(next / maxTravelPx)
                            if (progress >= config.activationThreshold && !crossedThreshold) {
                                crossedThreshold = true
                                if (config.hapticIntensity > 0.05f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            } else if (progress < config.activationThreshold - 0.1f) {
                                crossedThreshold = false
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetY.animateTo(
                                    0f,
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        },
                        onDragEnd = {
                            val vy = velocityTracker.calculateVelocity().y
                            val outcome = GestureEngineMath.evaluateVerticalRelease(
                                offsetY = offsetY.value,
                                maxTravelPx = maxTravelPx,
                                velocityY = vy,
                                activationThreshold = config.activationThreshold,
                                velocityThresholdPx = config.velocityThresholdPx,
                                invertDirection = config.invertDirection,
                                isCallStillRinging = isCallRinging,
                                alreadyTriggered = triggered
                            )
                            when (outcome) {
                                VerticalGestureOutcome.ANSWER -> onTrigger(true)
                                VerticalGestureOutcome.DECLINE -> onTrigger(false)
                                VerticalGestureOutcome.NONE -> {
                                    scope.launch {
                                        offsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
        ) {
            Icon(
                imageVector = when {
                    declineProgress > 0.35f -> Icons.Rounded.CallEnd
                    else -> Icons.Rounded.Call
                },
                contentDescription = "Call action handle",
                tint = if (answerProgress > 0.35f || declineProgress > 0.35f) Color.White else ApexColors.BackgroundDark,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        // Bottom target zone (Decline by default)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(1f + declineProgress * 0.16f)
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = bottomTargetColor.copy(alpha = 0.75f),
                modifier = Modifier
                    .offset(y = guideOffset.dp)
                    .size(20.dp)
            )
            Text(
                text = bottomLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = CircleShape,
                color = bottomTargetColor.copy(alpha = 0.22f + declineProgress * 0.55f),
                border = BorderStroke(1.5.dp, bottomTargetColor.copy(alpha = 0.7f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (config.invertDirection) Icons.Rounded.Call else Icons.Rounded.CallEnd,
                        contentDescription = bottomLabel,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DualVerticalSlidersControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        SingleUpwardSlider(
            label = "Decline",
            color = declineColor,
            icon = Icons.Rounded.CallEnd,
            threshold = config.activationThreshold,
            enabled = isCallRinging && !triggered,
            tag = "dual_slider_decline",
            onActivate = { onTrigger(false) }
        )
        SingleUpwardSlider(
            label = "Answer",
            color = answerColor,
            icon = Icons.Rounded.Call,
            threshold = config.activationThreshold,
            enabled = isCallRinging && !triggered,
            tag = "dual_slider_answer",
            onActivate = { onTrigger(true) }
        )
    }
}

@Composable
private fun SingleUpwardSlider(
    label: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    threshold: Float,
    enabled: Boolean,
    tag: String,
    onActivate: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val maxPx = with(LocalDensity.current) { 100.dp.toPx() }
    val offsetY = remember { Animatable(0f) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(176.dp)
                .clip(RoundedCornerShape(38.dp))
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                contentDescription = null,
                tint = color.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            )
            Box(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(color)
                    .testTag(tag)
                    .pointerInput(enabled) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (offsetY.value + dragAmount).coerceIn(-maxPx, 0f)
                                scope.launch { offsetY.snapTo(next) }
                            },
                            onDragEnd = {
                                if (-offsetY.value / maxPx >= threshold && enabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onActivate()
                                } else {
                                    scope.launch { offsetY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { offsetY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun HorizontalSliderControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val maxPx = with(LocalDensity.current) { 112.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    val progress = (offsetX.value / maxPx).coerceIn(-1f, 1f)
    val thumbColor = when {
        progress > 0.05f -> lerp(Color.White, answerColor, progress)
        progress < -0.05f -> lerp(Color.White, declineColor, -progress)
        else -> Color.White
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(78.dp)
            .clip(RoundedCornerShape(40.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CallEnd, contentDescription = "Decline", tint = declineColor)
                Spacer(Modifier.width(4.dp))
                Text("Decline", style = MaterialTheme.typography.labelMedium, color = declineColor)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Answer", style = MaterialTheme.typography.labelMedium, color = answerColor)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Call, contentDescription = "Answer", tint = answerColor)
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .size(62.dp)
                .clip(CircleShape)
                .background(thumbColor)
                .testTag("horizontal_drag_handle")
                .pointerInput(isCallRinging, triggered) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val next = (offsetX.value + amount).coerceIn(-maxPx, maxPx)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val outcome = GestureEngineMath.evaluateHorizontalRelease(
                                offsetX = offsetX.value,
                                maxTravelPx = maxPx,
                                velocityX = tracker.calculateVelocity().x,
                                activationThreshold = config.activationThreshold,
                                velocityThresholdPx = config.velocityThresholdPx,
                                isCallStillRinging = isCallRinging,
                                alreadyTriggered = triggered
                            )
                            when (outcome) {
                                VerticalGestureOutcome.ANSWER -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTrigger(true)
                                }
                                VerticalGestureOutcome.DECLINE -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTrigger(false)
                                }
                                VerticalGestureOutcome.NONE -> scope.launch {
                                    offsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offsetX.animateTo(0f, spring()) } }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.PhoneInTalk,
                contentDescription = "Swipe left or right",
                tint = ApexColors.BackgroundDark,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun SlideToAnswerControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val maxPx = with(LocalDensity.current) { 210.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        FilledTonalButton(
            onClick = { onTrigger(false) },
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = declineColor.copy(alpha = 0.24f),
                contentColor = Color.White
            ),
            modifier = Modifier
                .height(48.dp)
                .testTag("iphone_decline_button")
        ) {
            Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = declineColor)
            Spacer(Modifier.width(8.dp))
            Text("Decline Call")
        }
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(37.dp))
                .background(Color.White.copy(alpha = 0.16f))
                .padding(6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "slide to answer",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = (1f - (offsetX.value / maxPx)).coerceIn(0.15f, 0.85f)),
                modifier = Modifier.align(Alignment.Center)
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(answerColor)
                    .testTag("iphone_slide_handle")
                    .pointerInput(isCallRinging, triggered) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                val next = (offsetX.value + amount).coerceIn(0f, maxPx)
                                scope.launch { offsetX.snapTo(next) }
                            },
                            onDragEnd = {
                                if (offsetX.value / maxPx >= config.activationThreshold && isCallRinging && !triggered) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTrigger(true)
                                } else {
                                    scope.launch { offsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
                                }
                            },
                            onDragCancel = { scope.launch { offsetX.animateTo(0f, spring()) } }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Call, contentDescription = "Slide right to answer", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun ClassicButtonsControl(
    answerColor: Color,
    declineColor: Color,
    sizeDp: Float,
    onTrigger: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 44.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledIconButton(
                onClick = { onTrigger(false) },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = declineColor, contentColor = Color.White),
                modifier = Modifier
                    .size(sizeDp.dp)
                    .testTag("classic_decline_button")
            ) {
                Icon(Icons.Rounded.CallEnd, contentDescription = "Decline call", modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("Decline", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledIconButton(
                onClick = { onTrigger(true) },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = answerColor, contentColor = Color.White),
                modifier = Modifier
                    .size(sizeDp.dp)
                    .testTag("classic_answer_button")
            ) {
                Icon(Icons.Rounded.Call, contentDescription = "Answer call", modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("Answer", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun CircularDragControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val radiusPx = with(LocalDensity.current) { 92.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }

    Box(
        modifier = Modifier
            .size(240.dp)
            .testTag("circular_drag_container"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.minDimension / 2.2f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
        }
        Surface(
            shape = CircleShape,
            color = declineColor.copy(alpha = 0.25f),
            border = BorderStroke(1.5.dp, declineColor),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CallEnd, contentDescription = "Decline target", tint = Color.White)
            }
        }
        Surface(
            shape = CircleShape,
            color = answerColor.copy(alpha = 0.25f),
            border = BorderStroke(1.5.dp, answerColor),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Call, contentDescription = "Answer target", tint = Color.White)
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .size(66.dp)
                .clip(CircleShape)
                .background(Color.White)
                .pointerInput(isCallRinging, triggered) {
                    detectDragGestures(
                        onDrag = { change, drag ->
                            change.consume()
                            val nx = offsetX.value + drag.x
                            val ny = offsetY.value + drag.y
                            val dist = hypot(nx, ny)
                            val clamped = if (dist > radiusPx) {
                                Offset(nx * radiusPx / dist, ny * radiusPx / dist)
                            } else Offset(nx, ny)
                            scope.launch {
                                offsetX.snapTo(clamped.x)
                                offsetY.snapTo(clamped.y)
                            }
                        },
                        onDragEnd = {
                            val normX = offsetX.value / radiusPx
                            if (normX >= config.activationThreshold && isCallRinging && !triggered) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTrigger(true)
                            } else if (normX <= -config.activationThreshold && isCallRinging && !triggered) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTrigger(false)
                            } else {
                                scope.launch {
                                    offsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                    offsetY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(0f, spring())
                                offsetY.animateTo(0f, spring())
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Phone, contentDescription = "Drag toward ring", tint = ApexColors.BackgroundDark, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun MinimalGestureBarControl(
    config: GestureConfigurationEntity,
    answerColor: Color,
    declineColor: Color,
    isCallRinging: Boolean,
    triggered: Boolean,
    onTrigger: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val maxPx = with(LocalDensity.current) { 120.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .pointerInput(isCallRinging, triggered) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, drag ->
                        change.consume()
                        scope.launch { offsetX.snapTo((offsetX.value + drag).coerceIn(-maxPx, maxPx)) }
                    },
                    onDragEnd = {
                        val norm = offsetX.value / maxPx
                        when {
                            norm >= config.activationThreshold && isCallRinging && !triggered -> onTrigger(true)
                            norm <= -config.activationThreshold && isCallRinging && !triggered -> onTrigger(false)
                            else -> scope.launch { offsetX.animateTo(0f, spring()) }
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f, spring()) } }
                )
            }
    ) {
        Text(
            text = "← Decline   •   Swipe Anywhere   •   Answer →",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.horizontalGradient(listOf(declineColor.copy(alpha = 0.6f), Color.White.copy(alpha = 0.25f), answerColor.copy(alpha = 0.6f)))
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .width(56.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun AccessibilityCallButtons(
    answerColor: Color,
    declineColor: Color,
    onTrigger: (Boolean) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Button(
            onClick = { onTrigger(true) },
            colors = ButtonDefaults.buttonColors(containerColor = answerColor, contentColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("accessibility_answer_button")
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text("ANSWER CALL", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = { onTrigger(false) },
            colors = ButtonDefaults.buttonColors(containerColor = declineColor, contentColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("accessibility_decline_button")
        ) {
            Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text("DECLINE CALL", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
