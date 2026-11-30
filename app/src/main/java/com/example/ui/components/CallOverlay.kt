package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CallSession
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.InputSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianStage
import com.example.ui.theme.SpotlightAmberSoft
import com.example.ui.theme.StageEmerald
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.util.ChatLogic

@Composable
fun IncomingCallDialog(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BackstageCard,
            border = BorderStroke(1.dp, StrongBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("incoming_call_dialog")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "PANGGILAN SUARA MASUK",
                    style = MaterialTheme.typography.labelSmall,
                    color = SpotlightAmberSoft
                )
                UserAvatar(
                    name = call.callerName,
                    photoUrl = call.callerPhotoUrl,
                    size = 76.dp,
                    accentFallback = true
                )
                Text(
                    text = call.callerName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Mengajak bicara di Theater Fullday...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onDecline,
                        colors = ButtonDefaults.buttonColors(containerColor = CurtainRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("decline_call_button")
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Tolak", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = StageEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("accept_call_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Angkat", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    callState: ActiveCallUiState,
    myUid: String,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    val session = callState.session
    val isCaller = session.callerUid == myUid
    val peerName = if (isCaller) session.calleeName else session.callerName
    val peerPhoto = if (isCaller) session.calleePhotoUrl else session.callerPhotoUrl

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianStage.copy(alpha = 0.96f))
                .padding(24.dp)
                .testTag("active_call_overlay")
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ElevatedSlate,
                    border = BorderStroke(1.dp, StrongBorder)
                ) {
                    Text(
                        text = if (session.status == "ringing") "Memanggil..." else callState.connectionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = SpotlightAmberSoft,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                UserAvatar(
                    name = peerName,
                    photoUrl = peerPhoto,
                    size = 112.dp,
                    accentFallback = true
                )

                Text(
                    text = peerName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (session.status == "active") {
                        ChatLogic.formatDurationSec(callState.elapsedSeconds)
                    } else {
                        "Menunggu jawaban..."
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextMuted
                    )
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onToggleMute,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (callState.isMuted) StageIndigo else InputSurface
                        ),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("call_mute_button")
                    ) {
                        Icon(
                            imageVector = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Bisukan mikrofon",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = if (callState.isMuted) "Dibisukan" else "Mikrofon",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onEndCall,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = CurtainRed
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("call_end_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "Akhiri panggilan",
                            tint = TextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "Akhiri",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onToggleSpeaker,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (callState.isSpeakerOn) StageIndigo else InputSurface
                        ),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("call_speaker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Speaker",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = "Speaker",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
