package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TheaterComedy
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FriendContact
import com.example.data.model.FriendRequest
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HighestSlate
import com.example.ui.theme.InputSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpotlightAmber
import com.example.ui.theme.SpotlightAmberContainer
import com.example.ui.theme.SpotlightAmberSoft
import com.example.ui.theme.StageEmerald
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

@Composable
fun HomeSidebarPane(
    profile: UserProfile?,
    friendsState: UiState<List<FriendContact>>,
    incomingRequests: List<FriendRequest>,
    outgoingRequests: List<FriendRequest>,
    activeDestinationKey: String?,
    onOpenMainStage: () -> Unit,
    onOpenStatusFeed: () -> Unit,
    onOpenPrivateChat: (UserProfile) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAddFriend: () -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onDeclineOrCancelRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlineOnly by remember { mutableStateOf(false) }

    val allFriends = (friendsState as? UiState.Success)?.data.orEmpty()
    val onlineCount = allFriends.count { it.profile.online }
    val filteredFriends = remember(allFriends, searchQuery, onlineOnly) {
        val q = searchQuery.trim().lowercase()
        allFriends.filter { contact ->
            val matchOnline = !onlineOnly || contact.profile.online
            val matchQuery = q.isEmpty() ||
                contact.profile.name.lowercase().contains(q) ||
                contact.profile.pin.orEmpty().lowercase().contains(q)
            matchOnline && matchQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VelvetSurface)
    ) {
        // Brand Header
        Surface(
            color = VelvetSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(R.drawable.theater_app_emblem),
                        contentDescription = stringResource(R.string.cd_app_emblem),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "PIN: ${profile?.pin ?: "--------"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = StageIndigoSoft
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onOpenAddFriend,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sidebar_add_friend_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = stringResource(R.string.cd_add_friend),
                            tint = TextPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenProfile)
                            .testTag("sidebar_profile_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        UserAvatar(
                            name = profile?.name ?: "Penonton",
                            photoUrl = profile?.photoUrl,
                            size = 34.dp,
                            accentFallback = true,
                            showOnlineDot = true,
                            online = true
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Featured Panggung Utama Card
            item(key = "main_stage_card") {
                val selected = activeDestinationKey == "panggung-utama"
                Surface(
                    onClick = onOpenMainStage,
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) SpotlightAmberContainer else BackstageCard,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) SpotlightAmber else SpotlightAmber.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("panggung_utama_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SpotlightAmber.copy(alpha = 0.2f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.TheaterComedy,
                                    contentDescription = null,
                                    tint = SpotlightAmberSoft,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Panggung Utama",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Obrolan grup terbuka · Semua penonton",
                                style = MaterialTheme.typography.bodySmall,
                                color = SpotlightAmberSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = SpotlightAmberSoft
                        )
                    }
                }
            }

            // Featured Beranda Status Card
            item(key = "status_feed_card") {
                val selected = activeDestinationKey == "status"
                Surface(
                    onClick = onOpenStatusFeed,
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) StageIndigoTint else BackstageCard,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) StageIndigo else HairlineBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("beranda_status_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StageIndigo.copy(alpha = 0.2f),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = StageIndigoSoft,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Beranda Status",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Status teks & video YouTube, TikTok, IG",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted
                        )
                    }
                }
            }

            // Incoming Friend Requests
            if (incomingRequests.isNotEmpty()) {
                item(key = "incoming_header") {
                    Text(
                        text = "Permintaan Masuk (${incomingRequests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = SpotlightAmberSoft,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(incomingRequests, key = { "in_${it.id}" }) { req ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BackstageCard,
                        border = BorderStroke(1.dp, SpotlightAmber.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatar(
                                    name = req.fromName,
                                    photoUrl = req.fromPhotoUrl,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = req.fromName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = req.fromStatus.ifBlank { "Ingin terhubung via PIN" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onDeclineOrCancelRequest(req.id) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = CurtainRed)
                                    Text(" Tolak", color = CurtainRed)
                                }
                                Button(
                                    onClick = { onAcceptRequest(req) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StageEmerald),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Terima", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Outgoing Friend Requests
            if (outgoingRequests.isNotEmpty()) {
                item(key = "outgoing_header") {
                    Text(
                        text = "Menunggu Persetujuan (${outgoingRequests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(outgoingRequests, key = { "out_${it.id}" }) { req ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedSlate,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PIN ${req.toPin}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = StageIndigoSoft
                                )
                                Text(
                                    text = "Permintaan terkirim",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            OutlinedButton(
                                onClick = { onDeclineOrCancelRequest(req.id) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Batalkan", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Contacts Section Header & Filters
            item(key = "contacts_controls") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Kontak Teman (${allFriends.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Text(
                            text = "$onlineCount online",
                            style = MaterialTheme.typography.labelSmall,
                            color = StageEmeraldBright
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TextHint
                            )
                        },
                        placeholder = {
                            Text("Cari nama atau PIN...", color = TextHint)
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
                            .testTag("contact_search_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !onlineOnly,
                            onClick = { onlineOnly = false },
                            label = { Text("Semua (${allFriends.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StageIndigoTint,
                                selectedLabelColor = StageIndigoSoft
                            )
                        )
                        FilterChip(
                            selected = onlineOnly,
                            onClick = { onlineOnly = true },
                            label = { Text("Online ($onlineCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StageIndigoTint,
                                selectedLabelColor = StageEmeraldBright
                            )
                        )
                    }
                }
            }

            // Contacts List / States
            when (friendsState) {
                is UiState.Loading -> {
                    item(key = "friends_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StageIndigo)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "friends_error") {
                        Text(
                            text = friendsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CurtainRed,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredFriends.isEmpty()) {
                        item(key = "friends_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = BackstageCard,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (allFriends.isEmpty()) {
                                            "Belum ada teman terhubung. Tambahkan teman dengan PIN 8 karakter."
                                        } else {
                                            "Tidak ada kontak yang cocok dengan filter."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                    if (allFriends.isEmpty()) {
                                        Button(
                                            onClick = onOpenAddFriend,
                                            colors = ButtonDefaults.buttonColors(containerColor = StageIndigo),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Text(" Tambah Teman via PIN")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredFriends, key = { it.profile.uid }) { contact ->
                            val friend = contact.profile
                            val selected = activeDestinationKey == friend.uid
                            Surface(
                                onClick = { onOpenPrivateChat(friend) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) HighestSlate else BackstageCard,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) StageIndigo else HairlineBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_card_${friend.uid}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    UserAvatar(
                                        name = friend.name,
                                        photoUrl = friend.photoUrl,
                                        size = 46.dp,
                                        showOnlineDot = true,
                                        online = friend.online,
                                        dotBorderColor = if (selected) HighestSlate else BackstageCard
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = friend.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (friend.online) {
                                                Text(
                                                    text = "• Online",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StageEmeraldBright
                                                )
                                            }
                                        }
                                        Text(
                                            text = friend.status.ifBlank { "Anggota Theater Fullday" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = TextHint
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
