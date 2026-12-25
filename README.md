# Galeri Foto v2.0.0

**Galeri Foto & Video Android bergaya AOSP / LineageOS — ultra-ringan (< 5 MB) & secepat kilat.**  
Dibangun dengan Kotlin & Jetpack Compose **tanpa library berat** (tanpa Coil/Glide/Firebase/Room/Icons-Extended), R8 minify + resource shrink aktif.

![Version](https://img.shields.io/badge/Version-v2.0.0-4DB6AC?style=flat-square)
![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--37)-1D777F?style=flat-square)
![APK Size](https://img.shields.io/badge/Release%20APK-%3C%205%20MB-FFCA28?style=flat-square)
![Auto Release](https://img.shields.io/badge/GitHub%20Actions-Auto%20Release-blue?style=flat-square)

---

## Pembaruan Penting v2.0.0

1. **Ikon bergaya LineageOS:** Ikon adaptif minimalis bernuansa teal-slate khas galeri AOSP / LineageOS.
2. **Cubit layar untuk ukuran grid & tampilan:** Cubit (*pinch in / zoom out*) langsung di layar untuk mengubah ukuran grid **Foto** (2–5 kolom) maupun tampilan **Folder** (*Grid → Ringkas → Daftar*), lengkap dengan indikator & getaran halus.
3. **Perbaikan hapus foto (anti force close):** Path `FileProvider` untuk folder `trash/` kini terdaftar dengan benar, indeks `HorizontalPager` diamankan saat item berubah, dan penghapusan di Android 10–14+ memakai alur izin sistem resmi (`MediaStore.createDeleteRequest` / `RecoverableSecurityException`) sehingga **tidak pernah force close** lagi saat menghapus foto atau video.
4. **Sembunyikan / kunci ke Brankas benar-benar menghilangkan file dari galeri:** Saat foto atau video dipindahkan ke **Brankas Privat**, salinan disimpan aman di penyimpanan privat aplikasi (`.nomedia` + kunci PIN), URI asli langsung disembunyikan dari seluruh tampilan **Galeri Foto**, dan sistem Android diminta menghapus file asli (`createDeleteRequest`) agar **tidak lagi muncul di galeri publik**.
5. **Desain AOSP Material Gray Dark:** Tema default kini **Abu Gelap (AOSP)** dengan frame ikon & kontrol Material Design 3 tonal yang bersih dan kontras nyaman.
6. **Ukuran APK tetap di bawah 5 MB:** Build `release` menggunakan R8 minify + shrink resources dengan ikon vektor XML ultra-ringan.

---

## Fitur Utama

- **Tampilan Utama Ringkas (Foto | Folder):** Halaman utama bersih hanya dengan dua pilihan tab (**Foto** & **Folder**) dan satu tombol **Pengaturan** di pojok kanan atas.
- **Kunci Aplikasi & Brankas Privat:** Kunci PIN 4 digit (hash SHA-256 + salt acak), dukungan **Sidik Jari (`BiometricPrompt`)**, kunci otomatis saat keluar ke background, serta **Brankas Privat** & **Sampah** yang tersimpan rapi di menu **Pengaturan**.
- **Viewer Layar Penuh & Video Player:** Geser antar media (`HorizontalPager`), pinch-to-zoom, double-tap zoom, slideshow otomatis, pemutar video bawaan, ganti nama, salin/pindah folder, atur sebagai wallpaper, dan info EXIF lengkap.
- **Editor Foto Bawaan:** Putar ±90°, balik horizontal/vertikal, potong rasio (*1:1, 4:3, 3:4, 16:9, 9:16*), filter warna, serta slider kecerahan, kontras, dan saturasi.
- **Akses Media Fleksibel:** Mendukung penuh `MediaStore` maupun opsi **Pilih Foto (Tanpa Izin)** lewat Android Photo Picker.

---

## Rilis & Update Otomatis (GitHub Releases)

Workflow GitHub Actions di [`.github/workflows/release.yml`](.github/workflows/release.yml) otomatis:
1. Mengompilasi APK `release` (R8 minified + shrink resources, `< 5 MB`) setiap ada **push ke branch `main`** atau **tag versi `v*`** (contoh `v2.0.0`).
2. Menerbitkan APK langsung sebagai **Latest Release** di halaman awal menu **Releases** repositori.

```bash
git tag v2.0.0
git push origin v2.0.0
```

## Build Lokal

```bash
./gradlew assembleRelease
```
Hasil APK berada di `app/build/outputs/apk/release/app-release.apk`.
