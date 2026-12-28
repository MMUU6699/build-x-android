package app.buildx.chat.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import app.buildx.chat.R
import app.buildx.chat.data.model.DmMessage
import app.buildx.chat.data.model.StagedAttachment
import app.buildx.chat.ui.components.pressScaleClickable
import app.buildx.chat.ui.theme.BuildXTheme
import app.buildx.chat.ui.theme.isRtlText
import coil.compose.AsyncImage

private val inputBlue = Color(0xFF229AF0)
private val sendEase = CubicBezierEasing(.23f, 1f, .32f, 1f)
private val panelEase = CubicBezierEasing(.19919473f, .01064453f, .27920937f, .9102539f)

@Composable
fun ChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    stagedAttachments: List<StagedAttachment>,
    onRemoveAttachment: (StagedAttachment) -> Unit,
    replyingTo: DmMessage?,
    onCancelReply: () -> Unit,
    editing: DmMessage?,
    onCancelEdit: () -> Unit,
    onAttachClick: () -> Unit,
    onSendClick: () -> Unit,
    onVoiceDictationClick: () -> Unit,
    chatColors: ChatColors,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    onInputBoundsChanged: ((Rect) -> Unit)? = null,
    applyImeInsets: Boolean = false,
    onEmojiClick: (() -> Unit)? = null,
    onReplyPreviewClick: (String) -> Unit = {},
    currentText: (() -> String)? = null
) {
    val draft = currentText?.invoke() ?: text
    val colors = BuildXTheme.colors
    val strings = BuildXTheme.strings
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val fieldBounds = remember { mutableStateOf<Rect?>(null) }
    val lineBounds = remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val ime = WindowInsets.ime
    val navBars = WindowInsets.navigationBars
    val density = LocalDensity.current
    var trayHeight by remember { mutableStateOf(254.dp) }
    var switchingToKeyboard by remember { mutableStateOf(false) }
    var emojiOpen by remember { mutableStateOf(false) }
    LaunchedEffect(switchingToKeyboard) {
        if (switchingToKeyboard) {
            // Release the placeholder even if a hardware keyboard suppresses the IME.
            kotlinx.coroutines.delay(400)
            switchingToKeyboard = false
        }
    }
    var editor by remember { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    // Keep IME composition/selection locally. The view model remains authoritative
    // when sending, editing, restoring a draft or accepting a transcript.
    val value = if (editor.text == draft) editor else TextFieldValue(draft, TextRange(draft.length))
    if (editor !== value) SideEffect { editor = value }
    BackHandler(enabled = emojiOpen) { emojiOpen = false }

    val keyboard = LocalSoftwareKeyboardController.current
    val hasContent = draft.isNotBlank() || stagedAttachments.isNotEmpty()
    val showSend = hasContent || editing != null
    val hint = if (colors.isDark) Color(0xFF8997A5) else Color(0xFF858A84)
    val icons = if (colors.isDark) Color(0xFFABB6C2) else Color(0xFF8E959B)
    val regularText = if (colors.isDark) Color.White else Color.Black
    LaunchedEffect(replyingTo?.id, editing?.id) {
        if (replyingTo != null || editing != null) {
            emojiOpen = false
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val isTextRtl = remember(draft, strings.isRtl) {
        isRtlText(draft, defaultRtl = strings.isRtl)
    }
    val hasLeadingArabic = remember(draft) {
        draft.firstOrNull { !it.isWhitespace() }?.let { ch ->
            val dir = Character.getDirectionality(ch)
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING ||
                dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE
        } ?: false
    }
    val effectiveInputRtl = if (draft.isEmpty()) strings.isRtl else (hasLeadingArabic || isTextRtl)

    val target = editing ?: replyingTo
    val panel = target?.let { message ->
        val sender = listOf(message.senderDisplayName, message.senderHandle, message.senderUsername)
            .firstOrNull { !it.isNullOrBlank() } ?: stringResource(R.string.dm_you)
        val title = if (editing != null) stringResource(R.string.dm_editing_message)
            else stringResource(R.string.dm_replying_to, ChatBidiFormatter.isolateFirstStrong(sender))
        val preview = when {
            message.isDeleted -> stringResource(R.string.dm_message_deleted)
            message.content.isBlank() -> stringResource(R.string.dm_media_attachment)
            else -> message.content.replace('\n', ' ').replace('\r', ' ')
        }
        val photo = message.attachmentPath?.takeIf {
            !message.isDeleted && message.attachmentMime?.startsWith("image/", true) == true
        }
        PanelInfo(message.id, title, preview, photo, editing != null)
    }
    val container = Modifier.fillMaxWidth()
        .then(if (applyImeInsets) Modifier.windowInsetsPadding(
            WindowInsets.navigationBars.union(WindowInsets.ime)
        ) else Modifier)
        .padding(start = 7.dp, end = 7.dp, top = 4.dp, bottom = 8.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier) {
            DmComposerGlass(colors.isDark, container.testTag("dm_composer")) {
                Column(Modifier.fillMaxWidth()) {
                    ReplyPanel(panel, icons, regularText, reduceMotion, strings.isRtl,
                        onReplyPreviewClick, onCancelReply, onCancelEdit)
                    AnimatedVisibility(
                        visible = stagedAttachments.isNotEmpty(),
                        enter = expandVertically(tween(if (reduceMotion) 0 else 250, easing = panelEase)),
                        exit = shrinkVertically(tween(if (reduceMotion) 0 else 250, easing = panelEase))
                    ) {
                        val lastAttachments = remember { mutableStateOf(stagedAttachments) }
                        if (stagedAttachments.isNotEmpty()) SideEffect { lastAttachments.value = stagedAttachments }
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(stagedAttachments.ifEmpty { lastAttachments.value }, key = { it.uri.toString() }) { att ->
                                Box(modifier = Modifier.size(56.dp)) {
                                    AsyncImage(
                                        model = att.uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable { onRemoveAttachment(att) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_close),
                                            contentDescription = stringResource(R.string.dm_cancel),
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(Modifier.padding(start = 2.dp).size(44.dp).clip(CircleShape)
                            .clickable {
                                if (onEmojiClick != null) onEmojiClick()
                                else if (emojiOpen) {
                                    switchingToKeyboard = true
                                    emojiOpen = false
                                    focusRequester.requestFocus()
                                    keyboard?.show()
                                } else {
                                    val current = ime.getBottom(density) - navBars.getBottom(density)
                                    if (current > 0) trayHeight = with(density) { current.toDp() }
                                    switchingToKeyboard = false
                                    keyboard?.hide()
                                    emojiOpen = true
                                }
                            }, contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(emojiOpen, label = "keyboard_toggle",
                                transitionSpec = {
                                    val ms = if (reduceMotion) 0 else 160
                                    (scaleIn(tween(ms), initialScale = .6f) + fadeIn(tween(ms))) togetherWith
                                        (scaleOut(tween(ms), targetScale = .6f) + fadeOut(tween(ms)))
                                }) { open ->
                                Icon(painterResource(if (open) R.drawable.dm_input_keyboard else R.drawable.dm_input_smile),
                                    if (open) "Keyboard" else "Emoji", Modifier.size(28.dp), tint = icons)
                            }
                        }
                        // Center: Multi-line draft field with automatic TextDirection.ContentOrLtr
                        // and safe horizontal padding so Arabic draft never collides with icons
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .padding(
                                    start = 4.dp,
                                    end = 4.dp,
                                    top = 10.dp,
                                    bottom = 10.dp
                                ),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.dm_composer_placeholder),
                                    color = hint,
                                    style = ChatTypography.composerPlaceholder.copy(fontSize = 18.sp, lineHeight = 24.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = if (strings.isRtl) TextAlign.Right else TextAlign.Left
                                )
                            }

                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (effectiveInputRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                BasicTextField(
                                    value = value,
                                    onValueChange = { updated ->
                                        editor = updated
                                        if (draft != updated.text) onTextChange(updated.text)
                                    },
                                    minLines = 1,
                                    maxLines = 6,
                                    onTextLayout = { layoutResult ->
                                        lineBounds.value = if (layoutResult.lineCount == 1) {
                                            layoutResult.getLineLeft(0) to layoutResult.getLineRight(0)
                                        } else null
                                    },
                                    textStyle = ChatTypography.composerInput.copy(
                                        color = regularText,
                                        fontSize = 18.sp, lineHeight = 24.sp,
                                        textAlign = if (effectiveInputRtl) TextAlign.Right else TextAlign.Left,
                                        textDirection = TextDirection.ContentOrLtr
                                    ),
                                    cursorBrush = SolidColor(inputBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 24.dp, max = 144.dp)
                                        .onGloballyPositioned { coords ->
                                            fieldBounds.value = coords.boundsInWindow()
                                        }
                                        .testTag("dm_field")
                                        .pointerInput(emojiOpen) {
                                            if (emojiOpen) awaitEachGesture {
                                                awaitFirstDown(requireUnconsumed = false)
                                                switchingToKeyboard = true
                                                emojiOpen = false
                                                keyboard?.show()
                                            }
                                        }
                                        .focusRequester(focusRequester)
                                )
                            }
                        }

                        val clipTime = if (reduceMotion) 0 else 100
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !showSend,
                            enter = fadeIn(tween(clipTime)),
                            exit = fadeOut(tween(clipTime))
                        ) {
                            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onAttachClick),
                                contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.dm_msg_input_attach2), "Attach",
                                    Modifier.size(24.dp), tint = icons)
                            }
                        }
                        ComposerAction(showSend, editing != null, reduceMotion, hasContent,
                            onVoiceDictationClick = { emojiOpen = false; onVoiceDictationClick() },
                            onSend = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                // Freeze the visible line before the draft clears and the
                                // attachment icon returns. Wrapped drafts use the full field.
                                fieldBounds.value?.let { field ->
                                    val line = lineBounds.value
                                    val source = if (draft.isNotBlank() && line != null && line.second > line.first) {
                                        Rect(field.left + line.first, field.top, field.left + line.second, field.bottom)
                                    } else field
                                    onInputBoundsChanged?.invoke(source)
                                }
                                onSendClick()
                            })
                    }
                }
            }
            if (emojiOpen || switchingToKeyboard) {
                // Consume only the missing part of the keyboard. Keep the picker grid
                // measured at its final height throughout the IME animation.
                val latestInsert by rememberUpdatedState<(String) -> Unit>({ emoji ->
                    val selection = value.selection
                    val next = value.text.replaceRange(selection.min, selection.max, emoji)
                    editor = TextFieldValue(next, TextRange(selection.min + emoji.length))
                    onTextChange(next)
                })
                AndroidView(
                    modifier = Modifier.fillMaxWidth().clipToBounds()
                        .layout { measurable, constraints ->
                            val keyboard = ime.getBottom(this) - navBars.getBottom(this)
                            val target = trayHeight.roundToPx()
                            val shown = dmTrayVisibleHeight(target, keyboard, constraints.maxHeight)
                            val picker = measurable.measure(constraints.copy(minHeight = target, maxHeight = target))
                            layout(picker.width, shown) { picker.place(0, 0) }
                        }
                        .background(chatColors.pageBackground)
                        .then(if (emojiOpen) Modifier.testTag("dm_emoji_tray") else Modifier),
                    factory = { context ->
                        val theme = if (colors.isDark) android.R.style.Theme_Material_NoActionBar
                            else android.R.style.Theme_Material_Light_NoActionBar
                        val themed = android.view.ContextThemeWrapper(context, theme)
                        EmojiPickerView(themed).apply {
                            setOnEmojiPickedListener { if (emojiOpen) latestInsert(it.emoji) }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ComposerAction(
    send: Boolean,
    edit: Boolean,
    reduceMotion: Boolean,
    hasContent: Boolean,
    onVoiceDictationClick: () -> Unit,
    onSend: () -> Unit
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) .91f else 1f,
        tween(if (reduceMotion) 0 else if (pressed) 65 else 170, easing = sendEase), label = "press")
    val progress = animateFloatAsState(if (send) 1f else 0f,
        if (send) tween(if (reduceMotion) 0 else 220, easing = sendEase)
        else tween(if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "voice_to_send")
    val appear = animateFloatAsState(if (send) 1f else 0f,
        tween(if (reduceMotion) 0 else if (send) 320 else 150, easing = sendEase), label = "plane")
    val enabled = !edit || hasContent
    val description = if (send) stringResource(R.string.dm_send) else "Voice"
    Box(
        Modifier.size(44.dp).testTag(if (send) "dm_send" else "dm_voice")
            .clickable(interactionSource = touch, indication = null, enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = if (send) onSend else onVoiceDictationClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(38.dp).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            alpha = if (enabled) 1f else .45f
        }.clip(CircleShape).background(inputBlue), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.dm_voice), if (!send) description else null,
                Modifier.size(24.dp).graphicsLayer {
                    alpha = 1f - progress.value
                    scaleX = 1f - .9f * progress.value
                    scaleY = scaleX
                }, tint = Color.White)
            Icon(painterResource(if (edit) R.drawable.dm_input_done else R.drawable.dm_plane),
                if (send) description else null,
                Modifier.size(if (edit) 28.dp else 24.dp).graphicsLayer {
                    val p = progress.value
                    val entry = if (edit || !send) 1f else appear.value
                    alpha = p
                    scaleX = (.1f + .9f * p) * (.35f + .65f * entry)
                    scaleY = scaleX
                    translationX = -24.dp.toPx() * (1f - entry) * p
                    translationY = -translationX
                    rotationZ = 60f * (1f - entry)
                }, tint = Color.White)
        }
    }
}

