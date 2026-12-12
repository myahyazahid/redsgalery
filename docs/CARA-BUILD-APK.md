# Cara Build APK — Galeri (redsgalery)

Panduan manual, dari nol sampai APK siap dipasang di HP.

Project ini **Android native** (Kotlin + Jetpack Compose), jadi build-nya pakai **Gradle**,
bukan Flutter/React Native. Tidak ada langkah `flutter build` atau `npm run build`.

| Item | Nilai |
|---|---|
| Package / applicationId | `com.redproject.galeri` |
| Versi sekarang | `versionName 0.1.0`, `versionCode 1` |
| minSdk / targetSdk / compileSdk | 29 (Android 10) / 36 / 36 |
| Gradle wrapper | 8.14.3 |
| Android Gradle Plugin | 8.11.1 |
| Kotlin | 2.2.20 |
| JDK untuk build | 17 atau lebih baru (di laptop ini: JDK 21 bawaan Android Studio) |
| Hasil build | `app\build\outputs\apk\release\app-release.apk` (± 2,5 MB) |

> Sudah dites di laptop ini: `BUILD SUCCESSFUL in 13s`, APK jadi 2,5 MB.

---

## 0. Yang harus ada dulu (checklist)

1. **Android Studio** terpasang (bawa JDK sendiri di `C:\Program Files\Android\Android Studio\jbr`).
2. **Android SDK Platform 36** + **Build-Tools 36** terpasang.
   Cek di Android Studio: `Settings > Languages & Frameworks > Android SDK`.
3. **JDK 17+**. Di laptop ini `java` **tidak ada di PATH**, jadi `JAVA_HOME` harus di-set manual
   (lihat langkah 2A/2B). Tanpa ini Gradle langsung mati dengan pesan `'java' is not recognized`.
4. Folder project: `C:\repository\redproject\redsgalery`.

Cek cepat dari PowerShell:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -version   # harus keluar versi 17/21
Test-Path "C:\Users\- LENOVO -\AppData\Local\Android\Sdk\platforms\android-36"   # harus True
```

---

## 1. Cara paling gampang: lewat Android Studio (GUI)

Cocok kalau kamu mau lihat error-nya jelas dan bisa langsung coba di emulator.

1. Buka **Android Studio** → `File > Open` → pilih folder `C:\repository\redproject\redsgalery`
   (pilih foldernya, **bukan** file di dalamnya).
2. Tunggu **Gradle Sync** selesai (progress bar bawah). Pertama kali bisa 2–5 menit karena
   download Gradle 8.14.3 + dependency Compose/Coil.
3. Kalau muncul notifikasi "Android SDK is missing / platform 36 not installed", klik
   **Install missing SDK package** lalu sync ulang.
4. Untuk build APK: menu **`Build > Build App Bundle(s) / APK(s) > Build APK(s)`**.
5. Setelah selesai muncul notifikasi "APK(s) generated successfully" → klik **`locate`**.
   File-nya ada di `app\build\outputs\apk\debug\app-debug.apk`.

Catatan: menu Build di Android Studio menghasilkan **debug APK** (besar, ± 26 MB, ada info debug).
Untuk APK rilis yang kecil, pakai terminal (langkah 2).

Untuk langsung jalan di HP: sambungkan HP (USB debugging aktif) → pilih device di toolbar →
klik tombol **Run ▶**. Android Studio otomatis build + install.

---

## 2. Cara terminal: build APK release (yang ± 2,5 MB)

Buka **PowerShell** di folder project:

```powershell
cd C:\repository\redproject\redsgalery
```

### 2A. Sekali setup per jendela terminal

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

# WAJIB di laptop ini: folder user mengandung spasi, bikin Gradle gagal
# "Unable to establish loopback connection". Solusi: tmpdir dipindah ke path tanpa spasi.
$t = "C:\repository\redproject\redsgalery\.gradle\tmp"
New-Item -ItemType Directory -Force $t | Out-Null
$env:GRADLE_OPTS = "-Djdk.net.unixdomain.tmpdir=$t -Djava.io.tmpdir=$t"
$env:TEMP = $t
$env:TMP  = $t
```

### 2B. Jalankan build

```powershell
.\gradlew.bat assembleRelease
```

Yang terjadi: compile Kotlin → R8/minify + shrink resource → sign → package APK.
Pertama kali ± 3–5 menit, berikutnya ± 15 detik (pakai cache).

Kalau sukses, baris terakhirnya:

