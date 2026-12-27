# TuneFlow — Pemutar Musik Bebas Iklan (`yt-dlp` + Media3)

Aplikasi pemutar musik Android berbasis **Kotlin + Jetpack Compose** dengan identitas visual Midnight Audio (AMOLED black, electric purple, lavender, dan aksen cyan), tanpa SDK iklan, ditenagai oleh **`youtubedl-android` (`yt-dlp` + `FFmpeg`)** dan **AndroidX Media3 (ExoPlayer)**.

## Fitur Utama
- **Bebas Iklan 100%**: Tidak ada iklan audio, banner, maupun interstitial.
- **Cari Lagu & Tempel Link**: Pencarian cepat via `yt-dlp` atau tempel URL publik non-DRM langsung (juga mendukung tombol *Share* dari aplikasi lain ke TuneFlow).
- **UI Midnight Audio**: latar AMOLED `#080611`, aksen ungu elektrik `#8B3DFF`, lavender `#B78AFF`, dan cyan `#65D9FF`, gradient dinamis dari sampul album (`Palette`), Quick-Pick Grid, MiniPlayer mengambang dengan gesture swipe, dan Full-Screen Now Playing.
- **Pemutaran Background & Kontrol Notifikasi**: Menggunakan `MediaSessionService` (ExoPlayer) sehingga musik tetap jalan saat layar mati dan bisa dikontrol lewat lockscreen/headset.
- **Download Offline (`.m4a`)**: Simpan lagu ke penyimpanan internal untuk diputar kapan saja tanpa internet.
- **Playlist Lokal & Lagu Favorit**: Simpan histori putar, lagu yang disukai, serta buat/kelola playlist pribadi dengan Room Database.
- **Update `yt-dlp` Langsung di Aplikasi**: Perbarui binary `yt-dlp` (Stable / Nightly) lewat menu Pengaturan tanpa harus rebuild APK.

## Build APK Otomatis via GitHub Actions
Workflow [.github/workflows/build-apk.yml](.github/workflows/build-apk.yml) menjalankan `gradle testDebugUnitTest` dan `gradle assembleDebug` sesuai trigger yang didefinisikan di file workflow.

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
3. Buka tab **Actions** di GitHub, pilih workflow run yang berstatus sukses, lalu unduh artifact **`TuneFlow-APKs`**. Artifact debug bukan APK release yang ditandatangani untuk distribusi.

> **Catatan:** `yt-dlp` hanya mendukung ekstraksi media publik non-DRM.


## Build and release

Pull requests and branch builds publish debug APKs as CI artifacts for testing. Debug APKs are never attached to a GitHub Release.

A tagged signed release requires these GitHub Actions secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_STORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The release workflow skips publishing when signing secrets are absent. Keep the keystore and passwords outside the repository.
