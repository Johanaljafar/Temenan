package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.BlockedUser
import com.example.data.model.StageSoundOption
import com.example.data.model.UserProfile
import com.example.ui.components.LegalModal
import com.example.ui.components.LegalTab
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.CurtainRedContainer
import com.example.ui.theme.CurtainRedSoft
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InputSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianStage
import com.example.ui.theme.SpotlightAmber
import com.example.ui.theme.SpotlightAmberContainer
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

private val QUICK_STATUSES = listOf(
    "\uD83C\uDFAD Siap naik panggung",
    "\uD83C\uDFAC Lagi latihan adegan",
    "\u2615 Istirahat di backstage",
    "\uD83C\uDFA7 Fokus dengar musik",
    "\u2728 Tersedia untuk ngobrol"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    email: String?,
    stageSoundOption: StageSoundOption,
    privatePushEnabled: Boolean,
    blockedUsers: List<BlockedUser>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onUpdateProfileInfo: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onUpdateQuickStatus: (String) -> Unit,
    onUpdateAvatar: (android.net.Uri, (Result<Unit>) -> Unit) -> Unit,
    onRemoveAvatar: ((Result<Unit>) -> Unit) -> Unit,
    onSelectStageSound: (StageSoundOption) -> Unit,
    onTogglePrivatePush: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onSignOut: (CredentialManager) -> Unit,
    onDeleteAccount: (CredentialManager, (Result<Unit>) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var nameInput by remember(profile.name) { mutableStateOf(profile.name) }
    var statusInput by remember(profile.status) { mutableStateOf(profile.status) }
    var savingProfile by remember { mutableStateOf(false) }
    var savingAvatar by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var feedbackError by remember { mutableStateOf(false) }
    var legalTab by remember { mutableStateOf<LegalTab?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteConfirmInput by remember { mutableStateOf("") }
    var deletingAccount by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            savingAvatar = true
            feedbackMsg = null
            onUpdateAvatar(uri) { res ->
                savingAvatar = false
                res.onSuccess {
                    feedbackError = false
                    feedbackMsg = "Foto profil berhasil diperbarui."
                }.onFailure { err ->
                    feedbackError = true
                    feedbackMsg = err.localizedMessage ?: "Gagal memperbarui foto profil."
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTogglePrivatePush(true)
            feedbackError = false
            feedbackMsg = "Notifikasi push pesan pribadi diaktifkan."
        } else {
            onTogglePrivatePush(false)
            feedbackError = true
            feedbackMsg = "Izin notifikasi ditolak. Aktifkan lewat Pengaturan perangkat untuk menerima push."
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianStage)
    ) {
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
                Column {
                    Text(
                        text = "Profil & PIN",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = email?.takeIf { it.isNotBlank() } ?: "Akun Google Terhubung",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Avatar & Identity Card
            item(key = "avatar_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, StrongBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserAvatar(
                            name = profile.name,
                            photoUrl = profile.photoUrl,
                            size = 84.dp,
                            accentFallback = true,
                            showOnlineDot = true,
                            online = true,
                            dotBorderColor = BackstageCard
                        )
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                enabled = !savingAvatar,
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (savingAvatar) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Text(" Ubah Foto")
                            }
                            if (!profile.photoUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    enabled = !savingAvatar,
                                    onClick = {
                                        savingAvatar = true
                                        onRemoveAvatar { res ->
                                            savingAvatar = false
                                            res.onSuccess {
                                                feedbackError = false
                                                feedbackMsg = "Foto profil dihapus."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Hapus Foto", color = CurtainRedSoft)
                                }
                            }
                        }
                    }
                }
            }

            // PIN Card
            item(key = "pin_card") {
                val pinValue = profile.pin ?: "--------"
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = StageIndigoTint,
                    border = BorderStroke(1.dp, StageIndigo.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PIN PERTEMANAN ANDA",
                            style = MaterialTheme.typography.labelSmall,
                            color = StageIndigoSoft
                        )
                        Text(
                            text = pinValue,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = TextPrimary
                            ),
                            modifier = Modifier.testTag("profile_pin_value")
                        )
                        Text(
                            text = "Bagikan PIN 8 karakter ini ke teman untuk saling terhubung di obrolan pribadi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Theater PIN", pinValue))
                                    feedbackError = false
                                    feedbackMsg = "PIN $pinValue disalin ke papan klip."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StageIndigo),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy_pin), modifier = Modifier.size(16.dp))
                                Text(" Salin PIN")
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Tambahkan saya di Theater Fullday! PIN saya: $pinValue"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Bagikan PIN Theater Fullday"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.cd_share_pin), modifier = Modifier.size(16.dp))
                                Text(" Bagikan")
                            }
                        }
                    }
                }
            }

            // Edit Name & Status
            item(key = "edit_profile_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Nama & Status Panggung",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (it.length <= 60) nameInput = it },
                            label = { Text("Nama Tampilan") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = InputSurface,
                                unfocusedContainerColor = InputSurface,
                                focusedBorderColor = StageIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_name_input")
                        )
                        OutlinedTextField(
                            value = statusInput,
                            onValueChange = { if (it.length <= 140) statusInput = it },
                            label = { Text("Status Saat Ini") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = InputSurface,
                                unfocusedContainerColor = InputSurface,
                                focusedBorderColor = StageIndigo,
                                unfocusedBorderColor = HairlineBorder
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_status_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_STATUSES.forEach { preset ->
                                FilterChip(
                                    selected = statusInput == preset,
                                    onClick = {
                                        statusInput = preset
                                        onUpdateQuickStatus(preset)
                                    },
                                    label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SpotlightAmberContainer,
                                        selectedLabelColor = SpotlightAmberSoft
                                    )
                                )
                            }
                        }

                        if (feedbackMsg != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (feedbackError) CurtainRedContainer else StageEmeraldContainer
                            ) {
                                Text(
                                    text = feedbackMsg!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (feedbackError) CurtainRedSoft else StageEmeraldBright,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            enabled = !savingProfile,
                            onClick = {
                                savingProfile = true
                                feedbackMsg = null
                                onUpdateProfileInfo(nameInput, statusInput) { res ->
                                    savingProfile = false
                                    res.onSuccess {
                                        feedbackError = false
                                        feedbackMsg = "Profil berhasil disimpan."
                                    }.onFailure { err ->
                                        feedbackError = true
                                        feedbackMsg = err.localizedMessage ?: "Gagal menyimpan profil."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StageIndigo),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_profile_button")
                        ) {
                            if (savingProfile) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TextPrimary)
                            } else {
                                Text("Simpan Perubahan", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Stage Sound Preferences
            item(key = "sound_prefs_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = SpotlightAmber)
                            Text(
                                text = "Suara Notifikasi Panggung",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        StageSoundOption.entries.forEach { option ->
                            val selected = stageSoundOption == option
                            Surface(
                                onClick = { onSelectStageSound(option) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) StageIndigoTint else ElevatedSlate,
                                border = BorderStroke(1.dp, if (selected) StageIndigo else HairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSelectStageSound(option) },
                                        colors = RadioButtonDefaults.colors(selectedColor = StageIndigo)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = option.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedSlate,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Notifikasi Push Pesan Pribadi (FCM)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Terima pemberitahuan saat teman mengirim pesan pribadi baru.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                                Switch(
                                    checked = privatePushEnabled,
                                    onCheckedChange = { wantEnable ->
                                        if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPerm) {
                                                onTogglePrivatePush(true)
                                            } else {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        } else {
                                            onTogglePrivatePush(wantEnable)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = TextPrimary,
                                        checkedTrackColor = StageIndigo
                                    ),
                                    modifier = Modifier.testTag("private_push_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Blocked Users Card
            item(key = "blocked_users_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = CurtainRedSoft)
                            Text(
                                text = "Pengguna Diblokir (${blockedUsers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        if (blockedUsers.isEmpty()) {
                            Text(
                                text = "Tidak ada pengguna yang diblokir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        } else {
                            blockedUsers.forEach { blocked ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ElevatedSlate,
                                    border = BorderStroke(1.dp, HairlineBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = blocked.blockedName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        TextButton(onClick = { onUnblockUser(blocked.uid) }) {
                                            Text("Buka Blokir", color = StageIndigoSoft)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legal & Account Actions Card
            item(key = "account_actions_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BackstageCard,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = StageIndigoSoft)
                            Text(
                                text = "Legal, Privasi & Akun",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { legalTab = LegalTab.PRIVACY }) {
                                Text("Kebijakan Privasi")
                            }
                            OutlinedButton(onClick = { legalTab = LegalTab.TERMS }) {
                                Text("Syarat & Ketentuan")
                            }
                            OutlinedButton(onClick = { legalTab = LegalTab.DELETE }) {
                                Text("Info Hapus Akun")
                            }
                        }

                        OutlinedButton(
                            onClick = { onSignOut(credentialManager) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Keluar dari Akun")
                        }

                        Button(
                            onClick = {
                                deleteConfirmInput = ""
                                showDeleteConfirm = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CurtainRedContainer),
                            border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_account_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = CurtainRedSoft, modifier = Modifier.size(18.dp))
                            Text(" Hapus Akun Permanen", color = CurtainRedSoft, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    legalTab?.let { tab ->
        LegalModal(initialTab = tab, onDismiss = { legalTab = null })
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteConfirm = false },
            containerColor = BackstageCard,
            title = {
                Text("Hapus Akun Permanen?", color = TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tindakan ini menghapus profil, email privat, PIN 8 karakter, daftar teman, dan status publik Anda secara permanen. Ketik HAPUS untuk melanjutkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = deleteConfirmInput,
                        onValueChange = { deleteConfirmInput = it.uppercase() },
                        placeholder = { Text("Ketik HAPUS", color = TextHint) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = InputSurface,
                            unfocusedContainerColor = InputSurface,
                            focusedBorderColor = CurtainRed,
                            unfocusedBorderColor = HairlineBorder
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !deletingAccount && deleteConfirmInput.trim() == "HAPUS",
                    onClick = {
                        deletingAccount = true
                        onDeleteAccount(credentialManager) { res ->
                            deletingAccount = false
                            showDeleteConfirm = false
                            res.onFailure { err ->
                                feedbackError = true
                                feedbackMsg = err.localizedMessage
                                    ?: "Silakan keluar lalu masuk kembali sebelum menghapus akun."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CurtainRed)
                ) {
                    Text(if (deletingAccount) "Menghapus..." else "Hapus Permanen")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !deletingAccount,
                    onClick = { showDeleteConfirm = false }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