```
BUILD SUCCESSFUL in 13s
```

### 2C. Ambil hasilnya

```
app\build\outputs\apk\release\app-release.apk
```

Buka foldernya langsung dari PowerShell:

```powershell
explorer app\build\outputs\apk\release
```

---

## 3. Perintah lain yang sering dipakai

```powershell
.\gradlew.bat assembleDebug      # APK debug, cepat, tanpa minify  -> apk\debug\app-debug.apk
.\gradlew.bat assembleRelease    # APK rilis kecil + minify         -> apk\release\app-release.apk
.\gradlew.bat bundleRelease      # AAB untuk Play Store             -> bundle\release\app-release.aab
.\gradlew.bat clean              # hapus hasil build (kalau hasilnya aneh)
.\gradlew.bat clean assembleRelease   # build bersih dari nol
.\gradlew.bat --stop             # matikan Gradle daemon (kalau RAM penuh / build nyangkut)
```

Debug vs Release:

| | Debug | Release |
|---|---|---|
| Perintah | `assembleDebug` | `assembleRelease` |
| Ukuran | ± 26 MB | ± 2,5 MB |
| Minify (R8) | tidak | ya |
| Debuggable | ya | tidak |
| Untuk | tes cepat di HP sendiri | dibagikan / dipasang permanen |

---

## 4. Install APK ke HP

### Opsi A — lewat kabel (paling cepat, bisa lihat error)

1. Di HP: aktifkan **Opsi pengembang** (tap 7x "Nomor build" di Tentang ponsel) →
   nyalakan **USB debugging**.
2. Sambungkan kabel, pilih mode **Transfer file (MTP)**, lalu izinkan prompt "Allow USB debugging".
3. Cek dari PowerShell:

```powershell
$adb = "C:\Users\- LENOVO -\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb devices          # harus muncul nomor device + tulisan "device"
& $adb install -r "app\build\outputs\apk\release\app-release.apk"
```

Kalau muncul `Success`, aplikasi sudah terpasang.

### Opsi B — tanpa kabel

1. Copy `app-release.apk` ke HP (kabel/data, Google Drive, Telegram, WhatsApp ke diri sendiri).
2. Buka file-nya lewat **Files/My Files** di HP.
3. Kalau ditolak, aktifkan **Install unknown apps** untuk aplikasi yang membuka file itu
   (Chrome/Files) di Settings.
4. Install seperti biasa.

Catatan penting: **jangan** kirim lewat WhatsApp sebagai dokumen kalau nanti di-rename —
pastikan nama file tetap berakhiran `.apk`, kalau tidak muncul "Can't open file" / parse error.

---

## 5. Sebelum dibagikan ke orang lain: ganti tanda tangan (signing)

Sekarang `app/build.gradle.kts` masih memakai **kunci debug**:

```kotlin
// Sementara ditandatangani kunci debug supaya APK release bisa langsung dipasang untuk uji.
signingConfig = signingConfigs.getByName("debug")
```

Artinya: APK-nya bisa dipasang, tapi (a) tidak bisa diupload ke Play Store, (b) dianggap
"Android Debug" oleh sistem, (c) kalau nanti kamu ganti ke kunci asli, orang harus uninstall dulu.

### 5.1 Buat keystore (sekali seumur project)

```powershell
cd C:\repository\redproject\redsgalery
& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v `
  -keystore redsgalery-release.jks -alias redsgalery `
  -keyalg RSA -keysize 4096 -validity 10000
```

Isi password + data identitas. **Simpan file `.jks` dan password-nya baik-baik**
(kalau hilang, aplikasi tidak bisa di-update di Play Store — harus terbit ulang dengan ID baru).

### 5.2 Simpan password di file terpisah, jangan di kode

Buat `keystore.properties` di root project:

```properties
storeFile=redsgalery-release.jks
storePassword=PASSWORD_KAMU
keyAlias=redsgalery
keyPassword=PASSWORD_KAMU
```

Lalu tambahkan ke `.gitignore` (jangan sampai masuk Git):

```
keystore.properties
*.jks
*.keystore
```

### 5.3 Pakai di `app/build.gradle.kts`

Tambahkan di bagian paling atas file:

```kotlin
import java.util.Properties
import java.io.FileInputStream

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) FileInputStream(keystorePropsFile).use { load(it) }
}
```

Di dalam blok `android { }`, **sebelum** `buildTypes`:

```kotlin
    signingConfigs {
        create("release") {
            storeFile = file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }
```

