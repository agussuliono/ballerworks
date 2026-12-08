# BallerWorks v4.19 — snapshot source

Snapshot source aplikasi BallerWorks (paket `id.ballerworks.app`, versionCode 44 / versionName 4.19) untuk audit dan uji emulator. Rumus kalkulator tidak berubah dari v4.18.

## Isi snapshot

- `app/` — source Android: `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/ballerworks/app/` (MainActivity, GalleryActivity, ShareProvider, SelfTest), `app/src/main/assets/` (index.html, app-0.js–app-8.js, gridfoto.html, style.css, style-2.css, sw.js cache `ballerworks-shell-v61`, font Manrope/Sora/PJS terbundel lokal), `app/src/main/res/values/`, `app/build.gradle` (44/4.19).
- `build/manual/build-v419.sh` — skrip build manual (aapt2 + javac + d8 + zipalign + apksigner, assert badging 44/4.19).
- `BallerWorks-v4.19.apk` — APK hasil build di root repo (diunduh workflow emulator dari raw.githubusercontent).
- `.github/workflows/ballerworks-apk-test.yml` — workflow uji emulator (bukti ke branch `evidence/v4.19`).

## Lima perubahan v4.19 (disetujui Mas sesudah full preview)

1. Panel laci **Putih Frost** di kedua tema: latar `rgba(255,255,255,.92)`, border `rgba(255,255,255,.95)`, teks `#0F1E35`, ikon `#6D28D9` di atas `#EFEAFF`, garis `rgba(15,30,53,.09)`, bayangan `0 18px 36px rgba(15,30,53,.20)`; fallback tanpa backdrop-filter/reduced-transparency solid putih.
2. Efek tekan numpad gabungan: `scale(.92)` + cahaya tepi ungu/biru, latar ditekan Terang `rgba(255,255,255,.98)` / Gelap `rgba(255,255,255,.22)`, transisi `.16s`, reduced-motion `.01s`. Getar 8 ms tetap.
3. Efek tekan tombol utama (SIMPAN, Kirim WA kedua jalur, dock): `scale(.93)` + glow ungu + `brightness(1.07)`; item panel `scale(.98)` + latar ungu lembut tanpa glow.
4. Indikator sibuk Kirim WA bertahap nyata di kedua jalur (`gridfoto.html` + `app-8.js`): "Menyiapkan…" → "Membangun foto…" → "Membuka WA…" → "Selesai — WhatsApp terbuka" + status `role=status`; kunci sibuk M-15/`GF.waSibuk` dipertahankan, JPEG 4096 segar tetap.
5. Blur panel dikecilkan `blur(8px) saturate(160%)` (Performa 1).

Performa 2 (decode foto seukuran tampilan) ditunda sebagai langkah tersendiri.

## Cara build

Dari direktori proyek Android (JDK 17 + Android SDK build-tools 34.0.0):

```bash
bash build/manual/build-v419.sh
```

Hasil: `build/manual/BallerWorks.apk`, terverifikasi apksigner v2/v3 + assert badging 44/4.19 di dalam skrip.

## Pengecualian snapshot

Tidak termasuk: `res/mipmap-*`, `res/drawable`, direktori `build/` (kecuali `build/manual/build-v419.sh`), `local.properties`, keystore/kredensial penandatanganan. Tidak ada rahasia di snapshot ini.
