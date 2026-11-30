package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.StatusPost
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.CurtainRedContainer
import com.example.ui.theme.CurtainRedSoft
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HighestSlate
import com.example.ui.theme.InputSurface
import com.example.ui.theme.ObsidianStage
import com.example.ui.theme.SpotlightAmberSoft
import com.example.ui.theme.StageEmeraldBright
import com.example.ui.theme.StageEmeraldContainer
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StageIndigoSoft
import com.example.ui.theme.StageIndigoTint
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.TextHint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VelvetSurface
import com.example.ui.viewmodel.StatusViewModel
import com.example.util.ChatLogic
import com.example.util.VideoEmbedParser
import com.example.util.VideoParseResult

enum class StatusFilter(val label: String) {
    ALL("Semua"),
    FRIENDS("Teman"),
    VIDEO("Video"),
    MINE("Saya")
}

@Composable
fun StatusFeedScreen(
    myProfile: UserProfile,
    friendUids: Set<String>,
    blockedUids: Set<String>,
    showBackButton: Boolean,
    statusViewModel: StatusViewModel,
    onBack: () -> Unit,
    onOpenFriendChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val postsState by statusViewModel.postsState.collectAsStateWithLifecycle()
    val isPublishing by statusViewModel.isPublishing.collectAsStateWithLifecycle()

    var textInput by remember { mutableStateOf("") }
    var videoUrlInput by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var postFeedback by remember { mutableStateOf<String?>(null) }
    var expandedPlayerPostId by remember { mutableStateOf<String?>(null) }

    val candidateVideoUrl = remember(textInput, videoUrlInput) {
        videoUrlInput.trim().ifEmpty {
            VideoEmbedParser.extractFirstHttpUrl(textInput).orEmpty()
        }
    }
    val parsedVideoPreview = remember(candidateVideoUrl) {
        if (candidateVideoUrl.isEmpty()) VideoParseResult.Empty
        else VideoEmbedParser.parseVideoUrl(candidateVideoUrl)
    }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val filteredPosts = remember(allPosts, activeFilter, friendUids, blockedUids, myProfile.uid) {
        allPosts.filter { post ->
            if (post.uid in blockedUids) return@filter false
            when (activeFilter) {
                StatusFilter.ALL -> true
                StatusFilter.FRIENDS -> post.uid == myProfile.uid || post.uid in friendUids
                StatusFilter.VIDEO -> !post.videoId.isNullOrBlank()
                StatusFilter.MINE -> post.uid == myProfile.uid
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianStage)
    ) {
        // Header
        Surface(
            color = VelvetSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StageIndigoTint,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StageIndigoSoft
                        )
                    }
                }
                Column {
                    Text(
                        text = "Beranda Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "YouTube · TikTok · Instagram & Cerita Penonton",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Composer Card
            item(key = "status_composer") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, StrongBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { if (it.length <= 600) textInput = it },
                            placeholder = {
                                Text(
                                    "Tulis kabar panggung atau tempel link YouTube/TikTok/IG...",
                                    color = TextHint
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = InputSurface,
                                unfocusedContainerColor = InputSurface,
                                focusedBorderColor = StageIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("status_text_input")
                        )

                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = { if (it.length <= 500) videoUrlInput = it },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Link, contentDescription = null, tint = StageIndigoSoft)
                            },
                            placeholder = {
                                Text(
                                    "Tautan video YouTube / TikTok / IG (opsional)",
                                    color = TextHint
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = InputSurface,
                                unfocusedContainerColor = InputSurface,
                                focusedBorderColor = StageIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("status_video_url_input")
                        )

                        when (val preview = parsedVideoPreview) {
                            is VideoParseResult.Valid -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StageEmeraldContainer,
                                    border = BorderStroke(1.dp, StageEmeraldBright.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Videocam,
                                            contentDescription = null,
                                            tint = StageEmeraldBright,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Video ${preview.embed.platform.label} siap disematkan (${preview.embed.kind})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StageEmeraldBright
                                        )
                                    }
                                }
                            }
                            is VideoParseResult.Invalid -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CurtainRedContainer,
                                    border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = preview.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CurtainRedSoft,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            VideoParseResult.Empty -> {}
                        }

                        if (postFeedback != null) {
                            Text(
                                text = postFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = CurtainRedSoft
                            )
                        }

                        Button(
                            onClick = {
                                postFeedback = null
                                statusViewModel.publishStatus(myProfile, textInput, videoUrlInput) { res ->
                                    res.onSuccess {
                                        textInput = ""
                                        videoUrlInput = ""
                                        postFeedback = null
                                    }.onFailure { err ->
                                        postFeedback = err.localizedMessage ?: "Gagal mempublikasikan status."
                                    }
                                }
                            },
                            enabled = !isPublishing,
                            colors = ButtonDefaults.buttonColors(containerColor = StageIndigo),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("publish_status_button")
                        ) {
                            if (isPublishing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = TextPrimary
                                )
                            } else {
                                Text("Bagikan Status", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item(key = "status_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StatusFilter.entries) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StageIndigoTint,
                                selectedLabelColor = StageIndigoSoft
                            )
                        )
                    }
                }
            }

            when (val state = postsState) {
                is UiState.Loading -> {
                    item(key = "status_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StageIndigo)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "status_error") {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CurtainRedSoft,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredPosts.isEmpty()) {
                        item(key = "status_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BackstageCard,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Belum ada status pada filter ini. Bagikan momen panggung pertama Anda!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredPosts, key = { it.id }) { post ->
                            StatusPostCard(
                                post = post,
                                isMine = post.uid == myProfile.uid,
                                isFriend = post.uid in friendUids,
                                isPlayerExpanded = expandedPlayerPostId == post.id,
                                onTogglePlay = {
                                    expandedPlayerPostId =
                                        if (expandedPlayerPostId == post.id) null else post.id
                                },
                                onOpenExternal = { url ->
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                },
                                onChatFriend = { onOpenFriendChat(post.uid) },
                                onDelete = { statusViewModel.deletePost(post.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StatusPostCard(
    post: StatusPost,
    isMine: Boolean,
    isFriend: Boolean,
    isPlayerExpanded: Boolean,
    onTogglePlay: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onChatFriend: () -> Unit,
    onDelete: () -> Unit
) {
    val timeMs = post.createdAt?.toDate()?.time ?: 0L
    val embedUrl = VideoEmbedParser.buildEmbedUrl(post.videoPlatform, post.videoId, post.videoKind)
    val thumbUrl = VideoEmbedParser.buildThumbnailUrl(post.videoPlatform, post.videoId)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BackstageCard,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatar(
                    name = post.authorName,
                    photoUrl = post.authorPhotoUrl,
                    size = 42.dp,
                    dotBorderColor = BackstageCard
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = ChatLogic.formatRelativeTimeId(timeMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }

                if (isFriend && !isMine) {
                    IconButton(onClick = onChatFriend, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "Chat ${post.authorName}",
                            tint = StageIndigoSoft
                        )
                    }
                }
                if (isMine) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus status",
                            tint = CurtainRedSoft
                        )
                    }
                }
            }

            if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }

            if (!embedUrl.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HighestSlate,
                    border = BorderStroke(1.dp, StrongBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        if (isPlayerExpanded) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.mediaPlaybackRequiresUserGesture = false
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        webChromeClient = WebChromeClient()
                                        webViewClient = WebViewClient()
                                        loadUrl(embedUrl)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(ElevatedSlate)
                                    .clickable(onClick = onTogglePlay),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!thumbUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumbUrl,
                                        contentDescription = "Thumbnail video ${post.videoPlatform}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.35f))
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = StageIndigo,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Putar video",
                                                tint = TextPrimary,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Putar ${post.videoPlatform?.uppercase() ?: "VIDEO"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SpotlightAmberSoft
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${post.videoPlatform?.replaceFirstChar { it.uppercase() } ?: "Video"} · ${post.videoKind ?: "clip"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted
                            )
                            post.videoUrl?.let { srcUrl ->
                                OutlinedButton(
                                    onClick = { onOpenExternal(srcUrl) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(" Buka Sumber", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
