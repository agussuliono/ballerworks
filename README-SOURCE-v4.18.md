# BallerWorks — Source snapshot v4.18 (untuk audit independen)

Snapshot source aplikasi BallerWorks (paket `id.ballerworks.app`) pada keadaan
2026-12-08, sesudah semua perbaikan v4.18 di bawah. Disimpan di repo ini
supaya auditor independen (ChatGPT) bisa membaca diff aktual — audit
pra-build v4.18 sebelumnya NO-GO karena source tidak tersedia di repo.

## Status versi

- Manifest masih `versionCode 42 / versionName 4.17` — akan di-bump ke
  `43 / 4.18` saat build. Jadi snapshot ini = "v4.18" menurut isi source,
  bukan menurut manifest.
- APK v4.18 BELUM di-build dari snapshot ini.

## Yang berubah sejak v4.17 (APK terakhir, SHA e50e161b…)

- HD WhatsApp: `gridfoto.html` `shareWAPreview()` membangun
  `buildExportBlob("image/jpeg", 4096)` segar di jalur bridge APK maupun web;
  `buildExportBlob(type, px)` baru (kanvas sisi `px`, `setTransform` skala,
  JPEG q0.92 bila `px` diberi). `waCache` 2400 hanya untuk pratinjau.
- Kursor kolom pad dipindah ke akhir isi (`kursorKeAkhir`, 5 titik).
- Font Manrope dibundel lokal (`font-manrope.woff2`, OFL); Sora tetap fallback.
- M-07: self-test runtime tidak lagi membuang foto (gerbang grid kosong +
  tidak memuat, gerbang kedua sebelum ekspor sintetis, foto asli yang tiba
  selama tes dikumpulkan per iterasi + sisa tes dibatalkan).
- M-08: ketuk dua kali Penuh/Pas hanya lewat `noteTap` JS; `GestureDetector`
  native + `__toggleFitAt` dihapus.
- M-09: `origUrl` ditempel ke objek `File` sebelum `addFiles`, disalin saat
  record dibuat; interval berbasis indeks dihapus.
- Minor: m-06 (nilai balik bridge + fallback web), m-07 (`vibrateMs`),
  m-08 (`shareWADocument` dihapus), m-09-revoke (URL unduhan 60 dtk),
  m-10 (ukur teks Manrope), m-11 (kursor 2 titik + hapus cabang Escape mati),
  m-12 (galeri: cursor null = gagal, pulihkan album+sort, `modifiedCache`,
  `contentDescription "Foto N"`, kunci thumbnail memakai DATE_MODIFIED,
  cabang gagal tampil "error", pengaman `albums.get(0)`),
  m-14 (label bagian Palet), m-15 (font Grid Foto Manrope),
  m-16 (Kirim WA selalu JPEG), m-17 (tabindex Palet), m-18 (kotak ketuk
  judul ref8 disamakan dengan `baseY` gambar), m-19 (precache
  `gridfoto.html`, cache SW v60), m-20 (chooser WA kedua try/catch),
  m-13 (hapus kode mati: `loadSamples`/`makeSample`,
  `savedCopy`/`collectImageEntries`, handler `dblclick` mati,
  CSS `.tile .del`/`.sthumb`, `temps`/`srcByIdx` luar, SW fallback v35→v60).
- Dialog/sheet Unduh di `gridfoto.html` dihapus atas perintah pemilik
  (2026-12-08): Grid Foto APK kini hanya punya Kirim WA; tidak ada lagi
  jalur simpan/unduh di halaman itu. `exportImage` ikut dihapus.

## Yang TIDAK termasuk di snapshot ini

- `res/mipmap-*` + `res/drawable` (artwork launcher — tidak relevan buat audit).
- `build/` (skrip build manual + APK lama) dan `local.properties` (path SDK lokal).
- Tidak ada kredensial, keystore, atau API key di snapshot ini.

## Build

Build manual memakai JDK 17 + Android SDK (build-tools 34.0.0), skrip
`build/manual/build-v4XX.sh` (tidak termasuk di snapshot). Verifikasi lokal
snapshot ini: `node --check` semua JS + kedua blok `<script>` gridfoto.html
lulus; `javac` (dengan `android.jar` API 34) lulus.
