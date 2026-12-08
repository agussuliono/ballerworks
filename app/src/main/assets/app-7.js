
"use strict";
/* ---------- Peristiwa (delegasi) ---------- */
document.addEventListener("click", function (e) {
  var el = e.target && e.target.closest ? e.target.closest("[data-aksi]") : null;
  if (!el) return;
  var aksi = el.getAttribute("data-aksi");
  kunciKlikTerakhir = kunciFokusEl(el);
  if (aksi === "buka-pad") { bukaPad(el.getAttribute("data-grup"), Number(el.getAttribute("data-i"))); return; }
  if (aksi === "buka-pad-kolom") { bukaPadKolom(el.getAttribute("data-kolom")); return; }
  if (aksi === "pad-tekan") { if (e.detail > 0) return; tekanPad(el.getAttribute("data-tombol")); return; }
  if (aksi === "pad-panah") { pindahPad(Number(el.getAttribute("data-arah"))); return; }
  if (aksi === "editor") {
    var jenis = el.getAttribute("data-jenis");
    /* Membuka editor konteks MENUTUP numpad: dua editor tidak boleh
       aktif bersamaan — di HP numpad yang masih terbuka menutupi
       editor Mesin dan merebut sentuhan, salah satu sebab nama
       mesin terasa tidak bisa diganti (laporan Mas 2026-12-04).
       Editor kini TERSEMBUNYI di kartu seperti pil Shift (preview
       Mas 2026-12-04): ketukan membuka / menutupnya lewat state
       machine editor — kartu melar / menyusut slow smooth satu
       alur, isi bawah mengikuti menjaga jarak, tidak pernah
       bertumpukan. Ketuk ulang jenis yang sama menutup; ketuk
       jenis lain saat terbuka mengganti isi editor di tempat
       (tinggi ruangnya sama, tanpa animasi ulang); di tengah
       transisi ketukan membalik arah dari posisi aktual, dan
       ketuk jenis lain di tengah transisi menutup seketika lalu
       membuka yang baru. */
    S.pad = null;
    if (faseEditor === FASE_ED_MEMBUKA || faseEditor === FASE_ED_MENUTUP) {
      if (S.editorKonteks === jenis) { balikArahEditor(); return; }
      tutupEditorInstan();
    } else if (faseEditor === FASE_ED_TERBUKA) {
      if (S.editorKonteks === jenis) { simpanMesinTerakhir(); muatSaran(); mulaiTutupEditor(); return; }
      S.editorKonteks = jenis;
      render();
      var elGanti = document.getElementById(jenis === "mesin" ? "mesin" : "tanggal");
      if (elGanti) { elGanti.focus(); kursorKeAkhir(elGanti); }
      return;
    }
    /* Tinggi band ditangkap SEBELUM pil Shift ditutup seketika:
       bila band pil masih tampil (diam terbuka atau di tengah
       gerak), melar editor melanjutkan dari tinggi itu
       (serah-terima band), bukan dari awal. */
    var tinggiLain = tinggiBandAktual();
    tutupPilShiftInstan();
    S.editorKonteks = jenis;
    mulaiTransisiEditor("buka", tinggiLain);
    lepasJagaAnimShift();
    render();
    mulaiJagaAnimShift(DURASI_PIL_BUKA + 20);
    jadwalFokusEditor(transisiEditor.id);
    return;
  }
  if (aksi === "editor-tutup") {
    /* Selesai: simpan seperti biasa, lalu kartu MENYUSUT slow
       smooth kembali ringkas (mulaiTutupEditor) — bukan hilang
       seketika. Bila state machine tidak sedang memegang editor
       (keadaan tak terduga), tutup seketika seperti perilaku lama. */
    simpanMesinTerakhir(); muatSaran();
    if (editorAdaRuang()) { mulaiTutupEditor(); return; }
    S.editorKonteks = null; render(); return;
  }
  if (aksi === "hari-ini") { S.tanggal = tanggalHariIni(); S.tanggalManual = false; render(); return; }
  if (aksi === "buka-shift") {
    /* Ketuk teks "Shift N" di baris konteks: menggerakkan state
       machine pil Shift satu langkah — tertutup membuka, terbuka
       menutup, dan di tengah transisi (membuka / menutup) ketukan
       MEMBALIK arah dari posisi aktual isi bawah, bukan
       membatalkan ke keadaan diam yang salah. Membuka pil menutup
       numpad & editor konteks — satu editor dalam satu waktu,
       sama seperti jalur editor lain. */
    if (fasePilShift === FASE_PIL_MENUTUP || fasePilShift === FASE_PIL_MEMBUKA) { balikArahPilShift(); return; }
    if (fasePilShift === FASE_PIL_TERBUKA) { mulaiTutupPilShift(); return; }
    S.pad = null;
    /* Editor Tanggal / Mesin ditutup seketika lewat state
       machine-nya; melar pil melanjutkan dari KETERBUKAAN BAND
       editor yang terukur saat ini juga (serah-terima band):
       dari editor yang diam terbuka ruang band sudah penuh,
       jadi pil tinggal memainkan tahap munculnya (memudar
       masuk tanpa ruang bergerak); dari keadaan ringkas band
       membuka dari 0 lewat kedua tahapnya. */
    var tinggiEd = tinggiBandAktual();
    tutupEditorInstan();
    mulaiTransisiPilShift("buka", tinggiEd);
    lepasJagaAnimShift();
    render();
    /* Jaga jendela animasi buka (300ms): render async lain ditunda
       sampai kartu selesai melar supaya gerakannya tidak tersendat. */
    mulaiJagaAnimShift(DURASI_PIL_BUKA + 20);
    return;
  }
  if (aksi === "pilih-shift") {
    var shiftBaru = el.getAttribute("data-shift");
    var shiftBeda = shiftBaru !== S.shift;
    /* Catat posisi lama + cap waktu supaya renderHeader memainkan
       geseran pil slow smooth dari shift lama ke shift baru — dan
       melanjutkannya (bukan memotongnya) bila ada render lain di
       tengah jalan. Ketukan pada shift yang sudah aktif tidak
       memicu animasi geser. */
    if (shiftBeda) animShiftGerak = { dari: parseInt(S.shift, 10) - 1, mulai: performance.now() };
    S.shift = shiftBaru;
    /* Numpad ditutup seperti jalur editor lama: konteks berganti,
       kolom entry yang sedang diedit tidak lagi berlaku. */
    S.pad = null;
    tutupEditorInstan();
    /* Sesudah dipilih, pil MENUTUP dan header balik ringkas —
       tetapi TIDAK seketika: luncuran indikator (300ms) dan denyut
       tekan efek sentuh A dibiarkan selesai dulu, baru animasi
       tutup slow smooth dimulai (jadwalTutupPilShift). Memilih
       shift yang sudah aktif menutup lebih cepat (240ms) karena
       tidak ada luncuran yang ditunggu. Pil tetap MANUAL: jadwal
       ini hanya menutup tampilannya, shift tidak berpindah
       sendiri. Jadwal beridentitas: ketukan lain sesudah ini
       (mis. membuka lagi) mengganti jadwal ini tanpa sisa. */
    jadwalTutupPilShift(shiftBeda ? 310 : 240);
    muatSaran();
    /* Render pemasang luncuran berjalan lebih dulu, BARU penjaga
       dipasang: selama luncuran (300ms) + jeda + animasi tutup
       berjalan, render async dari muatSaran di atas (dan render
       lain) ditunda supaya tidak ada pembangunan ulang DOM di
       tengah gerakan — itulah yang membuat luncuran terasa
       patah-patah di HP. Penjaga dilepas oleh penyelesaian
       transisi tutup (selesaikanTransisiPilShift), yang
       sekaligus menjalankan render tertunda dengan keadaan
       terbaru. */
    lepasJagaAnimShift();
    render();
    mulaiJagaAnimShift(shiftBeda ? 690 : 620);
    return;
  }
  if (aksi === "ke-pengaturan" || aksi === "buka-laci") { /* Numpad ditutup di sini, bukan di pointerdown: ketukan pada tombol judul kini sampai sebagai klik utuh (lihat handler pointerdown), jadi satu ketukan menutup numpad DAN membuka laci. */ S.pad = null; tutupPilShiftInstan(); tutupEditorInstan(); S.laci = true; animBaru.laci = true; S.konfirmasiHapusSemua = false; render(); mulaiAnimLaci(); segarkan().then(function () { if (S.laci) render(); }); return; }
  if (aksi === "tutup-laci") { S.laci = false; S.bantuan = false; S.konfirmasiHapusSemua = false; render(); return; }
  if (aksi === "buka-setting") { S.laci = false; S.bantuan = false; S.konfirmasiHapusSemua = false; S.setting = true; animBaru.setting = true; render(); window.scrollTo({ top: 0 }); return; }
  if (aksi === "buka-grid") { /* Grid Foto dari panel samping (D2): numpad & band ditutup seperti jalur laci lain, lalu lapisan Grid Foto dibuka. Kolom-kolom Laporan di S tidak diubah sama sekali — draft tetap persis. */ S.pad = null; tutupPilShiftInstan(); tutupEditorInstan(); S.laci = false; S.bantuan = false; S.konfirmasiHapusSemua = false; if (window.AndroidBridge && typeof AndroidBridge.openGallery === "function") { try { AndroidBridge.clearInitialPhotos(); } catch (e) {} AndroidBridge.openGallery(); return; } if (window.AndroidBridge) { location.href = "gridfoto.html"; return; } S.gridFoto = true; render(); return; }
  if (aksi === "gf-tutup") { S.gridFoto = false; if (typeof GF !== "undefined") { GF.sheet = null; GF.sheetUnduh = false; } render(); window.scrollTo({ top: 0 }); return; }
  if (aksi === "tutup-setting") { S.setting = false; render(); return; }
  if (aksi === "akhir-pekan") {
    /* Numpad yang sedang terbuka pada kolom Ball/Press terkait ditutup
       dulu: kolomnya berpindah tempat mengikuti saklar ini. */
    if (S.pad !== null && (("grup" in S.pad && S.pad.grup === "total" && S.pad.i >= 2) || ("kolom" in S.pad && (S.pad.kolom === "ball" || S.pad.kolom === "press")))) S.pad = null;
    if (!S.akhirPekan) {
      /* DIAKTIFKAN: nilai Ball & Press Total Hasil saat ini PINDAH ke
         bawah menjadi Ball & Press Aktual. Ekspresi jumlah ("2+3")
         dijumlahkan dulu karena kolom Aktual hanya menerima angka
         biasa. Kolom atas dikosongkan — selama mode ini tampilannya
         memang terkunci 0 dan hitungannya memakai nilai Aktual. */
      S.ballAktualStr = bentukTotalEkspresi(S.total[2] || "");
      S.pressAktualStr = bentukTotalEkspresi(S.total[3] || "");
      S.total = [S.total[0] || "", S.total[1] || "", "", ""];
    } else {
      /* DINONAKTIFKAN: nilai Ball & Press Aktual PINDAH balik ke atas
         menjadi Ball & Press Total Hasil; kolom Aktual dikosongkan. */
      S.total = [S.total[0] || "", S.total[1] || "", S.ballAktualStr || "", S.pressAktualStr || ""];
      S.ballAktualStr = "";
      S.pressAktualStr = "";
    }
    S.akhirPekan = !S.akhirPekan;
    animBaru.pekan = true;
    render();
    return;
  }
  if (aksi === "tanggal-otomatis") {
    PENGATURAN.tanggalOtomatis = !PENGATURAN.tanggalOtomatis;
    simpanPengaturan();
    if (PENGATURAN.tanggalOtomatis) { S.tanggal = tanggalHariIni(); S.tanggalManual = false; }
    else { S.tanggalManual = true; }
    render();
    return;
  }
  if (aksi === "getar") {
    PENGATURAN.getar = !PENGATURAN.getar;
    simpanPengaturan();
    render();
    return;
  }
  if (aksi === "tema-gelap" || aksi === "tema-terang" || aksi === "tema-sistem") {
    /* Ganti tema langsung diterapkan di semua layar (tanpa restart):
       terapkanTema memasang data-tema, render memperbarui tombol aktif. */
    PENGATURAN.tema = aksi.slice(5);
    simpanPengaturan();
    terapkanTema();
    render();
    return;
  }
  if (aksi === "hapus-semua") { S.konfirmasiHapusSemua = true; render(); return; }
  if (aksi === "hapus-semua-batal") { S.konfirmasiHapusSemua = false; render(); return; }
  if (aksi === "hapus-semua-ya") {
    dbGantiSemua([]).then(function () {
      S.konfirmasiHapusSemua = false;
      S.info = "Semua laporan terhapus.";
      segarkan().then(function () { render(); });
    }).catch(function () { S.galat = "Gagal menghapus laporan, coba lagi."; render(); });
    return;
  }
  if (aksi === "ke-entry") { S.layar = "entry"; S.laci = false; S.setting = false; S.info = null; S.galat = null; render(); window.scrollTo({ top: 0 }); return; }
  if (aksi === "bantuan") { S.bantuan = true; animBaru.lembar = true; render(); return; }
  if (aksi === "bantuan-tutup") { S.bantuan = false; render(); return; }
  if (aksi === "pasang-aplikasi") {
    if (promptPasangTersedia) {
      var pp = promptPasangTersedia;
      promptPasangTersedia = null;
      S.pesanPasang = null;
      /* Prompt pasang bawaan browser (BeforeInstallPromptEvent) — bukan
         dialog window.prompt; dipanggil lewat alias terikat. */
      var tampilkanPromptPasang = pp.prompt.bind(pp);
      tampilkanPromptPasang();
      if (pp.userChoice) pp.userChoice.then(function () { render(); }, function () { render(); });
    } else {
      S.pesanPasang = "Tombol pasang otomatis belum disediakan browser ini. Buka link BallerWorks di Brave/Chrome, ketuk menu ⋮, lalu pilih Instal aplikasi atau Tambahkan ke Layar Utama.";
      render();
    }
    return;
  }
  if (aksi === "rincian-buka") { bukaRincian(); return; }
  if (aksi === "rincian-tutup") { tutupRincian(); return; }
  if (aksi === "kirim-wa") { klikKirimWA(); return; }
  if (aksi === "kirim-wa-batal") { S.konfirmasiWA = false; render(); return; }
  if (aksi === "kirim-wa-ya") { lakukanKirimWA(); return; }
  if (aksi === "reset-buka") { S.pad = null; S.konfirmasiReset = true; animBaru.lembar = true; render(); return; }
  if (aksi === "batal-ubah") { batalUbah(); return; }
  if (aksi === "reset-batal") { S.konfirmasiReset = false; render(); return; }
  if (aksi === "reset-ya") { lakukanReset(); return; }
});
document.addEventListener("input", function (e) {
  var el = e.target;
  if (!el || !el.getAttribute) return;
  var jenis = el.getAttribute("data-input");
  if (jenis === "tanggal") {
    S.tanggal = el.value;
    S.tanggalManual = el.value !== tanggalHariIni();
    /* Tanpa render penuh: pemilih tanggal bawaan tidak tertutup di
       tengah memilih; label meta diperbarui langsung di tempatnya. */
    var tombolTgl = document.querySelector('[data-aksi="editor"][data-jenis="tanggal"]');
    if (tombolTgl) tombolTgl.textContent = formatTanggalSingkat(S.tanggal);
    simpanDraft();
    return;
  }
  if (jenis === "mesin") {
    S.mesin = el.value;
    var tombolMesin = document.querySelector('[data-aksi="editor"][data-jenis="mesin"]');
    if (tombolMesin) tombolMesin.textContent = S.mesin.trim() || "Mesin";
    /* Simpan sebagai mesin terakhir PADA SAAT diketik juga, bukan
       hanya saat change/Enter/Selesai: bila aplikasi ditutup di
       tengah mengedit (change tidak sempat terkirim), nama mesin
       tidak hilang dan header tidak kembali ke placeholder. */
    simpanMesinTerakhir();
    simpanDraft();
    return;
  }
  if (jenis === "tol-bawah" || jenis === "tol-atas") {
    var tv = parseInt(el.value, 10);
    if (isFinite(tv)) {
      /* Validasi toleransi: bilangan bulat dalam rentang wajar, dan
         batas bawah tidak boleh melewati batas atas — nilai yang
         melewati batas lawannya ditahan tepat di batas itu, jadi
         rentang terbalik (yang membuat SEMUA hasil "Periksa") tidak
         pernah tersimpan. Kolom di layar ikut dikoreksi di tempat. */
      tv = Math.max(-100000, Math.min(100000, tv));
      if (jenis === "tol-bawah") {
        if (tv > PENGATURAN.tolAtas) tv = PENGATURAN.tolAtas;
        PENGATURAN.tolBawah = tv;
      } else {
        if (tv < PENGATURAN.tolBawah) tv = PENGATURAN.tolBawah;
        PENGATURAN.tolAtas = tv;
      }
      if (String(tv) !== el.value) el.value = String(tv);
      simpanPengaturan();
    }
    return;
  }
});
/* Penanda ketukan yang sedang menuju klik pada kontrol
   ber-data-aksi. pointerdown fase tangkap di document berjalan
   SEBELUM fokus berpindah dari kolom Mesin/Tanggal dan peristiwa
   change terkirim, jadi penanda ini sudah terpasang saat handler
   change di bawah memutuskan boleh tidaknya merender. Penanda
   direset pada klik berikutnya (fase tangkap, sebelum handler
   klik utama berjalan), pada pointercancel, dan pada ketikan
   papan tombol, jadi tidak pernah basi melewati satu ketukan. */
