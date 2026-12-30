package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ChildChoresSnapshot
import com.example.engine.ChoreIconKey
import com.example.engine.ChoreStatus
import com.example.engine.DailyChoreItem
import com.example.engine.DailyChoresEngine
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber

fun choreIconVector(iconKey: ChoreIconKey): ImageVector = when (iconKey) {
    ChoreIconKey.BOOK -> Icons.AutoMirrored.Filled.MenuBook
    ChoreIconKey.HOME -> Icons.Filled.Home
    ChoreIconKey.SCHOOL -> Icons.Filled.School
    ChoreIconKey.DINING -> Icons.Filled.DinnerDining
    ChoreIconKey.MOON -> Icons.Filled.Bedtime
    ChoreIconKey.STAR -> Icons.Filled.Star
}

private fun choreIconLabelRes(iconKey: ChoreIconKey): Int = when (iconKey) {
    ChoreIconKey.BOOK -> R.string.requests_reason_reading
    ChoreIconKey.HOME -> R.string.nav_home
    ChoreIconKey.SCHOOL -> R.string.chores_icon_school
    ChoreIconKey.DINING -> R.string.chores_icon_dining
    ChoreIconKey.MOON -> R.string.dialog_bedtime_label
    ChoreIconKey.STAR -> R.string.chores_icon_star
}

private data class ChorePresetTemplate(
    val titleRes: Int,
    val rewardMinutes: Int,
    val iconKey: ChoreIconKey
)

private val CHORE_PRESET_TEMPLATES = listOf(
    ChorePresetTemplate(R.string.chores_preset_read, 15, ChoreIconKey.BOOK),
    ChorePresetTemplate(R.string.chores_preset_tidy, 15, ChoreIconKey.HOME),
    ChorePresetTemplate(R.string.chores_preset_homework, 20, ChoreIconKey.SCHOOL),
    ChorePresetTemplate(R.string.chores_preset_dishes, 10, ChoreIconKey.DINING),
    ChorePresetTemplate(R.string.chores_preset_bedtime, 10, ChoreIconKey.MOON)
)

