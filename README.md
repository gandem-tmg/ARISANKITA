# ArisanKita

Aplikasi Android untuk mengelola grup arisan, kocokan undian, catatan iuran, laporan keuangan transparan, pinjaman anggota, dan pengumuman secara real-time dengan **Firebase** dan **Jetpack Compose**.

---

## Unduh Aplikasi (APK)

Unduh versi terbaru langsung dari halaman **GitHub Releases**:

👉 **[Download ArisanKita.apk Terbaru](https://github.com/gandem-tmg/ARISANKITA/releases)**

> Aplikasi juga memiliki fitur **Cek Pembaruan** langsung di menu **Pengaturan** agar anggota selalu mendapatkan versi terbaru dengan mudah.

---

## Fitur Utama

### Manajemen Grup & Anggota
- **Multi-Grup Arisan**: Pembuat grup dapat membuat, mengelola, memilih, dan menghapus beberapa grup arisan dari satu akun.
- **Gabung Langsung (Kode / QR)**: Anggota baru dapat langsung bergabung menggunakan kode undangan atau scan QR grup tanpa menunggu persetujuan.
- **Tautkan Nama Anggota**: Anggota yang bergabung dapat menetapkan nama dari daftar yang sudah diatur oleh pengurus (mendukung lebih dari 1 nama dalam satu akun, misalnya untuk keluarga).
- **Peran Pengurus**: Dukungan pengaturan peran anggota (seperti pengurus & bendahara per kategori iuran).

### Kocokan Undian & Putaran Kustom
- Pengocokan pemenang arisan dengan animasi undian dan riwayat pemenang.
- Pengurus dapat **mengubah status anggota** menjadi *Sudah Dapat Arisan* atau *Belum Dapat* beserta nomor putaran dapatnya.
- **Putaran Kustom**: Pengurus dapat menentukan nomor putaran aktif secara manual atau menekan **Ikuti Putaran Terakhir** agar kocokan berikutnya otomatis melanjutkan dari putaran terakhir yang tercatat.

### Keuangan Transparan
Halaman **Keuangan** dibagi menjadi 4 tab geser:
1. **Laporan**: Ringkasan kas, grafik pemasukan/pengeluaran, filter periode laporan, dan tombol bagikan laporan.
2. **Iuran**: Catatan pembayaran iuran non-arisan (dana sosial, kas, dll.) dengan nominal tetap maupun custom.
3. **Arisan**: Catatan setoran arisan utama yang terpisah dari laporan kas transparan.
4. **Pinjaman**: Pencatatan pinjaman anggota, pengembalian, serta pemantauan sisa kekurangan.

### Notifikasi & Pengumuman
- **Pengumuman Grup**: Pengurus dapat membagikan info penting dan jadwal pertemuan rutin.
- **Notifikasi Pintar**: Ikon lonceng hanya menampilkan notifikasi yang belum dibaca dan otomatis menyembunyikannya setelah dibaca.
- **Histori Lengkap**: Seluruh riwayat notifikasi (baru maupun sudah dibaca) tetap dapat dilihat di menu **Notifikasi & Aktivitas**.
- **Push Notification**: Terintegrasi dengan Firebase Cloud Messaging (FCM).

### Nyaman & Ramah Orang Tua
- **Navigasi Model Geser**: Menu utama (**Beranda**, **Undian**, **Keuangan**, **Info**), tab **Keuangan**, dan tab **Daftar Anggota** semuanya mendukung gestur geser kiri/kanan.
- **Pengaturan Lengkap**: Pilihan tema (Terang / Gelap / Sistem), **ukuran teks** yang dapat diperbesar, dan **cek pembaruan APK** langsung di menu **Pengaturan**.
- **Tipografi Jelas**: Menggunakan font **Inter** yang tajam untuk antarmuka dan **JetBrains Mono** khusus nominal uang agar angka sejajar rapi.

---

## Teknologi

- **Bahasa**: Kotlin
- **UI**: Jetpack Compose & Material Design 3
- **Arsitektur**: MVVM (`ViewModel`, `StateFlow`, Kotlin Coroutines)
- **Autentikasi**: Firebase Auth + Google Sign-In (Android Credential Manager)
- **Database**: Cloud Firestore (real-time & dukungan offline cache)
- **Notifikasi**: Firebase Cloud Messaging (FCM)
- **Font**: Inter & JetBrains Mono (bundled lokal)
- **CI/CD**: GitHub Actions (otomatis build APK, publish GitHub Release, dan sinkronisasi SHA ke Firebase Console)

---

## Persyaratan Build

- **JDK**: 21
- **Android Compile / Target SDK**: 37 (`minSdk`: 24)
- **Application ID**: `com.aistudio.arisankita.krmqvx`

---

## Konfigurasi GitHub Secrets (CI/CD)

Workflow otomatis berada di `.github/workflows/android-apk.yml` dan akan berjalan setiap kali Anda melakukan `push` ke branch `main`/`master` atau membuat tag `v*`.

Tambahkan secret berikut di **GitHub → Settings → Secrets and variables → Actions**:

| Nama Secret | Wajib? | Keterangan |
|---|---|---|
| `GOOGLE_SERVICES_JSON` | Wajib jika file tidak ada di repo | Isi file `app/google-services.json` (JSON mentah atau Base64). |
| `DEBUG_KEYSTORE_BASE64` | Sangat disarankan | Keystore debug dalam format Base64 agar tanda tangan APK selalu sama (mencegah error gagal update dan menjaga Login Google tetap aktif). |
| `FIREBASE_SERVICE_ACCOUNT` | Opsional | File JSON Service Account Firebase (peran **Firebase Admin**) untuk mendaftarkan SHA-1 & SHA-256 otomatis ke Firebase Console dan memperbarui `google-services.json` sebelum APK dibangun. |

### Cara Mendapatkan `FIREBASE_SERVICE_ACCOUNT`
1. Buka **Firebase Console → Project Settings → Service accounts**.
2. Klik **Generate new private key** untuk mengunduh file JSON.
3. Pastikan **Firebase Management API** aktif di Google Cloud project terkait.
4. Salin seluruh isi file JSON tersebut ke GitHub Secret bernama `FIREBASE_SERVICE_ACCOUNT` (format JSON mentah atau Base64 keduanya didukung).

> **Penting:** Jangan pernah meng-commit file Service Account JSON atau private keystore mentah langsung ke repositori publik.

---

## Lisensi & Catatan

Proyek ini dibuat untuk mempermudah pengelolaan arisan kelompok secara transparan, rapi, dan mudah digunakan oleh semua anggota.
