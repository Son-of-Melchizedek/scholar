package com.scholar.learning.ui.screens.aihelp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.data.model.ChatMessageEntity
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

private val SUGGESTIONS = listOf(
    "Explain like I'm 5",
    "Give me a memory trick",
    "Quiz me on what I just learned"
)

@Composable
fun AiHelpScreen(viewModel: AiHelpViewModel, reducedMotion: Boolean = false) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette
    val listState = rememberLazyListState()

    // Keep the newest message visible after send/reply (chat convention);
    // also follow the streamed draft so the answer stays on screen.
    LaunchedEffect(state.messages.size, state.assistantDraft.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScholarDimens.screenPadding)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(ScholarDimens.space2))
            Column {
                Text("AI Help", style = ScholarType.sectionTitle, color = palette.onBackground)
                Text(
                    "Your learning assistant — ask anything",
                    style = ScholarType.caption,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(Modifier.height(ScholarDimens.space4))

        // Conversation or empty state
        if (state.loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Loading…", style = ScholarType.body, color = palette.textSecondary)
            }
        } else if (state.messages.isEmpty() && !state.sending) {
            EmptyChat(onSuggestion = viewModel::send, reducedMotion = reducedMotion)
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)
            ) {
                items(state.messages, key = { it.id }) { message ->
                    ChatBubble(message)
                }
                if (state.sending) {
                    if (state.assistantDraft.isNotEmpty()) {
                        item(key = "draft") { DraftBubble(state.assistantDraft) }
                    } else {
                        item { ThinkingBubble() }
                    }
                }
            }
        }

        // Error banner
        state.error?.let { error ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ScholarDimens.space2)
                    .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                    .background(palette.error.copy(alpha = 0.12f))
                    .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    error,
                    style = ScholarType.caption,
                    color = palette.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = viewModel::retry) {
                    Text("Retry", color = palette.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space2))

        // Input row
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.input,
                onValueChange = viewModel::onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai-input"),
                placeholder = { Text("Ask a question…", style = ScholarType.bodySmall, color = palette.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(ScholarDimens.radiusCard),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.45f),
                    focusedContainerColor = palette.surfaceSolid,
                    unfocusedContainerColor = palette.surfaceSolid,
                    cursorColor = palette.primary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { viewModel.send() })
            )
            Spacer(Modifier.width(ScholarDimens.space2))
            Box(
                modifier = Modifier
                    .testTag("ai-send")
                    .size(ScholarDimens.touchTarget)
                    .clip(CircleShape)
                    .background(
                        if (state.sending || state.input.isBlank()) palette.textSecondary.copy(alpha = 0.22f)
                        else palette.primary
                    )
                    .border(
                        width = 1.dp,
                        color = if (state.sending || state.input.isBlank()) palette.textSecondary.copy(alpha = 0.35f)
                        else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable(enabled = !state.sending && state.input.isNotBlank()) { viewModel.send() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (state.sending || state.input.isBlank()) palette.textSecondary else palette.onPrimary
                )
            }
        }

        // Clearance for the floating glass bottom nav (HomeScreen reserves 120dp).
        Spacer(Modifier.height(ScholarDimens.navHeight + ScholarDimens.space6))
    }
}

@Composable
private fun ColumnScope.EmptyChat(onSuggestion: (String) -> Unit, reducedMotion: Boolean) {
    val palette = ScholarThemeTokens.palette
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScholarDimens.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PigeonMascot(state = PigeonState.THINKING, sizeDp = 88, reducedMotion = reducedMotion)
        Spacer(Modifier.height(ScholarDimens.space4))
        Text(
            "Ask me anything about what you're learning",
            style = ScholarType.body,
            color = palette.onBackground
        )
        Spacer(Modifier.height(ScholarDimens.space1))
        Text(
            "I explain, quiz, and help you remember.",
            style = ScholarType.caption,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(ScholarDimens.space6))
        GlassSurface(shape = RoundedCornerShape(ScholarDimens.radiusCardLarge)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(ScholarDimens.space4)
            ) {
                Text(
                    "TRY ASKING",
                    style = ScholarType.monoLabel,
                    color = palette.primary
                )
                Spacer(Modifier.height(ScholarDimens.space2))
                SUGGESTIONS.forEach { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = ScholarDimens.touchTarget)
                            .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                            .clickable { onSuggestion(suggestion) }
                            .padding(vertical = ScholarDimens.space2, horizontal = ScholarDimens.space2),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            suggestion,
                            style = ScholarType.bodySmall,
                            color = palette.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(ScholarDimens.space8))
    }
}

@Composable
private fun ChatBubble(message: ChatMessageEntity) {
    val palette = ScholarThemeTokens.palette
    val isUser = message.role == "user"
    val shape = RoundedCornerShape(
        topStart = ScholarDimens.radiusCard,
        topEnd = ScholarDimens.radiusCard,
        bottomStart = if (isUser) ScholarDimens.radiusCard else ScholarDimens.radiusSmall,
        bottomEnd = if (isUser) ScholarDimens.radiusSmall else ScholarDimens.radiusCard
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(
                    if (isUser) palette.primary.copy(alpha = 0.14f)
                    else palette.surfaceSolid
                )
                .border(
                    width = 1.dp,
                    color = if (isUser) palette.primary.copy(alpha = 0.30f) else palette.border,
                    shape = shape
                )
                .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2)
        ) {
            Text(
                message.content,
                style = ScholarType.bodySmall,
                color = palette.onBackground
            )
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val palette = ScholarThemeTokens.palette
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(ScholarDimens.radiusCard))
                .background(palette.surfaceSolid)
                .border(1.dp, palette.border, RoundedCornerShape(ScholarDimens.radiusCard))
                .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2)
        ) {
            Text("Thinking…", style = ScholarType.caption, color = palette.textSecondary)
        }
    }
}

/** Live assistant reply while tokens stream in (same visuals as ChatBubble). */
@Composable
private fun DraftBubble(text: String) {
    val palette = ScholarThemeTokens.palette
    val shape = RoundedCornerShape(
        topStart = ScholarDimens.radiusCard,
        topEnd = ScholarDimens.radiusCard,
        bottomStart = ScholarDimens.radiusSmall,
        bottomEnd = ScholarDimens.radiusCard
    )
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(palette.surfaceSolid)
                .border(1.dp, palette.border, shape)
                .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space2)
        ) {
            Text(
                text = buildAnnotatedString {
                    append(text)
                    // Blinking caret while streaming
                    withStyle(SpanStyle(color = palette.primary)) { append("▌") }
                },
                style = ScholarType.bodySmall,
                color = palette.onBackground
            )
        }
    }
}
