package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.QuestionAnswer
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ChildRequestsSnapshot
import com.example.engine.ParentRequestEngine
import com.example.engine.ParentRequestItem
import com.example.engine.ParentRequestStatus
import com.example.engine.ParentRequestType
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber

/**
 * Compact parent approval inbox shown inline on the Dashboard whenever the active
 * child has pending or recent extra-time / website-unblock requests.
 */
@Composable
fun DashboardRequestsInboxCard(
    snapshot: ChildRequestsSnapshot,
    onApproveRequest: (ParentRequestItem) -> Unit,
    onDenyRequest: (ParentRequestItem) -> Unit,
    onDismissRequest: (ParentRequestItem) -> Unit,
    onClearResolved: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (snapshot.items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val hasResolved = snapshot.approvedCount > 0 || snapshot.deniedCount > 0

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (snapshot.pendingCount > 0) StatusWarnAmber.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("dashboard_requests_inbox_card")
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (snapshot.pendingCount > 0) StatusWarnAmber.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.primaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Inbox,
                            contentDescription = null,
                            tint = if (snapshot.pendingCount > 0) StatusWarnAmber else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.requests_inbox_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.requests_inbox_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                AnimatedContent(
                    targetState = snapshot.pendingCount > 0,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "requestsInboxHeaderAction"
                ) { hasPending ->
                    if (hasPending) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusWarnAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = stringResource(R.string.requests_pending_badge, snapshot.pendingCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarnAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    } else if (hasResolved) {
                        TextButton(
                            onClick = onClearResolved,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("requests_clear_resolved_button")
                        ) {
                            Text(
                                text = stringResource(R.string.requests_clear_resolved),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                snapshot.items.forEach { request ->
                    DashboardRequestRow(
                        request = request,
                        onApprove = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onApproveRequest(request)
                        },
                        onDeny = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDenyRequest(request)
                        },
                        onDismiss = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismissRequest(request)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardRequestRow(
    request: ParentRequestItem,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    onDismiss: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = when (request.status) {
            ParentRequestStatus.PENDING -> StatusWarnAmber.copy(alpha = 0.10f)
            ParentRequestStatus.APPROVED -> StatusSafeGreen.copy(alpha = 0.09f)
            ParentRequestStatus.DENIED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = spring(),
        label = "requestRowBg"
    )
    val accentColor = when (request.status) {
        ParentRequestStatus.PENDING -> StatusWarnAmber
        ParentRequestStatus.APPROVED -> StatusSafeGreen
        ParentRequestStatus.DENIED -> StatusDangerRed
    }
    val headline = when (request.type) {
        ParentRequestType.EXTRA_TIME -> stringResource(R.string.requests_type_extra_time, request.minutesRequested)
        ParentRequestType.SITE_UNBLOCK -> stringResource(R.string.requests_type_unblock_site, request.domain)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = if (request.status == ParentRequestStatus.PENDING) {
            BorderStroke(1.dp, StatusWarnAmber.copy(alpha = 0.4f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("request_row_${request.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (request.type) {
                            ParentRequestType.EXTRA_TIME -> Icons.Filled.AccessTime
                            ParentRequestType.SITE_UNBLOCK -> Icons.Filled.Language
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (request.note.isNotBlank()) {
                        Text(
                            text = request.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(
                                when (request.status) {
                                    ParentRequestStatus.PENDING -> R.string.requests_status_waiting
                                    ParentRequestStatus.APPROVED -> R.string.requests_status_approved
                                    ParentRequestStatus.DENIED -> R.string.requests_status_denied
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }

                if (request.status != ParentRequestStatus.PENDING) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = stringResource(
                                if (request.status == ParentRequestStatus.APPROVED) {
                                    R.string.requests_status_approved
                                } else {
                                    R.string.requests_status_denied
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("request_dismiss_${request.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.requests_action_dismiss_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = request.status == ParentRequestStatus.PENDING,
                enter = fadeIn(tween(180)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(120)) + shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDeny,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .pressSpringScale(pressedScale = 0.95f)
                            .testTag("request_deny_${request.id}")
                    ) {
                        Text(stringResource(R.string.requests_action_deny))
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .pressSpringScale(pressedScale = 0.94f)
                            .testTag("request_approve_${request.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.requests_action_approve))
                    }
                }
            }
        }
    }
}

/**
 * Kid-friendly card inside Child Guard Mode allowing children to politely request
 * extra screen time or access to a specific school website.
 */
@Composable
fun ChildGuardRequestsCard(
    snapshot: ChildRequestsSnapshot,
    onOpenAskDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("child_guard_requests_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.QuestionAnswer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.requests_child_card_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.requests_child_card_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onOpenAskDialog,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressSpringScale(pressedScale = 0.94f)
                        .testTag("child_ask_parent_button")
                ) {
                    Text(
                        text = stringResource(R.string.requests_child_ask_btn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AnimatedVisibility(
                visible = snapshot.items.isNotEmpty(),
                enter = fadeIn(tween(180)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(120)) + shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    snapshot.items.take(3).forEach { req ->
                    val statusColor = when (req.status) {
                        ParentRequestStatus.PENDING -> StatusWarnAmber
                        ParentRequestStatus.APPROVED -> StatusSafeGreen
                        ParentRequestStatus.DENIED -> StatusDangerRed
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                req.status == ParentRequestStatus.PENDING -> Icons.Filled.HourglassTop
                                req.type == ParentRequestType.EXTRA_TIME -> Icons.Filled.AccessTime
                                else -> Icons.Filled.Language
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (req.type) {
                                ParentRequestType.EXTRA_TIME -> stringResource(
                                    R.string.requests_type_extra_time,
                                    req.minutesRequested
                                )
                                ParentRequestType.SITE_UNBLOCK -> stringResource(
                                    R.string.requests_type_unblock_site,
                                    req.domain
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = stringResource(
                                    when (req.status) {
                                        ParentRequestStatus.PENDING -> R.string.requests_status_waiting
                                        ParentRequestStatus.APPROVED -> R.string.requests_status_approved
                                        ParentRequestStatus.DENIED -> R.string.requests_status_denied
                                    }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
fun ChildAskParentDialog(
    onDismiss: () -> Unit,
    onSubmitExtraTime: (minutes: Int, note: String) -> Unit,
    onSubmitSiteUnblock: (domain: String, note: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(ParentRequestType.EXTRA_TIME) }
    var selectedMinutes by remember { mutableIntStateOf(15) }
    var domainInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var domainError by remember { mutableStateOf(false) }

    val timeReasons = listOf(
        R.string.requests_reason_homework,
        R.string.requests_reason_reading,
        R.string.requests_reason_finish
    )
    val siteReasons = listOf(
        R.string.requests_reason_school_site,
        R.string.requests_reason_homework,
        R.string.requests_reason_reading
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.requests_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedType == ParentRequestType.EXTRA_TIME,
                        onClick = {
                            selectedType = ParentRequestType.EXTRA_TIME
                            domainError = false
                        },
                        label = { Text(stringResource(R.string.requests_tab_more_time), maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ask_type_time_chip")
                    )
                    FilterChip(
                        selected = selectedType == ParentRequestType.SITE_UNBLOCK,
                        onClick = { selectedType = ParentRequestType.SITE_UNBLOCK },
                        label = { Text(stringResource(R.string.requests_tab_unblock_site), maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ask_type_site_chip")
                    )
                }

                AnimatedContent(
                    targetState = selectedType,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "askParentFormContent"
                ) { type ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (type == ParentRequestType.EXTRA_TIME) {
                            Text(
                                text = stringResource(R.string.requests_minutes_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ParentRequestEngine.EXTRA_TIME_PRESETS.forEach { mins ->
                                    FilterChip(
                                        selected = selectedMinutes == mins,
                                        onClick = { selectedMinutes = mins },
                                        label = { Text(stringResource(R.string.format_plus_minutes, mins)) },
                                        modifier = Modifier.testTag("ask_minutes_$mins")
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = domainInput,
                                onValueChange = {
                                    domainInput = it.take(120)
                                    domainError = false
                                },
                                label = { Text(stringResource(R.string.requests_domain_label)) },
                                placeholder = { Text(stringResource(R.string.requests_domain_placeholder)) },
                                isError = domainError,
                                supportingText = if (domainError) {
                                    { Text(stringResource(R.string.requests_domain_error)) }
                                } else null,
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ask_domain_input")
                            )
                        }

                        Text(
                            text = stringResource(R.string.requests_reason_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            (if (type == ParentRequestType.EXTRA_TIME) timeReasons else siteReasons).forEach { reasonRes ->
                                val label = stringResource(reasonRes)
                                AssistChip(
                                    onClick = { noteInput = label },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it.take(ParentRequestEngine.MAX_NOTE_LENGTH) },
                            label = { Text(stringResource(R.string.requests_note_label)) },
                            placeholder = { Text(stringResource(R.string.requests_note_placeholder)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ask_note_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedType == ParentRequestType.EXTRA_TIME) {
                        onSubmitExtraTime(selectedMinutes, noteInput)
                    } else {
                        val valid = ParentRequestEngine.normalizeRequestedDomain(domainInput)
                        if (valid == null) {
                            domainError = true
                        } else {
                            onSubmitSiteUnblock(valid, noteInput)
                        }
                    }
                },
                modifier = Modifier.testTag("ask_submit_button")
            ) {
                Text(stringResource(R.string.requests_submit_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
