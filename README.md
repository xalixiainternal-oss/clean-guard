# CleanGuard 1.0.0

Pembersih file, pemblokir iklan DNS lokal, dan toolkit perangkat untuk Android. Semua diproses di perangkat: tanpa akun, analytics, pelaporan error pihak ketiga, atau iklan. Desain neobrutalism, bahasa Indonesia, mode terang/gelap.

> **Status build:** kode Tahap 1-6 ditulis tanpa Android SDK dan **belum pernah dikompilasi di lingkungan penulis**. Yang sudah dijalankan hanya unit test logika murni (JVM). Build pertama di GitHub Actions yang memverifikasi; lihat daftar uji manual di bawah.

## Fitur
- **Pembersih:** sampah, duplikat, file besar, analisis penyimpanan, manajer aplikasi, sisa media sosial, karantina 7 hari, jadwal otomatis. Level risiko AMAN / HATI-HATI / BERISIKO (ketik HAPUS) dari `assets/risk_rules.json`.
- **Blokir Iklan:** VPN lokal khusus DNS, paket daftar (Iklan, Pelacak, Malware/Phishing, Dewasa), whitelist, aturan sendiri, filter per aplikasi, log DNS langsung, statistik, Quick Settings tile, mulai saat boot, jadwal aktif.
- **Alat:** skor kesehatan, screenshot & foto sampah, kompres foto/video, hapus metadata, brankas terenkripsi, penjelajah file (SAF), pencari file, data internet per aplikasi, audit izin, aplikasi mencurigakan, notifikasi berisik, riwayat baterai, info perangkat + tes Hz, riwayat, widget/shortcut/backup/pengingat.
- **Pengaturan:** animasi Penuh/Hemat/Mati, tema, karantina, hapus data statistik, Kebijakan Privasi, Cara Kerja & FAQ.

## Batasan fitur (jujur)
- **Pemblokir iklan:** iklan di dalam YouTube dan TikTok disajikan dari domain yang sama dengan kontennya sehingga tidak bisa dipisahkan lewat DNS. Iklan jaringan pihak ketiga (game, aplikasi utilitas, banner) bisa diblokir. DoH/DoT bawaan aplikasi dan Private DNS mode ketat melewati filter (deteksi DoH hanya heuristik). Atribusi per aplikasi sering "tidak diketahui" karena DNS dikirim resolver sistem. Hanya satu VPN yang bisa aktif. TCP/53 dijawab RST (klien kembali ke UDP). Header ekstensi dan fragmen IPv6 tidak diproses. Daftar malware bawaan hanya domain uji; perbarui dari URL untuk daftar sungguhan.
- **Heuristik, bukan antivirus:** foto terusan/buram, aplikasi mencurigakan.
- **Brankas:** AES-256-GCM per blok 1 MB; kunci Keystore tidak terikat autentikasi (agar file tidak hilang bila kunci layar diubah); biometrik/PIN menjaga layar. **Uninstall atau hapus data menghapus brankas**, tanpa pemulihan.
- Kompres video bergantung pada encoder perangkat dan butuh layar tetap terbuka. Salinan tanpa metadata maks 4096 px (PNG menjadi JPEG).
- Data seluler per aplikasi di Android 9 ke bawah bisa nol. Batas data dicek tiap jam. Riwayat baterai bisa tertunda saat hemat daya.
- Hitungan notifikasi hanya mulai sejak akses diberikan; isi tidak dibaca.
- Aturan risiko hasil impor tidak bisa melonggarkan aturan BERISIKO bawaan.
- Penjelajah hanya menghapus folder kosong; berkas selalu lewat Karantina.
- Karena izin akses semua file dan `QUERY_ALL_PACKAGES`, aplikasi ditujukan untuk distribusi APK sendiri, bukan Google Play.