var ketukanAksiBerjalan = false;
document.addEventListener("pointerdown", function (e) {
  var t = e.target;
  ketukanAksiBerjalan = !!(t && t.closest && t.closest("[data-aksi]"));
}, true);
document.addEventListener("click", function () { ketukanAksiBerjalan = false; }, true);
document.addEventListener("pointercancel", function () { ketukanAksiBerjalan = false; }, true);
document.addEventListener("keydown", function () { ketukanAksiBerjalan = false; }, true);
document.addEventListener("change", function (e) {
  var el = e.target;
  if (!el || !el.getAttribute) return;
  if (el.getAttribute("data-input") === "mesin") {
    simpanMesinTerakhir();
    muatSaran();
    /* Render DILEWATI bila ketukan pada kontrol ber-data-aksi
       sedang menuju klik: render di sini membangun ulang DOM di
       antara pointerdown dan klik, elemen yang diketuk hancur
       sebelum kliknya tiba, dan ketukan pertama pada Selesai /
       Tanggal / Shift sesudah mengetik nama mesin hilang — hanya
       menutup keyboard tanpa menjalankan aksinya (sisa risiko
       editor, temuan deteksi bug 2026-12-04). Handler klik kontrol
       yang diketuk merender sendiri sesudah aksinya berjalan, dan
       muatSaran di atas tetap memuat saran seperti biasa. */
    if (!ketukanAksiBerjalan) render();
    return;
  }
  if (el.getAttribute("data-input") === "tanggal") { if (!ketukanAksiBerjalan) render(); }
});
document.addEventListener("keydown", function (e) {
  if (e.key === "Escape") {
    if (S.gridFoto) { if (typeof GF !== "undefined" && GF.sheetUnduh) { GF.sheetUnduh = false; gfSinkronView(); } else if (typeof GF !== "undefined" && GF.sheet) { gfTutupSheet(); } else { S.gridFoto = false; render(); } return; }
    if (pilShiftAdaRuang()) { mulaiTutupPilShift(); return; }
    if (editorAdaRuang()) { simpanMesinTerakhir(); muatSaran(); mulaiTutupEditor(); return; }
    if (S.setting) { S.setting = false; render(); return; }
    if (S.bantuan) { S.bantuan = false; render(); return; }
    if (S.rincian || S.konfirmasiReset || S.konfirmasiWA) {
      S.konfirmasiReset = false; S.konfirmasiWA = false;
      /* Rincian ditutup lewat Transisi A (pudar keluar); lembar
         konfirmasi di atasnya tetap tertutup seketika. */
      if (S.rincian) { tutupRincian(); } else { render(); }
      return;
    }
    if (S.laci) { S.laci = false; S.bantuan = false; S.konfirmasiHapusSemua = false; render(); }
    /* Numpad ditutup Escape juga (perbaikan risiko fokus
       2026-12-04): selama ini Escape tidak menyentuh numpad sama
       sekali, jadi pengguna keyboard tidak punya jalan keluar
       selain menghabiskan panah atau menyentuh area kosong.
       Cabangnya PALING AKHIR: lapisan di atasnya (pil, editor,
       dialog, laci) memang tidak pernah terbuka bersamaan dengan
       numpad — membukanya selalu menutup numpad lebih dulu —
       tetapi urutan ini menjaga Escape selalu menutup lapisan
       yang paling atas lebih dulu. selesaiPad mengembalikan
       fokus ke kolom asal, sama seperti penutupan jalur lain. */
    if (S.pad !== null) { selesaiPad(); }
    return;
  }
  if (e.key === "Enter") {
    var el2 = document.activeElement;
    if (el2 && el2.id === "mesin") { simpanMesinTerakhir(); muatSaran(); if (editorAdaRuang()) mulaiTutupEditor(); else { S.editorKonteks = null; render(); } }
  }
});
/* Aktivasi keyboard untuk kolom angka baca-saja (perbaikan risiko
   fokus 2026-12-04): kolom Sisa Awal / Total Hasil / Counter /
   Aktual adalah <input readonly> pembuka numpad — ketukan membukanya
   lewat handler klik, tetapi Enter / Spasi pada kolom yang sedang
   terfokus tidak melakukan apa-apa (readonly tidak menerima
   ketikan dan tidak ada form yang dikirim), jadi numpad tidak
   terjangkau keyboard sama sekali. Enter / Spasi kini menjalankan
   jalur buka yang PERSIS sama dengan ketukan (bukaPad /
   bukaPadKolom, termasuk penjaga kolom terkunci di dalamnya).
   Hanya input ber-data-kolom-pad yang disentuh; tombol dan kolom
   lain mempertahankan perilaku Enter / Spasi bawaannya. */
