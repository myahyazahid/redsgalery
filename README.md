# Galeri (redsgalery)

Galeri Android yang ringan dan cepat: Kotlin + Jetpack Compose, satu library tambahan (Coil 3).
minSdk 29 (Android 10), targetSdk 36. APK release sekitar 2,5 MB.

## Fitur

- **Foto**: semua foto dan video, dikelompokkan per bulan. Data dimuat bertahap (layar pertama tampil
  setelah 120 item terbaca), thumbnail kecil dari cache MediaStore (`loadThumbnail`).
- **Album**: per folder (bucket), sampul = item terbaru.
- **Viewer layar penuh**: swipe kiri-kanan, pinch zoom, ketuk dua kali untuk zoom, ketuk sekali untuk
  menyembunyikan kontrol. Video diputar dengan `VideoView` bawaan; kontrol tersembunyi otomatis setelah
  3 detik, dan tombol putar layar di bar atas memindahkan ke landscape.
- **Gestur video**: ketuk dua kali kiri/kanan mundur/maju 10 detik, geser vertikal kiri untuk kecerahan dan
  kanan untuk volume. Kecepatan 0,5x-2x, mute, dan layar tetap menyala selama video berjalan.
- **Favorit** (Android 11+): tombol hati di viewer; muncul sebagai album "Favorit".
- **Beres-beres** (menu ⋮): foto satu per satu, geser kiri buang, kanan simpan, atas favorit; diterapkan
  setelah ringkasan dikonfirmasi.
- **Penyimpanan** (menu ⋮): ruang terpakai per jenis, folder, dan bulan, serta 20 file terbesar.
- **Buka dari aplikasi lain**: bisa dipilih sebagai penampil foto/video default.
- **Pilih banyak** (tekan lama): bagikan, pilih semua, hapus. Hapus punya **Urungkan**:
  Android 11+ memakai Sampah sistem (dipulihkan lewat menu ⋮ > Sampah, otomatis hilang setelah 30 hari);
  Android 10 menunda penghapusan sampai snackbar lewat.
- **Detail**: nama, tanggal, ukuran, resolusi, durasi, tipe, folder.
- **Material You**: warna dari wallpaper (Android 12+), terang/gelap mengikuti sistem.

## Brankas tersembunyi

- Tidak ada tab atau menu. Dibuka dengan **mengetuk judul "Galeri" 5 kali dalam 2 detik**.
- Pertama kali: buat kode (PIN 4-8 angka, pola minimal 4 titik, atau password), lalu ulangi.
- Berikutnya muncul layar kode netral tanpa judul. **Kode salah = diam-diam kembali ke galeri.**
- Tambah item dari dalam brankas (tombol +). Berkas dienkripsi lalu aslinya dihapus dari galeri
  (Android 11+ menampilkan konfirmasi sistem; kalau dibatalkan, salinan di brankas ikut dibatalkan).
- Enkripsi: kunci master AES-256 di **Android Keystore**; tiap berkas punya kunci data acak sendiri
  (AES-GCM per potongan 256 KB). Daftar item juga terenkripsi. Disimpan di penyimpanan internal aplikasi.
- Kode disimpan sebagai hash PBKDF2 + salt, bukan teks asli.
- **Terkunci otomatis** saat aplikasi ditinggalkan, `FLAG_SECURE` aktif (tidak bisa di-screenshot,
  kosong di Recent), cache gambar dibersihkan saat terkunci.
- **Keluarkan** mengembalikan item ke folder asalnya (atau `Pictures/Galeri`, `Movies/Galeri`).
- Backup aplikasi dimatikan, jadi isi brankas **hilang kalau aplikasi di-uninstall atau data dihapus**.

Belum ada (opsional, nanti): buka dengan sidik jari, backup brankas terenkripsi.

## Build

Butuh Android Studio (JDK bawaannya) dan Android SDK 36.

Cara termudah: buka folder ini di Android Studio, tunggu sync, lalu Run.

Dari terminal (PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleRelease
```

Hasil: `app\build\outputs\apk\release\app-release.apk` (sementara ditandatangani kunci debug supaya
bisa langsung dipasang; ganti dengan keystore sendiri sebelum dibagikan).

Catatan laptop ini: Gradle gagal dengan `Unable to establish loopback connection` karena folder user
mengandung spasi. Solusinya arahkan folder sementara ke path tanpa spasi:

```powershell
$t = "$PWD\.gradle\tmp"; New-Item -ItemType Directory -Force $t | Out-Null
$env:GRADLE_OPTS = "-Djdk.net.unixdomain.tmpdir=$t -Djava.io.tmpdir=$t"; $env:TEMP = $t; $env:TMP = $t
.\gradlew.bat assembleRelease "-Dorg.gradle.jvmargs=-Xmx3g -Djdk.net.unixdomain.tmpdir=$t"
```