Dan di dalam `buildTypes { release { ... } }`, ganti baris `signingConfig` jadi:

```kotlin
            signingConfig = signingConfigs.getByName("release")
```

Build ulang, lalu cek tanda tangannya:

```powershell
& "C:\Users\- LENOVO -\AppData\Local\Android\Sdk\build-tools\36.0.0\apksigner.bat" `
  verify --print-certs app\build\outputs\apk\release\app-release.apk
```

Kalau masih muncul `CN=Android Debug`, berarti config-nya belum kepakai — cek ulang urutan blok.

---

## 6. Naikkan versi tiap kali rilis

Edit `app/build.gradle.kts`:

```kotlin
versionCode = 2          // WAJIB naik 1 setiap upload ke Play Store
versionName = "0.2.0"    // yang dilihat user
```

`versionCode` **tidak boleh** sama atau lebih kecil dari yang sudah diupload, kalau tidak Play Store
menolak. Untuk membedakan file, rename APK-nya setelah build:

```powershell
Copy-Item app\build\outputs\apk\release\app-release.apk `
          app\build\outputs\apk\release\galeri-0.2.0.apk
```

---

## 7. Kalau error — cari di tabel ini

| Pesan / gejala | Penyebab | Solusi |
|---|---|---|
| `'java' is not recognized` / `JAVA_HOME is not set` | JDK tidak ada di PATH (kondisi laptop ini) | `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` lalu build lagi |
| `Unable to establish loopback connection` | Folder user ada spasinya (`- LENOVO -`) | Pakai blok tmpdir di langkah 2A |
| `java.io.tmpdir is set to a directory that doesn't exist: \c\repository\...` | Path tmp dikirim gaya Unix (`/c/...`) | Pakai path gaya Windows: `C:\repository\...` |
| `SDK location not found` | `local.properties` hilang / salah | Pastikan ada `sdk.dir=C\:\\Users\\- LENOVO -\\AppData\\Local\\Android\\Sdk` (atau set `ANDROID_HOME`) |
| `Failed to find target with hash string 'android-36'` | Platform 36 belum terpasang | SDK Manager → centang **Android SDK Platform 36** + **Build-Tools 36.0.0** |
| `Unsupported class file major version` | JDK terlalu baru/terlalu tua | Pakai `jbr` Android Studio (21) atau JDK 17 — jangan JDK 25 |
| Build pertama lama banget (5+ menit) | Download Gradle 8.14.3 + dependency | Wajar, sekali saja. Berikutnya ± 15 detik |
| `Execution failed for task ':app:lintVitalRelease'` | Ada error lint yang dianggap fatal | Buka `app\build\reports\lint-results-release.html`, perbaiki; sementara bisa `.\gradlew.bat assembleRelease -x lintVitalRelease` |
| R8 error `Missing class ...` | Minify terlalu agresif | Tambah aturan `-keep` di `app/proguard-rules.pro`, atau sementara `isMinifyEnabled = false` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | APK lama di HP beda tanda tangan | `adb uninstall com.redproject.galeri` lalu install lagi |
| `INSTALL_FAILED_OLDER_SDK` | HP lebih lama dari Android 10 | minSdk 29 — perlu HP Android 10+ |
| "App not installed" / "Parse error" | File ke-rename (mis. jadi `.apk.zip`) atau download belum selesai | Cek nama file tetap `.apk`, copy ulang |
| Build nyangkut / RAM penuh | Gradle daemon menumpuk | `.\gradlew.bat --stop` lalu build lagi; turunkan `-Xmx3g` di `gradle.properties` |

---

## 8. Cheat sheet (yang paling sering dipakai)

```powershell
cd C:\repository\redproject\redsgalery
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$t = "C:\repository\redproject\redsgalery\.gradle\tmp"
New-Item -ItemType Directory -Force $t | Out-Null
$env:GRADLE_OPTS = "-Djdk.net.unixdomain.tmpdir=$t -Djava.io.tmpdir=$t"; $env:TEMP = $t; $env:TMP = $t

.\gradlew.bat assembleRelease
explorer app\build\outputs\apk\release
```

Atau tinggal jalankan script yang sudah disiapkan (otomatis set JAVA_HOME + tmpdir):

```powershell
.\build-apk.bat            # APK release
.\build-apk.bat debug      # APK debug
.\build-apk.bat bundle     # AAB untuk Play Store
.\build-apk.bat clean      # build bersih dari nol
```
