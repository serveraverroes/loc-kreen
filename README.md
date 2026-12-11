# loc kreen (Android) — v1.3

Layar kunci yang dibuka dengan menjawab soal matematika sederhana (angka satu digit).
Versi 1.3 menambahkan panduan wajib Xiaomi/POCO, uji otomatis, dan pembaruan mandiri
lewat rilis GitHub.

## Instal

1. **Hapus dulu loc kreen versi lama** (1.0–1.2) dari HP. Versi 1.3 ditandatangani kunci
   rilis baru, jadi Android menolak memasangnya sebagai pembaruan. Menghapus aplikasi juga
   menghapus pengaturannya.
2. Pasang `loc-kreen-1.3.apk` (izinkan "Instal aplikasi tak dikenal").
3. Buka **loc kreen**, izinkan **Notifikasi**.
4. Nyalakan **Aktifkan kunci** → izinkan **Tampil di atas aplikasi lain** (wajib).
5. Di bagian **Izin**, tekan **Izinkan** pada **Tanpa batasan baterai**.
6. Di Xiaomi/POCO, selesaikan **Pengaturan wajib Xiaomi / POCO** (6 langkah) sampai
   **Uji otomatis** menulis *Berhasil*.
7. Tekan **Coba layar kunci sekarang**.

## Panduan Xiaomi / POCO

| # | Langkah | Dicek otomatis? |
|---|---|---|
| 1 | Tampil di atas aplikasi lain | Ya |
| 2 | Tampilkan di layar Kunci (izin MIUI) | Ya, lewat op tidak resmi |
| 3 | Pop-up dari latar belakang (izin MIUI) | Ya, lewat op tidak resmi |
| 4 | Mulai otomatis (Autostart) | Tidak — centang manual |
| 5 | Penghemat baterai: Tidak ada batasan | Tidak — centang manual |
| 6 | Kunci di Recents | Tidak — centang manual |

Langkah 2 dan 3 memakai `AppOpsManager.checkOpNoThrow` dengan op internal MIUI
(`10020` dan `10021`). Bila ROM tidak menyediakan op tersebut, statusnya
**"? Tidak bisa dicek"** dan tidak pernah dianggap aman.

### Uji otomatis

Setiap `SCREEN_OFF`, layanan mencatat waktu percobaan lalu membuka layar soal. Layar soal
mencatat waktu benar-benar terbuka. Pengaturan membandingkan keduanya:

- **Berhasil** — layar soal terbuka otomatis.
- **Sedang diuji…** — belum 10 detik sejak layar mati.
- **GAGAL** — layar soal tidak terbuka; periksa langkah 1–3.

## Memperbarui dari v1.3 yang sudah terpasang

v1.3 yang beredar punya bug di `Updater.download`: setelah mengunduh, semua berkas di
folder unduhan dihapus kecuali nama APK final — termasuk berkas `.part` yang baru ditulis.
Akibatnya `renameTo` selalu gagal dan update tidak pernah bisa dipasang. Bug ini sudah
diperbaiki di source ini.

Karena itu, update pertama dari v1.3 **harus dipasang manual sekali**:

- Bila APK baru ditandatangani **kunci yang sama** dengan v1.3: pasang langsung di atas
  v1.3. Android menerimanya, pengaturan tetap tersimpan.
- Bila memakai **kunci baru**: hapus v1.3 dulu, lalu pasang APK baru. Pengaturan lama hilang.

Setelah versi yang diperbaiki terpasang, pembaruan berikutnya berjalan otomatis.

## Pembaruan mandiri

- Aplikasi mengecek `releases/latest/download/update.json` (paling sering 6 jam sekali,
  ditambah JobScheduler harian).
- APK diunduh, dicocokkan **SHA-256**, lalu dipasang lewat `PackageInstaller`.
- Bila pemasangan senyap tidak diizinkan ROM, muncul notifikasi; cukup ketuk **Perbarui**.
- Pengaturan tetap tersimpan karena pembaruan memakai package yang sama.
- Bila update terpasang saat HP terkunci, layar soal langsung muncul lagi.
- `update.json` hanya menerima `apkUrl` **https** dan SHA-256 64 digit heksadesimal.

