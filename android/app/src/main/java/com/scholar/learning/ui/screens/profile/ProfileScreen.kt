package com.scholar.learning.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.data.llm.ProviderPresets
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

private val THEMES = listOf("aurora", "ocean", "forest", "sunset", "space", "minimal", "classic")
private val THEME_LABELS = mapOf(
    "aurora" to "Aurora", "ocean" to "Ocean", "forest" to "Forest",
    "sunset" to "Sunset", "space" to "Space", "minimal" to "Minimal", "classic" to "Classic"
)
private val DARK_MODES = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(viewModel: ProfileViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading…", color = palette.textSecondary)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScholarDimens.screenPadding)
            .testTag("profile-scroll")
            .verticalScroll(rememberScrollState())
    ) {
        // Header — name + streak/XP
        GlassSurface(shape = RoundedCornerShape(ScholarDimens.radiusHero)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ScholarDimens.space5),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PigeonMascot(state = PigeonState.WAVE, sizeDp = 84, reducedMotion = state.prefs.reducedMotion)
                Spacer(Modifier.height(ScholarDimens.space3))
                OutlinedTextField(
                    value = state.prefs.profileName,
                    onValueChange = viewModel::setProfileName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-name"),
                    singleLine = true,
                    textStyle = ScholarType.sectionTitle,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = palette.primary
                    )
                )
                Spacer(Modifier.height(ScholarDimens.space3))
                Row(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space3)) {
                    StatPill("🔥 ${state.prefs.streak} day streak", palette.warmGold)
                    StatPill("⚡ ${state.prefs.xp} XP", palette.primary)
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space6))

        // Appearance
        SectionTitle("Appearance")
        ScholarCard {
            Column(Modifier.padding(ScholarDimens.space4)) {
                Text("Theme", style = ScholarType.metadata, color = palette.textSecondary)
                Spacer(Modifier.height(ScholarDimens.space2))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)
                ) {
                    THEMES.forEach { id ->
                        ChoiceChip(
                            label = THEME_LABELS[id] ?: id,
                            selected = state.prefs.theme == id,
                            onClick = { viewModel.setTheme(id) },
                            modifier = Modifier.testTag("theme-$id")
                        )
                    }
                }
                Spacer(Modifier.height(ScholarDimens.space4))
                Text("Dark mode", style = ScholarType.metadata, color = palette.textSecondary)
                Spacer(Modifier.height(ScholarDimens.space2))
                Row(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
                    DARK_MODES.forEach { (id, label) ->
                        ChoiceChip(
                            label = label,
                            selected = state.prefs.darkMode == id,
                            onClick = { viewModel.setDarkMode(id) },
                            modifier = Modifier.testTag("dark-$id")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space5))

        // Provider
        SectionTitle("AI Provider")
        ScholarCard {
            Column(Modifier.padding(ScholarDimens.space4)) {
                Text("Model provider", style = ScholarType.metadata, color = palette.textSecondary)
                Spacer(Modifier.height(ScholarDimens.space2))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2),
                    verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)
                ) {
                    ProviderPresets.all.forEach { preset ->
                        ChoiceChip(
                            label = preset.label,
                            selected = state.selectedProvider == preset.id,
                            onClick = { viewModel.selectProvider(preset.id) },
                            modifier = Modifier.testTag("provider-${preset.id}")
                        )
                    }
                }
                Spacer(Modifier.height(ScholarDimens.space2))
                Text(
                    state.preset.note,
                    style = ScholarType.caption,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(ScholarDimens.space3))

                if (state.selectedProvider == "custom" || state.selectedProvider == "ollama") {
                    LabeledField(
                        label = "Base URL",
                        value = state.baseUrl,
                        placeholder = state.preset.baseUrl.ifBlank { "https://…" },
                        onValueChange = viewModel::onBaseUrlChange,
                        tag = "provider-base-url"
                    )
                    Spacer(Modifier.height(ScholarDimens.space2))
                }
                if (state.preset.requiresKey) {
                    LabeledField(
                        label = "API key",
                        value = state.apiKey,
                        placeholder = "sk-…",
                        onValueChange = viewModel::onApiKeyChange,
                        tag = "provider-api-key",
                        masked = true
                    )
                    Spacer(Modifier.height(ScholarDimens.space2))
                }
                LabeledField(
                    label = "Model (optional — defaults to ${state.preset.defaultModel.ifBlank { "provider default" }})",
                    value = state.model,
                    placeholder = state.preset.defaultModel,
                    onValueChange = viewModel::onModelChange,
                    tag = "provider-model"
                )

                Spacer(Modifier.height(ScholarDimens.space3))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Temperature ${state.prefs.temperature}",
                        style = ScholarType.metadata,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (state.savedFlash) "Saved ✓" else "",
                        style = ScholarType.caption,
                        color = palette.positive,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = state.prefs.temperature / 100f,
                    onValueChange = { viewModel.setTemperature((it * 100).toInt()) },
                    modifier = Modifier.testTag("provider-temperature"),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = palette.border
                    )
                )
                Spacer(Modifier.height(ScholarDimens.space1))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider-save")
                        .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                        .background(palette.primary.copy(alpha = 0.14f))
                        .clickable(onClick = viewModel::saveProvider)
                        .padding(vertical = ScholarDimens.space3),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        "Save provider settings",
                        style = ScholarType.buttonLabel,
                        color = palette.primary
                    )
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space5))

        // Learning
        SectionTitle("Learning")
        ScholarCard {
            Column(Modifier.padding(ScholarDimens.space4)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Daily goal",
                        style = ScholarType.body,
                        color = palette.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    StepperButton(Icons.Filled.Remove, "goal-minus", "Decrease daily goal") {
                        viewModel.setDailyGoalDelta(-1)
                    }
                    Text(
                        "${state.prefs.dailyGoal} lessons",
                        style = ScholarType.buttonLabel,
                        color = palette.primary,
                        modifier = Modifier
                            .padding(horizontal = ScholarDimens.space3)
                            .testTag("daily-goal-value")
                    )
                    StepperButton(Icons.Filled.Add, "goal-plus", "Increase daily goal") {
                        viewModel.setDailyGoalDelta(+1)
                    }
                }
                Spacer(Modifier.height(ScholarDimens.space3))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Reduced motion", style = ScholarType.body, color = palette.onBackground)
                        Text(
                            "Calmer mascot + fewer animations",
                            style = ScholarType.caption,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = state.prefs.reducedMotion,
                        onCheckedChange = { viewModel.toggleReducedMotion() },
                        modifier = Modifier
                            .testTag("reduced-motion")
                            .semantics { contentDescription = "Reduced motion" },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onPrimary,
                            checkedTrackColor = palette.primary,
                            uncheckedThumbColor = palette.onSurface,
                            uncheckedTrackColor = palette.border
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space10))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = ScholarType.monoLabel,
        color = ScholarThemeTokens.palette.primary,
        modifier = Modifier.padding(bottom = ScholarDimens.space2)
    )
}

