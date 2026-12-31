# BallerWorks Native — Sapphire Studio 1.0.19

Versi ini mengembangkan basis native 1.0.18, tanpa mengganti rumus laporan produksi atau membuang gesture editor foto.

## Arah UI/UX
- Dua tema yang konsisten: slate/blue untuk tema terang, midnight/cyan untuk gelap; kartu lebih tenang, radius 18dp, label dan angka tetap terbaca.
- Beranda Laporan dengan hierarki status → input → hasil, CTA Kirim WA penuh, akses langsung ke Grid Foto dan Rincian, Reset tetap tindakan terpisah.
- Menu Workspace menampilkan tujuan aktif dan deskripsi singkat. Pengaturan dikelompokkan menurut tampilan, alur kerja, dan aplikasi.
- Studio Grid Foto: galeri adaptif, tray pilihan dengan jumlah, dock Tata Letak/Teks/Tambah Foto, progres ekspor HD, pratinjau dan simpan berkas JPEG 4096 × 4096 ke perangkat.
- Motion: masuk layar berjenjang 240ms, preview 260ms, respons tekan 110ms/lepas 190ms, pegas teredam dan graphicsLayer tanpa backdrop blur. Hormati pengurangan animasi sistem.

## Keandalan dan keamanan
- Draf laporan ditulis berurutan di background dengan retry dan penjaga snapshot terbaru; rumus produksi dan format pesan WA tetap dipertahankan.
- Pemilih foto sistem tersedia bila izin galeri ditolak, tanpa memerlukan akses seluruh koleksi.
- Offset paging MediaStore mengikuti jumlah baris sumber, bukan jumlah foto unik. Jalur decode membatasi metadata ekstrem dan piksel strip sementara.
- Ekspor menunjukkan progres, membersihkan file sementara, dan tidak mengirim foto otomatis. Pengguna memilih tujuan simpan sendiri.
- Pembaruan menerima tag native yang valid, nama aset yang cocok, HTTPS/host yang diperiksa sebelum tiap redirect, checksum SHA-256, paket & versi yang tepat, dan himpunan signer yang sama.
- FileProvider dibatasi pada direktori cache ekspor dan pembaruan. Release bertanda tangan produksi hanya pada tag native dengan secrets; debug memakai kunci debug, tanpa fallback keystore repo.

## Verifikasi / build
```sh
# JDK 17, Gradle 8.7, Android SDK 34
cd native
gradle :core-domain:test testDebugUnitTest --no-daemon
gradle :app:assembleDebug -PballerworksPreview=true --no-daemon
```

Preview memiliki application ID `id.ballerworks.native.preview`, nama BallerWorks Preview, dan data terpisah. Preview tidak mengganti instalasi produksi; build ini tidak ditandatangani kunci produksi dan tidak memakai kanal update produksi.
Rilis resmi tetap ID `id.ballerworks.native`. CI memverifikasi signature, package ID, tag/versionName, dan SHA sebelum publikasi. Jangan membuat tag sebelum QA selesai.

## Checklist QA perangkat
1. Instal preview di samping versi aktif; buka Laporan dan Grid Foto melalui menu dan dock.
2. Isi Sisa, Total, Counter; ubah Akhir Pekan, cek Rincian, salin atau buka WA, lalu periksa draft setelah aplikasi dibuka ulang.
3. Galeri dengan izin penuh, izin terbatas Android 14, dan pemilih sistem tanpa izin; pilih 1–10 foto, ganti satu foto, pan/pinch/rotasi, tata letak dan teks.
4. Ekspor JPEG 4096, simpan via pemilih dokumen, periksa dimensi hasil, kirim lewat chooser/WA.
5. Tema gelap & terang, ukuran 320–393dp, fontScale besar, mode reduced motion, tombol Back dan perangkat RAM rendah.
6. Uji updater dengan APK asli bertanda tangan yang tepat dan versi naik. Preview tidak boleh mencoba memasang produksi.

## Sky Glass 1.0.20 preview

Native Jetpack Compose port of the approved Sky Glass / Heritage preview, not a WebView wrapper. The report header and dock return to the v5.12 layout (Lihat Rincian above Kirim WA and Reset); two bottom editor tabs match v5.12, and native gallery access remains available from the menu and photo sheet. The shared palette supplies a slowly drifting light aurora, single-path translucent cards with a subtle rim, opaque dock, sapphire inputs and violet-to-blue large output values. The dark theme retains cyan/violet inputs and lime output hierarchy. Small report values remain solid for contrast; the displayed numeric result is never interpolated, only its visual emphasis animates. Reduced-motion setting is honored.

Build/install as a separate preview: `gradle :app:assembleDebug -PballerworksPreview=true` (application ID `id.ballerworks.native.preview`; version 1.0.20-preview; debug signature; does not replace production). GaleriNative, Android system photo-picker fallback, export 4096, draft storage, and production formula logic remain native and use the existing implementation. The preview app is a test build, not a production release.

Before release: verify real Android permission re-selection and photo access after background/process recreation; report draft persistence after process kill/rotation; cancel/retry a 10-image export at 4096 x 4096 on a low-memory device; check actual gallery, Save As and WA share on target devices; verify the production signing certificate.