@Composable
fun DashboardChoresCard(
    snapshot: ChildChoresSnapshot,
    onAddChore: () -> Unit,
    onApproveChore: (DailyChoreItem) -> Unit,
    onSendBackChore: (DailyChoreItem) -> Unit,
    onDeleteChore: (DailyChoreItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val animatedProgress by animateFloatAsState(
        targetValue = snapshot.progressFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "choresProgressBar"
    )
    val animatedBonus by animateIntAsState(
        targetValue = snapshot.bonusMinutesEarnedToday,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "choresBonusEarnedAnim"
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (snapshot.awaitingCount > 0) StatusWarnAmber.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("dashboard_chores_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.chores_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.chores_card_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onAddChore,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressSpringScale(pressedScale = 0.94f)
                        .testTag("add_chore_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.chores_add_button),
                        maxLines = 1
                    )
                }
            }

            // Badges Row (Streak / Earned Today / Waiting Approval)
            if (snapshot.streakDays > 0 || snapshot.bonusMinutesEarnedToday > 0 || snapshot.awaitingCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (snapshot.streakDays > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusWarnAmber.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = StatusWarnAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.chores_streak_badge, snapshot.streakDays),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarnAmber,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (snapshot.bonusMinutesEarnedToday > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusSafeGreen.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(R.string.chores_earned_today, animatedBonus),
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSafeGreen,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    if (snapshot.awaitingCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HourglassTop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.chores_awaiting_badge, snapshot.awaitingCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = snapshot.chores.isEmpty(),
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                label = "dashboardChoresContent"
            ) { isEmpty ->
                if (isEmpty) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.chores_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.chores_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Progress Header
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (snapshot.allDoneToday) {
                                    stringResource(R.string.chores_all_done_label)
                                } else {
                                    stringResource(
                                        R.string.chores_progress_label,
                                        snapshot.approvedCount,
                                        snapshot.totalCount
                                    )
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (snapshot.allDoneToday) StatusSafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (snapshot.allDoneToday) StatusSafeGreen else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        // Chore Rows
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            snapshot.chores.forEach { chore ->
                                DashboardChoreRow(
                                    chore = chore,
                                    onApprove = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onApproveChore(chore)
                                    },
                                    onSendBack = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSendBackChore(chore)
                                    },
                                    onDelete = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDeleteChore(chore)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardChoreRow(
    chore: DailyChoreItem,
    onApprove: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = when (chore.status) {
            ChoreStatus.AWAITING_APPROVAL -> StatusWarnAmber.copy(alpha = 0.12f)
            ChoreStatus.APPROVED -> StatusSafeGreen.copy(alpha = 0.08f)
            ChoreStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = spring(),
        label = "choreRowBg"
    )
    val iconTint = when (chore.status) {
        ChoreStatus.AWAITING_APPROVAL -> StatusWarnAmber
        ChoreStatus.APPROVED -> StatusSafeGreen
        ChoreStatus.PENDING -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = if (chore.status == ChoreStatus.AWAITING_APPROVAL) {
            BorderStroke(1.dp, StatusWarnAmber.copy(alpha = 0.45f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chore_row_${chore.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (chore.status == ChoreStatus.APPROVED) Icons.Filled.CheckCircle else choreIconVector(chore.iconKey),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = chore.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (chore.status == ChoreStatus.APPROVED) TextDecoration.LineThrough else null,
                    color = if (chore.status == ChoreStatus.APPROVED) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.format_plus_minutes, chore.rewardMinutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusSafeGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            when (chore.status) {
                                ChoreStatus.PENDING -> R.string.chores_status_pending
                                ChoreStatus.AWAITING_APPROVAL -> R.string.chores_status_waiting
                                ChoreStatus.APPROVED -> R.string.chores_status_approved
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chore.status == ChoreStatus.AWAITING_APPROVAL) StatusWarnAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (chore.status) {
                ChoreStatus.AWAITING_APPROVAL -> {
                    IconButton(
                        onClick = onSendBack,
                        modifier = Modifier.testTag("chore_send_back_${chore.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.chores_action_send_back),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .pressSpringScale(pressedScale = 0.94f)
                            .testTag("chore_approve_${chore.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.chores_action_approve),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                ChoreStatus.PENDING -> {
                    FilledTonalButton(
                        onClick = onApprove,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .pressSpringScale(pressedScale = 0.94f)
                            .testTag("chore_approve_${chore.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.format_plus_minutes, chore.rewardMinutes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                ChoreStatus.APPROVED -> Unit
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("chore_delete_${chore.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.chores_action_delete_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Kid-friendly inline card shown inside Child Guard Mode.
 * Kids can mark chores as "Done!" to request parent approval; they cannot self-grant screen time.
 */
@Composable
fun ChildGuardChoresCard(
    snapshot: ChildChoresSnapshot,
    onMarkDone: (DailyChoreItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (snapshot.chores.isEmpty()) return
    val haptic = LocalHapticFeedback.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("child_guard_chores_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = StatusWarnAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.chores_child_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (snapshot.streakDays > 0) {
                    Text(
                        text = stringResource(R.string.chores_streak_badge, snapshot.streakDays),
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWarnAmber,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            snapshot.chores.take(4).forEach { chore ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (chore.status == ChoreStatus.APPROVED) Icons.Filled.CheckCircle else choreIconVector(chore.iconKey),
                        contentDescription = null,
                        tint = when (chore.status) {
                            ChoreStatus.APPROVED -> StatusSafeGreen
                            ChoreStatus.AWAITING_APPROVAL -> StatusWarnAmber
                            ChoreStatus.PENDING -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chore.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (chore.status == ChoreStatus.APPROVED) TextDecoration.LineThrough else null
                        )
                        Text(
                            text = stringResource(R.string.format_plus_minutes, chore.rewardMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSafeGreen
                        )
                    }

                    when (chore.status) {
                        ChoreStatus.PENDING -> {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMarkDone(chore)
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .pressSpringScale(pressedScale = 0.94f)
                                    .testTag("child_chore_done_${chore.id}")
                            ) {
                                Text(
                                    text = stringResource(R.string.chores_child_done_btn),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        ChoreStatus.AWAITING_APPROVAL -> {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = StatusWarnAmber.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = stringResource(R.string.chores_child_waiting_pill),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarnAmber,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        ChoreStatus.APPROVED -> {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = StatusSafeGreen.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = stringResource(R.string.chores_child_approved_pill),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusSafeGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddChoreDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, rewardMinutes: Int, iconKey: ChoreIconKey) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedReward by remember { mutableIntStateOf(15) }
    var selectedIcon by remember { mutableStateOf(ChoreIconKey.STAR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chores_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.chores_dialog_quick_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CHORE_PRESET_TEMPLATES.forEach { preset ->
                        val label = stringResource(preset.titleRes)
                        AssistChip(
                            onClick = {
                                title = label
                                selectedReward = preset.rewardMinutes
                                selectedIcon = preset.iconKey
                            },
                            label = {
                                val bonusText = stringResource(R.string.format_plus_minutes, preset.rewardMinutes)
                                Text(
                                    text = "$label ($bonusText)",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("chore_preset_${preset.iconKey.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(DailyChoresEngine.MAX_TITLE_LENGTH) },
                    label = { Text(stringResource(R.string.chores_dialog_name_label)) },
                    placeholder = { Text(stringResource(R.string.chores_dialog_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chore_title_input")
                )

                Text(
                    text = stringResource(R.string.chores_dialog_reward_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DailyChoresEngine.REWARD_MINUTE_PRESETS.forEach { mins ->
                        FilterChip(
                            selected = selectedReward == mins,
                            onClick = { selectedReward = mins },
                            label = { Text(stringResource(R.string.format_plus_minutes, mins)) },
                            modifier = Modifier.testTag("chore_reward_$mins")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.chores_dialog_icon_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ChoreIconKey.entries.forEach { key ->
                        val isSelected = selectedIcon == key
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { selectedIcon = key }
                                .testTag("chore_icon_${key.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = choreIconVector(key),
                                contentDescription = stringResource(choreIconLabelRes(key)),
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim(), selectedReward, selectedIcon)
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("chore_save_button")
            ) {
                Text(stringResource(R.string.chores_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