document.addEventListener("keydown", function (e) {
  if (e.key !== "Enter" && e.key !== " " && e.key !== "Spacebar") return;
  var elPad = e.target;
  if (!elPad || !elPad.getAttribute) return;
  if (elPad.tagName !== "INPUT" || !elPad.hasAttribute("data-kolom-pad") || !elPad.readOnly) return;
  var aksiPad = elPad.getAttribute("data-aksi");
  if (aksiPad === "buka-pad") {
    e.preventDefault();
    bukaPad(elPad.getAttribute("data-grup"), Number(elPad.getAttribute("data-i")));
  } else if (aksiPad === "buka-pad-kolom") {
    e.preventDefault();
    bukaPadKolom(elPad.getAttribute("data-kolom"));
  }
});
/* Sesudah animasi buka laci selesai, lepas kelas animasinya: hanya
   will-change yang dilepas. Tampilan TIDAK berubah sama sekali saat
   kelas lepas — permukaan panel saat diam adalah permukaan yang sama
   dengan selama bergerak (kelas animasi tidak menyentuh properti
   gambar apa pun), dan blur latar bernilai sama dengan atau tanpa
   kelas animasinya. Posisi akhir tidak berubah karena transform
   akhir animasi sama dengan keadaan tanpa animasi. */
document.addEventListener("animationend", function (e) {
  var t = e.target;
  if (!t || !t.classList) return;
  if (t.id === "panel-laci") { t.classList.remove("anim-laci"); akhiriAnimLaci(); }
  else if (t.classList.contains("anim-laci-latar")) t.classList.remove("anim-laci-latar");
});
/* Geser panel laci ke kiri untuk menutup: sentuhan yang mulai di dalam
   panel, bergerak >56px ke kiri dengan gerak tegak kecil, menutup laci.
   Ketukan biasa dan gulir tegak di dalam panel tidak terpengaruh. */
var laciSentuhRef = null;
document.addEventListener("touchstart", function (e) {
  laciSentuhRef = null;
  if (!S.laci || !e.touches || e.touches.length !== 1) return;
  var panel = document.getElementById("panel-laci");
  if (!panel || !panel.contains(e.target)) return;
  laciSentuhRef = { x: e.touches[0].clientX, y: e.touches[0].clientY };
}, { passive: true });
document.addEventListener("touchend", function (e) {
  if (!laciSentuhRef || !S.laci) { laciSentuhRef = null; return; }
  var t = e.changedTouches && e.changedTouches[0];
  var awal = laciSentuhRef;
  laciSentuhRef = null;
  if (!t) return;
  if (awal.x - t.clientX > 56 && Math.abs(t.clientY - awal.y) < 48) {
    S.laci = false;
    S.bantuan = false;
    S.konfirmasiHapusSemua = false;
    render();
  }
}, { passive: true });
/* Hambatan di tepi geser: rentang gulir asli tetap ±4px
   (geser-mini), tetapi saat jari menarik melewati batas atas/bawah,
   isi ikut bergeser dengan hambatan (rubber-band) lalu kembali ke
   titik nol membal seperti pegas lembut — pilihan A Mas 2026-12-05
   untuk gerak DI DALAM halaman utama & Rincian (bukan transisi
   pindah antar keduanya): kurva lepasnya cubic-bezier pegas dengan
   SATU ayunan kecil melewati titik nol lalu menetap, jadi isi
   terasa kenyal saat berhenti, bukan berhenti kaku. Besaran
   ayunannya mengikuti jauhnya tarikan (maks ±22px), jadi tarikan
   kecil membalnya pun kecil. Elastisitasnya ditambah atas
   pilihan Mas 2026-12-05: tarikan lebih memberi (faktor 0,42)
   dan kurva lepasnya lebih membal (ordinat 1,9) dengan durasi
   lebih panjang (300ms) supaya redanya tetap landai. Hanya transform yang diubah,
   transisi dibersihkan sesudah gerakan selesai, dan efek mati
   total pada prefers-reduced-motion. Tidak aktif saat
   numpad/lembar terbuka atau saat gagang Reset diseret. */