private data class PanelInfo(
    val id: String, val title: String, val preview: String, val image: String?, val edit: Boolean
)

@Composable
private fun ReplyPanel(
    info: PanelInfo?,
    icons: Color,
    textColor: Color,
    reduce: Boolean,
    rtl: Boolean,
    onJump: (String) -> Unit,
    cancelReply: () -> Unit,
    cancelEdit: () -> Unit
) {
    // Preserve the last panel through its exit without retaining a stale click target.
    var previous by remember { mutableStateOf<PanelInfo?>(null) }
    if (info != null) SideEffect { previous = info }
    val duration = if (reduce) 0 else 250
    val swap = if (reduce) 0 else 320
    val shift = with(LocalDensity.current) { 20.dp.roundToPx() }
    AnimatedVisibility(
        visible = info != null,
        enter = expandVertically(tween(duration, easing = panelEase), expandFrom = Alignment.Top),
        exit = shrinkVertically(tween(duration, easing = panelEase), shrinkTowards = Alignment.Top)
    ) {
        val panel = info ?: previous ?: return@AnimatedVisibility
        val titleColor = if (BuildXTheme.colors.isDark) Color(0xFF63B9FF) else Color(0xFF298ACF)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dm_panel"),
            verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = panel, contentKey = { it.id to it.edit },
                modifier = Modifier.weight(1f).clipToBounds().testTag("dm_quote")
                    .clickable(enabled = info != null && !panel.edit) { onJump(panel.id) },
                transitionSpec = {
                    (fadeIn(tween(swap, easing = sendEase)) +
                        slideInVertically(tween(swap, easing = sendEase)) { shift } +
                        scaleIn(tween(swap, easing = sendEase), initialScale = .8f)) togetherWith
                        (fadeOut(tween(swap, easing = sendEase)) +
                        slideOutVertically(tween(swap, easing = sendEase)) { -shift } +
                        scaleOut(tween(swap, easing = sendEase), targetScale = .8f))
                }, label = "reply_target"
            ) { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(if (item.edit) R.drawable.dm_group_edit else R.drawable.dm_ic_ab_reply),
                            null, Modifier.size(24.dp), tint = inputBlue)
                    }
                    if (item.image != null) {
                        AsyncImage(model = item.image, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)))
                        Spacer(Modifier.width(8.dp))
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides
                        if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(item.title, Modifier.fillMaxWidth(), color = titleColor,
                                fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ChatBidiFormatter.isolateFirstStrong(item.preview), Modifier.fillMaxWidth(),
                                color = textColor, fontSize = 14.sp, lineHeight = 18.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Box(Modifier.width(52.dp).height(48.dp).clip(CircleShape).testTag("dm_close")
                .clickable(enabled = info != null, onClick = if (panel.edit) cancelEdit else cancelReply),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.dm_input_clear), stringResource(R.string.dm_cancel),
                    Modifier.size(28.dp), tint = icons)
            }
        }
    }
}

