# BallerWorks v4.60 — snapshot source

Snapshot source aplikasi BallerWorks (paket `id.ballerworks.app`, versionCode 85 / versionName 4.20) untuk audit dan uji emulator. Rumus kalkulator dan Java tidak berubah dari v4.19.

## Isi snapshot

- `app/` — source Android: `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/ballerworks/app/` (MainActivity, GalleryActivity, ShareProvider, SelfTest), `app/src/main/assets/` (index.html, app-0.js–app-8.js, gridfoto.html, style.css, style-2.css, sw.js cache `ballerworks-shell-v102`, font Manrope/Sora/PJS terbundel lokal), `app/src/main/res/values/`, `app/build.gradle` (45/4.20).
- `build/manual/build-v460.sh` — skrip build manual (aapt2 + javac + d8 + zipalign + apksigner, assert badging 45/4.20).
- `BallerWorks-v4.60.apk` — APK hasil build di root repo (diunduh workflow emulator dari raw.githubusercontent).
- `.github/workflows/ballerworks-apk-test.yml` — workflow uji emulator (bukti ke branch `evidence/v4.60`).

## Perubahan v4.60 (uji HP Mas 18:15 WIB) di atas v4.23

Double touch jendela 600 ms/90px + toast Penuh/Pas + fallback ketuk bersih terjaga anti-dobel. Keluar Grid Foto hanya lewat panah Pilih Foto; panah editor/Hasil Akhir dan gestur kembali menuju Pilih Foto; ketuk sel kosong tidak berpindah. Numpad hapus di atas, + di bawahnya; entry tanpa + hapus tetap di atas. Bangun foto: JPEG 4096 kualitas 0,90; warm4096 editor dicabut atas perintah Mas (mulai di Hasil Akhir). Pola diperbanyak merata (persetujuan Mas 18:37): 2 foto +Besar+1/Besar Atas+1, 3 +3 Tumpuk, 4 +Besar+3/Besar Atas+3/1-2-1, 5 +2-3/Besar Atas+4, 6 +Besar+5/1-2-3, 7 +2-2-3/Besar Atas+6, 9 +2-3-4/Besar Atas+8, 10 +Besar+9; Kustom tetap. v4.60 (gas semua Mas 18:44): reset teks terinterupsi diselesaikan, double touch di atas teks men-toggle foto bawahnya, ikon mini 2-3 diperbaiki, label panah Pilih Foto, lostpointercapture hapus lastDownTap, status WA 'Membuka WhatsApp…' tidak overclaim. v4.60 (Mas 18:46-18:50): ikon launcher artwork 82% lebih kecil, render supersample HD semua densitas; splash A Cincin Cahaya pilihan Mas, gambar 1080x2340 drawable-nodpi sebagai windowBackground. v4.60 (gas semuanya Mas 18:51): pola favorit per jumlah, encode worker latar berantrean + fallback, tahan tukar 350ms, splash animasi fade, tombol balik urutan; bug hunt menemukan encode bersamaan bisa menukar hasil dan sudah diperbaiki antrean. v4.60: run #67 M15 gagal ekspor karena worker blob ditolak WebView file://; encode worker dimatikan di file://, jalur toBlob utama di APK. v4.60: run #68 M15 ketuk ganda menghasilkan 2 berkas karena ekspor kini cepat; jeda 4 detik sesudah Kirim WA sukses. v4.60: run #69 LULUS (M15 sembuh, HD 4096 terbukti emulator); tiga keterangan kalkulator disederhanakan atas kata Mas (peringatan Case/Counter Printing + dua keterangan Counter g), rumus tidak berubah (uji acak 200rb uraian + 50rb palet bersih).

## Riwayat v4.23

Performa 2: salinan kerja foto 1024->768, kanvas pratinjau maks 2048->1600 (cepat 900->720), margin decode ekspor 1.25->1.05, decode ekspor maks 2 paralel. Ekspor WA tetap 4096 dari blob asli per sel.
Bug hunt: warm4096 satu pemilik + token generasi + fallback build segar; lastDownTap dibersihkan saat pan/hold/cubit/batal; animasi reset terinterupsi diselesaikan; mutasi numpad sinkron render rAF tergabung; flush draft saat disembunyikan; cache foto awal aman thread; izin foto terbatas Android 14 diterima; cek batas galeri; anti ketuk ganda openGallery; sig cache tanpa selected; SW fallback v65.

## Riwayat v4.22

1. Ketuk dua kali foto dideteksi pada pointerdown kedua (<=400 ms, foto sama, <=70px) — deteksi ketuk-bersih lama gagal di HP (M-08).
2. Gambar WA 4096 dibangun di latar saat masuk Hasil Akhir (warm4096, tanda keadaan) dan dipakai ulang Kirim WA bila sama.
3. Numpad: efek ditekan dilukis sebelum render per digit (rAF), transisi melar kolom 600→280 ms, simpan draft debounce 400 ms (laporan Mas: masih terasa delay).
4. Keterangan "Membangun gambar 4096 × 4096…" di bawah tombol Kirim WA dihapus (perintah Mas).

## Riwayat v4.21/v4.20

1. Panel laci **mengikuti tema**: Terang tetap Putih Frost `rgba(255,255,255,.92)` teks `#0F1E35` ikon `#6D28D9`/`#EFEAFF`; Gelap kaca navy `rgba(15,30,53,.78)`, border `rgba(255,255,255,.14)`, teks `#F1F5F9`, ikon `#C4B5FD` di atas `rgba(124,58,237,.25)`, garis `rgba(255,255,255,.10)`, bayangan `0 18px 36px rgba(0,0,0,.45)`; blur `blur(8px) saturate(160%)` tetap; fallback solid mengikuti tema (`#0f1e35`/`#ffffff`).
2. Respons numpad dipercepat: angka + getar 8 ms terdaftar saat tombol **disentuh** (pointerdown), klik susulan diabaikan sekali (`padKlikDiabaikan`, dilepas 350 ms sesudah pointerup/pointercancel), jalur keyboard tetap; animasi efek tekan `.16s` → `.08s`, tahan lepas 60 ms dihilangkan, cahaya tepi diringankan dua lapis.

Performa 2 (decode foto seukuran tampilan) ditunda sebagai langkah tersendiri.

## Cara build

Dari direktori proyek Android (JDK 17 + Android SDK build-tools 34.0.0):

```bash
bash build/manual/build-v460.sh
```

Hasil: `build/manual/BallerWorks.apk`, terverifikasi apksigner v2/v3 + assert badging 45/4.20 di dalam skrip.

## Pengecualian snapshot

Tidak termasuk: `res/mipmap-*`, `res/drawable`, direktori `build/` (kecuali `build/manual/build-v460.sh`), `local.properties`, keystore/kredensial penandatanganan. Tidak ada rahasia di snapshot ini.

v4.60: GestureDetector.onDoubleTap native dikembalikan (jalur kemarin malam yang terbukti di HP Mas) + __toggleFitAt dengan penjaga bersama; setup format teks WA dibatalkan Mas.

v4.60: splash Cyan Orbit Lock native (SplashView) ikon saja; diagnostik double touch toast koordinat (video HP Mas v4.35 double touch belum bisa).
