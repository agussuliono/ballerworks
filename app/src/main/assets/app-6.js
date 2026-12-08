
"use strict";
/* ---------- Aksi-aksi (cermin handler App.tsx) ---------- */
function segarkan() {
  return apiLokal.listLaporan(100, 0).then(function (res) {
    S.rows = res.laporan;
    S.totalRows = res.total;
    S.hasMore = res.hasMore;
    S.daftarMuat = false;
    S.daftarGalat = false;
    /* Nama mesin kosong (draft dan mesin terakhir sama-sama kosong,
       mis. data lama dari versi sebelumnya tidak membawa nama) tapi
       riwayat punya laporan bernama mesin: pakai nama mesin laporan
       TERBARU sebagai nama mesin saat ini dan simpan sebagai mesin
       terakhir, supaya header, Rincian, dan teks WA menampilkan nama
       sebenarnya — bukan placeholder "Mesin" — tanpa mengetik ulang.
       Hanya mengisi yang kosong; nama yang sedang dipakai tidak
       pernah ditimpa. */
    if (!S.mesin.trim() && S.editingId === null) {
      for (var ri = 0; ri < res.laporan.length; ri++) {
        var namaRiwayat = (res.laporan[ri].mesin || "").trim();
        if (namaRiwayat) {
          S.mesin = namaRiwayat;
          simpanMesinTerakhir();
          break;
        }
      }
    }
  }).catch(function () {
    S.daftarMuat = false;
    S.daftarGalat = true;
  }).then(function () {
    return apiLokal.ringkasanLaporan().then(function (r) { S.ringkasan = r; }).catch(function () { /* abaikan */ });
  }).then(function () { muatSaran(); });
}
function muatSaran() {
  var mesin = S.mesin.trim();
  if (!mesin) {
    S.saranData = null;
    /* Saran lama ditarik juga: sisa yang berasal dari saran dibersihkan
       lewat jalur yang sama seperti saran kosong. */
    terapkanSaran();
    return;
  }
  /* Konteks (mesin|shift) dibekukan saat permintaan dikirim. Jawaban
     yang tiba sesudah konteks berubah adalah hitungan BASI milik
     konteks lama — dibuang, tidak diterapkan ke form konteks baru. */
  var konteksSaatMinta = kunciKonteks();
  apiLokal.saranSisaAwal(mesin, S.shift).then(function (res) {
    if (kunciKonteks() !== konteksSaatMinta) return;
    S.saranData = res.saran;
    terapkanSaran();
    render();
  }).catch(function () {
    if (kunciKonteks() !== konteksSaatMinta) return;
    S.saranData = null;
  });
}
function terapkanSaran() {
  if (S.editingId !== null || S.baruTersimpan) return;
  if (sisaManualSet[kunciKonteks()]) return;
  if (S.saranData) {
    var nilai = [String(S.saranData.pallet), String(S.saranData.dus), String(S.saranData.ball), String(S.saranData.press)];
    if (S.sisa.join("|") !== nilai.join("|")) S.sisa = nilai.slice();
    var sd = S.sisaDari;
    if (!sd || sd.tanggal !== S.saranData.dariTanggal || sd.shift !== S.saranData.dariShift) {
      S.sisaDari = { tanggal: S.saranData.dariTanggal, shift: S.saranData.dariShift, akhirPekan: S.saranData.dariAkhirPekan };
    }
  } else if (S.saranData === null && S.sisaDari) {
    S.sisa = KOSONG.slice();
    S.sisaDari = null;
  }
}
function ubahSisa(v) {
  sisaManualSet[kunciKonteks()] = true;
  S.sisaDari = null;
  S.sisa = v;
}
/* --- Numpad --- */
function samaTargetPad(a, b) {
  if (!a || !b) return false;
  if ("grup" in a && "grup" in b) return a.grup === b.grup && a.i === b.i;
  if ("kolom" in a && "kolom" in b) return a.kolom === b.kolom;
  return false;
}
/* Dulu menutup/memindahkan numpad MENGGANTI isi kolom dengan
   totalnya (normalisasiKolomPad) — ekspresi mentah seperti
   "23+15+10" hilang selamanya dan kolom hanya bisa menampilkan 48.
   Sekarang ekspresi mentah dipertahankan di state; yang berubah
   hanya TAMPILAN (lihat GrupAngka): kolom aktif menampilkan
   ekspresi, kolom lain menampilkan totalnya. */
