package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.DowntimeEnforcementReason
import com.example.engine.DowntimeStatus
import com.example.ui.theme.AvatarIndigo
import com.example.ui.theme.HeroBedtimeEnd
import com.example.ui.theme.HeroBedtimeStart
import com.example.ui.theme.HeroCrimsonEnd
import com.example.ui.theme.HeroCrimsonStart
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveDowntimeBanner(
    downtimeStatus: DowntimeStatus,
    vpnRunning: Boolean,
    onResumePause: () -> Unit,
    onOpenBedtimeControls: () -> Unit,
    onOpenAllowlist: () -> Unit,
    onEnableVpn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    AnimatedVisibility(
        visible = downtimeStatus.isDowntimeActive,
        enter = fadeIn(tween(220)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(180)) + shrinkVertically(),
        modifier = modifier
    ) {
        val isManualPause = downtimeStatus.reason == DowntimeEnforcementReason.MANUAL_PAUSE
        val gradientColors = if (isManualPause) {
            listOf(HeroCrimsonStart, HeroCrimsonEnd)
        } else {
            listOf(HeroBedtimeStart, HeroBedtimeEnd)
        }
        val icon = if (isManualPause) Icons.Filled.PauseCircle else Icons.Filled.Bedtime
        val badgeText = if (isManualPause) {
            stringResource(R.string.downtime_banner_pause_badge)
        } else {
            "${downtimeStatus.bedtimeStart} – ${downtimeStatus.bedtimeEnd}"
        }
        val titleText = stringResource(
            if (isManualPause) R.string.downtime_banner_pause_title else R.string.downtime_banner_bedtime_title
        )
        val bodyText = if (vpnRunning) {
            if (!isManualPause && downtimeStatus.minutesUntilEnd > 0) {
                stringResource(
                    R.string.downtime_banner_bedtime_enforced_body,
                    downtimeStatus.minutesUntilEnd,
                    downtimeStatus.allowlistCount
                )
            } else {
                stringResource(
                    R.string.downtime_banner_enforced_body,
                    downtimeStatus.allowlistCount
                )
            }
        } else {
            stringResource(R.string.downtime_banner_vpn_needed_body)
        }
        val primaryInk = if (isManualPause) HeroCrimsonStart else HeroBedtimeStart

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("active_downtime_banner")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(gradientColors))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = bodyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!vpnRunning) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onEnableVpn()
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White,
                                    contentColor = primaryInk
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("downtime_enable_vpn_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Dns,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.vpn_disclosure_confirm),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (downtimeStatus.manualPaused) {
                            FilledTonalButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onResumePause()
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White,
                                    contentColor = primaryInk
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("downtime_resume_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.resume_device),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOpenBedtimeControls,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("downtime_manage_bedtime_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bedtime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.downtime_manage_bedtime),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenAllowlist,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("downtime_allowlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.downtime_allowlist_cta,
                                    downtimeStatus.allowlistCount
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DowntimeShieldStatusCard(
    downtimeStatus: DowntimeStatus,
    vpnRunning: Boolean,
    onResumePause: () -> Unit,
    onDisableBedtimeEnforcement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = downtimeStatus.isDowntimeActive || downtimeStatus.blockedAppPatterns.isNotEmpty()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + expandVertically(),
        exit = fadeOut(tween(160)) + shrinkVertically(),
        modifier = modifier
    ) {
        val accent = when {
            downtimeStatus.reason == DowntimeEnforcementReason.MANUAL_PAUSE -> StatusDangerRed
            downtimeStatus.reason == DowntimeEnforcementReason.BEDTIME -> AvatarIndigo
            else -> StatusWarnAmber
        }
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dns_downtime_status_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                downtimeStatus.reason == DowntimeEnforcementReason.MANUAL_PAUSE -> Icons.Filled.PauseCircle
                                downtimeStatus.reason == DowntimeEnforcementReason.BEDTIME -> Icons.Filled.Bedtime
                                else -> Icons.Filled.Apps
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when (downtimeStatus.reason) {
                                DowntimeEnforcementReason.MANUAL_PAUSE -> stringResource(R.string.downtime_banner_pause_title)
                                DowntimeEnforcementReason.BEDTIME -> stringResource(R.string.downtime_banner_bedtime_title)
                                DowntimeEnforcementReason.NONE -> stringResource(R.string.dns_app_rules_active_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (downtimeStatus.isDowntimeActive) {
                                if (vpnRunning) {
                                    stringResource(
                                        R.string.downtime_banner_enforced_body,
                                        downtimeStatus.allowlistCount
                                    )
                                } else {
                                    stringResource(R.string.downtime_banner_vpn_needed_body)
                                }
                            } else {
                                stringResource(
                                    R.string.dns_app_rules_active_body,
                                    downtimeStatus.blockedAppPackages.size,
                                    downtimeStatus.blockedAppPatterns.size
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (downtimeStatus.isDowntimeActive && downtimeStatus.blockedAppPatterns.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusSafeGreen.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.dns_app_rules_active_body,
                                downtimeStatus.blockedAppPackages.size,
                                downtimeStatus.blockedAppPatterns.size
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusSafeGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (downtimeStatus.manualPaused) {
                    OutlinedButton(
                        onClick = onResumePause,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dns_resume_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.resume_device))
                    }
                } else if (downtimeStatus.reason == DowntimeEnforcementReason.BEDTIME) {
                    OutlinedButton(
                        onClick = onDisableBedtimeEnforcement,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dns_disable_bedtime_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.dns_pause_bedtime_lock_btn))
                    }
                }
            }
        }
    }
}