var pantulRef = { aktif: false, t: null, yAkhir: 0, lebih: 0, timer: 0 };
var gerakDikurangi = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
function targetPantul(e) {
  if (gerakDikurangi) return null;
  /* Grid Foto terbuka: pantul pegas halaman Laporan tidak berlaku —
     sentuhan di lapisan Grid Foto tidak boleh menggerakkan isi
     Laporan di belakangnya atau menahan gulir daftar fotonya. */
  if (S.gridFoto) return null;
  if (S.rincian) {
    var rs = document.getElementById("rincian-scroll");
    var isi = document.getElementById("rincian-isi");
    if (rs && isi && rs.contains(e.target)) return { gulir: rs, el: isi, win: false };
    return null;
  }
  if (S.layar !== "entry" || S.pad !== null || S.konfirmasiReset || S.konfirmasiWA || S.bantuan || S.laci || S.setting) return null;
  var w = document.getElementById("wadah-scroll");
  if (!w) return null;
  return { gulir: null, el: w, win: true };
}
function posisiPantul(t) {
  if (t.win) {
    return { y: window.scrollY || 0, maks: Math.max(0, document.documentElement.scrollHeight - window.innerHeight) };
  }
  return { y: t.gulir.scrollTop, maks: Math.max(0, t.gulir.scrollHeight - t.gulir.clientHeight) };
}
function terapkanPantul() {
  var t = pantulRef.t;
  if (!t || !t.el) return;
  var geser = Math.max(-22, Math.min(22, pantulRef.lebih * 0.42));
  t.el.style.transform = geser === 0 ? "" : "translateY(" + geser.toFixed(1) + "px)";
}
function lepasPantul() {
  var t = pantulRef.t;
  pantulRef.aktif = false;
  pantulRef.lebih = 0;
  if (!t || !t.el) return;
  var el = t.el;
  /* Pegas lembut A + elastisitas (pilihan Mas 2026-12-05):
     kurva dengan ordinat kontrol 1,9 membuat nilai transform
     MELEWATI titik nol lebih jauh (ayunan balik sekitar
     seperlima jarak lepas, sebanding jarak tarik) lalu menetap
     tepat di nol — membalnya kini terasa, bukan sekadar
     menyentuh nol. Durasi 300ms memberi ruang ayunan terbaca
     dan reda yang landai tanpa terasa lambat; timer pembersih
     menunggu sesudahnya supaya transisi tidak dipotong di
     tengah ayunan. */
  el.style.transition = "transform 300ms cubic-bezier(0.34, 1.9, 0.64, 1)";
  el.style.transform = "translateY(0px)";
  if (pantulRef.timer) clearTimeout(pantulRef.timer);
  pantulRef.timer = setTimeout(function () {
    el.style.transition = "";
    el.style.transform = "";
  }, 760);
  pantulRef.t = null;
}
document.addEventListener("touchstart", function (e) {
  if (e.touches.length !== 1) { pantulRef.aktif = false; return; }
  var t = targetPantul(e);
  pantulRef.t = t;
  pantulRef.aktif = !!t;
  pantulRef.yAkhir = e.touches[0].clientY;
  pantulRef.lebih = 0;
  if (t && pantulRef.timer) { clearTimeout(pantulRef.timer); t.el.style.transition = ""; }
}, { passive: true });
document.addEventListener("touchmove", function (e) {
  if (!pantulRef.aktif || e.touches.length !== 1) return;
  var t = pantulRef.t;
  if (!t || !t.el) { pantulRef.aktif = false; return; }
  var y = e.touches[0].clientY;
  var d = y - pantulRef.yAkhir;
  pantulRef.yAkhir = y;
  if (d === 0) return;
  var p = posisiPantul(t);
  if (pantulRef.lebih !== 0) {
    /* Sedang memantul: gerakan kembali ke rentang dipakai melunasi
       kelebihan dulu sebelum gulir asli bergerak lagi. */
    var sisa = pantulRef.lebih + d;
    if ((pantulRef.lebih > 0 && sisa <= 0) || (pantulRef.lebih < 0 && sisa >= 0)) {
      pantulRef.lebih = 0;
      terapkanPantul();
      return;
    }
    pantulRef.lebih = sisa;
    e.preventDefault();
    terapkanPantul();
    return;
  }
  if ((p.y <= 0 && d > 0) || (p.y >= p.maks - 0.5 && d < 0)) {
    pantulRef.lebih = d;
    e.preventDefault();
    terapkanPantul();
  }
}, { passive: false });
document.addEventListener("touchend", lepasPantul, { passive: true });
document.addEventListener("touchcancel", lepasPantul, { passive: true });
/* Sentuh di luar kolom entry menutup numpad (cermin App.tsx). */
document.addEventListener("pointerdown", function (e) {
  if (S.pad === null) return;
  var t = e.target;
  if (!(t instanceof Node)) return;
  var panel = document.getElementById("panel-pad");
  if (panel && panel.contains(t)) return;
  if (t instanceof Element && t.closest("[data-kolom-pad]")) return;
  /* Sentuhan pada KONTROL apa pun (tombol ber-data-aksi, input,
     select, textarea) TIDAK menutup numpad di sini. Menutup di sini
     memanggil render() yang membangun ulang DOM sebelum peristiwa
     klik tiba, sehingga elemen yang disentuh hancur dan kliknya
     hilang: ketukan pertama hanya menutup numpad dan aksi tombolnya
     baru jalan pada ketukan kedua (dulu terlihat pada tombol editor
     konteks — screenshot Mas 2026-12-04 — dan berlaku sama untuk
     saklar Akhir Pekan dan tombol judul pembuka menu; temuan
     deteksi bug 2026-12-04). Handler klik yang menerima ketukan
     itulah yang menutup / mengelola numpad sesuai keperluannya:
     editor, Reset, dan Kirim WA menutupnya sendiri, saklar Akhir
     Pekan menutupnya untuk kolom Ball/Press terkait, dan tombol
     judul menutupnya saat membuka laci (lihat handler buka-laci). */
  if (t instanceof Element && t.closest("[data-aksi], input, select, textarea")) return;
  selesaiPad();
}, true);
/* Efek tekan numpad v4.19 (gabungan mengecil + cahaya tepi):
   listener delegasi PASIF di document — panel numpad dibangun ulang
   render(), jadi listener tidak bisa menempel di kontainernya.
   Hanya menambah/melepas kelas visual; tidak preventDefault, tidak
   menyentuh logika entry/getar/kursor sama sekali. Kelas dilepas
   60 ms sesudah pointerup supaya efek sempat terbaca pada ketukan
   cepat, dan langsung dilepas saat jari keluar tombol / batal. */
function tombolPadDari(e) {
  var t = e.target;
  if (!(t instanceof Element)) return null;
  var b = t.closest("#panel-pad button");
  return b || null;
}
document.addEventListener("pointerdown", function (e) {
  var b = tombolPadDari(e);
  if (!b) return;
  b.classList.add("pad-ditekan");
  /* v4.20 respons numpad (laporan Mas: kurang cepat): angka + getar
     terdaftar saat tombol DISENTUH, bukan saat jari diangkat.
     v4.21 (temuan audit M-21): klik susulan ketukan yang sama
     diabaikan lewat e.detail > 0 pada handler klik — tanpa token
     state global, jadi multi-sentuh tidak menggandakan angka,
     tahan lama tetap satu angka, dan klik keyboard/assistive
     (detail 0, tanpa pointerdown) tetap bekerja. Panel numpad
     tidak dibangun ulang renderLokalPad, kelas ditekan bertahan. */
  if (b.getAttribute("data-aksi") === "pad-tekan") {
    /* v4.22 (laporan Mas: numpad masih terasa delay): efek ditekan
       dilukis dulu satu frame, baru angka + render panel jalan —
       render lokal per digit tidak lagi menahan lukisan tombolnya.
       Urutan ketukan cepat tetap terjaga (rAF berurutan). */
    tekanPad(b.getAttribute("data-tombol")); /* v4.23: mutasi sinkron, render ditunda di tekanPad */
  }
}, { passive: true });
document.addEventListener("pointerup", function (e) {
  var b = tombolPadDari(e);
  if (b) b.classList.remove("pad-ditekan");
}, { passive: true });
document.addEventListener("pointerout", function (e) {
  var b = tombolPadDari(e);
  if (!b) return;
  if (e.relatedTarget instanceof Node && b.contains(e.relatedTarget)) return;
  b.classList.remove("pad-ditekan");
}, { passive: true });
document.addEventListener("pointercancel", function (e) {
  var b = tombolPadDari(e);
  if (b) b.classList.remove("pad-ditekan");
}, { passive: true });
/* v4.23 bug hunt: flush draft debounce saat disembunyikan/ditutup. */
function flushDraftPad() {
  if (window._draftTimerPad) { clearTimeout(window._draftTimerPad); window._draftTimerPad = null; simpanDraft(); }
}
document.addEventListener("visibilitychange", function () { if (document.hidden) flushDraftPad(); });
window.addEventListener("pagehide", flushDraftPad);
/* Keypad bawaan terbuka -> tutup numpad aplikasi (cermin App.tsx). */
if (window.visualViewport) {
  var vv = window.visualViewport;
  var cekKb = function () {
    var terbuka = window.innerHeight - vv.height > 120;
    if (terbuka !== S.kbTerbuka) {
      S.kbTerbuka = terbuka;
      if (terbuka && S.pad !== null) { S.pad = null; }
      /* Saat editor Mesin/Tanggal terbuka, JANGAN render di sini:
         keyboard yang muncul memicu handler ini, dan render
         membangun ulang DOM — elemen input yang sedang difokuskan
         hancur, keyboard tertutup, dan nama mesin tidak bisa
         diganti (laporan Mas 2026-12-04). Render jalan lagi normal
         sesudah editor ditutup. */
      /* Grid Foto terbuka: render di sini membangun ulang DOM dan
         menghancurkan kolom teks Grid Foto yang sedang difokuskan
         (judul teks / kolom kustom) — lewati selama lapisannya
         terbuka, sama seperti pengecualian editor Mesin/Tanggal. */
      if (S.layar === "entry" && S.editorKonteks === null && !S.gridFoto) render();
    }
  };
  vv.addEventListener("resize", cekKb);
}
/* Tanggal otomatis mengikuti hari ini WIB (cermin App.tsx).
   Polling BERHENTI saat aplikasi tidak aktif / tidak terlihat
   (perbaikan performa 2026-12-04): tidak ada yang bisa berubah
   saat halaman tersembunyi, dan pemeriksaan tanggalnya sudah
   dipicu ulang oleh handler visibilitychange tepat saat
   aplikasi kembali terlihat — jadi interval ini hanya bekerja
   selama aplikasi benar-benar dipakai. */
setInterval(function () {
  if (document.hidden) return;
  if (S.tanggalManual || !PENGATURAN.tanggalOtomatis) return;
  var ini = tanggalHariIni();
  if (S.tanggal !== ini) { S.tanggal = ini; if (S.layar === "entry") render(); }
}, 30000);
document.addEventListener("visibilitychange", function () {
  if (document.visibilityState !== "visible") return;
  /* Kembali terlihat: pulihkan blur lebih dulu (timer pelepas
     kelas gerak bisa tertahan selama halaman tersembunyi). */
  sinkronBlurPulih();
  if (!S.tanggalManual && PENGATURAN.tanggalOtomatis) {
    var ini = tanggalHariIni();
    if (S.tanggal !== ini) { S.tanggal = ini; if (S.layar === "entry") render(); }
  }
});
/* Banner tersimpan hilang begitu isi form berubah (cermin App.tsx).
   Sama seperti polling tanggal: berhenti saat tidak terlihat —
   isi form tidak bisa berubah saat halaman tersembunyi, dan
   sidik terakhir tetap tersimpan untuk dibandingkan pada
   pemeriksaan pertama sesudah kembali terlihat. */
var sidikFormTerakhir = "";
setInterval(function () {
  if (document.hidden) return;
  var sidik = [S.tanggal, S.shift, S.mesin, S.catatan, S.sisa.join("|"), S.total.join("|"), S.counterPrintingStr].join("~");
  if (sidikFormTerakhir && sidik !== sidikFormTerakhir && S.baruTersimpan) {
    S.baruTersimpan = null;
    render();
  }
  if (sidikFormTerakhir && sidik !== sidikFormTerakhir && S.galatSimpan) {
    S.galatSimpan = null;
    render();
  }
  sidikFormTerakhir = sidik;
}, 400);

/* ---------- Fokus dialog: akses keyboard & pembaca layar ----------
   Lembar/dialog (Rincian, Menu, Pengaturan, konfirmasi Reset & WA)
   dinyatakan role dialog/alertdialog + aria-modal, tetapi tanpa
   pengelolaan fokus janji modal itu kosong: render() membangun
   ulang DOM sehingga fokus jatuh ke <body>, dan Tab berkeliling ke
   halaman di belakang dialog (temuan deteksi bug 2026-12-04).
   Pengelola ini: (1) memindahkan fokus ke dalam dialog saat dialog
   terbuka — untuk alertdialog ke tombol Batal sebagai pilihan
   aman; (2) menahan Tab tetap berputar di dalam dialog teratas;
   (3) mengembalikan fokus ke tombol pembuka saat dialog ditutup. */