function nilaiPadKolom(kolom) {
  return kolom === "cp" ? S.counterPrintingStr : kolom === "cf" ? S.counterFlexlinkStr : kolom === "ball" ? S.ballAktualStr : S.pressAktualStr;
}
function setNilaiPadKolom(kolom, v) {
  if (kolom === "cp") S.counterPrintingStr = v;
  else if (kolom === "cf") S.counterFlexlinkStr = v;
  else if (kolom === "ball") S.ballAktualStr = v;
  else S.pressAktualStr = v;
}
/* Membuka numpad MENUTUP editor Mesin/Tanggal/Shift: dua editor
   tidak boleh aktif bersamaan (arah sebaliknya — membuka editor
   menutup numpad — sudah dijaga handler klik "editor"). Tanpa ini
   editor konteks tetap terbuka bersama numpad, merebut fokus dan
   sentuhan, dan keyboard bawaan bisa tampil bersamaan dengan
   numpad (sisa risiko editor, temuan deteksi bug 2026-12-04).
   Menutup editor Mesin lewat jalur ini menyimpan nama mesin dan
   memuat ulang saran, sama seperti tombol Selesai. */
function tutupEditorUntukPad() {
  /* Pil Shift ikut ditutup: numpad dan pil tidak tampil bersamaan. */
  if (pilShiftAdaRuang()) tutupPilShiftInstan();
  if (S.editorKonteks === null && !editorAdaRuang()) return;
  var dariMesin = S.editorKonteks === "mesin";
  /* Editor ditutup SEKETIKA lewat state machine-nya: numpad
     membuka seketika juga, jadi tidak ada animasi tutup yang
     berjalan bersamaan dengan numpad. */
  tutupEditorInstan();
  if (dariMesin) { simpanMesinTerakhir(); muatSaran(); }
}
function bukaPad(grup, i) {
  /* Kolom terkunci tidak bisa dibuka numpad-nya: saat Akhir Pekan,
     Bal & Pres Total Hasil terkunci 0 (isinya Ball/Press Aktual). */
  if (S.akhirPekan && grup === "total" && i >= 2) return;
  tutupEditorUntukPad();
  if (S.pad === null) animBaru.pad = true;
  S.pad = { grup: grup, i: i };
  render();
}
function bukaPadKolom(kolom) {
  tutupEditorUntukPad();
  if (S.pad === null) animBaru.pad = true;
  S.pad = { kolom: kolom };
  render();
}
/* Render LOKAL numpad (perbaikan P0 audit performa): ketukan angka /
   hapus / tanda + TIDAK lagi membangun ulang seluruh halaman
   (render() mengganti innerHTML #akar — header, panel, dock, dan
   numpad itu sendiri — pada SETIAP digit, dan frame panjangnya
   membuat ketikan terasa berat di HP). Yang diperbarui hanya dua
   panel yang nilainya bergantung pada ketikan itu — panel entry
   dan panel Hasil Produksi di dalam .bungkus-bawah — digambar
   ulang di tempatnya dengan pembangun HTML yang sama persis
   (renderPanelEntry / renderHasil), jadi rumus, perilaku ekspresi
   penjumlahan (mentah saat aktif, total saat tidak), Palet & Case
   otomatis, dan status Flexlink tidak berubah sama sekali.
   Header (state machine pil Shift / editor), dock, dan panel
   numpad TIDAK disentuh: tidak ada animasi yang terpotong, tidak
   ada fokus / gulir yang hilang, dan pesan galat di panel numpad
   diperbarui di tempatnya. Keadaan yang tidak cocok untuk render
   lokal (wadah tidak ada, lembar lain terbuka) jatuh kembali ke
   render() penuh seperti sebelumnya. */
