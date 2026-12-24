package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AiTutorUiState
import com.example.ui.MAX_USER_MESSAGE_CHARS
import com.example.ui.TutorChatMessage
import com.example.ui.components.RichStudyText
import com.example.ui.components.TypingDotsIndicator
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily

private data class StarterPromptCard(
    val subject: String,
    val prompt: String,
    val icon: ImageVector,
    val useSecondaryTint: Boolean = false,
    val useTertiaryTint: Boolean = false,
)

private val FEATURED_STARTERS = listOf(
    StarterPromptCard(
        subject = "Physics",
        prompt = "Explain projectile motion with a quick example",
        icon = Icons.Rounded.Bolt,
    ),
    StarterPromptCard(
        subject = "Biology",
        prompt = "Compare mitosis vs meiosis in simple points",
        icon = Icons.Rounded.Biotech,
        useSecondaryTint = true,
    ),
    StarterPromptCard(
        subject = "Geography",
        prompt = "What causes continental drift and plate movement?",
        icon = Icons.Rounded.Public,
        useTertiaryTint = true,
    ),
    StarterPromptCard(
        subject = "Exam Hack",
        prompt = "Series vs parallel capacitors — how do I remember?",
        icon = Icons.Rounded.Psychology,
    ),
)

private val QUICK_FOLLOW_UPS = listOf(
    "Explain simpler",
    "Show a worked example",
    "Give a memory tip",
)

private val EXTRA_STARTERS = listOf(
    "Light vs dark reactions of photosynthesis",
    "How to read contour lines on maps",
    "Faraday's law in 3 steps",
)

