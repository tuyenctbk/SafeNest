package com.example.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlertSeverity
import com.example.data.ChildProfile
import com.example.data.SafetyAlert
import com.example.data.UiState
import com.example.engine.AlertFilterMode
import com.example.engine.AlertTriageEngine
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.components.AlertQuickActionsRow
import com.example.ui.components.AlertTriageSummaryStrip
import com.example.ui.components.AlertsSearchBar
import com.example.ui.components.pressSpringScale
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@StringRes
private fun alertFilterLabelRes(mode: AlertFilterMode): Int = when (mode) {
    AlertFilterMode.ALL -> R.string.alert_filter_all
    AlertFilterMode.UNREVIEWED -> R.string.alert_filter_unreviewed
    AlertFilterMode.HIGH -> R.string.alert_filter_high
    AlertFilterMode.WEB_BLOCKED -> R.string.alert_filter_web_blocked
    AlertFilterMode.RISKS -> R.string.alert_filter_risks
    AlertFilterMode.LIMITS -> R.string.alert_filter_limits
}

@Composable
fun AlertsScreen(
    alertsState: UiState<List<SafetyAlert>>,
    children: List<ChildProfile> = emptyList(),
    allowedDomains: Set<String> = emptySet(),
    customBlockedDomains: Set<String> = emptySet(),
    onAcknowledge: (SafetyAlert, Boolean) -> Unit,
    onAcknowledgeAll: () -> Unit,
    onClearReviewed: () -> Unit = {},
    onDelete: (SafetyAlert) -> Unit,
    onAllowDomain: (String, SafetyAlert) -> Unit = { _, _ -> },
    onBlockDomain: (String, SafetyAlert) -> Unit = { _, _ -> },
    onAskCoach: (SafetyAlert) -> Unit = {}
) {
    var activeFilter by rememberSaveable { mutableStateOf(AlertFilterMode.ALL) }
    var filterChildId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    when (alertsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = alertsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        is UiState.Success -> {
            val allAlerts = alertsState.data
            val summary = remember(allAlerts) { AlertTriageEngine.computeSummary(allAlerts) }
            val filtered = remember(allAlerts, activeFilter, filterChildId, searchQuery) {
                AlertTriageEngine.filterAndSearch(
                    alerts = allAlerts,
                    filterMode = activeFilter,
                    selectedChildId = filterChildId,
                    query = searchQuery
                )
            }
            val hasActiveFilters = activeFilter != AlertFilterMode.ALL ||
                filterChildId != null ||
                searchQuery.isNotBlank()

            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (allAlerts.isNotEmpty()) {
                        AlertTriageSummaryStrip(
                            summary = summary,
                            searchExpanded = searchExpanded,
                            onToggleSearch = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) searchQuery = ""
                            },
                            onReviewAll = onAcknowledgeAll,
                            onClearReviewed = onClearReviewed
                        )
                    }

                    AlertsSearchBar(
                        visible = searchExpanded,
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )

                    // Multi-Facet Alert Category Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlertFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = activeFilter == mode,
                                onClick = { activeFilter = mode },
                                label = { Text(stringResource(alertFilterLabelRes(mode)), maxLines = 1) },
                                modifier = Modifier.testTag("alert_filter_${mode.name.lowercase()}")
                            )
                        }
                    }

                    // Inline Child Filter Row (visible when 2+ children exist)
                    if (children.size >= 2 && allAlerts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = filterChildId == null,
                                onClick = { filterChildId = null },
                                label = { Text(stringResource(R.string.alert_filter_all_children), maxLines = 1) },
                                modifier = Modifier.testTag("alert_child_filter_all")
                            )
                            children.forEach { child ->
                                FilterChip(
                                    selected = filterChildId == child.id,
                                    onClick = { filterChildId = if (filterChildId == child.id) null else child.id },
                                    label = { Text(child.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("alert_child_filter_${child.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = filtered.isEmpty(),
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(
                            initialScale = 0.97f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        )) togetherWith fadeOut(tween(140))
                    },
                    label = "alertsEmptyVsList"
                ) { isEmpty ->
                    if (isEmpty) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredEntrance(delayMillis = 40L)
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = stringResource(R.string.all_clear_cd),
                                            tint = StatusSafeGreen,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(
                                            if (hasActiveFilters) R.string.alerts_filter_empty_title
                                            else R.string.alerts_empty_title
                                        ),
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        text = stringResource(
                                            if (hasActiveFilters) R.string.alerts_filter_empty_subtitle
                                            else R.string.alerts_empty_subtitle
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (hasActiveFilters) {
                                        TextButton(
                                            onClick = {
                                                activeFilter = AlertFilterMode.ALL
                                                filterChildId = null
                                                searchQuery = ""
                                            },
                                            modifier = Modifier.testTag("alerts_reset_filters_button")
                                        ) {
                                            Text(stringResource(R.string.alerts_reset_filters))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { alert ->
                                SafetyAlertCard(
                                    alert = alert,
                                    allowedDomains = allowedDomains,
                                    customBlockedDomains = customBlockedDomains,
                                    onAcknowledge = { onAcknowledge(alert, !alert.acknowledged) },
                                    onDelete = { onDelete(alert) },
                                    onAllowDomain = { domain -> onAllowDomain(domain, alert) },
                                    onBlockDomain = { domain -> onBlockDomain(domain, alert) },
                                    onAskCoach = { onAskCoach(alert) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                            item { Spacer(modifier = Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyAlertCard(
    alert: SafetyAlert,
    allowedDomains: Set<String>,
    customBlockedDomains: Set<String>,
    onAcknowledge: () -> Unit,
    onDelete: () -> Unit,
    onAllowDomain: (String) -> Unit,
    onBlockDomain: (String) -> Unit,
    onAskCoach: () -> Unit,
    modifier: Modifier = Modifier
) {
    val severity = alert.parsedSeverity()
    val accentColor = when (severity) {
        AlertSeverity.HIGH -> StatusDangerRed
        AlertSeverity.MEDIUM -> StatusWarnAmber
        AlertSeverity.LOW -> StatusSafeGreen
    }
    val cardBg by animateColorAsState(
        targetValue = if (alert.acknowledged) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = spring(),
        label = "alertCardBg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (alert.acknowledged) {
            MaterialTheme.colorScheme.outlineVariant
        } else {
            accentColor.copy(alpha = 0.45f)
        },
        animationSpec = spring(),
        label = "alertCardBorder"
    )
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val timestampText = remember(alert.createdAt) {
        val ts = alert.createdAt ?: Timestamp.now()
        formatter.format(ts.toDate())
    }
    val extractedDomain = remember(alert.redactedSnippet) {
        AlertTriageEngine.extractDomainFromSnippet(alert.redactedSnippet)
    }
    val isAllowlisted = remember(extractedDomain, allowedDomains) {
        extractedDomain != null && AlertTriageEngine.isDomainInSet(extractedDomain, allowedDomains)
    }
    val isBlocked = remember(extractedDomain, customBlockedDomains) {
        extractedDomain != null && AlertTriageEngine.isDomainInSet(extractedDomain, customBlockedDomains)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(width = 1.dp, color = cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("safety_alert_card_${alert.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val severityLabel = stringResource(severity.labelRes)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (alert.acknowledged) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = severityLabel,
                        tint = if (alert.acknowledged) StatusSafeGreen else accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(alert.parsedType().labelRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${alert.childName} • ${alert.appSource} • $timestampText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = severityLabel.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = alert.redactedSnippet,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Confidence Meter
            val pct = (alert.confidence * 100).toInt().coerceIn(0, 100)
            val animatedConfidence by animateFloatAsState(
                targetValue = alert.confidence.toFloat().coerceIn(0f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "alertConfidenceBar"
            )
            val haptic = LocalHapticFeedback.current
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.alert_confidence_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
                LinearProgressIndicator(
                    progress = { animatedConfidence },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // Inline One-Tap Remediation Actions (Always Allow / Block Site / Ask Coach)
            AlertQuickActionsRow(
                extractedDomain = extractedDomain,
                isAllowlisted = isAllowlisted,
                isBlocked = isBlocked,
                onAllowDomain = onAllowDomain,
                onBlockDomain = onBlockDomain,
                onAskCoach = onAskCoach
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAcknowledge()
                    },
                    modifier = Modifier
                        .pressSpringScale(pressedScale = 0.96f)
                        .testTag("acknowledge_alert_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (alert.acknowledged) R.string.alert_reviewed else R.string.alert_mark_reviewed))
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDelete()
                    },
                    modifier = Modifier.testTag("delete_alert_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.alert_delete_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