function renderLokalPad() {
  var wadah = document.querySelector(".bungkus-bawah");
  var panelPad = document.getElementById("panel-pad");
  if (!wadah || !panelPad || S.rincian || S.laci || S.setting || S.konfirmasiReset || S.konfirmasiWA) { render(); return; }
  /* Fokus keyboard yang sedang berada di dalam wadah dicatat
     SEBELUM innerHTML diganti (perbaikan risiko fokus 2026-12-04):
     pembangunan ulang di bawah menghancurkan elemen yang
     difokuskan — mis. kolom asal yang dibuka lewat Enter — dan
     tanpa catatan ini fokus jatuh ke <body> pada ketukan pertama,
     persis risiko yang ditutup pulihkanFokusUmum untuk render
     penuh tetapi belum dijaga jalur lokal ini. Sesudah gambar
     ulang, fokus dikembalikan ke elemen yang sama di DOM baru. */
  var elFokusLokal = document.activeElement;
  var kunciFokusLokal = elFokusLokal && wadah.contains(elFokusLokal) ? kunciFokusEl(elFokusLokal) : null;
  /* Kelancaran melar kolom (perbaikan "masih patah-patah"
     2026-12-04): posisi visual grid SAAT INI JUGA ditangkap
     sebelum DOM dibongkar — gridTemplateColumns terhitung
     (piksel hasil interpolasi transisi yang sedang berjalan)
     dan ukuran font ekspresi yang sedang tampil. Grid baru
     selama ini memulai transisinya dari template TARGET
     sebelumnya (lebarKolomSimpan), jadi ketukan yang lebih
     cepat dari 600ms menyentak kolom mundur ke target lama
     lalu mulai lagi — itulah patahnya. Dengan titik awal =
     posisi visual persis, transisi MELANJUTKAN dari tempatnya
     berada; target, urutan geser / menyempit, dan batas mentok
     sejajar Palet tidak berubah sama sekali. */
  /* Tangkapan & pemasangan memakai helper yang DIBAGI dengan
     jalur render penuh (tangkapPosisiVisualGrid /
     pasangPosisiVisualGrid): titik awal transisi grid baru
     adalah posisi visual persis, dan lebar grid hasil tangkapan
     yang sama dipakai pasUkuranEkspresi — tidak ada lagi bacaan
     clientWidth sesudah innerHTML pada jalur ketukan ini. */
  tangkapPosisiVisualGrid(wadah);
  var h = hitungForm();
  terapkanCaseOtomatis(h);
  h = hitungForm();
  if (S.sisa[0] !== "0") S.sisa = ["0", S.sisa[1] || "", S.sisa[2] || "", S.sisa[3] || ""];
  wadah.innerHTML = renderPanelEntry(h) + renderHasil(h);
  /* Titik awal visual dipasang ke grid baru SEBELUM pasLebarKolom
     menggesernya ke target pada frame berikutnya: transisi CSS
     berjalan dari posisi yang sedang terlihat, bukan dari
     template awal bawaan markup. Urutan grid di DOM baru sama
     dengan urutan tangkapan (struktur panel tidak berubah antar
     ketukan), jadi pemasangan per indeks aman. */
  pasangPosisiVisualGrid(wadah);
  /* Pesan galat kolom aktif di panel numpad diperbarui di tempat:
     ditambah bila baru muncul, diubah bila isinya berganti, dan
     dibuang bila galatnya hilang — panel numpadnya sendiri diam. */
  var pad = S.pad;
  var g = galatPadAktif(h);
  var errEl = panelPad.querySelector("p[role='alert']");
  if (g !== null && pad) {
    var sumberStr = "grup" in pad ? (pad.grup === "sisa" ? S.sisa : S.total)[pad.i] || "" : "";
    var teksErr = g + (("grup" in pad && sumberStr.endsWith("+")) ? " — ketik angka lanjutannya atau hapus tanda +." : "");
    if (errEl) {
      if (errEl.textContent !== teksErr) errEl.textContent = teksErr;
    } else {
      var pBaru = document.createElement("p");
      pBaru.setAttribute("role", "alert");
      pBaru.className = "mt-1 px-1 text-xs font-semibold text-[var(--warn)]";
      pBaru.textContent = teksErr;
      var dalamPad = panelPad.querySelector(".mx-auto");
      if (dalamPad) dalamPad.insertBefore(pBaru, dalamPad.firstChild);
    }
  } else if (errEl) {
    errEl.parentNode.removeChild(errEl);
  }
  /* v4.22: simpan draft di-debounce 400 ms pada jalur ketukan —
     tulis localStorage per digit ikut menahan frame di HP. */
  if (window._draftTimerPad) clearTimeout(window._draftTimerPad);
  window._draftTimerPad = setTimeout(function () { window._draftTimerPad = null; simpanDraft(); }, 400);
  pasUkuranEkspresi();
  pasLebarKolom();
  posisikanKolomPad();
  /* Fokus yang jatuh ke <body> karena elemennya ikut terbangun
     ulang dikembalikan ke elemen yang sama di DOM baru (kunci
     dicatat di awal fungsi ini). Fokus yang masih hidup — mis.
     tombol numpad yang baru diketuk — tidak pernah direbut. */
  if (kunciFokusLokal) {
    var aktifLokal = document.activeElement;
    if (!aktifLokal || aktifLokal === document.body || aktifLokal === document.documentElement) {
      var elSamaLokal = cariElKunciFokus(kunciFokusLokal, wadah);
      if (elSamaLokal) { elSamaLokal.focus({ preventScroll: true }); kursorKeAkhir(elSamaLokal); }
    }
  }
}
function tekanPad(tombol) {
  var pad = S.pad;
  if (!pad) return;
  getar(8);
  if ("kolom" in pad) {
    var kolom = pad.kolom;
    var cur0 = nilaiPadKolom(kolom);
    var baru0 = cur0;
    if (/^[0-9]$/.test(tombol)) {
      baru0 = cur0 === "0" ? tombol : cur0 + tombol;
      if (baru0.length > 15) return;
    } else if (tombol === "hapus") baru0 = cur0.slice(0, -1);
    else return;
    if (baru0 !== cur0) setNilaiPadKolom(kolom, baru0);
    jadwalRenderPad();
    return;
  }
  var grup = pad.grup, i = pad.i;
  var sumber = grup === "sisa" ? S.sisa : S.total;
  var cur = sumber[i] || "";
  var baru = cur;
  if (/^[0-9]$/.test(tombol)) {
    var potong = cur.lastIndexOf("+");
    var segmen = potong === -1 ? cur : cur.slice(potong + 1);
    baru = segmen === "0" ? cur.slice(0, cur.length - 1) + tombol : cur + tombol;
    if (baru.length > 15) return;
  } else if (tombol === "+") {
    if (!/[0-9]$/.test(cur) || cur.length >= 15) return;
    baru = cur + "+";
  } else if (tombol === "hapus") {
    baru = cur.slice(0, -1);
  }
  if (baru !== cur) {
    var berikut = sumber.map(function (x, j) { return j === i ? baru : x; });
    if (grup === "sisa") ubahSisa(berikut); else S.total = berikut;
  }
  jadwalRenderPad();
}
/* v4.23: render per digit ditunda satu frame + digabung; mutasi sinkron. */
var _renderPadJadwal = false;
function jadwalRenderPad() {
  if (_renderPadJadwal) return;
  _renderPadJadwal = true;
  requestAnimationFrame(function () { _renderPadJadwal = false; renderLokalPad(); });
}
/* Kunci fokus (kunciFokusEl) kolom asal yang sedang diedit
   numpad: input Sisa Awal / Total Hasil dicari dari data-aksi +
   data-grup + data-i-nya, kolom Counter / Aktual dari
   data-kolom-nya. Dipakai jalur penutup numpad untuk mencatat
   tujuan kembalinya fokus SEBELUM render membongkar DOM. */
