# TuneFlow — Pemutar Musik Bebas Iklan (`yt-dlp` + Media3)

Aplikasi pemutar musik Android berbasis **Kotlin + Jetpack Compose** dengan tampilan gelap terinspirasi Spotify, tanpa SDK iklan, ditenagai oleh **`youtubedl-android` (`yt-dlp` + `FFmpeg`)** dan **AndroidX Media3 (ExoPlayer)**.

## Fitur Utama
- **Bebas Iklan 100%**: Tidak ada iklan audio, banner, maupun interstitial.
- **Cari Lagu & Tempel Link**: Pencarian cepat via `yt-dlp` atau tempel URL publik non-DRM langsung (juga mendukung tombol *Share* dari aplikasi lain ke TuneFlow).
- **UI/UX Bergaya Spotify**: Dark theme `#121212`, aksen hijau `#1DB954`, gradient dinamis dari sampul album (`Palette`), Quick-Pick Grid, Floating MiniPlayer dengan swipe gesture, dan Full-Screen Now Playing.
- **Pemutaran Background & Kontrol Notifikasi**: Menggunakan `MediaSessionService` (ExoPlayer) sehingga musik tetap jalan saat layar mati dan bisa dikontrol lewat lockscreen/headset.
- **Download Offline (`.m4a`)**: Simpan lagu ke penyimpanan internal untuk diputar kapan saja tanpa internet.
- **Playlist Lokal & Lagu Favorit**: Simpan histori putar, lagu yang disukai, serta buat/kelola playlist pribadi dengan Room Database.
- **Update `yt-dlp` Langsung di Aplikasi**: Perbarui binary `yt-dlp` (Stable / Nightly) lewat menu Pengaturan tanpa harus rebuild APK.

## Build APK Otomatis via GitHub Actions
Workflow [.github/workflows/build-apk.yml](.github/workflows/build-apk.yml) akan otomatis menjalankan `gradle testDebugUnitTest` dan `gradle assembleDebug` setiap kali push ke branch `main`.

File `.apk` yang dihasilkan di **Actions → Workflow Run → Artifacts (`TuneFlow-APKs`)**:
- `TuneFlow-arm64-v8a-debug.apk` — direkomendasikan untuk mayoritas HP Android modern (ukuran lebih ringkas).
- `TuneFlow-armeabi-v7a-debug.apk` — untuk perangkat ARM 32-bit lama.
- `TuneFlow-universal-debug.apk` — kompatibel di semua arsitektur.

## Cara Push ke GitHub
1. Buat repository kosong baru di GitHub (mis. `tuneflow`).
2. Hubungkan remote & push:
   ```bash
   cd ~/tuneflow
   git remote add origin https://github.com/<username>/tuneflow.git
   git push -u origin main
   ```
3. Buka tab **Actions** di GitHub, tunggu proses build selesai (~3–5 menit), lalu unduh artifact **`TuneFlow-APKs`**.

> **Catatan:** `yt-dlp` hanya mendukung ekstraksi media publik non-DRM.