@Composable
fun AiTutorScreen(
    tutorState: AiTutorUiState,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    contentPadding: PaddingValues,
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val examColors = LocalExamColors.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isImeVisible = imeBottomPx > 0
    val bottomAnchorIndex = tutorState.messages.size
    var lastViewportHeightPx by remember { mutableIntStateOf(0) }
    var shouldStayAtBottom by remember { mutableStateOf(true) }

    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) return@derivedStateOf true
            val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            lastVisible.index >= info.totalItemsCount - 1
        }
    }

    LaunchedEffect(tutorState.messages.isEmpty()) {
        if (tutorState.messages.isEmpty()) {
            lastViewportHeightPx = 0
            shouldStayAtBottom = true
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to isNearBottom }
            .collect { (scrolling, nearBottom) ->
                if (scrolling && !nearBottom) {
                    shouldStayAtBottom = false
                } else if (nearBottom) {
                    shouldStayAtBottom = true
                }
            }
    }

    val lastMsg = tutorState.messages.lastOrNull()

    // Always jump to show newly sent messages and incoming replies.
    LaunchedEffect(tutorState.messages.size) {
        if (tutorState.messages.isNotEmpty()) {
            shouldStayAtBottom = true
            listState.animateScrollToItem(bottomAnchorIndex)
        }
    }

    // Keep the tail of a streaming response visible while user stays near the bottom.
    LaunchedEffect(lastMsg?.text?.length, lastMsg?.isStreaming) {
        if (tutorState.messages.isNotEmpty() && lastMsg?.isStreaming == true && shouldStayAtBottom) {
            listState.scrollToItem(bottomAnchorIndex)
        }
    }

    // Re-anchor to the latest response as the keyboard opens or animates in.
    LaunchedEffect(imeBottomPx) {
        if (tutorState.messages.isNotEmpty() && imeBottomPx > 0 && shouldStayAtBottom) {
            listState.scrollToItem(bottomAnchorIndex)
        }
    }

    val showQuickFollowUps = !isImeVisible &&
        lastMsg != null &&
        !lastMsg.isUser &&
        !lastMsg.isStreaming &&
        !lastMsg.isError &&
        !tutorState.isSending

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            // Compact modern header (tightens further while typing so chat stays visible)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 20.dp,
                                vertical = if (isImeVisible) 6.dp else 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary,
                                            ),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "AI Tutor",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = examColors.correctBg,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(examColors.correct, CircleShape),
                                            )
                                            Text(
                                                text = if (tutorState.isSending) "Thinking" else "Ready",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp,
                                                ),
                                                color = examColors.correct,
                                            )
                                        }
                                    }
                                }
                                if (!isImeVisible) {
                                    Text(
                                        text = "Physics · Biology · Chemistry · Geography",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (tutorState.messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.testTag("ai_tutor_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear conversation",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            // Welcome empty state or active conversation
            if (tutorState.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))

                    // Layered emblem
                    Box(
                        modifier = Modifier.size(76.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f),
                                        ),
                                    ),
                                    CircleShape,
                                ),
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Stuck on a question?",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Ask directly and get clear, step-by-step answers without the fluff.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(22.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Try asking",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                        FEATURED_STARTERS.forEach { card ->
                            StarterPromptRowCard(
                                card = card,
                                onClick = { onSendMessage(card.prompt) },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(EXTRA_STARTERS) { prompt ->
                            SuggestionChip(
                                onClick = { onSendMessage(prompt) },
                                shape = RoundedCornerShape(999.dp),
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                label = { Text(prompt, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Requires internet connection",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            val prevHeight = lastViewportHeightPx
                            lastViewportHeightPx = size.height
                            // When the composer expands or keyboard resizes the window, keep the latest reply visible.
                            if (prevHeight > 0 && size.height < prevHeight && shouldStayAtBottom) {
                                scope.launch {
                                    listState.scrollToItem(bottomAnchorIndex)
                                }
                            }
                        },
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(tutorState.messages, key = { it.id }) { msg ->
                            ChatBubble(
                                message = msg,
                                onRetryLast = {
                                    val lastUser = tutorState.messages.lastOrNull { it.isUser }?.text
                                    if (!lastUser.isNullOrBlank()) onSendMessage(lastUser)
                                },
                            )
                        }
                        item(key = "bottom_anchor") {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isNearBottom,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 3.dp,
                        ) {
                            IconButton(
                                onClick = {
                                    shouldStayAtBottom = true
                                    scope.launch {
                                        listState.animateScrollToItem(bottomAnchorIndex)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_tutor_scroll_bottom_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Scroll to latest message",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Smart one-tap follow-up chips after a completed answer
            AnimatedVisibility(
                visible = showQuickFollowUps,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(QUICK_FOLLOW_UPS) { followUp ->
                        SuggestionChip(
                            onClick = { onSendMessage(followUp) },
                            shape = RoundedCornerShape(999.dp),
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.primary,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            label = {
                                Text(
                                    text = followUp,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            // Floating-style input composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp,
                                vertical = if (isImeVisible) 8.dp else 10.dp,
                            ),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it.take(MAX_USER_MESSAGE_CHARS) },
                                placeholder = {
                                    Text(
                                        text = "Ask a question or paste a problem...",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                ),
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (inputText.isNotBlank() && !tutorState.isSending) {
                                            onSendMessage(inputText)
                                            inputText = ""
                                        }
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_tutor_input"),
                            )
                            if (inputText.length > 1100) {
                                Text(
                                    text = "${inputText.length}/$MAX_USER_MESSAGE_CHARS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .padding(top = 4.dp, end = 8.dp),
                                )
                            }
                        }

                        FilledIconButton(
                            onClick = {
                                if (inputText.isNotBlank() && !tutorState.isSending) {
                                    onSendMessage(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !tutorState.isSending,
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("ai_tutor_send_button"),
                        ) {
                            if (tutorState.isSending) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send question")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StarterPromptRowCard(
    card: StarterPromptCard,
    onClick: () -> Unit,
) {
    val tint = when {
        card.useSecondaryTint -> MaterialTheme.colorScheme.secondary
        card.useTertiaryTint -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val container = when {
        card.useSecondaryTint -> MaterialTheme.colorScheme.secondaryContainer
        card.useTertiaryTint -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(container, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = card.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = card.subject,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint,
                )
                Text(
                    text = card.prompt,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChatBubble(
    message: TutorChatMessage,
    onRetryLast: () -> Unit,
) {
    val examColors = LocalExamColors.current

    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 4.dp,
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                )
            }
        }
        return
    }

    // Assistant reply: subtle left avatar icon, clean structured body, NO repetitive name banner on every bubble.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(28.dp)
                .background(
                    color = if (message.isError) examColors.wrongBg else MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (message.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (message.isError) examColors.wrong else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp),
            )
        }

        Spacer(Modifier.width(8.dp))

        Surface(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            ),
            color = if (message.isError) examColors.wrongBg else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (message.isError) examColors.wrong.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    message.isStreaming && message.text.isEmpty() -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 2.dp),
                        ) {
                            TypingDotsIndicator(color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "Working it out...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    message.isError -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = examColors.wrong,
                        )
                        OutlinedButton(
                            onClick = onRetryLast,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, examColors.wrong.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = examColors.wrong,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Retry", color = examColors.wrong)
                        }
                    }

                    else -> {
                        RichStudyText(
                            text = message.text,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            textColor = MaterialTheme.colorScheme.onSurface,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            accentContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                }
            }
        }
    }
}
