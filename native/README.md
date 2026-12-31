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

## Workspace 1.0.21 preview

- Replace viewport-proportional report card height with intrinsic content layout. Report header has no card; form uses one quiet surface with focus/error-only field outlines; result uses one distinct glass surface with existing output palette.
- Measure scroll viewport above the dock/keypad; on short displays with standard font size use compact horizontal action row. Keep accessible status, draft, calculations, reset and WhatsApp confirmation unchanged.
- Rincian uses intrinsic table rows, muted dividers and a visually distinct Netto summary. Keep full detail and weekend logic.
- Menu sizes to content. Settings use grouped, consistent surfaces. Native photo gallery reduces thumbnail decoration, retains selection ordering and tray. Editor keeps the square native canvas and 4096 export, with contextual count and straightforward toolbar.
- Verify with native screenshots, short display scrolling, large fonts, keypad, native gallery/export and full unit tests. This is an independent debug preview, not a production release.
- Reflected glass adds one translucent surface, diffuse reflection and a single fine light rim. A restrained 900ms sheen runs once when a valid result appears or its summary opens; no repeated flash while typing, and system reduced motion disables the sheen.

### Aurora Glass Signature
- Floating glass action dock with one primary CTA, accessible secondary actions and 48dp touch targets. Compact layout remains a single row on short screens; natural scroll viewport avoids the dock and keypad.
- Netto Pres is the dominant typographic result, with tabular numbers and the same violet–blue light gradient; secondary results and labels are quieter. Status uses a restrained dot.
- The 900ms one-shot light sweep also illuminates the single glass edge in motion. No repeating highlight; no change to computed values.
- Photo editor prioritizes the native square canvas, context count and native export, with compact floating controls; sheet, tab and gallery navigation remain accessible.
- Editorial result layout follows reading order: Netto Pres and Counter Case labels aligned on one baseline, primary value followed by secondary metric, then the four unit counts. Tall display spacing is distributed between sections rather than creating empty card interiors.

### Refined glass direction
Remove the moving specular sweep after visual review. Preserve the soft aurora drift, static light reflection, single fine edge, theme palette, and existing interaction motion; no artificial light band on report values.

## 1.0.22 preview
- Refine the existing BallerWorks launcher mark without changing its design. Use the original high-resolution splash source and original alpha silhouette, full-bleed navy adaptive background, safe-area centered foreground, legacy circle/square fallbacks and Android 13 monochrome. Regenerate with `python tools/refine_launcher.py` (Pillow/NumPy/SciPy), source mask retained.
- No sweeping light flash. Preserve aurora and reflected glass.
- Native keypad has a wide zero, explicit Tutup and at least 48dp key height. The complete report output folds away during entry; the same compact live summary adapts to available report space or stays pinned to the keypad on short displays. The keypad surface floats on the original aurora without a separate backdrop layer.
- Floating keypad retains one glass card. Its surrounding margin is transparent, without a full-width backdrop or scrim. The adaptive summary on a short viewport stays within that glass card.
- Refined splash shares the new original-brand badge and aurora palette. 740ms one-pass entrance/dissolve (260ms static if reduced motion); no progress simulation, orbit, or repeated flash. Android's system splash stays empty to avoid duplicate icons.

## 1.0.24 preview — refined daily UI and reliability
- Keep the existing three-item navigation and report detail without an archive. Refined dark glass menu and low-noise export progress presentation follow the same theme tokens.
- Draft writer enqueues each changed snapshot promptly, coalesces bursts on one background worker, guards against stale sequence writes, and flushes on pause/stop. No main-thread disk commit.
- Grid Foto gives short selection feedback, preserves existing edits if re-selection fails, supports cancellation and explicit retry of the HD export, and keeps preview/export local.

## 1.0.25 preview — Aurora Studio Precision
- Grid Foto uses one contextual panel in place of the idle dock, with the header action switching between Simpan and Selesai. The existing native gallery, transforms, local export and report workflow remain intact.
- Studio theme tokens, compact icon tabs, unlabeled geometry thumbnails with accessibility names, grouped text size controls, nine-point alignment and subtle touch-only photo selection. Jarak and Sudut controls are available in their dedicated tabs rather than duplicated under Pola.
- The canvas follows the panel using the actual panel overlap; small screens retain vertical scrolling and the expanded panel. Reduced-motion preference remains supported.

### 1.0.26-preview — Facet Aurora Glass
- Grid Foto uses one anchored, measured Facet console with an independently scrollable five-tool rail and contextual editing controls. Canvas stays above, with native gestures, crop/fit, text, and HD export retained.
- Galeri Native uses two columns, a single horizontal selected-photo tray below the header, direct top action, and full-root folder/sort dialogs. Permission and media paging paths stay intact.
- Shared original 43 solid Facet glyphs; report calculation, draft persistence, launcher/splash and absence of report history unchanged.