## Izin
| Izin | Alasan |
|---|---|
| Akses semua file (`MANAGE_EXTERNAL_STORAGE`; API 26-29 baca/tulis penyimpanan) | Memindai, mengkarantina, memulihkan, kompres, pencari |
| Akses data penggunaan | Ukuran/cache/terakhir dipakai, data internet per aplikasi, audit izin |
| `QUERY_ALL_PACKAGES`, `REQUEST_DELETE_PACKAGES` | Manajer aplikasi, audit, dialog copot |
| `POST_NOTIFICATIONS` | Ringkasan pembersihan, status VPN, batas data, pengingat |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Unduh daftar blokir (atas aksi/jadwal pengguna), DNS upstream |
| `BIND_VPN_SERVICE` | VPN lokal khusus DNS (dialog persetujuan sistem) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SYSTEM_EXEMPTED` | Layanan VPN (tipe `systemExempted` untuk aplikasi VPN, Android 14+) |
| `RECEIVE_BOOT_COMPLETED` | Pemblokir menyala lagi saat boot (opsional, default mati) |
| `BIND_QUICK_SETTINGS_TILE` | Tile Blokir Iklan |
| `USE_BIOMETRIC` | Gerbang brankas (memakai API sistem) |
| Akses notifikasi (diberikan di pengaturan sistem) | Hanya menghitung notifikasi per aplikasi |

Tiap izin dijelaskan di layar rationale sebelum diminta. **Satu-satunya lalu lintas keluar:** unduhan daftar blokir dan DNS upstream.

## Dependency
| Komponen | Versi | Alasan |
|---|---|---|
| AGP / Gradle | 8.7.3 / 8.9 | Pasangan kompatibel (AGP 8.7 butuh Gradle 8.9) |
| Kotlin / KSP | 2.0.21 / 2.0.21-1.0.28 | KSP harus sama dengan Kotlin; plugin `kotlin.compose` |
| Compose BOM | 2024.10.01 | Foundation 1.7 untuk `animateItem` |
| Hilt / Room / WorkManager / Coil | 2.52 / 2.6.1 / 2.9.1 / 2.7.0 | DI, database (migrasi eksplisit 1->5), pekerjaan terjadwal, thumbnail |
| androidx.exifinterface | 1.3.7 | Baca metadata foto |
| Media3 transformer/effect/common | 1.4.1 | Kompres video; kompatibel compileSdk 35 |
| androidx.glance:glance-appwidget | 1.1.1 | Widget layar utama |
| androidx.profileinstaller | 1.4.1 | Memasang Baseline Profile saat pemasangan pertama |
| benchmark-macro-junit4 / uiautomator (modul `:macrobenchmark`) | 1.3.3 / 2.3.0 | Pengukuran kelancaran dan pembuatan profil |

compile/target SDK 35, minSdk 26. Release memakai R8 + `shrinkResources` (aturan di `app/proguard-rules.pro`; Hilt/Room/WorkManager/Glance/Media3 membawa aturan consumer sendiri).

## Push ke GitHub dan ambil APK
1. `git init && git add . && git commit -m "CleanGuard 1.0.0" && git branch -M main && git remote add origin <URL> && git push -u origin main`
2. Tab **Actions** -> **Build CleanGuard** (unit test dulu, lalu `assembleDebug`).
3. Unduh artifact `CleanGuard-debug-apk`, ekstrak.
4. Release bertanda tangan hanya bila Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` diisi.
5. **Tautan repo (opsional):** tambahkan `cleanguard.repo=https://github.com/USERNAME/CleanGuard` ke `gradle.properties` (atau `-Pcleanguard.repo=...`). Tanpa ini, menu Cek Pembaruan dan Hubungi Pengembang disembunyikan.

## Memasang
Aktifkan "pasang dari sumber tak dikenal" untuk aplikasi pengelola file/browser, buka `app-debug.apk`, lalu ikuti layar izin di dalam aplikasi. Untuk widget: tahan lama layar utama > Widget > CleanGuard.