@Preview(showBackground = true, name = "Composer - Light Empty")
@Composable
private fun PreviewChatComposerLightEmpty() {
    BuildXTheme(appearance = app.buildx.chat.data.model.AppAppearance.LIGHT) {
        ChatComposer(
            text = "",
            onTextChange = {},
            stagedAttachments = emptyList(),
            onRemoveAttachment = {},
            replyingTo = null,
            onCancelReply = {},
            editing = null,
            onCancelEdit = {},
            onAttachClick = {},
            onSendClick = {},
            onVoiceDictationClick = {},
            chatColors = BuildXTheme.colors.toChatColors(),
            reduceMotion = true
        )
    }
}

@Preview(showBackground = true, name = "Composer - Dark Typing Arabic")
@Composable
private fun PreviewChatComposerDarkTypingRtl() {
    BuildXTheme(appearance = app.buildx.chat.data.model.AppAppearance.DARK) {
        val chatColors = BuildXTheme.colors.toChatColors()
        Box(modifier = Modifier.background(chatColors.pageBackground)) {
            ChatComposer(
                text = "مرحباً، كيف حالك اليوم؟",
                onTextChange = {},
                stagedAttachments = emptyList(),
                onRemoveAttachment = {},
                replyingTo = null,
                onCancelReply = {},
                editing = null,
                onCancelEdit = {},
                onAttachClick = {},
                onSendClick = {},
                onVoiceDictationClick = {},
                chatColors = chatColors,
                reduceMotion = true
            )
        }
    }
}


// Insets exclude the navigation bar, which is already consumed by the chat root.
internal fun dmTrayVisibleHeight(targetPx: Int, keyboardPx: Int, availablePx: Int): Int =
    (targetPx - keyboardPx.coerceAtLeast(0)).coerceIn(0, availablePx)