## Rilis baru

Buka **Actions → Release → Run workflow**, isi versi (mis. `1.4`), lalu Run. Workflow:

1. memvalidasi versi dan menghitung `versionCode` (`1.4` → `10400`);
2. memulihkan kunci dari 4 secret;
3. menjalankan unit test, lint, dan `assembleRelease`;
4. memverifikasi tanda tangan, menghitung SHA-256, dan menulis `update.json`;
5. menerbitkan rilis GitHub berisi APK + `update.json`.

Secret yang diperlukan:

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | isi berkas `.jks` dalam base64 |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | alias kunci |
| `KEY_PASSWORD` | password kunci |

> **Penting:** kunci ini permanen. Bila hilang, aplikasi yang sudah terpasang tidak bisa
> diperbarui lagi dan setiap HP harus memasang ulang. Simpan di dua tempat aman.

## Cara kerja

| Bagian | Fungsi |
|---|---|
| `LockService` | Layanan latar depan yang menunggu `SCREEN_OFF`, lalu mengunci dan membuka `LockActivity` |
| `LockActivity` | Layar soal di atas keyguard (`showWhenLocked`); tombol Back diblok |
| `QuestionGenerator` | Soal angka satu digit; jawaban bilangan bulat 0–81 |
| `BootReceiver` | Menyalakan layanan setelah restart dan menjadwalkan cek update |
| `MainActivity` | Pengaturan, panduan Xiaomi, uji otomatis, dan bagian update |
| `Miui` | Deteksi op MIUI dan pintasan halaman izin khusus |
| `Updater` | Cek rilis, unduh APK, verifikasi SHA-256, pasang lewat `PackageInstaller` |
| `UpdateJobService` | Cek update harian lewat `JobScheduler` |
| `InstallReceiver` | Menangani hasil pemasangan dan dialog persetujuan ROM |
| `OemSettings` | Pintasan halaman pengaturan merek lain (Oppo, Vivo, Huawei, Samsung, Asus) |

Aturan:
- Semua angka satu digit (1–9). **Mudah**: + −, jawaban 0–9. **Sedang**: + −, jawaban
  sampai 18. **Sulit**: × 2–9.
- Jumlah soal benar berturut-turut: 1–3.
- 3× salah → keypad dikunci 15 detik dan soal diganti.
- **Mode ketat**: Home/Recents memunculkan layar soal lagi.
- **Panggilan darurat**: dialer 112 dan mode ketat ditangguhkan 2 menit.

## Catatan v1.3

- Atribut `turnScreenOn` dihapus. Di 1.0–1.2 atribut itu bisa menyalakan layar lagi
  sesaat setelah dimatikan, sehingga layar soal muncul tanpa pengguna membuka HP.
- `versionCode` dibaca dari `BuildConfig`, bukan `longVersionCode` (API 28), sehingga
  tidak crash di Android 8.1.

## Batasan (penting)

- Aplikasi ini tampil **di atas** kunci bawaan Android, bukan menggantikannya. PIN atau
  pola HP tetap diminta setelah soal terjawab.
- Notifikasi dan panel cepat tetap bisa ditarik di atas layar soal.
- Tombol darurat sengaja memberi jalan keluar. Kunci aktif lagi saat layar mati berikutnya.
- Bila layanan dimatikan paksa oleh sistem atau pengguna, kunci berhenti sampai aplikasi
  dibuka lagi.
- HP harus bisa mengunduh dari GitHub. Repo rilis harus **public**; repo privat tidak bisa
  diakses oleh aplikasi tanpa token.

## Build dari sumber

Butuh JDK 17+ dan Android SDK (platform 35).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

Untuk APK rilis bertanda tangan:

```bash
export LOC_KREEN_KEYSTORE=/path/keystore.jks
export LOC_KREEN_STORE_PASSWORD=...
export LOC_KREEN_KEY_ALIAS=...
export LOC_KREEN_KEY_PASSWORD=...
./gradlew assembleRelease -PappVersion=1.3
```