## Cek performa
Target: frame time di bawah **8,3 ms** (120 Hz); 16,7 ms untuk 60 Hz.
1. **Di aplikasi:** Info Perangkat > Tes Hz (5 detik). Lihat Hz aktual, jitter, dan frame terlewat. Layar adaptif bisa menurunkan Hz saat diam.
2. **Profile GPU Rendering:** Opsi Pengembang > "Profile HWUI rendering" > "On screen as bars"; garis hijau ~8,3 ms (120 Hz) / 16 ms (60 Hz) tidak boleh sering terlewati saat scroll daftar scan.
3. **Macrobenchmark** (perangkat nyata, build `benchmark`):
   `./gradlew -Pbenchmark :macrobenchmark:connectedBenchmarkAndroidTest`
   Perhatikan `frameDurationCpuMs` P90/P99 pada `scrollHome` dan `timeToInitialDisplayMs` pada `startupCold`.
4. **Baseline Profile:** `app/src/main/baseline-prof.txt` adalah profil tulisan tangan yang luas. Untuk profil hasil ukur, jalankan kelas `GenerateProfile` di `:macrobenchmark`, lalu ganti isinya.
Modul `:macrobenchmark` hanya dimuat dengan `-Pbenchmark` agar CI biasa tidak terpengaruh.

## Animasi dan aksesibilitas
- Mode Penuh/Hemat/Mati di Pengaturan; "Remove animations" sistem selalu menang. Berlaku di efek tekan, toggle, progres, gauge/donut/bar, transisi navigasi, dan stagger daftar.
- Geser kanan pada baris file untuk memilih; geser kiri pada whitelist/aturan sendiri untuk menghapus. Daftar menutup celah dengan `animateItem()`.
- Kontras: pasangan aksen/teks diaudit WCAG AA (>= 4,5:1) untuk tema terang dan gelap. Hasil: hanya Indigo terang gagal dengan teks hitam (3,89:1), jadi teks di atasnya memakai putih (4,86:1). `MotionContrastTest` menjaga ini.
- Target sentuh >= 48 dp; judul ditandai heading untuk TalkBack; bilah dan judul tidak lagi punya tinggi tetap sehingga aman untuk font besar. Ikon dekoratif di samping teks tidak diberi deskripsi (praktik Compose); semua tombol ikon mandiri punya deskripsi.

## Struktur proyek
```
app/src/main/java/com/cleanguard/app/
  adblock/        VPN DNS, daftar blokir, statistik, tile, boot; core/ = logika murni (paket DNS, parser, jadwal)
  data/           SettingsStore, repositori, CleanExecutor, scan/, quarantine/, db/ (Room + Migrations.kt)
  risk/           RuleEngine + provider (aturan bawaan + impor)
  tools/          media, kompres, brankas, SAF, data usage, backup; core/ = logika murni
  work/           Scheduler, worker, widget Glance
  ui/             theme/, components/, motion/, navigation/, screens/
  util/ model/
app/src/main/assets/   risk_rules.json, blocklists/
app/src/main/baseline-prof.txt
macrobenchmark/        modul benchmark (opsional, -Pbenchmark)
.github/workflows/build.yml
```

## Uji
- **Otomatis (CI):** `./gradlew testDebugUnitTest` - paket DNS, parser, whitelist, jadwal, statistik, skor, zip-slip, enkripsi brankas, backup, frame stats, streak, kontras, pemilihan mode layar.
- **Manual di perangkat nyata (belum pernah dijalankan):** VPN (nyala/mati, pindah Wi-Fi/seluler, revoke, tile, boot, jadwal), brankas (biometrik, FLAG_SECURE), kompres video, SAF + kartu SD, widget Bersihkan Aman, akses notifikasi, tes Hz di 120 Hz, migrasi database dari versi lama, build release R8 (jalankan semua layar; cari `ClassNotFoundException`).