var dialogKunciAktif = null;
var pemanggilDialogKunci = null;
var fokusDalamDialogKunci = null;
/* Kunci kontrol ber-data-aksi terakhir yang diklik: cadangan
   pencatat tombol pembuka dialog bila elemen itu tidak sedang
   memegang fokus saat render() berjalan (tidak semua browser
   memindahkan fokus ke tombol saat disentuh). Diisi handler klik. */
var kunciKlikTerakhir = null;
function kunciFokusEl(el) {
  if (!el || !el.getAttribute) return null;
  if (el.id) return "id:" + el.id;
  var aksi = el.getAttribute("data-aksi");
  if (!aksi) return null;
  return "aksi:" + aksi + "|" + (el.getAttribute("data-jenis") || "") + "|" +
    (el.getAttribute("data-kolom") || "") + "|" + (el.getAttribute("data-grup") || "") + "|" +
    (el.getAttribute("data-i") || "") + "|" + (el.getAttribute("data-shift") || "");
}
function cariElKunciFokus(kunci, akar) {
  if (!kunci) return null;
  if (kunci.indexOf("id:") === 0) {
    var byId = document.getElementById(kunci.slice(3));
    return byId && (!akar || akar.contains(byId)) ? byId : null;
  }
  var els = (akar || document).querySelectorAll('[data-aksi="' + kunci.split("|")[0].slice(5) + '"]');
  var cadangan = null;
  for (var i = 0; i < els.length; i++) {
    /* Tombol latar penutup selebar layar tidak pernah jadi tujuan. */
    if (els[i].classList && els[i].classList.contains("inset-0")) continue;
    if (cadangan === null) cadangan = els[i];
    if (kunciFokusEl(els[i]) === kunci) return els[i];
  }
  return cadangan;
}
function dialogTeratasEl() {
  var ds = document.querySelectorAll('[role="dialog"], [role="alertdialog"]');
  return ds.length ? ds[ds.length - 1] : null;
}
function elemenFokusDialog(dlg) {
  var semua = dlg.querySelectorAll('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
  var daftar = [];
  for (var i = 0; i < semua.length; i++) {
    if (semua[i].disabled) continue;
    if (semua[i].classList && semua[i].classList.contains("inset-0")) continue;
    daftar.push(semua[i]);
  }
  return daftar;
}
function fokusAwalDialog(dlg, daftar) {
  if (!daftar.length) return null;
  if (dlg.getAttribute("role") === "alertdialog") {
    for (var i = 0; i < daftar.length; i++) {
      var a = daftar[i].getAttribute("data-aksi") || "";
      if (a.slice(-6) === "-batal") return daftar[i];
    }
  }
  return daftar[0];
}
/* Pemulihan fokus UMUM sesudah render penuh (perbaikan risiko
   fokus, temuan uji regresi 2026-12-04): render() membangun ulang
   DOM, jadi elemen yang sedang difokuskan hancur dan fokus jatuh
   ke <body> — sebelum ini hanya kolom Mesin/Tanggal dan dialog
   yang dijaga, sehingga fokus keyboard hilang sesudah hampir
   semua render lain, termasuk sesudah editor Tanggal/Mesin dan
   pil Shift menutup. Urutan pemulihan di sini:
   (1) kunci kembali band (fokusKembaliKunci) yang dicatat jalur
   penutup editor / pil — fokus kembali ke tombol konteks
   pemanggilnya; (2) kunci stabil elemen yang difokuskan sebelum
   render (kunciFokusAwal dari render()) — elemen yang sama
   difokuskan lagi di DOM baru. Hanya berjalan bila fokus memang
   sudah jatuh ke <body>: fokus yang masih hidup (mis. kolom
   Mesin yang baru dipulihkan render(), atau fokus di dalam
   dialog) tidak pernah direbut. Dialog punya pengelolanya
   sendiri (kelolaFokusDialog) dan didahulukan dengan mundur
   dari sini bila ada dialog di DOM baru. */
/* Kursor ke AKHIR isi input sesudah fokus dipulihkan (permintaan Mas
   2026-12-08: garis di kiri angka 36 pindah ke kanan): input yang
   baru dibuat ulang DOM-nya selalu mulai dengan kursor di posisi 0.
   Hanya untuk input teks; tombol / elemen lain tidak disentuh. */
function kursorKeAkhir(el) {
  try {
    if (!el || el.tagName !== "INPUT") return;
    var t = (el.getAttribute("type") || "text").toLowerCase();
    if (t !== "text" && t !== "search" && t !== "tel" && t !== "url") return;
    var n = (el.value || "").length;
    if (typeof el.setSelectionRange === "function") el.setSelectionRange(n, n);
  } catch (e) { /* abaikan */ }
}
function pulihkanFokusUmum(kunciFokusAwal) {
  var kunciKembali = fokusKembaliKunci;
  fokusKembaliKunci = null;
  if (dialogTeratasEl()) return;
  var aktif = document.activeElement;
  if (aktif && aktif !== document.body && aktif !== document.documentElement) return;
  if (kunciKembali) {
    var kePemanggil = cariElKunciFokus(kunciKembali);
    if (kePemanggil) { kePemanggil.focus({ preventScroll: true }); kursorKeAkhir(kePemanggil); return; }
  }
  if (!kunciFokusAwal) return;
  var elSama = cariElKunciFokus(kunciFokusAwal);
  if (elSama) { elSama.focus({ preventScroll: true }); kursorKeAkhir(elSama); }
}
function kelolaFokusDialog(kunciPembuka) {
  var dlg = dialogTeratasEl();
  var kunci = dlg ? (dlg.getAttribute("aria-label") || "dialog") : null;
  if (kunci !== dialogKunciAktif) {
    var sebelumnya = dialogKunciAktif;
    dialogKunciAktif = kunci;
    fokusDalamDialogKunci = null;
    if (dlg) {
      /* Dialog baru terbuka (atau berganti dialog): pembuka hanya
         dicatat saat datang dari keadaan tanpa dialog, supaya
         rantai Menu -> Pengaturan tetap mengembalikan fokus ke
         tombol judul awal, bukan ke tombol di dalam Menu. */
      if (sebelumnya === null) pemanggilDialogKunci = kunciPembuka || kunciKlikTerakhir || null;
      var target = fokusAwalDialog(dlg, elemenFokusDialog(dlg));
      if (target) { target.focus({ preventScroll: true }); fokusDalamDialogKunci = kunciFokusEl(target); }
    } else if (sebelumnya !== null) {
      var pemanggil = pemanggilDialogKunci ? cariElKunciFokus(pemanggilDialogKunci) : null;
      pemanggilDialogKunci = null;
      if (pemanggil) pemanggil.focus({ preventScroll: true });
    }
    return;
  }
  if (!dlg) return;
  /* Dialog yang sama sesudah render ulang: DOM lama hancur dan
     fokus bisa jatuh ke <body>; kembalikan ke elemen terakhir yang
     difokuskan di dalam dialog ini. */
  var aktif = document.activeElement;
  if (aktif && dlg.contains(aktif)) return;
  var el = fokusDalamDialogKunci ? cariElKunciFokus(fokusDalamDialogKunci, dlg) : null;
  var tujuan = el || fokusAwalDialog(dlg, elemenFokusDialog(dlg));
  if (tujuan) tujuan.focus({ preventScroll: true });
}
document.addEventListener("focusin", function (e) {
  var dlg = dialogTeratasEl();
  if (dlg && e.target && dlg.contains(e.target)) {
    var k = kunciFokusEl(e.target);
    if (k) fokusDalamDialogKunci = k;
  }
});
/* Tab tidak keluar dari dialog teratas (jebakan fokus modal). */
document.addEventListener("keydown", function (e) {
  if (e.key !== "Tab") return;
  var dlg = dialogTeratasEl();
  if (!dlg) return;
  var daftar = elemenFokusDialog(dlg);
  if (!daftar.length) return;
  var idx = daftar.indexOf(document.activeElement);
  if (e.shiftKey) {
    if (idx <= 0) { e.preventDefault(); daftar[daftar.length - 1].focus(); }
  } else if (idx === -1 || idx === daftar.length - 1) {
    e.preventDefault();
    daftar[0].focus();
  }
});

/* ---------- Muat awal ---------- */
/* Pengaman kembali-ke-depan untuk transisi pil Shift: WebView HP
   menahan timer saat aplikasi di latar, jadi timer penyelesaian
   transisi bisa tertunda lama sesudah animasinya sendiri berhenti
   di keadaan akhir tahapnya. Begitu halaman terlihat / terfokus
   lagi, transisi yang jendelanya SUDAH lewat diselesaikan
   seketika lewat jalur atomik yang sama — keadaan akhir selalu
   konsisten (untuk tutup: tanpa ruang cadangan dan tanpa sisa
   transform), tidak ada lapisan yang tertinggal membeku.
   Transisi yang jendelanya belum habis tidak disentuh. */
function selesaikanPilShiftSaatTerlihat() {
  var berubah = false;
  if (transisiPilShift !== null && performance.now() >= batasAkhirTransisiPil(transisiPilShift)) {
    if (selesaikanTransisiPilShift(transisiPilShift.id, false)) berubah = true;
  }
  /* Transisi editor Tanggal / Mesin diselesaikan dengan jalur
     atomik yang sama supaya tidak ada editor yang tertinggal
     membeku setengah jalan sesudah aplikasi di latar. */
  if (transisiEditor !== null && performance.now() >= batasAkhirTransisiEditor(transisiEditor)) {
    if (selesaikanTransisiEditor(transisiEditor.id, false)) berubah = true;
  }
  /* Pudar keluar Rincian yang jendelanya sudah lewat selama
     aplikasi di latar diselesaikan lewat jalur atomik yang sama:
     lembar lepas tuntas, tidak tertinggal sebagai hantu. */
  if (siklusRincian !== null && siklusRincian.fase === "keluar" && performance.now() >= siklusRincian.batasAkhir) {
    if (selesaikanTutupRincian(siklusRincian.id, false)) berubah = true;
  }
  if (berubah) {
    lepasJagaAnimShift();
    render();
  }
}
document.addEventListener("visibilitychange", function () {
  if (document.visibilityState === "visible") selesaikanPilShiftSaatTerlihat();
});
window.addEventListener("pageshow", selesaikanPilShiftSaatTerlihat);
window.addEventListener("focus", selesaikanPilShiftSaatTerlihat);
mintaLayarNyala();
render();
segarkan().then(function () { render(); });
/* Ukuran ekspresi diukur dengan font Inter; bila font baru selesai
   dimuat sesudah render pertama, ukur ulang supaya pasnya tepat. */
if (document.fonts && document.fonts.ready) {
  document.fonts.ready.then(function () { pasUkuranEkspresi(); });
}

/* ---------- PWA: prompt pasang + service worker ---------- */
var promptPasangTersedia = null;
window.addEventListener("beforeinstallprompt", function (e) {
  e.preventDefault();
  promptPasangTersedia = e;
  if (S.bantuan || S.setting) render();
});
window.addEventListener("appinstalled", function () {
  promptPasangTersedia = null;
  S.pesanPasang = "BallerWorks terpasang. Buka dari ikon kubus di layar utama.";
  if (S.bantuan || S.setting) render();
});
if ("serviceWorker" in navigator) {
  /* Muat ulang SATU KALI saat service worker baru mengambil alih,
     supaya shell versi terbaru langsung tampil — tanpa ini pengguna
     bisa lama terjebak di shell cache lama. Penanda hanya di memori
     halaman, jadi tidak ada putaran muat ulang berulang. */
  var swSudahMuatUlang = false;
  if (navigator.serviceWorker.controller) {
    navigator.serviceWorker.addEventListener("controllerchange", function () {
      if (swSudahMuatUlang) return;
      swSudahMuatUlang = true;
      window.location.reload();
    });
  }
  window.addEventListener("load", function () {
    /* Service worker utama tinggal sejajar index.html (./sw.js) dengan
       cakupan ./ sehingga benar-benar mengendalikan halaman web app —
       syarat prompt Instal aplikasi. Cadangan terakhir: sw.js di assets/
       (cakupannya terbatas di folder assets/, hanya untuk cache aset).
       Sesudah terdaftar, update() dipanggil supaya versi worker
       terbaru segera dicek, bukan menunggu siklus bawaan browser. */
    navigator.serviceWorker.register("./sw.js", { scope: "./" })
      .catch(function () { return navigator.serviceWorker.register("data:application/javascript;base64,LyogQmFsbGVyV29ya3MgUFdBIOKAlCBzZXJ2aWNlIHdvcmtlcgogICBIYW55YSBtZW5ndXJ1cyBjYWNoZSBhc2V0IGFwcCBzaGVsbC4gVElEQUsgUEVSTkFIIG1lbnllbnR1aCBJbmRleGVkREIKICAgYXRhdSBsb2NhbFN0b3JhZ2U6IGRhdGEgbGFwb3JhbiBhbWFuIHNhYXQgY2FjaGUgZGlwZXJiYXJ1aS4KCiAgIFBFUkJBSUtBTiBOQVZJR0FTSSBPRkZMSU5FIChkaWFnbm9zaXMgcnVuIEdpdEh1YiBBY3Rpb25zIDQ3MzM0OTk1MjgxKToKICAgaGFuZGxlciBuYXZpZ2FzaSBsYW1hIG1lbmNhcmkgY2FjaGUgZGVuZ2FuIHNhdHUga3VuY2kgc2FqYSwgcGFkYWhhbAogICBVUkwgYWthciBhcGxpa2FzaSAoJy4uLycgZGFyaSBmb2xkZXIgaW5pLCAnLycgZGkgc2VydmVyKSBkYW4gVVJMCiAgIGRva3VtZW4gKCcuLi9pbmRleC5odG1sJykgYWRhbGFoIGt1bmNpIGNhY2hlIHlhbmcgQkVSQkVEQSDigJQgeWFuZwogICB0ZXJzaW1wYW4gaGFueWEga3VuY2kgaW5kZXgsIGphZGkgcGVuY2FyaWFuIHVudHVrIFVSTCBha2FyIHNlbGFsdQogICBtZWxlc2V0IGRhbiByZWxvYWQgT0ZGTElORSBiZXJha2hpciBuZXQ6OkVSUl9GQUlMRUQuIFBlcmJhaWthbm55YToKICAgcHJlY2FjaGUgbWVueWltcGFuIGt1bmNpIGFrYXIgREFOIGt1bmNpIGluZGV4LCByZXNwb25zIG5hdmlnYXNpCiAgIG9ubGluZSBkaXNpbXBhbiBkaSBiYXdhaCBVUkwgcGVybWludGFhbiBkYW4ga3VuY2kgaW5kZXgsIGRhbgogICBjYWRhbmdhbiBvZmZsaW5lIG1lbmNvYmEga2V0aWdhIGt1bmNpIGl0dSBiZXJ1cnV0YW4uIEluc3RhbGwganVnYQogICB0aWRhayBsYWdpIGdhZ2FsIHRvdGFsIGJpbGEgc2F0dSBVUkwgcHJlY2FjaGUgZ2FnYWwuICovCnZhciBDQUNIRSA9ICdiYWxsZXJ3b3Jrcy1zaGVsbC12NjAnOwp2YXIgU0hFTEwgPSBbCiAgJy4uLycsCiAgJy4uL2luZGV4Lmh0bWwnLAogICcuLi9ncmlkZm90by5odG1sJywKICAnLi4vc3R5bGUuY3NzJywKICAnLi4vc3R5bGUtMi5jc3MnLAogICcuLi9hcHAtMC5qcycsCiAgJy4uL2FwcC0xLmpzJywKICAnLi4vYXBwLTIuanMnLAogICcuLi9hcHAtMy5qcycsCiAgJy4uL2FwcC00LmpzJywKICAnLi4vYXBwLTUuanMnLAogICcuLi9hcHAtNi5qcycsCiAgJy4uL2FwcC03LmpzJywKICAnLi4vYXBwLTguanMnLAogICcuLi9mb250LTAud29mZjInLAogICcuLi9mb250LTEud29mZjInLAogICcuLi9mb250LTIud29mZjInLAogICcuLi9mb250LTMud29mZjInLAogICcuLi9mb250LTQud29mZjInLAogICcuLi9mb250LXBqcy53b2ZmMicsCiAgJy4uL2ZvbnQtc29yYS53b2ZmMicsCiAgJy4uL2ZvbnQtbWFucm9wZS53b2ZmMicsCiAgJy4uL21hbmlmZXN0LndlYm1hbmlmZXN0JywKICAnLi4vaWNvbi0xOTIucG5nJwpdOwoKc2VsZi5hZGRFdmVudExpc3RlbmVyKCdpbnN0YWxsJywgZnVuY3Rpb24gKGUpIHsKICBlLndhaXRVbnRpbCgKICAgIGNhY2hlcy5vcGVuKENBQ0hFKS50aGVuKGZ1bmN0aW9uIChjKSB7CiAgICAgIHJldHVybiBjLmFkZEFsbChTSEVMTCkuY2F0Y2goZnVuY3Rpb24gKCkgewogICAgICAgIHJldHVybiBQcm9taXNlLmFsbChTSEVMTC5tYXAoZnVuY3Rpb24gKHUpIHsKICAgICAgICAgIHJldHVybiBjLmFkZCh1KS5jYXRjaChmdW5jdGlvbiAoKSB7IC8qIGFiYWlrYW4gcGVyIGl0ZW0gKi8gfSk7CiAgICAgICAgfSkpOwogICAgICB9KTsKICAgIH0pLnRoZW4oZnVuY3Rpb24gKCkgewogICAgICByZXR1cm4gc2VsZi5za2lwV2FpdGluZygpOwogICAgfSkKICApOwp9KTsKCnNlbGYuYWRkRXZlbnRMaXN0ZW5lcignYWN0aXZhdGUnLCBmdW5jdGlvbiAoZSkgewogIGUud2FpdFVudGlsKAogICAgY2FjaGVzLmtleXMoKS50aGVuKGZ1bmN0aW9uIChrZXlzKSB7CiAgICAgIHJldHVybiBQcm9taXNlLmFsbChrZXlzLm1hcChmdW5jdGlvbiAoaykgewogICAgICAgIHJldHVybiBrID09PSBDQUNIRSA/IG51bGwgOiBjYWNoZXMuZGVsZXRlKGspOwogICAgICB9KSk7CiAgICB9KS50aGVuKGZ1bmN0aW9uICgpIHsgcmV0dXJuIHNlbGYuY2xpZW50cy5jbGFpbSgpOyB9KQogICk7Cn0pOwoKc2VsZi5hZGRFdmVudExpc3RlbmVyKCdmZXRjaCcsIGZ1bmN0aW9uIChlKSB7CiAgaWYgKGUucmVxdWVzdC5tZXRob2QgIT09ICdHRVQnKSByZXR1cm47CiAgLyogTmF2aWdhc2kgKGRva3VtZW4gdXRhbWEpOiBKQVJJTkdBTiBEVUxVIOKAlCBzaGVsbCBIVE1MIHRpZGFrIHBlcm5haAogICAgIGRpc2FqaWthbiBiYXNpIGRhcmkgY2FjaGUgc2FhdCBvbmxpbmUsIGphZGkgZGVwbG95IGJhcnUgbGFuZ3N1bmcKICAgICBzYW1wYWkga2UgcGVuZ2d1bmE7IGNhY2hlIGhhbnlhIGNhZGFuZ2FuIHNhYXQgb2ZmbGluZS4gUmVzcG9ucwogICAgIG9ubGluZSBkaXNpbXBhbiBkaSBiYXdhaCBVUkwgcGVybWludGFhbiBpdHUgc2VuZGlyaSBEQU4ga3VuY2kKICAgICBrYW5vbmlzICcuLi9pbmRleC5odG1sJywgc3VwYXlhIGNhZGFuZ2FuIG9mZmxpbmUgbWVuZW11a2FuIHNoZWxsCiAgICAgbGV3YXQga3VuY2kgbWFuYSBwdW4geWFuZyBkaW1pbnRhLiAqLwogIGlmIChlLnJlcXVlc3QubW9kZSA9PT0gJ25hdmlnYXRlJykgewogICAgZS5yZXNwb25kV2l0aCgKICAgICAgZmV0Y2goZS5yZXF1ZXN0KS50aGVuKGZ1bmN0aW9uIChyZXMpIHsKICAgICAgICB2YXIgY29weSA9IHJlcy5jbG9uZSgpOwogICAgICAgIHZhciBzYWxpbmFuID0gcmVzLmNsb25lKCk7CiAgICAgICAgY2FjaGVzLm9wZW4oQ0FDSEUpLnRoZW4oZnVuY3Rpb24gKGMpIHsKICAgICAgICAgIGMucHV0KCcuLi9pbmRleC5odG1sJywgY29weSkuY2F0Y2goZnVuY3Rpb24gKCkgeyAvKiBhYmFpa2FuICovIH0pOwogICAgICAgICAgYy5wdXQoZS5yZXF1ZXN0LnVybCwgc2FsaW5hbikuY2F0Y2goZnVuY3Rpb24gKCkgeyAvKiBhYmFpa2FuICovIH0pOwogICAgICAgIH0pOwogICAgICAgIHJldHVybiByZXM7CiAgICAgIH0pLmNhdGNoKGZ1bmN0aW9uICgpIHsKICAgICAgICByZXR1cm4gY2FjaGVzLm1hdGNoKGUucmVxdWVzdCwgeyBpZ25vcmVTZWFyY2g6IHRydWUgfSkKICAgICAgICAgIC50aGVuKGZ1bmN0aW9uIChoaXQpIHsgcmV0dXJuIGhpdCB8fCBjYWNoZXMubWF0Y2goJy4uL2luZGV4Lmh0bWwnLCB7IGlnbm9yZVNlYXJjaDogdHJ1ZSB9KTsgfSkKICAgICAgICAgIC50aGVuKGZ1bmN0aW9uIChoaXQpIHsgcmV0dXJuIGhpdCB8fCBjYWNoZXMubWF0Y2goJy4uLycsIHsgaWdub3JlU2VhcmNoOiB0cnVlIH0pOyB9KQogICAgICAgICAgLnRoZW4oZnVuY3Rpb24gKGhpdCkgewogICAgICAgICAgICBpZiAoaGl0KSByZXR1cm4gaGl0OwogICAgICAgICAgICB0aHJvdyBuZXcgRXJyb3IoJ29mZmxpbmUgZGFuIHNoZWxsIGJlbHVtIGFkYSBkaSBjYWNoZScpOwogICAgICAgICAgfSk7CiAgICAgIH0pCiAgICApOwogICAgcmV0dXJuOwogIH0KICAvKiBBc2V0IHN0YXRpczogY2FjaGUgZHVsdSAoY2VwYXQgZGFuIHRldGFwIGphbGFuIG9mZmxpbmUpLgogICAgIEFzZXQgQkVSVkVSU0kgKD92PS4uLikgZGljb2Nva2thbiBQRVJTSVMgdGVybWFzdWsgcXVlcnktbnlhOgogICAgIHBlbmNvY29rYW4gaWdub3JlU2VhcmNoIGRpIHNpbmkgZHVsdSBtZW1idWF0IG5vbW9yIHZlcnNpCiAgICAgdGlkYWsgYmVyYXJ0aSDigJQgcGVybWludGFhbiA/dj02MSBkaWphd2FiIGNhY2hlID92PTYwIHlhbmcKICAgICBiYXNpLiBpZ25vcmVTZWFyY2gga2luaSBoYW55YSBjYWRhbmdhbiB1bnR1ayBwZXJtaW50YWFuCiAgICAgdGFucGEgcXVlcnkgc2FtYSBzZWthbGkuICovCiAgdmFyIGJlcnZlcnNpID0gZS5yZXF1ZXN0LnVybC5pbmRleE9mKCc/JykgIT09IC0xOwogIHZhciBjb2NvayA9IGJlcnZlcnNpCiAgICA/IGNhY2hlcy5tYXRjaChlLnJlcXVlc3QpCiAgICA6IGNhY2hlcy5tYXRjaChlLnJlcXVlc3QpLnRoZW4oZnVuY3Rpb24gKGhpdCkgewogICAgICAgIHJldHVybiBoaXQgfHwgY2FjaGVzLm1hdGNoKGUucmVxdWVzdCwgeyBpZ25vcmVTZWFyY2g6IHRydWUgfSk7CiAgICAgIH0pOwogIGUucmVzcG9uZFdpdGgoCiAgICBjb2Nvay50aGVuKGZ1bmN0aW9uIChoaXQpIHsKICAgICAgaWYgKGhpdCkgcmV0dXJuIGhpdDsKICAgICAgcmV0dXJuIGZldGNoKGUucmVxdWVzdCkudGhlbihmdW5jdGlvbiAocmVzKSB7CiAgICAgICAgaWYgKHJlcyAmJiByZXMub2spIHsKICAgICAgICAgIHZhciBjb3B5ID0gcmVzLmNsb25lKCk7CiAgICAgICAgICBjYWNoZXMub3BlbihDQUNIRSkudGhlbihmdW5jdGlvbiAoYykgeyBjLnB1dChlLnJlcXVlc3QsIGNvcHkpOyB9KTsKICAgICAgICB9CiAgICAgICAgcmV0dXJuIHJlczsKICAgICAgfSk7CiAgICB9KQogICk7Cn0pOwo=", { scope: "./" }); })
      .catch(function () { return navigator.serviceWorker.register("data:application/javascript;base64,LyogQmFsbGVyV29ya3MgUFdBIOKAlCBzZXJ2aWNlIHdvcmtlcgogICBIYW55YSBtZW5ndXJ1cyBjYWNoZSBhc2V0IGFwcCBzaGVsbC4gVElEQUsgUEVSTkFIIG1lbnllbnR1aCBJbmRleGVkREIKICAgYXRhdSBsb2NhbFN0b3JhZ2U6IGRhdGEgbGFwb3JhbiBhbWFuIHNhYXQgY2FjaGUgZGlwZXJiYXJ1aS4KCiAgIFBFUkJBSUtBTiBOQVZJR0FTSSBPRkZMSU5FIChkaWFnbm9zaXMgcnVuIEdpdEh1YiBBY3Rpb25zIDQ3MzM0OTk1MjgxKToKICAgaGFuZGxlciBuYXZpZ2FzaSBsYW1hIG1lbmNhcmkgY2FjaGUgZGVuZ2FuIHNhdHUga3VuY2kgc2FqYSwgcGFkYWhhbAogICBVUkwgYWthciBhcGxpa2FzaSAoJy4uLycgZGFyaSBmb2xkZXIgaW5pLCAnLycgZGkgc2VydmVyKSBkYW4gVVJMCiAgIGRva3VtZW4gKCcuLi9pbmRleC5odG1sJykgYWRhbGFoIGt1bmNpIGNhY2hlIHlhbmcgQkVSQkVEQSDigJQgeWFuZwogICB0ZXJzaW1wYW4gaGFueWEga3VuY2kgaW5kZXgsIGphZGkgcGVuY2FyaWFuIHVudHVrIFVSTCBha2FyIHNlbGFsdQogICBtZWxlc2V0IGRhbiByZWxvYWQgT0ZGTElORSBiZXJha2hpciBuZXQ6OkVSUl9GQUlMRUQuIFBlcmJhaWthbm55YToKICAgcHJlY2FjaGUgbWVueWltcGFuIGt1bmNpIGFrYXIgREFOIGt1bmNpIGluZGV4LCByZXNwb25zIG5hdmlnYXNpCiAgIG9ubGluZSBkaXNpbXBhbiBkaSBiYXdhaCBVUkwgcGVybWludGFhbiBkYW4ga3VuY2kgaW5kZXgsIGRhbgogICBjYWRhbmdhbiBvZmZsaW5lIG1lbmNvYmEga2V0aWdhIGt1bmNpIGl0dSBiZXJ1cnV0YW4uIEluc3RhbGwganVnYQogICB0aWRhayBsYWdpIGdhZ2FsIHRvdGFsIGJpbGEgc2F0dSBVUkwgcHJlY2FjaGUgZ2FnYWwuICovCnZhciBDQUNIRSA9ICdiYWxsZXJ3b3Jrcy1zaGVsbC12NjAnOwp2YXIgU0hFTEwgPSBbCiAgJy4uLycsCiAgJy4uL2luZGV4Lmh0bWwnLAogICcuLi9ncmlkZm90by5odG1sJywKICAnLi4vc3R5bGUuY3NzJywKICAnLi4vc3R5bGUtMi5jc3MnLAogICcuLi9hcHAtMC5qcycsCiAgJy4uL2FwcC0xLmpzJywKICAnLi4vYXBwLTIuanMnLAogICcuLi9hcHAtMy5qcycsCiAgJy4uL2FwcC00LmpzJywKICAnLi4vYXBwLTUuanMnLAogICcuLi9hcHAtNi5qcycsCiAgJy4uL2FwcC03LmpzJywKICAnLi4vYXBwLTguanMnLAogICcuLi9mb250LTAud29mZjInLAogICcuLi9mb250LTEud29mZjInLAogICcuLi9mb250LTIud29mZjInLAogICcuLi9mb250LTMud29mZjInLAogICcuLi9mb250LTQud29mZjInLAogICcuLi9mb250LXBqcy53b2ZmMicsCiAgJy4uL2ZvbnQtc29yYS53b2ZmMicsCiAgJy4uL2ZvbnQtbWFucm9wZS53b2ZmMicsCiAgJy4uL21hbmlmZXN0LndlYm1hbmlmZXN0JywKICAnLi4vaWNvbi0xOTIucG5nJwpdOwoKc2VsZi5hZGRFdmVudExpc3RlbmVyKCdpbnN0YWxsJywgZnVuY3Rpb24gKGUpIHsKICBlLndhaXRVbnRpbCgKICAgIGNhY2hlcy5vcGVuKENBQ0hFKS50aGVuKGZ1bmN0aW9uIChjKSB7CiAgICAgIHJldHVybiBjLmFkZEFsbChTSEVMTCkuY2F0Y2goZnVuY3Rpb24gKCkgewogICAgICAgIHJldHVybiBQcm9taXNlLmFsbChTSEVMTC5tYXAoZnVuY3Rpb24gKHUpIHsKICAgICAgICAgIHJldHVybiBjLmFkZCh1KS5jYXRjaChmdW5jdGlvbiAoKSB7IC8qIGFiYWlrYW4gcGVyIGl0ZW0gKi8gfSk7CiAgICAgICAgfSkpOwogICAgICB9KTsKICAgIH0pLnRoZW4oZnVuY3Rpb24gKCkgewogICAgICByZXR1cm4gc2VsZi5za2lwV2FpdGluZygpOwogICAgfSkKICApOwp9KTsKCnNlbGYuYWRkRXZlbnRMaXN0ZW5lcignYWN0aXZhdGUnLCBmdW5jdGlvbiAoZSkgewogIGUud2FpdFVudGlsKAogICAgY2FjaGVzLmtleXMoKS50aGVuKGZ1bmN0aW9uIChrZXlzKSB7CiAgICAgIHJldHVybiBQcm9taXNlLmFsbChrZXlzLm1hcChmdW5jdGlvbiAoaykgewogICAgICAgIHJldHVybiBrID09PSBDQUNIRSA/IG51bGwgOiBjYWNoZXMuZGVsZXRlKGspOwogICAgICB9KSk7CiAgICB9KS50aGVuKGZ1bmN0aW9uICgpIHsgcmV0dXJuIHNlbGYuY2xpZW50cy5jbGFpbSgpOyB9KQogICk7Cn0pOwoKc2VsZi5hZGRFdmVudExpc3RlbmVyKCdmZXRjaCcsIGZ1bmN0aW9uIChlKSB7CiAgaWYgKGUucmVxdWVzdC5tZXRob2QgIT09ICdHRVQnKSByZXR1cm47CiAgLyogTmF2aWdhc2kgKGRva3VtZW4gdXRhbWEpOiBKQVJJTkdBTiBEVUxVIOKAlCBzaGVsbCBIVE1MIHRpZGFrIHBlcm5haAogICAgIGRpc2FqaWthbiBiYXNpIGRhcmkgY2FjaGUgc2FhdCBvbmxpbmUsIGphZGkgZGVwbG95IGJhcnUgbGFuZ3N1bmcKICAgICBzYW1wYWkga2UgcGVuZ2d1bmE7IGNhY2hlIGhhbnlhIGNhZGFuZ2FuIHNhYXQgb2ZmbGluZS4gUmVzcG9ucwogICAgIG9ubGluZSBkaXNpbXBhbiBkaSBiYXdhaCBVUkwgcGVybWludGFhbiBpdHUgc2VuZGlyaSBEQU4ga3VuY2kKICAgICBrYW5vbmlzICcuLi9pbmRleC5odG1sJywgc3VwYXlhIGNhZGFuZ2FuIG9mZmxpbmUgbWVuZW11a2FuIHNoZWxsCiAgICAgbGV3YXQga3VuY2kgbWFuYSBwdW4geWFuZyBkaW1pbnRhLiAqLwogIGlmIChlLnJlcXVlc3QubW9kZSA9PT0gJ25hdmlnYXRlJykgewogICAgZS5yZXNwb25kV2l0aCgKICAgICAgZmV0Y2goZS5yZXF1ZXN0KS50aGVuKGZ1bmN0aW9uIChyZXMpIHsKICAgICAgICB2YXIgY29weSA9IHJlcy5jbG9uZSgpOwogICAgICAgIHZhciBzYWxpbmFuID0gcmVzLmNsb25lKCk7CiAgICAgICAgY2FjaGVzLm9wZW4oQ0FDSEUpLnRoZW4oZnVuY3Rpb24gKGMpIHsKICAgICAgICAgIGMucHV0KCcuLi9pbmRleC5odG1sJywgY29weSkuY2F0Y2goZnVuY3Rpb24gKCkgeyAvKiBhYmFpa2FuICovIH0pOwogICAgICAgICAgYy5wdXQoZS5yZXF1ZXN0LnVybCwgc2FsaW5hbikuY2F0Y2goZnVuY3Rpb24gKCkgeyAvKiBhYmFpa2FuICovIH0pOwogICAgICAgIH0pOwogICAgICAgIHJldHVybiByZXM7CiAgICAgIH0pLmNhdGNoKGZ1bmN0aW9uICgpIHsKICAgICAgICByZXR1cm4gY2FjaGVzLm1hdGNoKGUucmVxdWVzdCwgeyBpZ25vcmVTZWFyY2g6IHRydWUgfSkKICAgICAgICAgIC50aGVuKGZ1bmN0aW9uIChoaXQpIHsgcmV0dXJuIGhpdCB8fCBjYWNoZXMubWF0Y2goJy4uL2luZGV4Lmh0bWwnLCB7IGlnbm9yZVNlYXJjaDogdHJ1ZSB9KTsgfSkKICAgICAgICAgIC50aGVuKGZ1bmN0aW9uIChoaXQpIHsgcmV0dXJuIGhpdCB8fCBjYWNoZXMubWF0Y2goJy4uLycsIHsgaWdub3JlU2VhcmNoOiB0cnVlIH0pOyB9KQogICAgICAgICAgLnRoZW4oZnVuY3Rpb24gKGhpdCkgewogICAgICAgICAgICBpZiAoaGl0KSByZXR1cm4gaGl0OwogICAgICAgICAgICB0aHJvdyBuZXcgRXJyb3IoJ29mZmxpbmUgZGFuIHNoZWxsIGJlbHVtIGFkYSBkaSBjYWNoZScpOwogICAgICAgICAgfSk7CiAgICAgIH0pCiAgICApOwogICAgcmV0dXJuOwogIH0KICAvKiBBc2V0IHN0YXRpczogY2FjaGUgZHVsdSAoY2VwYXQgZGFuIHRldGFwIGphbGFuIG9mZmxpbmUpLgogICAgIEFzZXQgQkVSVkVSU0kgKD92PS4uLikgZGljb2Nva2thbiBQRVJTSVMgdGVybWFzdWsgcXVlcnktbnlhOgogICAgIHBlbmNvY29rYW4gaWdub3JlU2VhcmNoIGRpIHNpbmkgZHVsdSBtZW1idWF0IG5vbW9yIHZlcnNpCiAgICAgdGlkYWsgYmVyYXJ0aSDigJQgcGVybWludGFhbiA/dj02MSBkaWphd2FiIGNhY2hlID92PTYwIHlhbmcKICAgICBiYXNpLiBpZ25vcmVTZWFyY2gga2luaSBoYW55YSBjYWRhbmdhbiB1bnR1ayBwZXJtaW50YWFuCiAgICAgdGFucGEgcXVlcnkgc2FtYSBzZWthbGkuICovCiAgdmFyIGJlcnZlcnNpID0gZS5yZXF1ZXN0LnVybC5pbmRleE9mKCc/JykgIT09IC0xOwogIHZhciBjb2NvayA9IGJlcnZlcnNpCiAgICA/IGNhY2hlcy5tYXRjaChlLnJlcXVlc3QpCiAgICA6IGNhY2hlcy5tYXRjaChlLnJlcXVlc3QpLnRoZW4oZnVuY3Rpb24gKGhpdCkgewogICAgICAgIHJldHVybiBoaXQgfHwgY2FjaGVzLm1hdGNoKGUucmVxdWVzdCwgeyBpZ25vcmVTZWFyY2g6IHRydWUgfSk7CiAgICAgIH0pOwogIGUucmVzcG9uZFdpdGgoCiAgICBjb2Nvay50aGVuKGZ1bmN0aW9uIChoaXQpIHsKICAgICAgaWYgKGhpdCkgcmV0dXJuIGhpdDsKICAgICAgcmV0dXJuIGZldGNoKGUucmVxdWVzdCkudGhlbihmdW5jdGlvbiAocmVzKSB7CiAgICAgICAgaWYgKHJlcyAmJiByZXMub2spIHsKICAgICAgICAgIHZhciBjb3B5ID0gcmVzLmNsb25lKCk7CiAgICAgICAgICBjYWNoZXMub3BlbihDQUNIRSkudGhlbihmdW5jdGlvbiAoYykgeyBjLnB1dChlLnJlcXVlc3QsIGNvcHkpOyB9KTsKICAgICAgICB9CiAgICAgICAgcmV0dXJuIHJlczsKICAgICAgfSk7CiAgICB9KQogICk7Cn0pOwo="); })
      .then(function (reg) { if (reg && reg.update) return reg.update().catch(function () { /* abaikan */ }); })
      .catch(function () { /* abaikan */ });
  });
}
