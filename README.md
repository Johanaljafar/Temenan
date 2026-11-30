# Theater Fullday (Native Android)

Aplikasi komunitas dan ruang obrolan real-time native Android menggunakan **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Authentication (Google Sign-In via Credential Manager)**, **Cloud Firestore**, dan **WebRTC**.

## Fitur Utama

- **Autentikasi Google Sign-In**: Masuk aman menggunakan Jetpack Credential Manager (`GetSignInWithGoogleOption` + auto sign-in `GetGoogleIdOption`).
- **Panggung Utama**: Ruang obrolan grup terbuka dengan daftar penonton hadir secara real-time, stiker/emoji panggung teater, pengiriman foto terkompresi, pesan suara, lampiran file (inline & chunked di Firestore), serta laporan moderasi & blokir pengguna.
- **Pertemanan Berbasis PIN 8 Karakter**: Setiap akun memiliki PIN 8 karakter unik untuk mengirim, menerima, atau menyetujui otomatis permintaan pertemanan.
- **Obrolan Pribadi 1-on-1 & Panggilan Suara**: Percakapan pribadi dengan indikator sedang mengetik, tanda pesan dibaca, dan panggilan suara P2P melalui WebRTC + pensinyalan Firestore.
- **Beranda Status**: Umpan status komunitas dengan filter (*Semua*, *Teman*, *Video*, *Saya*) serta pemutar sematan untuk tautan **YouTube**, **TikTok**, dan **Instagram**.
- **Profil & Preferensi**: Ubah nama tampilan, status cepat, foto profil, pilih suara notifikasi panggung (DataStore), kelola pengguna terblokir, dokumen legal, keluar akun, dan hapus akun permanen.

## Pengujian Aturan Keamanan Firestore

```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