function kunciKolomPadAktif() {
  var pad = S.pad;
  if (!pad) return null;
  var el = "kolom" in pad
    ? document.querySelector('[data-aksi="buka-pad-kolom"][data-kolom="' + pad.kolom + '"]')
    : document.querySelector('[data-aksi="buka-pad"][data-grup="' + pad.grup + '"][data-i="' + pad.i + '"]');
  return el ? kunciFokusEl(el) : null;
}
function selesaiPad() {
  if (S.pad === null) return;
  /* Fokus keyboard KEMBALI ke kolom asal saat numpad ditutup
     (perbaikan risiko fokus 2026-12-04): render() membangun ulang
     DOM, jadi tanpa kunci kembali ini fokus jatuh ke <body> dan
     pengguna keyboard kehilangan tempatnya — risiko yang sama
     yang sudah ditutup untuk editor Tanggal / Mesin dan pil
     Shift lewat fokusKembaliKunci, kini berlaku juga untuk
     numpad. pulihkanFokusUmum di render() memakainya: fokus
     dipulihkan ke kolom yang baru saja diedit (termasuk sesudah
     pindah kolom lewat panah, karena kuncinya dibaca dari
     S.pad yang aktif saat menutup), hanya bila fokus memang
     jatuh ke <body> — fokus hidup di tempat lain tidak direbut.
     Ring yang tampil mengikuti :focus-visible, jadi penutupan
     lewat sentuh tidak memunculkan ring seperti sebelumnya. */
  var kunciAsalPad = kunciKolomPadAktif();
  S.pad = null;
  if (kunciAsalPad) fokusKembaliKunci = kunciAsalPad;
  render();
}
function pindahPad(arah) {
  var pad = S.pad;
  if (!pad) return;
  getar(8);
  var urutan = [{ grup: "sisa", i: 1 }, { grup: "sisa", i: 2 }, { grup: "sisa", i: 3 }, { grup: "total", i: 1 }];
  /* Kolom TERKUNCI tidak pernah masuk urutan panah: Palet (i=0) memang
     tidak ada di sini, dan saat Akhir Pekan Bal & Pres Total Hasil
     terkunci 0 — panah melompat dari Case langsung ke Counter
     Printing, lalu ke Bal & Pres Aktual. Tanpa ini panah berhenti di
     kolom terkunci dan ketikan numpad mengubah angka tak terlihat
     yang muncul lagi saat mode Akhir Pekan dimatikan. */
  if (!S.akhirPekan) urutan.push({ grup: "total", i: 2 }, { grup: "total", i: 3 });
  urutan.push({ kolom: "cp" }, { kolom: "cf" });
  if (S.akhirPekan) urutan.push({ kolom: "ball" }, { kolom: "press" });
  var pos = -1;
  urutan.forEach(function (u, idx) { if (samaTargetPad(u, pad)) pos = idx; });
  var tujuan = pos === -1 ? undefined : urutan[pos + arah];
  if (!tujuan) { selesaiPad(); return; }
  if ("kolom" in tujuan) bukaPadKolom(tujuan.kolom);
  else bukaPad(tujuan.grup, tujuan.i);
}
function teksHasilForm() {
  var h = hitungForm();
  return teksSalinRingkas({
    mesin: S.mesin.trim(), uraian: h.nettoUraian, nettoPres: h.nettoPresTampil,
    sisaAktual: h.sisaAktualTampil, catatan: S.catatan,
  });
}
function kirimWA(teks) {
  window.open("https://wa.me/?text=" + encodeURIComponent(teks), "_blank");
}
function klikKirimWA() {
  var h = hitungForm();
  if (h.status !== "valid") {
    S.galat = "Hasil belum bisa dikirim. Lengkapi angkanya dulu.";
    render();
    return;
  }
  if (!S.mesin.trim()) {
    S.galat = "Nama mesin belum diisi. Ketuk nama mesin di bagian atas untuk mengisi.";
    render();
    return;
  }
  S.galat = null;
  S.pad = null;
  S.konfirmasiWA = true;
  animBaru.lembar = true;
  render();
}
function lakukanKirimWA() {
  var h = hitungForm();
  if (h.status !== "valid" || !S.mesin.trim()) {
    S.konfirmasiWA = false;
    S.galat = "Hasil belum bisa dikirim. Lengkapi angkanya dulu.";
    render();
    return;
  }
  var teks = teksHasilForm();
  S.konfirmasiWA = false;
  S.galat = null;
  kirimWA(teks);
  render();
}
function lakukanReset() {
  tutupPilShiftInstan();
  tutupEditorInstan();
  S.tanggal = tanggalHariIni();
  S.tanggalManual = false;
  /* Shift TIDAK ikut berubah (permintaan Mas 2026-12-04): shift yang
     sedang dipilih tetap dipakai sesudah Reset, sama seperti nama
     mesin — Reset hanya membersihkan angka. */
  /* Nama mesin TIDAK ikut terhapus: yang tampil di header adalah nama
     mesin terakhir dipakai, dan Reset membersihkan angka saja. Bila
     simpanan mesin terakhir kosong, nama yang sedang tampil dipakai
     apa adanya (tidak pernah kembali ke placeholder sesudah Reset). */
  S.mesin = MESIN_TERAKHIR || S.mesin;
  S.catatan = "";
  S.sisa = KOSONG.slice();
  S.total = KOSONG.slice();
  S.counterG = null;
  S.counterPrintingStr = "";
  S.counterFlexlinkStr = "";
  S.akhirPekan = false;
  S.ballAktualStr = "";
  S.pressAktualStr = "";
  S.editingId = null;
  S.editingUpdatedAt = null;
  S.paletDariFoto = false;
  S.sisaDari = null;
  sisaManualSet = {};
  /* Konteks (mesin|shift) saat ini ditandai manual: muatSaran() di
     bawah tetap berjalan, tetapi terapkanSaran TIDAK mengisi lagi
     Sisa Awal dari laporan sebelumnya dan catatan "Dari laporan
     sebelumnya" tidak muncul lagi sesudah Reset (laporan Mas
     2026-12-05: sesudah Reset, Sisa Awal terisi lagi 4/0/4 dari
     laporan sebelumnya). Shift memang tidak berubah oleh Reset,
     jadi konteks yang ditandai persis konteks yang sedang tampil.
     Penanda ini ikut tersimpan di draft (lihat simpanDraft), jadi
     keputusan Reset tetap berlaku sesudah aplikasi ditutup dan
     dibuka lagi; konteks lain (mesin/shift berbeda) tidak ikut
     tertandai dan sarannya berjalan seperti biasa. */
  sisaManualSet[kunciKonteks()] = true;
  S.galat = null;
  S.info = null;
  S.konfirmasiReset = false;
  S.konfirmasiWA = false;
  caseSigRef = null;
  S.pad = null;
  S.galatSimpan = null;
  S.baruTersimpan = null;
  muatSaran();
  render();
}
function batalUbah() {
  S.editingId = null;
  S.editingUpdatedAt = null;
  S.paletDariFoto = false;
  S.sisa = KOSONG.slice();
  S.total = KOSONG.slice();
  S.catatan = "";
  S.counterG = null;
  S.counterPrintingStr = "";
  S.counterFlexlinkStr = "";
  S.akhirPekan = false;
  S.ballAktualStr = "";
  S.pressAktualStr = "";
  S.galat = null;
  render();
}
