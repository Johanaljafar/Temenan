package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.BackstageCard
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.SpotlightAmber
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class LegalTab(val title: String) {
    PRIVACY("Kebijakan Privasi"),
    TERMS("Syarat & Ketentuan"),
    DELETE("Info Hapus Akun")
}

@Composable
fun LegalModal(
    initialTab: LegalTab,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BackstageCard,
            border = BorderStroke(1.dp, StrongBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 640.dp)
                .testTag("legal_modal")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Informasi Legal & Privasi",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Theater Fullday · Kepatuhan Google Play",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("legal_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TextMuted
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab.ordinal,
                    containerColor = ElevatedSlate,
                    contentColor = StageIndigo
                ) {
                    LegalTab.entries.forEach { tab ->
                        Tab(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            text = {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        LegalTab.PRIVACY -> {
                            LegalSectionTitle("1. Data yang Kami Kumpulkan")
                            LegalBody("Theater Fullday mengumpulkan nama tampilan, email akun Google (disimpan terpisah secara privat), PIN pertemanan 8 karakter, status teks, foto profil opsional, serta pesan teks, foto, pesan suara, sinyal panggilan suara 1-on-1, dan lampiran file yang Anda kirim.")
                            LegalSectionTitle("2. Penggunaan Data")
                            LegalBody("Data digunakan murni untuk autentikasi akun, komunikasi real-time di Panggung Utama maupun chat pribadi, Beranda Status, serta fitur keamanan komunitas (blokir dan lapor pesan). Kami tidak menjual data Anda kepada pihak ketiga.")
                            LegalSectionTitle("3. Keamanan & Penyimpanan")
                            LegalBody("Seluruh data ditransmisikan terenkripsi melalui Google Firebase (Firebase Authentication & Cloud Firestore) dengan aturan akses berbasis kepemilikan pengguna.")
                            LegalSectionTitle("4. Kontak Privasi")
                            LegalBody("Hubungi pengembang melalui fulldaytheater@gmail.com untuk pertanyaan privasi.")
                        }
                        LegalTab.TERMS -> {
                            LegalSectionTitle("1. Aturan Konten Komunitas")
                            LegalBody("Pengguna bertanggung jawab penuh atas pesan teks, foto, suara, status video, dan file yang dibagikan di Panggung Utama maupun chat pribadi. Dilarang mengirim spam, penipuan, pelecehan, ujaran kebencian, ancaman kekerasan, atau materi berbahaya.")
                            LegalSectionTitle("2. Moderasi, Pelaporan & Pemblokiran")
                            LegalBody("Anda dapat melaporkan pesan yang melanggar aturan melalui tombol Laporkan / Blokir pada pesan pengguna lain atau memblokir akun langsung untuk menyembunyikan pesannya.")
                            LegalSectionTitle("3. Akun & Penghentian Layanan")
                            LegalBody("Anda dapat menghentikan penggunaan layanan dan menghapus akun secara permanen kapan saja melalui menu Profil > Hapus Akun Permanen.")
                        }
                        LegalTab.DELETE -> {
                            LegalSectionTitle("Cara Menghapus Akun di Aplikasi")
                            LegalBody("1. Buka tab Profil di Theater Fullday.\n2. Gulir ke bagian Hapus Akun Permanen.\n3. Ketik HAPUS untuk mengonfirmasi dan selesaikan verifikasi keamanan.")
                            LegalSectionTitle("Data yang Dihapus Secara Langsung")
                            LegalBody("Akun Firebase Authentication, profil pengguna, informasi email privat, pemetaan PIN 8 karakter, daftar kontak teman, daftar blokir, status publik, dan kehadiran Panggung Utama milik Anda akan dihapus permanen.")
                            LegalSectionTitle("Bantuan Email")
                            LegalBody("Anda juga dapat mengajukan bantuan penghapusan data melalui fulldaytheater@gmail.com.")
                        }
                    }
                }

                HorizontalDivider(color = HairlineBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = StageIndigo)
                    ) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionTitle(text: String) {
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = SpotlightAmber
    )
}

@Composable
private fun LegalBody(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )
}
