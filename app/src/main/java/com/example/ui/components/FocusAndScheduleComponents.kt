package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChildProfile
import com.example.engine.DailySchedulePlan
import com.example.engine.DayScheduleKind
import com.example.engine.FocusPreset
import com.example.engine.FocusScheduleEngine
import com.example.engine.FocusSessionState
import com.example.ui.theme.HeroEmeraldEnd
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber
import kotlinx.coroutines.delay

@Composable
fun rememberFocusNowMs(focusSession: FocusSessionState): Long {
    var nowMs by remember(focusSession.active, focusSession.endsAtMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(focusSession.active, focusSession.endsAtMs) {
        while (focusSession.active && System.currentTimeMillis() < focusSession.endsAtMs) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }
    return nowMs
}

private fun focusPresetTitleRes(preset: FocusPreset): Int = when (preset) {
    FocusPreset.HOMEWORK -> R.string.focus_preset_homework_title
    FocusPreset.DEEP_STUDY -> R.string.focus_preset_study_title
    FocusPreset.FAMILY_TIME -> R.string.focus_preset_family_title
}

private fun focusPresetDescRes(preset: FocusPreset): Int = when (preset) {
    FocusPreset.HOMEWORK -> R.string.focus_preset_homework_desc
    FocusPreset.DEEP_STUDY -> R.string.focus_preset_study_desc
    FocusPreset.FAMILY_TIME -> R.string.focus_preset_family_desc
}

private fun focusPresetIcon(preset: FocusPreset): ImageVector = when (preset) {
    FocusPreset.HOMEWORK -> Icons.AutoMirrored.Filled.MenuBook
    FocusPreset.DEEP_STUDY -> Icons.Filled.AutoStories
    FocusPreset.FAMILY_TIME -> Icons.Filled.DinnerDining
}

@Composable
fun ActiveFocusModeBanner(
    focusSession: FocusSessionState,
    vpnRunning: Boolean,
    onExtend15Min: () -> Unit,
    onStopFocus: () -> Unit,
    onEnableVpn: () -> Unit,
    onOpenFocusSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMs = rememberFocusNowMs(focusSession)
    val isActive = focusSession.isActiveAt(nowMs)
    val haptic = LocalHapticFeedback.current

    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(tween(240)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(180)) + shrinkVertically(),
        modifier = modifier
    ) {
        val remainingMs = focusSession.remainingMs(nowMs)
        val countdownText = FocusScheduleEngine.formatCountdown(remainingMs)
        val blockedCount = remember(focusSession.preset, focusSession.active, focusSession.endsAtMs) {
            FocusScheduleEngine.focusBlockedPatterns(focusSession, nowMs).size
        }
        val progress by animateFloatAsState(
            targetValue = focusSession.progressFraction(nowMs),
            animationSpec = tween(350),
            label = "focusProgress"
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable { onOpenFocusSheet() }
                .testTag("active_focus_banner")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(HeroEmeraldStart, HeroEmeraldEnd))
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = focusPresetIcon(focusSession.preset),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.focus_banner_active_title,
                                        stringResource(focusPresetTitleRes(focusSession.preset))
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.focus_banner_blocks_count, blockedCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("focus_banner_countdown")
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (1f - progress).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.24f),
                        strokeCap = StrokeCap.Round
                    )

                    if (!vpnRunning) {
                        Surface(
                            onClick = onEnableVpn,
                            shape = RoundedCornerShape(12.dp),
                            color = StatusWarnAmber.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("focus_banner_enable_vpn_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.focus_banner_enable_vpn_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onExtend15Min()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("focus_extend_15_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreTime,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.focus_extend_15_button))
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStopFocus()
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("focus_end_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.StopCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.focus_end_button),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardQuickActionBar(
    child: ChildProfile,
    focusSession: FocusSessionState,
    vpnRunning: Boolean,
    onOpenFocusSheet: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleVpn: (Boolean) -> Unit,
    onGrantBonusTime: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMs = rememberFocusNowMs(focusSession)
    val isFocusActive = focusSession.isActiveAt(nowMs)
    val focusRemainingMin = focusSession.remainingMinutesCeil(nowMs)
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.quick_actions_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionTile(
                icon = Icons.Filled.Timer,
                title = stringResource(R.string.quick_action_focus_label),
                subtitle = if (isFocusActive) {
                    stringResource(R.string.quick_action_focus_active_short, focusRemainingMin)
                } else {
                    stringResource(R.string.quick_action_focus_idle)
                },
                active = isFocusActive,
                accentColor = MaterialTheme.colorScheme.primary,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenFocusSheet()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_focus")
            )

            QuickActionTile(
                icon = if (child.downtimePaused) Icons.Filled.PlayCircle else Icons.Filled.PauseCircle,
                title = stringResource(
                    if (child.downtimePaused) R.string.quick_action_resume_label else R.string.quick_action_pause_label
                ),
                subtitle = stringResource(
                    if (child.downtimePaused) R.string.quick_action_paused_sub else R.string.quick_action_active_sub
                ),
                active = child.downtimePaused,
                accentColor = StatusWarnAmber,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePause()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_pause")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionTile(
                icon = Icons.Filled.Dns,
                title = stringResource(R.string.quick_action_dns_label),
                subtitle = stringResource(
                    if (vpnRunning) R.string.quick_action_dns_on else R.string.quick_action_dns_off
                ),
                active = vpnRunning,
                accentColor = StatusSafeGreen,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleVpn(!vpnRunning)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_dns")
            )

            QuickActionTile(
                icon = Icons.Filled.AddCircleOutline,
                title = stringResource(R.string.quick_action_bonus_label),
                subtitle = stringResource(R.string.quick_action_bonus_sub),
                active = false,
                accentColor = MaterialTheme.colorScheme.tertiary,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onGrantBonusTime()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_bonus_time")
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (active) {
            accentColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quickActionBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) {
            accentColor.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quickActionBorder"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 68.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = if (active) 0.22f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusModeBottomSheet(
    focusSession: FocusSessionState,
    vpnRunning: Boolean,
    onDismiss: () -> Unit,
    onStartFocus: (FocusPreset, Int) -> Unit,
    onExtend15Min: () -> Unit,
    onStopFocus: () -> Unit,
    onEnableVpn: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nowMs = rememberFocusNowMs(focusSession)
    val isActive = focusSession.isActiveAt(nowMs)
    var selectedPreset by remember(focusSession.preset) { mutableStateOf(focusSession.preset) }
    var selectedMinutes by remember(selectedPreset) { mutableIntStateOf(selectedPreset.defaultMinutes) }
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.focus_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.focus_sheet_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.focus_banner_active_title,
                                    stringResource(focusPresetTitleRes(focusSession.preset))
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = FocusScheduleEngine.formatCountdown(focusSession.remainingMs(nowMs)),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = stringResource(R.string.focus_sheet_active_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onExtend15Min()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.focus_extend_15_button))
                            }
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStopFocus()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.focus_end_button))
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.focus_sheet_preset_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusPreset.entries.forEach { preset ->
                    val selected = preset == selectedPreset
                    Surface(
                        onClick = { selectedPreset = preset },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .testTag("focus_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = focusPresetIcon(preset),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(focusPresetTitleRes(preset)),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(focusPresetDescRes(preset)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.focus_sheet_duration_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusScheduleEngine.DURATION_PRESETS_MIN.forEach { mins ->
                    FilterChip(
                        selected = selectedMinutes == mins,
                        onClick = { selectedMinutes = mins },
                        label = { Text(stringResource(R.string.minutes_short, mins)) },
                        modifier = Modifier.testTag("focus_duration_$mins")
                    )
                }
            }

            if (!vpnRunning) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusWarnAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusWarnAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.focus_banner_enable_vpn_hint),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                onDismiss()
                                onEnableVpn()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.focus_sheet_vpn_cta))
                        }
                    }
                }
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStartFocus(selectedPreset, selectedMinutes)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("start_focus_session_button")
            ) {
                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.focus_sheet_start_button))
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun ControlsFocusEntryCard(
    focusSession: FocusSessionState,
    onOpenFocusSheet: () -> Unit,
    onStopFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMs = rememberFocusNowMs(focusSession)
    val isActive = focusSession.isActiveAt(nowMs)
    val remMins = focusSession.remainingMinutesCeil(nowMs)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isActive) focusPresetIcon(focusSession.preset) else Icons.Filled.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.controls_focus_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isActive) {
                        stringResource(
                            R.string.controls_focus_card_subtitle_active,
                            stringResource(focusPresetTitleRes(focusSession.preset)),
                            remMins
                        )
                    } else {
                        stringResource(R.string.controls_focus_card_subtitle_idle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isActive) {
                OutlinedButton(
                    onClick = onStopFocus,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("controls_focus_stop_button")
                ) {
                    Text(stringResource(R.string.focus_end_button))
                }
            } else {
                FilledTonalButton(
                    onClick = onOpenFocusSheet,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("controls_focus_start_button")
                ) {
                    Text(stringResource(R.string.controls_focus_start_button))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDailyScheduleCard(
    activeChild: ChildProfile,
    plan: DailySchedulePlan,
    onUpdatePlan: (DailySchedulePlan) -> Unit,
    onApplyToday: (DailySchedulePlan) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayResolution = remember(
        plan,
        activeChild.dailyLimitMin,
        activeChild.bedtimeStart,
        activeChild.bedtimeEnd
    ) {
        FocusScheduleEngine.resolveTodaySchedule(
            plan = plan,
            currentLimitMin = activeChild.dailyLimitMin,
            currentBedtimeStart = activeChild.bedtimeStart,
            currentBedtimeEnd = activeChild.bedtimeEnd
        )
    }
    var editingKind by remember { mutableStateOf(todayResolution.dayKind) }
    val scheduleBedtimeOptions = remember {
        listOf(
            "20:30" to "06:30",
            "21:00" to "06:30",
            "21:30" to "06:30",
            "22:30" to "07:30"
        )
    }
    val selectedLimit = if (editingKind == DayScheduleKind.WEEKEND) plan.weekendLimitMin else plan.weekdayLimitMin
    val selectedStart = if (editingKind == DayScheduleKind.WEEKEND) plan.weekendBedtimeStart else plan.weekdayBedtimeStart
    val selectedEnd = if (editingKind == DayScheduleKind.WEEKEND) plan.weekendBedtimeEnd else plan.weekdayBedtimeEnd

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.smart_schedule_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.smart_schedule_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = plan.enabled,
                    onCheckedChange = { enabled ->
                        onUpdatePlan(plan.copy(enabled = enabled))
                    },
                    modifier = Modifier.testTag("smart_schedule_toggle")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = editingKind == DayScheduleKind.WEEKDAY,
                    onClick = { editingKind = DayScheduleKind.WEEKDAY },
                    label = { Text(stringResource(R.string.smart_schedule_weekday_label)) },
                    modifier = Modifier.testTag("schedule_tab_weekday")
                )
                FilterChip(
                    selected = editingKind == DayScheduleKind.WEEKEND,
                    onClick = { editingKind = DayScheduleKind.WEEKEND },
                    label = { Text(stringResource(R.string.smart_schedule_weekend_label)) },
                    modifier = Modifier.testTag("schedule_tab_weekend")
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(
                            if (todayResolution.dayKind == DayScheduleKind.WEEKEND) {
                                R.string.smart_schedule_today_weekend
                            } else {
                                R.string.smart_schedule_today_weekday
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.smart_schedule_limit_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FocusScheduleEngine.SCHEDULE_LIMIT_PRESETS_MIN.forEach { mins ->
                    val label = if (mins % 60 == 0) {
                        stringResource(R.string.insights_duration_h, mins / 60)
                    } else {
                        stringResource(R.string.hours_minutes_short, mins / 60, mins % 60)
                    }
                    FilterChip(
                        selected = selectedLimit == mins,
                        onClick = {
                            val updated = if (editingKind == DayScheduleKind.WEEKEND) {
                                plan.copy(weekendLimitMin = mins)
                            } else {
                                plan.copy(weekdayLimitMin = mins)
                            }
                            onUpdatePlan(updated)
                        },
                        label = { Text(label) },
                        modifier = Modifier.testTag("schedule_limit_${editingKind.name.lowercase()}_$mins")
                    )
                }
            }

            Text(
                text = stringResource(R.string.smart_schedule_bedtime_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                scheduleBedtimeOptions.forEach { (start, end) ->
                    FilterChip(
                        selected = selectedStart == start && selectedEnd == end,
                        onClick = {
                            val updated = if (editingKind == DayScheduleKind.WEEKEND) {
                                plan.copy(weekendBedtimeStart = start, weekendBedtimeEnd = end)
                            } else {
                                plan.copy(weekdayBedtimeStart = start, weekdayBedtimeEnd = end)
                            }
                            onUpdatePlan(updated)
                        },
                        label = { Text(stringResource(R.string.format_time_range, start, end)) },
                        modifier = Modifier.testTag("schedule_bedtime_${editingKind.name.lowercase()}_${start.replace(":", "")}")
                    )
                }
            }

            if (todayResolution.isAppliedToChild && plan.enabled) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSafeGreen.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = StatusSafeGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.smart_schedule_applied_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusSafeGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Button(
                    onClick = { onApplyToday(plan) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("apply_today_schedule_button")
                ) {
                    Text(stringResource(R.string.smart_schedule_apply_now))
                }
            }
        }
    }
}