@Composable
private fun StatPill(text: String, color: Color) {
    val palette = ScholarThemeTokens.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2)
    ) {
        Text(text, style = ScholarType.metadata, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = ScholarThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.primary.copy(alpha = 0.16f) else palette.backgroundAlt)
            .border(
                width = 1.dp,
                color = if (selected) palette.primary.copy(alpha = 0.5f) else palette.border,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2)
    ) {
        Text(
            label,
            style = ScholarType.caption,
            color = if (selected) palette.primary else palette.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    tag: String,
    masked: Boolean = false
) {
    val palette = ScholarThemeTokens.palette
    Column {
        Text(label, style = ScholarType.caption, color = palette.textSecondary)
        Spacer(Modifier.height(ScholarDimens.space1))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag),
            placeholder = { Text(placeholder, style = ScholarType.bodySmall, color = palette.textSecondary) },
            singleLine = true,
            visualTransformation = if (masked) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            shape = RoundedCornerShape(50),
            textStyle = ScholarType.bodySmall,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.45f),
                focusedContainerColor = palette.backgroundAlt,
                unfocusedContainerColor = palette.backgroundAlt,
                cursorColor = palette.primary
            )
        )
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    description: String,
    onClick: () -> Unit
) {
    val palette = ScholarThemeTokens.palette
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .testTag(tag)
            .size(ScholarDimens.touchTarget)
            .clip(CircleShape)
            .background(palette.backgroundAlt)
    ) {
        Icon(icon, contentDescription = description, tint = palette.primary)
    }
}
