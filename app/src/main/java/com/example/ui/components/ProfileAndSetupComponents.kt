package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AvatarTone
import com.example.data.ChildProfile
import com.example.engine.AgeSafetyTier
import com.example.engine.ProtectionReadinessEngine
import com.example.engine.ProtectionReadinessSummary
import com.example.engine.ProtectionSetupStepId
import com.example.ui.theme.StatusSafeGreen
import com.example.ui.theme.StatusWarnAmber
import kotlin.math.roundToInt

@Composable
fun ageTierLabelRes(tier: AgeSafetyTier): Int = when (tier) {
    AgeSafetyTier.EARLY_EXPLORER -> R.string.age_tier_early_explorer
    AgeSafetyTier.GROWING_LEARNER -> R.string.age_tier_growing_learner
    AgeSafetyTier.RESPONSIBLE_TEEN -> R.string.age_tier_responsible_teen
}

@Composable
fun EditChildProfileDialog(
    child: ChildProfile,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        age: Long,
        deviceModel: String,
        tone: AvatarTone,
        applyAgePreset: Boolean
    ) -> Unit
) {
    val defaultPhoneModel = stringResource(R.string.default_phone_model)
    var name by remember(child.id) { mutableStateOf(child.name) }
    var ageFloat by remember(child.id) {
        mutableFloatStateOf(child.age.coerceIn(3L, 18L).toFloat())
    }
    var deviceModel by remember(child.id, defaultPhoneModel) {
        mutableStateOf(
            if (child.deviceModel.isBlank() || child.deviceModel == "Android Device") {
                defaultPhoneModel
            } else {
                child.deviceModel
            }
        )
    }
    var selectedTone by remember(child.id) { mutableStateOf(child.tone()) }
    var applyAgePreset by remember(child.id) { mutableStateOf(false) }

    val selectedAge = ageFloat.roundToInt().toLong()
    val preset = remember(selectedAge) { ProtectionReadinessEngine.recommendedPresetForAge(selectedAge) }
    val animatedAvatarColor by animateColorAsState(
        targetValue = avatarColorFor(selectedTone),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "editAvatarColor"
    )
    val canSave = name.trim().isNotEmpty()
    val previewInitial = name.trim().take(1).uppercase().ifEmpty { "?" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.edit_child_dialog_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Avatar & Profile Preview Strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(animatedAvatarColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = previewInitial,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.trim().ifEmpty { stringResource(R.string.dialog_child_name_hint) },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.profile_preview_meta,
                                    selectedAge,
                                    stringResource(ageTierLabelRes(preset.tier))
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.dialog_child_name_label)) },
                    placeholder = { Text(stringResource(R.string.dialog_child_name_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_child_name_input")
                )

                OutlinedTextField(
                    value = deviceModel,
                    onValueChange = { deviceModel = it.take(60) },
                    label = { Text(stringResource(R.string.dialog_device_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_child_device_input")
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_age_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = stringResource(R.string.dialog_age_years, selectedAge.toInt()),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = ageFloat,
                        onValueChange = { ageFloat = it },
                        valueRange = 3f..18f,
                        steps = 14,
                        modifier = Modifier.testTag("edit_child_age_slider")
                    )
                }

                Text(
                    text = stringResource(R.string.dialog_avatar_color_label),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AvatarTone.entries.forEach { tone ->
                        val toneColor = avatarColorFor(tone)
                        val isSelected = selectedTone == tone
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedTone = tone }
                                .testTag("edit_avatar_tone_${tone.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(toneColor)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = stringResource(R.string.edit_avatar_selected_cd),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Optional Age-Recommended Safety Preset Switch
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (applyAgePreset) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (applyAgePreset) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.edit_child_apply_preset_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val limitHrs = (preset.dailyLimitMin / 60L).toInt()
                            val limitMins = (preset.dailyLimitMin % 60L).toInt()
                            val socialLabel = stringResource(
                                if (preset.blockSocial) R.string.age_preset_social_blocked
                                else R.string.age_preset_social_allowed
                            )
                            Text(
                                text = stringResource(
                                    R.string.edit_child_apply_preset_summary,
                                    stringResource(R.string.hours_minutes_short, limitHrs, limitMins),
                                    preset.bedtimeStart,
                                    preset.bedtimeEnd,
                                    socialLabel
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = applyAgePreset,
                            onCheckedChange = { applyAgePreset = it },
                            modifier = Modifier.testTag("edit_child_apply_preset_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        selectedAge,
                        deviceModel.trim(),
                        selectedTone,
                        applyAgePreset
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("edit_child_save_button")
            ) {
                Text(stringResource(R.string.save_changes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("edit_child_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ControlsChildProfileCard(
    child: ChildProfile,
    onEditChild: () -> Unit,
    onApplyAgePreset: () -> Unit
) {
    val toneColor = avatarColorFor(child.tone())
    val preset = remember(child.age) { ProtectionReadinessEngine.recommendedPresetForAge(child.age) }
    val matchesPreset = remember(
        child.age,
        child.dailyLimitMin,
        child.bedtimeStart,
        child.bedtimeEnd,
        child.blockAdult,
        child.blockGambling,
        child.blockMalware,
        child.blockSocial,
        child.safeSearchEnabled
    ) {
        ProtectionReadinessEngine.matchesAgePreset(
            age = child.age,
            dailyLimitMin = child.dailyLimitMin,
            bedtimeStart = child.bedtimeStart,
            bedtimeEnd = child.bedtimeEnd,
            blockAdult = child.blockAdult,
            blockGambling = child.blockGambling,
            blockMalware = child.blockMalware,
            blockSocial = child.blockSocial,
            safeSearchEnabled = child.safeSearchEnabled
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("controls_child_profile_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(toneColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = child.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.child_name_age, child.name, child.age),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val resolvedDeviceModel = if (child.deviceModel.isBlank() || child.deviceModel == "Android Device") {
                        stringResource(R.string.default_phone_model)
                    } else {
                        child.deviceModel
                    }
                    Text(
                        text = "$resolvedDeviceModel • ${stringResource(ageTierLabelRes(preset.tier))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalIconButton(
                    onClick = onEditChild,
                    modifier = Modifier.testTag("controls_edit_child_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.edit_child_profile_cd),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (matchesPreset) {
                    StatusSafeGreen.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                if (matchesPreset) {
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
                            text = stringResource(R.string.controls_age_preset_matched, child.age),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val limitHrs = (preset.dailyLimitMin / 60L).toInt()
                            val limitMins = (preset.dailyLimitMin % 60L).toInt()
                            Text(
                                text = stringResource(R.string.controls_age_preset_title, child.age),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    R.string.controls_age_preset_desc,
                                    stringResource(R.string.hours_minutes_short, limitHrs, limitMins),
                                    preset.bedtimeStart,
                                    preset.bedtimeEnd
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onApplyAgePreset,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("controls_apply_age_preset_button")
                        ) {
                            Text(stringResource(R.string.apply_preset_short))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardProtectionChecklistCard(
    readiness: ProtectionReadinessSummary,
    onStartStep: (ProtectionSetupStepId) -> Unit
) {
    var dismissedForSession by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }

    if (readiness.isFullyProtected || dismissedForSession) return

    val animatedProgress by animateFloatAsState(
        targetValue = readiness.progressFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "checklistProgress"
    )
    val nextStepId = readiness.nextStep

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, StatusWarnAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_protection_checklist_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        .background(StatusWarnAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = StatusWarnAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.checklist_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.checklist_progress_badge,
                                    readiness.completedCount,
                                    readiness.totalCount
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.checklist_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("checklist_expand_toggle")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = stringResource(
                            if (expanded) R.string.checklist_collapse_cd else R.string.checklist_expand_cd
                        )
                    )
                }

                IconButton(
                    onClick = { dismissedForSession = true },
                    modifier = Modifier.testTag("checklist_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.checklist_dismiss_cd),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (readiness.completedCount >= 3) StatusSafeGreen else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            // Next Recommended Step Callout (always actionable with 1 tap)
            if (nextStepId != null) {
                val meta = checklistMetaFor(nextStepId)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.checklist_next_step_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(meta.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(meta.descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onStartStep(nextStepId) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("checklist_next_step_action")
                        ) {
                            Text(stringResource(meta.actionRes))
                        }
                    }
                }
            }

            // Expandable Full 5-Step Readiness List
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    readiness.steps.forEach { step ->
                        val meta = checklistMetaFor(step.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (step.completed) Icons.Filled.CheckCircle else meta.icon,
                                contentDescription = null,
                                tint = if (step.completed) StatusSafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(meta.titleRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (step.completed) FontWeight.Normal else FontWeight.SemiBold,
                                    color = if (step.completed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                            if (step.completed) {
                                Text(
                                    text = stringResource(R.string.checklist_step_done),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusSafeGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                TextButton(
                                    onClick = { onStartStep(step.id) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("checklist_step_action_${step.id.name.lowercase()}")
                                ) {
                                    Text(stringResource(meta.actionRes))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ChecklistStepMeta(
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
    val actionRes: Int
)

private fun checklistMetaFor(id: ProtectionSetupStepId): ChecklistStepMeta = when (id) {
    ProtectionSetupStepId.LOCAL_DNS_VPN -> ChecklistStepMeta(
        icon = Icons.Filled.VpnLock,
        titleRes = R.string.checklist_step_vpn_title,
        descRes = R.string.checklist_step_vpn_desc,
        actionRes = R.string.checklist_action_turn_on
    )

    ProtectionSetupStepId.USAGE_ACCESS -> ChecklistStepMeta(
        icon = Icons.Filled.Insights,
        titleRes = R.string.checklist_step_usage_title,
        descRes = R.string.checklist_step_usage_desc,
        actionRes = R.string.checklist_action_allow
    )

    ProtectionSetupStepId.PARENT_PIN -> ChecklistStepMeta(
        icon = Icons.Filled.Lock,
        titleRes = R.string.checklist_step_pin_title,
        descRes = R.string.checklist_step_pin_desc,
        actionRes = R.string.checklist_action_set_pin
    )

    ProtectionSetupStepId.NOTIFICATION_ACCESS -> ChecklistStepMeta(
        icon = Icons.Filled.NotificationsActive,
        titleRes = R.string.checklist_step_notif_title,
        descRes = R.string.checklist_step_notif_desc,
        actionRes = R.string.checklist_action_allow
    )

    ProtectionSetupStepId.BATTERY_KEEP_ALIVE -> ChecklistStepMeta(
        icon = Icons.Filled.BatteryChargingFull,
        titleRes = R.string.checklist_step_battery_title,
        descRes = R.string.checklist_step_battery_desc,
        actionRes = R.string.checklist_action_fix
    )
}
