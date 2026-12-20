# loc kreen

Layar kunci Android yang dibuka dengan menjawab soal matematika sederhana (angka satu digit).
Dioptimalkan untuk Xiaomi / Redmi / POCO (MIUI & HyperOS), dengan auto-update dari GitHub Releases.

## Pasang pertama kali (sekali saja per HP)

1. Unduh APK terbaru (`loc-kreen-1.3.1.apk` atau lebih baru) dari halaman **Releases**, buka, izinkan "Instal aplikasi tidak dikenal".
2. Bila versi lama (Kunci Matematika / loc kreen 1.0–1.2) masih terpasang, aplikasi menampilkan
   peringatan merah: tekan **Hapus versi lama**.
3. Nyalakan **Aktifkan kunci**, lalu selesaikan bagian
   **Pengaturan wajib Xiaomi / POCO** (7 langkah) sampai semua bertanda ✓.
4. Matikan lalu nyalakan layar. Bagian **Uji otomatis** harus menulis *Berhasil*.
5. Di bagian **Update**, izinkan **Instal update**.

Mulai versi 1.3.1, semua versi berikutnya terpasang lewat auto-update.

### "App not installed"

Build 1.3.1 memakai ID aplikasi `id.lockreen`. APK 1.3 dari sesi sebelumnya
(`loc-kreen-1.3.apk`) memakai `id.kuncimatematika` dengan kunci tanda tangan sementara; bila ID-nya
sama, sisa instalasi lama (termasuk di Ruang kedua / Aplikasi ganda Xiaomi) membuat Android menolak
dengan `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, yang di MIUI tampil sebagai "App not installed".
Diuji di emulator Android 9: pemasangan 1.3.1 berhasil walau versi lama masih ada, dan tombol
**Hapus versi lama** menghapusnya.

### Dari 1.3 ke 1.3.1: pasang manual sekali

Auto-update di 1.3 punya bug: setelah unduhan selesai, berkas `.part` yang baru ditulis ikut
terhapus sebelum di-rename, sehingga update selalu gagal ("Gagal menyimpan APK"). Diperbaiki di
1.3.1 (`Updater.download`). Karena 1.3 tidak bisa memperbarui dirinya sendiri, 1.3.1 harus dipasang
manual sekali.

Perhatikan ID paketnya:

- Jika di HP masih ada 1.3 (`id.kuncimatematika`), 1.3.1 (`id.lockreen`) terpasang sebagai
  **aplikasi terpisah**, bukan menimpa 1.3. Pengaturan 1.3 tidak ikut pindah; atur ulang 1.3.1,
  lalu hapus 1.3 lewat tombol **Hapus versi lama**.
- Jika yang terpasang sudah 1.3.1 (`id.lockreen`), pemasangan versi berikutnya menimpa aplikasi
  yang sama dan pengaturan tetap tersimpan.

Setelah 1.3.1 aktif, pembaruan berikutnya berjalan otomatis.

### Panggilan darurat (sejak 1.3.2)

Tombol **Panggilan darurat** membuka dialer 112 selama 2 menit. Mulai 1.3.2 `LockService`
mengawasi aplikasi yang tampil di layar depan selama jendela itu:

- dialer, layar panggilan, dan dialog sistem tetap boleh tampil;
- begitu pengguna menekan **Home/Recents** dari dialer dan launcher/aplikasi lain tampil,
  `LockActivity` langsung dibuka lagi (dalam ±0,5 detik);
- setelah 2 menit, pengawasan tetap berjalan sampai pengguna keluar dari dialer.

Pengawasan ini memerlukan izin **Akses data penggunaan**. Tanpa izin itu, tombol darurat tetap
berfungsi tetapi alur dialer → Home masih bisa membuka daftar aplikasi. Izin diberikan lewat
**Izin → Akses data penggunaan → Izinkan**, atau langkah 7 di panduan Xiaomi/POCO.

### Diagnostik

Bila layar soal hilang sendiri, buka aplikasi → **Diagnostik** → **Salin log**. Log mencatat kapan
layar soal dibuka, ditutupi jendela lain, ditutup atau crash, beserta status izin Xiaomi.

## Merilis versi baru

1. Buka tab **Actions** → **Release** → **Run workflow**.
2. Isi **versi** (mis. `1.4`, harus lebih tinggi dari rilis terakhir) dan catatan singkat (opsional).
3. Tekan **Run workflow**. Sekitar 5 menit kemudian muncul rilis `v1.4` berisi APK bertanda tangan
   dan `update.json`.

Di HP: aplikasi mengecek sekali sehari (dan setiap kali dibuka, paling sering tiap 6 jam), mengunduh
APK, mencocokkan SHA-256, lalu menampilkan notifikasi **"loc kreen 1.4 tersedia"**. Ketuk, lalu
**Perbarui**. Di Android 12+ update bisa terpasang tanpa ketukan bila loc kreen sendiri pemasang
terakhirnya; di MIUI/HyperOS biasanya tetap muncul konfirmasi.

Pengaturan dan statistik tetap tersimpan. Bila update terpasang saat HP terkunci, layar soal muncul lagi.

### Nomor versi

`versionCode` diturunkan dari nama: `1.4` → 10400, `1.4.2` → 10402 (`app/build.gradle.kts` dan
`UpdateInfo.codeFor`, diuji di `UpdateInfoTest`). Setiap komponen maksimal 99.

## Kunci tanda tangan (PENTING)

Android hanya mau memperbarui aplikasi dengan **kunci yang sama**. Kunci rilis disimpan di
GitHub Secrets dan **tidak pernah** di-commit:

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | file `loc-kreen-release.jks`, di-base64 |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | `loc-kreen` |
| `KEY_PASSWORD` | password kunci (sama dengan keystore) |

Simpan cadangan `loc-kreen-release.jks` dan password-nya di tempat aman (password manager +
penyimpanan offline). **Bila kunci hilang, update otomatis tidak mungkin lagi**: setiap HP harus
menghapus aplikasi dan memasang ulang.

Sidik jari sertifikat (SHA-256):
`21:60:2A:38:ED:DF:BD:8B:3A:A3:6D:EF:00:DD:D5:FC:92:F8:ED:B5:82:C2:BA:F9:D4:BC:14:35:94:0D:8A:DE`

## Keamanan update

- Hanya `https`; redirect ke non-https ditolak.
- SHA-256 APK harus cocok dengan `update.json`, kalau tidak file dibuang.
- Android sendiri menolak APK yang ditandatangani kunci lain, jadi orang lain tidak bisa
  mendorong "update" palsu walau bisa mengubah `update.json`.

## Cara kerja

| Bagian | Fungsi |
|---|---|
| `LockService` | Layanan latar depan; saat layar mati, mengunci dan membuka `LockActivity`; mengawasi layar depan selama mode darurat |
| `Foreground` | Membaca paket layar depan lewat UsageStats (butuh izin Akses data penggunaan) |
| `LockActivity` | Layar soal di atas keyguard (`showWhenLocked`); Back diblok; mencatat uji otomatis |
| `QuestionGenerator` | Soal angka satu digit; jawaban bilangan bulat 0–81 |
| `Miui` | Membaca izin khusus MIUI (op 10020/10021) dan membuka halaman pengaturannya |
| `OemSettings` | Pintasan pengaturan untuk merek lain |
| `Updater`, `UpdateJobService`, `InstallReceiver` | Cek, unduh, verifikasi, pasang update |
| `BootReceiver` | Menyalakan layanan setelah restart / update; menjadwalkan cek update |
| `MainActivity` | Pengaturan, status izin, uji otomatis, update |

Aturan kunci: 3× salah → keypad dikunci 15 detik. **Mode ketat**: Home/Recents memunculkan soal lagi.
**Panggilan darurat**: membuka dialer 112 dan menangguhkan mode ketat 2 menit. Dengan izin
**Akses data penggunaan**, menekan Home/Recents dari dialer akan memunculkan layar soal lagi.

## Batasan

- Tampil **di atas** kunci bawaan Android, bukan menggantikannya. PIN/pola HP tetap berlaku.
- Panel notifikasi tetap bisa ditarik di atas layar soal.
- Status izin MIUI dibaca lewat API tidak resmi; bila tidak terbaca ditampilkan "Tidak bisa dicek".
- Pintasan halaman pengaturan MIUI tidak resmi; bila tidak ditemukan, yang dibuka "Info aplikasi".
- Google Play tidak mengizinkan beberapa izin yang dipakai (optimasi baterai, instal paket);
  aplikasi ini untuk dipasang langsung dari APK.

## Build lokal

JDK 17+ dan Android SDK (platform 35).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Untuk APK rilis, buat `keystore.properties` di root (lihat tabel secret di atas, `storeFile` = path
ke `.jks`), lalu `./gradlew assembleRelease -PappVersionName=1.4`.
