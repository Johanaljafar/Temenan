package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.repository.AddFriendOutcome
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.CurtainRed
import com.example.ui.theme.CurtainRedContainer
import com.example.ui.theme.CurtainRedSoft
import com.example.ui.theme.InputSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StageEmerald
import com.example.ui.theme.StageEmeraldBright
import com.example.ui.theme.StageEmeraldContainer
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.TextHint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.util.ChatLogic
import kotlinx.coroutines.launch

@Composable
fun AddFriendDialog(
    myPin: String?,
    onSendRequest: suspend (String) -> Result<AddFriendOutcome>,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        val normalized = ChatLogic.normalizePin(pinInput)
        if (!ChatLogic.isValidPin(normalized)) {
            errorMessage = "PIN harus tepat 8 karakter huruf dan angka."
            successMessage = null
            return
        }
        busy = true
        errorMessage = null
        successMessage = null
        scope.launch {
            val res = onSendRequest(normalized)
            busy = false
            res.onSuccess { outcome ->
                pinInput = ""
                successMessage = when (outcome) {
                    is AddFriendOutcome.AutoAccepted ->
                        "${outcome.friendName} sudah mengirim permintaan ke Anda — kalian langsung berteman!"
                    is AddFriendOutcome.RequestSent ->
                        "Permintaan pertemanan terkirim ke PIN ${outcome.toPin}. Menunggu persetujuan."
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Gagal mengirim permintaan pertemanan."
            }
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BackstageCard,
            border = BorderStroke(1.dp, StrongBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_friend_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = StageIndigo
                        )
                        Text(
                            text = "Tambah Teman via PIN",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    IconButton(onClick = { if (!busy) onDismiss() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TextMuted
                        )
                    }
                }

                Text(
                    text = "Masukkan PIN 8 karakter teman Anda untuk mengirim permintaan pertemanan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                if (!myPin.isNullOrBlank()) {
                    Text(
                        text = "PIN Anda: $myPin",
                        style = MaterialTheme.typography.labelSmall,
                        color = StageIndigo
                    )
                }

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        pinInput = ChatLogic.normalizePin(raw).take(8)
                        errorMessage = null
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Contoh: AB3K9MPQ",
                            color = TextHint,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    },
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = InputSurface,
                        unfocusedContainerColor = InputSurface,
                        focusedBorderColor = StageIndigo,
                        unfocusedBorderColor = StrongBorder
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_friend_pin_input")
                )

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CurtainRedContainer,
                        border = BorderStroke(1.dp, CurtainRed.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = CurtainRedSoft,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (successMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StageEmeraldContainer,
                        border = BorderStroke(1.dp, StageEmerald.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = successMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StageEmeraldBright,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (!busy) onDismiss() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Tutup")
                    }
                    Button(
                        onClick = { submit() },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = StageIndigo),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_friend_request_button")
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                        } else {
                            Text("Kirim PIN")
                        }
                    }
                }
            }
        }
    }
}
