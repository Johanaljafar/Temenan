package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.StageSoundOption
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ModerationReportDialog
import com.example.ui.components.PhotoLightboxDialog
import com.example.ui.components.StageAttendeesDialog
import com.example.ui.components.TheaterRemoteOrDataImage
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.CurtainRedContainer
import com.example.ui.theme.CurtainRedSoft
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HighestSlate
import com.example.ui.theme.InputSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianStage
import com.example.ui.theme.SpotlightAmber
import com.example.ui.theme.SpotlightAmberContainer
import com.example.ui.theme.SpotlightAmberSoft
import com.example.ui.theme.StageEmeraldBright
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StageIndigoSoft
import com.example.ui.theme.StageIndigoTint
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.TextHint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VelvetSurface
import com.example.ui.viewmodel.ChatViewModel
import com.example.util.ChatLogic
import com.example.util.StageEmojiCategory
import com.example.util.StageEmojis

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatRoomScreen(
    chatId: String,
    myProfile: UserProfile,
    partnerProfile: UserProfile?,
    friendUids: Set<String>,
    blockedUids: Set<String>,
    soundOption: StageSoundOption,
    soundMuted: Boolean,
    showBackButton: Boolean,
    chatViewModel: ChatViewModel,
    onBack: () -> Unit,
    onToggleSoundMute: () -> Unit,
    onStartVoiceCall: (UserProfile) -> Unit,
    onOpenFriendChatByUid: (String) -> Unit,
    onBlockUser: (String, String, (Result<Unit>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMainStage = chatId == ChatLogic.MAIN_STAGE_CHAT_ID

    val messagesState by chatViewModel.messagesState.collectAsStateWithLifecycle()
    val partnerTyping by chatViewModel.partnerTyping.collectAsStateWithLifecycle()
    val attendees by chatViewModel.stageAttendees.collectAsStateWithLifecycle()
    val isSending by chatViewModel.isSending.collectAsStateWithLifecycle()
    val isRecording by chatViewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordingSec by chatViewModel.recordingSeconds.collectAsStateWithLifecycle()
    val playingAudioId by chatViewModel.playingAudioId.collectAsStateWithLifecycle()
    val isAudioPlaying by chatViewModel.isAudioPlaying.collectAsStateWithLifecycle()
    val downloadingFileMsgId by chatViewModel.downloadingFileMessageId.collectAsStateWithLifecycle()
    val notice by chatViewModel.chatNotice.collectAsStateWithLifecycle()

    var draft by remember(chatId) { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var emojiCategory by remember { mutableStateOf(StageEmojiCategory.ALL) }
    var showAttendeesModal by remember { mutableStateOf(false) }
    var moderationTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var lightboxImage by remember { mutableStateOf<String?>(null) }
    var pendingVoicePermissionAction by remember { mutableStateOf<String?>(null) }
    var permissionDeniedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(chatId, partnerProfile?.uid) {
        chatViewModel.openChat(chatId, partnerProfile?.uid, myProfile)
    }

    DisposableEffect(chatId) {
        onDispose {
            chatViewModel.leaveChat()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            chatViewModel.sendImageFromUri(myProfile, uri)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            chatViewModel.sendFileFromUri(myProfile, uri)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingVoicePermissionAction
        pendingVoicePermissionAction = null
        if (granted) {
            permissionDeniedNotice = null
            when (action) {
                "record" -> chatViewModel.startVoiceRecording()
                "call" -> partnerProfile?.let { onStartVoiceCall(it) }
            }
        } else {
            permissionDeniedNotice = "Izin mikrofon diperlukan untuk pesan suara dan panggilan."
        }
    }

    fun requestAudioThen(action: String, block: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            block()
        } else {
            pendingVoicePermissionAction = action
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(rawMessages, blockedUids, soundOption, soundMuted, chatId) {
        if (messagesState is UiState.Success) {
            chatViewModel.onMessagesObserved(
                chatId = chatId,
                messages = rawMessages,
                blockedUids = blockedUids,
                soundOption = soundOption,
                soundMuted = soundMuted
            )
        }
    }

    val visibleMessages = remember(rawMessages, blockedUids) {
        rawMessages.filter { it.uid !in blockedUids }
    }
    val visibleAttendees = remember(attendees, blockedUids) {
        attendees.filter { it.uid !in blockedUids }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianStage)
            .imePadding()
    ) {
        // Chat Header
        Surface(
            color = VelvetSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                }

                if (isMainStage) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SpotlightAmberContainer,
                        border = BorderStroke(1.dp, SpotlightAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.TheaterComedy,
                                contentDescription = null,
                                tint = SpotlightAmberSoft,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    UserAvatar(
                        name = partnerProfile?.name ?: "Teman",
                        photoUrl = partnerProfile?.photoUrl,
                        size = 42.dp,
                        showOnlineDot = true,
                        online = partnerProfile?.online == true
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMainStage) "Panggung Utama" else partnerProfile?.name ?: "Obrolan Pribadi",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        isMainStage -> "${visibleAttendees.size} penonton hadir di panggung"
                        partnerTyping -> "Sedang mengetik..."
                        partnerProfile?.online == true -> partnerProfile.status.ifBlank { "Online" }
                        else -> partnerProfile?.status?.ifBlank { "Offline" } ?: "Offline"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            isMainStage -> SpotlightAmberSoft
                            partnerTyping -> StageEmeraldBright
                            partnerProfile?.online == true -> StageEmeraldBright
                            else -> TextMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isMainStage) {
                    IconButton(
                        onClick = { showAttendeesModal = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stage_attendees_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = stringResource(R.string.cd_stage_attendees),
                            tint = SpotlightAmberSoft
                        )
                    }
                } else if (partnerProfile != null) {
                    IconButton(
                        onClick = {
                            requestAudioThen("call") {
                                onStartVoiceCall(partnerProfile)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("start_voice_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = stringResource(R.string.cd_voice_call),
                            tint = StageEmeraldBright
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSoundMute,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("toggle_chat_sound_button")
                ) {
                    Icon(
                        imageVector = if (soundMuted || soundOption == StageSoundOption.OFF) {
                            Icons.Rounded.VolumeOff
                        } else {
                            Icons.Rounded.VolumeUp
                        },
                        contentDescription = stringResource(R.string.cd_toggle_sound),
                        tint = if (soundMuted || soundOption == StageSoundOption.OFF) TextHint else TextSecondary
                    )
                }
            }
        }

        // Notice Banner
        val activeNotice = permissionDeniedNotice ?: notice
        if (activeNotice != null) {
            Surface(
                color = CurtainRedContainer,
                border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = activeNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = CurtainRedSoft,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            permissionDeniedNotice = null
                            chatViewModel.clearNotice()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = CurtainRedSoft,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Messages Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = messagesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = StageIndigo)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CurtainRedSoft
                        )
                    }
                }
                is UiState.Success -> {
                    if (visibleMessages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isMainStage) {
                                        "Tirai panggung terbuka! Sapa penonton lain sekarang."
                                    } else {
                                        "Belum ada pesan. Mulai percakapan pribadi Anda."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(visibleMessages, key = { it.id.ifBlank { "${it.uid}_${it.hashCode()}" } }) { msg ->
                                val isMine = msg.uid == myProfile.uid
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    showSenderName = isMainStage && !isMine,
                                    showReadTicks = !isMainStage && isMine,
                                    isPlayingAudio = playingAudioId == msg.id && isAudioPlaying,
                                    isDownloadingFile = downloadingFileMsgId == msg.id,
                                    onImageClick = { img -> lightboxImage = img },
                                    onAudioClick = { chatViewModel.toggleAudioMessage(msg) },
                                    onFileDownloadClick = { chatViewModel.downloadAndOpenFile(msg) },
                                    onReportClick = { moderationTarget = msg }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expandable Stage Emoji Picker
        AnimatedVisibility(visible = showEmojiPicker && !isRecording) {
            Surface(
                color = BackstageCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        StageEmojiCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = emojiCategory == cat,
                                onClick = { emojiCategory = cat },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StageIndigoTint,
                                    selectedLabelColor = StageIndigoSoft
                                )
                            )
                        }
                    }
                    val filteredEmojis = remember(emojiCategory) {
                        if (emojiCategory == StageEmojiCategory.ALL) StageEmojis.all
                        else StageEmojis.all.filter { it.category == emojiCategory }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        filteredEmojis.forEach { item ->
                            Surface(
                                onClick = {
                                    draft += item.emoji
                                    chatViewModel.onDraftChanged(draft)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedSlate,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = item.emoji, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // Composer Bar
        Surface(
            color = VelvetSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { chatViewModel.cancelVoiceRecording() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Batalkan rekaman",
                            tint = CurtainRedSoft
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CurtainRedContainer,
                        border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(CurtainRed)
                            )
                            Text(
                                text = "Merekam pesan suara · ${ChatLogic.formatDurationSec(recordingSec)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = CurtainRedSoft
                            )
                        }
                    }
                    Surface(
                        onClick = { chatViewModel.stopAndSendVoiceRecording(myProfile) },
                        shape = CircleShape,
                        color = StageIndigo,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stop_and_send_voice_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_stop_voice),
                                tint = TextPrimary
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { showEmojiPicker = !showEmojiPicker },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("emoji_picker_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = stringResource(R.string.cd_emoji),
                            tint = if (showEmojiPicker) SpotlightAmberSoft else TextMuted
                        )
                    }

                    IconButton(
                        enabled = !isSending,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = stringResource(R.string.cd_attach_photo),
                            tint = TextMuted
                        )
                    }

                    IconButton(
                        enabled = !isSending,
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = stringResource(R.string.cd_attach_file),
                            tint = TextMuted
                        )
                    }

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { next ->
                            if (next.length <= 2000) {
                                draft = next
                                chatViewModel.onDraftChanged(next)
                            }
                        },
                        placeholder = { Text("Tulis pesan...", color = TextHint) },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = InputSurface,
                            unfocusedContainerColor = InputSurface,
                            focusedBorderColor = StageIndigo,
                            unfocusedBorderColor = HairlineBorder
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    Spacer(modifier = Modifier.size(4.dp))

                    if (draft.isNotBlank()) {
                        Surface(
                            onClick = {
                                showEmojiPicker = false
                                chatViewModel.sendText(myProfile, draft) {
                                    draft = ""
                                }
                            },
                            enabled = !isSending,
                            shape = CircleShape,
                            color = StageIndigo,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_message_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = TextPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.cd_send),
                                        tint = TextPrimary
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                requestAudioThen("record") {
                                    showEmojiPicker = false
                                    chatViewModel.startVoiceRecording()
                                }
                            },
                            enabled = !isSending,
                            shape = CircleShape,
                            color = ElevatedSlate,
                            border = BorderStroke(1.dp, StrongBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("record_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = TextPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.cd_record_voice),
                                        tint = SpotlightAmberSoft
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAttendeesModal) {
        StageAttendeesDialog(
            attendees = visibleAttendees,
            myUid = myProfile.uid,
            friendUids = friendUids,
            onChatFriend = onOpenFriendChatByUid,
            onDismiss = { showAttendeesModal = false }
        )
    }

    moderationTarget?.let { target ->
        ModerationReportDialog(
            senderName = target.senderName,
            onSubmitReport = { reason, details, alsoBlock, cb ->
                chatViewModel.submitReport(
                    reportedUid = target.uid,
                    messageId = target.id,
                    reason = reason,
                    details = details
                ) { reportRes ->
                    if (reportRes.isSuccess && alsoBlock) {
                        onBlockUser(target.uid, target.senderName) { blockRes ->
                            cb(blockRes)
                        }
                    } else {
                        cb(reportRes)
                    }
                }
            },
            onBlockOnly = { cb ->
                onBlockUser(target.uid, target.senderName, cb)
            },
            onDismiss = { moderationTarget = null }
        )
    }

    lightboxImage?.let { img ->
        PhotoLightboxDialog(imageSource = img, onDismiss = { lightboxImage = null })
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    showReadTicks: Boolean,
    isPlayingAudio: Boolean,
    isDownloadingFile: Boolean,
    onImageClick: (String) -> Unit,
    onAudioClick: () -> Unit,
    onFileDownloadClick: () -> Unit,
    onReportClick: () -> Unit
) {
    val bubbleColor = if (isMine) StageIndigo else BackstageCard
    val bubbleBorder = if (isMine) StageIndigo.copy(alpha = 0.6f) else HairlineBorder
    val timeMillis = message.createdAt?.toDate()?.time ?: 0L

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp
                ),
                color = bubbleColor,
                border = BorderStroke(1.dp, bubbleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSenderName) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            color = SpotlightAmberSoft
                        )
                    }

                    when (message.type) {
                        "image" -> {
                            val img = message.image.orEmpty()
                            if (img.isNotBlank()) {
                                TheaterRemoteOrDataImage(
                                    source = img,
                                    contentDescription = "Foto yang dikirim oleh ${message.senderName}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 140.dp, max = 240.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onImageClick(img) }
                                )
                            }
                        }
                        "audio" -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onAudioClick)
                                    .padding(vertical = 2.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isMine) TextPrimary.copy(alpha = 0.2f) else StageIndigoTint,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlayingAudio) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Putar pesan suara",
                                            tint = TextPrimary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (isPlayingAudio) "Memutar pesan suara..." else "Pesan Suara",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = ChatLogic.formatDurationSec(message.audioDurationSec ?: 0),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = if (isMine) TextPrimary.copy(alpha = 0.85f) else TextMuted
                                    )
                                }
                            }
                        }
                        "file" -> {
                            Surface(
                                onClick = onFileDownloadClick,
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMine) ObsidianStage.copy(alpha = 0.25f) else HighestSlate
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = SpotlightAmberSoft,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.fileName ?: "Lampiran",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ChatLogic.formatFileSize(message.fileSize ?: 0L),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = if (isMine) TextPrimary.copy(alpha = 0.8f) else TextMuted
                                        )
                                    }
                                    if (isDownloadingFile) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = TextPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Unduh file",
                                            tint = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = message.text.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = ChatLogic.formatMessageClock(timeMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMine) TextPrimary.copy(alpha = 0.78f) else TextHint
                        )
                        if (showReadTicks) {
                            Icon(
                                imageVector = if (message.read == true) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = if (message.read == true) "Sudah dibaca" else "Terkirim",
                                tint = if (message.read == true) StageEmeraldBright else TextPrimary.copy(alpha = 0.75f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            if (!isMine && message.id.isNotBlank()) {
                IconButton(
                    onClick = onReportClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Laporkan atau blokir ${message.senderName}",
                        tint = TextHint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
