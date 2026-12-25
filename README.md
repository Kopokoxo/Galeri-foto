# ⚡ Galeri Foto

**Galeri Foto & Video Android Ultra-Ringan (~3 MB) bergaya QuickPic.**  
Dibangun dengan Kotlin, Jetpack Compose, **tanpa library berat** (tanpa Coil/Glide/Firebase/Room/Icons-Extended) sehingga ukuran rilis APK sangat kecil, hemat memori, dan terbuka secepat kilat.

![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--37)-00D4B4?style=flat-square)
![Target APK](https://img.shields.io/badge/Release%20APK-~3%20MB-FFB300?style=flat-square)
![Auto Release](https://img.shields.io/badge/GitHub%20Actions-Auto%20Release-blue?style=flat-square)

---

## ✨ Fitur Lengkap (Gaya QuickPic)

- **⚡ Performa Kilat & Ukuran Mini (~3 MB)**
  - Thumbnail loader buatan sendiri berbasis `LruCache` RAM + cache disk WebP + decoder bawaan Android (`loadThumbnail` / `BitmapFactory` / `ExifInterface`).
  - Seluruh ikon menggunakan XML Vector ringan (< 12 KB total) menggantikan library ikon besar.
  - Aktifkan R8 Minify & Shrink Resources pada build `release`.
- **🔒 Kunci Aplikasi & Brankas Privat**
  - Kunci seluruh aplikasi dengan **4 digit PIN** (hash SHA-256 + salt acak).
  - Dukungan **Sidik Jari / Biometrik** bawaan Android (`BiometricPrompt`).
  - **Brankas Privat** tersembunyi (dilindungi `.nomedia` & kunci PIN terpisah).
  - Kunci otomatis saat aplikasi keluar ke background (*Langsung / 30 detik / 1 menit / 5 menit*).
- **📁 Tampilan Bersih: Foto & Folder**
  - Halaman utama ringkas hanya dengan dua pilihan tab: **Foto** (timeline semua foto & video) dan **Folder** (Grid, Ringkas 3 kolom, dan Daftar).
  - Sematkan folder di atas (*Pin*), sembunyikan folder (*Exclude*), tampilkan folder berawalan titik (`.`).
  - Pencarian cepat & pengurutan lengkap (Tanggal, Nama, Ukuran).
  - Aksi massal (Multi-select): Bagikan, Salin, Pindah ke Folder, Kunci ke Brankas, Hapus ke Sampah, Pulihkan, Hapus Permanen.
  - Ubah jumlah kolom grid (2–5 kolom) dengan cubit layar (*pinch*).
  - Akses **Brankas Privat** & **Sampah** tersedia rapi di menu **Pengaturan**.
- **🖼️ Viewer Layar Penuh & Video Player**
  - Geser antar media (`HorizontalPager`), **pinch-to-zoom**, **pan**, & **double-tap zoom**.
  - **Slideshow otomatis** dengan interval yang bisa diatur.
  - **Info & Detail EXIF lengkap** (resolusi, ukuran, kamera, aperture, shutter speed, ISO, focal length, orientasi, GPS).
  - Atur langsung sebagai **Wallpaper**, Putar 90°, Ganti Nama, Salin, Pindah.
  - Pemutar video bawaan & dukungan `ACTION_VIEW` (buka foto/video langsung dari File Manager).
- **🎨 Editor Foto Bawaan**
  - Putar ±90°, Balik Horizontal/Vertikal, Potong rasio (*1:1, 4:3, 3:4, 16:9, 9:16*).
  - Filter cepat (*Hitam Putih, Sepia, Vivid, Dingin, Hangat, Film*).
  - Slider **Kecerahan, Kontras, & Saturasi** dengan pratinjau langsung (`ColorMatrix`).
- **🌙 Tema AMOLED & Kustomisasi Aksen**
  - Mode: **AMOLED Hitam**, **Gelap**, **Terang**, dan **Ikuti Sistem**.
  - 5 pilihan warna aksen khas QuickPic: Teal Kilat, Emas Amber, Koral Merah, Biru Langit, Zamrud.
- **🛡️ Akses Media Fleksibel**
  - Mendukung penuh `MediaStore` (`READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` / pemilihan sebagian Android 14+).
  - Tersedia opsi **Pilih Foto (Tanpa Izin)** menggunakan Android Photo Picker bawaan.

---

## 📦 Rilis & Update Otomatis (GitHub Releases)

Repositori ini dilengkapi workflow **GitHub Actions** di [`.github/workflows/release.yml`](.github/workflows/release.yml):
1. Setiap kali ada **push ke branch `main`** atau **tag versi baru** (misalnya `v1.0.1`), GitHub otomatis mengompilasi APK `release` (R8 minified + resource shrink).
2. APK langsung diunggah ke halaman **Releases** dengan label ukuran file dan ditandai sebagai **Latest Release**.
3. Pengguna cukup membuka menu **Releases** di halaman utama repositori (atau lewat *Pengaturan → Cek Pembaruan di GitHub Releases* di dalam aplikasi) untuk mengunduh versi terbaru.

> **Tips rilis versi baru:**
> ```bash
> git tag v1.0.1
> git push origin v1.0.1
> ```
> Opsional: simpan secret `KEYSTORE_BASE64`, `STORE_PASSWORD`, dan `KEY_PASSWORD` di **Settings → Secrets and variables → Actions** agar tanda tangan APK selalu konsisten antar pembaruan.

---

## 🛠️ Build Lokal

```bash
./gradlew assembleRelease
```
Hasil APK berada di:
```text
app/build/outputs/apk/release/app-release.apk
```
