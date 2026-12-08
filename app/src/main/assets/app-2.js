
"use strict";
/* ---------- Pengaturan aplikasi (tersimpan lokal di perangkat) ---------- */
var KUNCI_PENGATURAN = "ballerworks-pengaturan-v1";
var PENGATURAN = { tolBawah: -10, tolAtas: 60, tanggalOtomatis: true, tema: "sistem", getar: true };
try {
  var pMentah = window.localStorage.getItem(KUNCI_PENGATURAN);
  if (pMentah) {
    var pp = JSON.parse(pMentah);
    if (pp && typeof pp === "object") {
      if (typeof pp.tolBawah === "number" && isFinite(pp.tolBawah)) PENGATURAN.tolBawah = Math.trunc(pp.tolBawah);
      if (typeof pp.tolAtas === "number" && isFinite(pp.tolAtas)) PENGATURAN.tolAtas = Math.trunc(pp.tolAtas);
      /* Rentang terbalik dari penyimpanan lama tidak boleh lolos:
         tukar supaya bawah <= atas sebelum dipakai hitungan apa pun
         (rentang terbalik membuat semua hasil berstatus Periksa). */
      if (PENGATURAN.tolBawah > PENGATURAN.tolAtas) {
        var tolTukar = PENGATURAN.tolBawah;
        PENGATURAN.tolBawah = PENGATURAN.tolAtas;
        PENGATURAN.tolAtas = tolTukar;
      }
      if (typeof pp.tanggalOtomatis === "boolean") PENGATURAN.tanggalOtomatis = pp.tanggalOtomatis;
      if (typeof pp.getar === "boolean") PENGATURAN.getar = pp.getar;
      if (typeof pp.tema === "string" && (pp.tema === "gelap" || pp.tema === "terang" || pp.tema === "sistem")) PENGATURAN.tema = pp.tema;
    }
  }
} catch (e) { /* abaikan */ }
function simpanPengaturan() {
  try { window.localStorage.setItem(KUNCI_PENGATURAN, JSON.stringify(PENGATURAN)); } catch (e) { /* abaikan */ }
}
/* Getar halus (v4.17): 8 ms tiap ketuk numpad, 18 ms saat simpan Grid Foto.
   Mati bila saklar Getar di Pengaturan dimatikan. Jembatan native memeriksa
   mode senyap HP (vibrateMs); jalur web memakai navigator.vibrate (tanpa
   akses mode senyap). Durasi 20 ms vibrate() lama tetap ada untuk pemakai
   lain, tidak dipakai jalur ini. */
function getar(ms) {
  if (PENGATURAN.getar === false) return;
  try {
    if (window.AndroidBridge && typeof AndroidBridge.vibrateMs === "function") { AndroidBridge.vibrateMs(ms); return; }
  } catch (e) { /* abaikan: lanjut ke fallback */ }
  try {
    if (window.AndroidBridge && typeof AndroidBridge.vibrate === "function") { AndroidBridge.vibrate(); return; }
  } catch (e) { /* abaikan */ }
  try { if (navigator.vibrate) navigator.vibrate(ms); } catch (e) { /* abaikan */ }
}
/* ---------- Tema (v4.16): Gelap / Terang Sky Glass / Sesuai Sistem ----------
   Pilihan tersimpan di PENGATURAN.tema ("sistem" = bawaan). Penyelesaian:
   "terang"/"gelap" langsung, "sistem" mengikuti prefers-color-scheme
   dan ikut berubah saat mode HP diganti (tanpa restart). Diterapkan
   lewat data-tema di <html>; galeri native diberi tahu lewat jembatan
   AndroidBridge.simpanTema supaya warnanya ikut (lihat GalleryActivity). */
var TEMA_PILIHAN = ["gelap", "terang", "sistem"];
if (TEMA_PILIHAN.indexOf(PENGATURAN.tema) === -1) PENGATURAN.tema = "sistem";
var mediaTemaTerang = null;
try { mediaTemaTerang = window.matchMedia("(prefers-color-scheme: light)"); } catch (e) { mediaTemaTerang = null; }
function temaTerpecahkan() {
  if (PENGATURAN.tema === "terang") return "terang";
  if (PENGATURAN.tema === "gelap") return "gelap";
  return (mediaTemaTerang && mediaTemaTerang.matches) ? "terang" : "gelap";
}
function terapkanTema() {
  var t = temaTerpecahkan();
  document.documentElement.setAttribute("data-tema", t);
  var meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute("content", t === "terang" ? "#e8f1fe" : "#0b1220");
  if (window.AndroidBridge && typeof AndroidBridge.simpanTema === "function") {
    try { AndroidBridge.simpanTema(PENGATURAN.tema); } catch (e) { /* abaikan */ }
  }
}
if (mediaTemaTerang && typeof mediaTemaTerang.addEventListener === "function") {
  mediaTemaTerang.addEventListener("change", function () { if (PENGATURAN.tema === "sistem") terapkanTema(); });
} else if (mediaTemaTerang && typeof mediaTemaTerang.addListener === "function") {
  mediaTemaTerang.addListener(function () { if (PENGATURAN.tema === "sistem") terapkanTema(); });
}
terapkanTema();
/* Nama mesin terakhir dipakai: disimpan TERPISAH dari draft form,
   supaya tetap ada sesudah Reset dan sesudah aplikasi ditutup —
   header menampilkan nama mesin terakhir, bukan placeholder "Mesin".
   Draft form boleh berubah atau terhapus tanpa menghilangkan nama
   ini; Rincian dan teks WA membaca nilai yang sama dari S.mesin. */
var KUNCI_MESIN_TERAKHIR = "ballerworks-mesin-terakhir-v1";
var MESIN_TERAKHIR = "";
try {
  var mMentah = window.localStorage.getItem(KUNCI_MESIN_TERAKHIR);
  if (typeof mMentah === "string") MESIN_TERAKHIR = mMentah;
} catch (e) { /* abaikan */ }
function simpanMesinTerakhir() {
  MESIN_TERAKHIR = S.mesin.trim();
  try { window.localStorage.setItem(KUNCI_MESIN_TERAKHIR, MESIN_TERAKHIR); } catch (e) { /* abaikan */ }
}
/* Layar tetap nyala (Wake Lock): selalu aktif otomatis selama aplikasi
   terbuka dan terlihat — tanpa saklar di Pengaturan. Diminta ulang tiap
   aplikasi kembali terlihat. */
var wakeLockAktif = null;
function mintaLayarNyala() {
  if (!("wakeLock" in navigator)) return;
  if (wakeLockAktif) return;
  navigator.wakeLock.request("screen").then(function (wl) {
    wakeLockAktif = wl;
    wl.addEventListener("release", function () { wakeLockAktif = null; });
  }).catch(function () { /* abaikan */ });
}
document.addEventListener("visibilitychange", function () {
  if (document.visibilityState === "visible") mintaLayarNyala();
});

/* ---------- State form (cermin useState App.tsx) ---------- */
var KUNCI_DRAFT = "draft-laporan-produksi-v1";
var KOSONG = ["", "", "", ""];
var draftCache;
function ambilDraft() {
  if (draftCache !== undefined) return draftCache;
  draftCache = null;
  try {
    var mentah = window.localStorage.getItem(KUNCI_DRAFT);
    if (mentah) {
      var d = JSON.parse(mentah);
      if (d && Array.isArray(d.sisa) && Array.isArray(d.total)) draftCache = d;
    }
  } catch (e) { /* abaikan */ }
  return draftCache;
}
function empat(v) { return [(v && v[0]) || "", (v && v[1]) || "", (v && v[2]) || "", (v && v[3]) || ""]; }

var draftAwal = ambilDraft();
var S = {
  layar: "entry",
  tanggalManual: draftAwal ? (draftAwal.editingId != null || !!draftAwal.tanggalManual) : false,
  tanggal: "",
  shift: (draftAwal && draftAwal.shift) || "1",
  mesin: (draftAwal && draftAwal.mesin) || MESIN_TERAKHIR || "",
  /* Catatan TIDAK dipulihkan dari draft: versi ini tidak punya kolom
     catatan, jadi catatan warisan draft lama tidak boleh tampil di
     Rincian atau ikut terkirim ke WA tanpa pernah terlihat. */
  catatan: "",
  sisa: empat(draftAwal && draftAwal.sisa),
  total: empat(draftAwal && draftAwal.total),
  counterPrintingStr: (draftAwal && draftAwal.counterPrinting) || "",
  counterFlexlinkStr: (draftAwal && draftAwal.counterFlexlink) || "",
  akhirPekan: !!(draftAwal && draftAwal.akhirPekan),
  ballAktualStr: (draftAwal && draftAwal.ballAktual) || "",
  pressAktualStr: (draftAwal && draftAwal.pressAktual) || "",
  counterG: draftAwal && draftAwal.counterG != null ? draftAwal.counterG : null,
  editingId: draftAwal && draftAwal.editingId != null ? draftAwal.editingId : null,
  editingUpdatedAt: (draftAwal && draftAwal.editingUpdatedAt) || null,
  paletDariFoto: draftAwal ? draftAwal.editingId != null : false,
  sisaDari: (draftAwal && draftAwal.sisaDari) || null,
  hapusId: null,
  tersalinId: null,
  tersalinForm: false,
  konfirmasiReset: false,
  konfirmasiWA: false,
  konfirmasiHapusSemua: false,
  laci: false,
  setting: false,
  /* Grid Foto terbuka (lapisan penuh di atas Laporan). TIDAK disimpan
     ke draft dan tidak mengubah satu pun kolom Laporan: masuk/keluar
     Grid Foto membiarkan draft persis seperti sebelumnya. */
  gridFoto: false,
  bantuan: false,
  pesanPasang: null,
  galat: null,
  galatSimpan: null,
  info: null,
  baruTersimpan: null,
  cari: "",
  editorKonteks: null,
  /* Keadaan pil Shift TIDAK lagi disimpan sebagai boolean di sini:
     satu-satunya sumber kebenaran adalah state machine fasePilShift
     (tertutup / membuka / terbuka / menutup) di bawah — boolean
     terpisah terbukti bisa tidak sinkron dengan penanda animasi
     dan menghasilkan panel yang saling menimpa. Tidak disimpan ke
     draft — membuka aplikasi selalu mulai dari keadaan ringkas. */
  pad: null,
  rincian: false,
  /* Transisi A: true selama lembar Rincian memainkan pudar keluar
     cepat (140ms) sebelum benar-benar dilepas dari DOM oleh
     tutupRincian. Tidak disimpan ke draft. */
  rincianMenutup: false,
  kbTerbuka: false,
  menyimpan: false,
  tarikAtas: 0,
  tarikAktif: false,
  /* data riwayat */
  rows: [],
  totalRows: 0,
  hasMore: false,
  muatBerikutnya: false,
  daftarMuat: true,
  daftarGalat: false,
  ringkasan: null,
  saranData: undefined, /* undefined = belum termuat */
};
S.tanggal = S.tanggalManual ? ((draftAwal && draftAwal.tanggal) || tanggalHariIni()) : tanggalHariIni();
var sisaManualSet = {};
if (draftAwal && !draftAwal.sisaDari && draftAwal.sisa.some(function (v) { return String(v).trim() !== ""; })) {
  sisaManualSet[((draftAwal.mesin || "").trim().toLowerCase()) + "|" + (draftAwal.shift || "1")] = true;
}
if (draftAwal && Array.isArray(draftAwal.sisaManualKonteks)) {
  /* Penanda konteks manual tersimpan dari sesi sebelumnya —
     termasuk keadaan sesudah Reset yang sisa awalnya kosong:
     saran sisa awal tidak diterapkan untuk konteks ini. */
  draftAwal.sisaManualKonteks.forEach(function (k) { if (typeof k === "string" && k) sisaManualSet[k] = true; });
}
var caseSigRef = (function () {
  var cpStr = draftAwal && draftAwal.counterPrinting ? String(draftAwal.counterPrinting).trim() : "";
  var cpNum = cpStr === "" ? null : nilaiKolom(cpStr).nilai;
  var sisaCaseDraft = nilaiKolomJumlah((draftAwal && draftAwal.sisa && draftAwal.sisa[1]) || "").nilai;
  return cpNum !== null && sisaCaseDraft !== null ? cpNum + "|" + sisaCaseDraft : null;
})();
var sidikSimpanRef = null;
var tarikMulaiRef = null;
var tarikJarakRef = 0;
var ambangTarikRef = false;
var rafTarikRef = null;
/* Penanda animasi masuk satu kali: disetel handler pembuka, dipakai
   (dan dibersihkan) oleh fungsi render terkait. */
var animBaru = { rincian: false, pad: false, lembar: false, laci: false, setting: false, pekan: false };
/* ===== Siklus transisi Rincian (kunci lifecycle Transisi A,
   pola yang sama dengan state machine pil Shift) =====
   SATU objek siklus beridentitas untuk seluruh buka–tutup
   Rincian: { id, fase: "masuk" | "keluar", batasAkhir, timer }.
   Setiap buka / tutup MENCATAT siklus baru ber-id lebih besar
   dan membatalkan timer siklus sebelumnya, jadi callback basi
   dari siklus lama tidak pernah bisa melepas atau mengubah
   lembar milik siklus yang lebih baru — buka-tutup cepat
   berulang tidak menumpuk timer dan tidak meninggalkan ghost.
   Penyelesaian tutup hanya lewat selesaikanTutupRincian(id)
   yang memeriksa id ini. Durasi di sini persis durasi animasi
   CSS-nya (.anim-rincian-masuk 200ms / .anim-rincian-keluar
   140ms). Tidak disimpan ke draft. */
var DURASI_RINCIAN_MASUK = 200;
var DURASI_RINCIAN_KELUAR = 140;
var siklusRincian = null;
var idSiklusRincian = 0;
/* Gerakan pil Shift yang sedang berjalan: { dari: indeks shift
   SEBELUM pindah (0/1/2), mulai: cap waktu performance.now() saat
   ketukan }. null berarti tidak ada geseran berjalan. Disetel
   handler pilih-shift; renderHeader memakainya untuk memasang
   animasi geser — dan memasangnya ULANG dengan delay negatif pada
   render berikutnya selama jendela 300ms belum habis, supaya
   render asinkron di tengah jalan tidak memotong luncuran. */
var animShiftGerak = null;
/* ===== State machine pil Shift (perbaikan bug hunt ChatGPT,
   laporan Mas 2026-12-04 "masih saling menimpa") =====
   Cara lama menyimpan keadaan pil di BANYAK tempat yang bisa
   tidak sinkron: boolean S.pilShiftTerbuka, dua penanda animasi
   terpisah (animShiftBuka / animShiftTutup), dan tiga timer
   dengan penjaga generasi bersama. Callback tutup lama bisa
   mengubah transisi yang lebih baru, dan render akhir bisa
   membuang ruang cadangan pil sementara transform isi di bawah
   header (animasi tutup, fill both) masih aktif — hasilnya isi
   bawah membeku bergeser naik 52px menimpa kartu header.
   Cara baru: SATU state machine dengan empat fase dan SATU
   objek transisi beridentitas. Tidak ada keadaan lain yang
   boleh menyimpulkan pil tampil / tidak tampil selain fase ini.
     tertutup : pil tidak ada di DOM, tidak ada ruang band.
                (invarian ringkas)
     membuka  : transisi buka berjalan; band pil di dalam aliran
                kartu sejak frame pertama (MEKANISME SATU GARIS
                WAKTU DUA TAHAP — Pilihan A, lihat blok koreografi
                CSS-nya): tahap ruang (0–60%) lapisan permukaan
                kartu menggeser tepi bawahnya -52px ke 0 dan isi
                di bawah header meluncur turun dengan transform
                FLIP dari -52px ke 0 selagi isi band masih
                opacity 0; tahap muncul (60–100%) isi band
                memudar masuk UTUH TANPA BERGESER (animasi
                band-pil-*: hanya opacity, tanpa transform,
                tanpa clip) di dalam ruang yang sudah penuh.
     terbuka  : pil diam tampil pada tinggi band penuh.
                (invarian terbuka)
     menutup  : band pil TETAP di dalam aliran kartu selama
                tutup berjalan (ikut dirender pada fase ini);
                cermin arah buka: tahap hilang (0–40%) isi band
                memudar keluar di tempatnya sampai tidak terlihat
                (hanya opacity, tanpa clip) selagi ruang masih
                penuh, lalu tahap ruang (40–100%) isi bawah
                meluncur naik dengan transform FLIP dari 0 ke
                -52px menutup ruangnya pada garis waktu yang
                sama; render penyelesaian membuang band tepat
                saat posisi visual isi bawah persis posisi
                layout ringkasnya.
   Invarian anti-tumpuk dari mekanisme satu garis waktu: band
   selalu anak aliran kartu itu sendiri (tidak ada lapisan
   absolut / permukaan palsu), kompensasi FLIP isi bawah selalu
   persis 52px = tinggi band, kartu atas berada di atas isi
   bawah selama keduanya bertumpang sesaat, dan pil tidak
   pernah dipotong tepi mana pun — jadi tidak ada titik
   waktu, termasuk animasi yang dibekukan WebView di tengah
   jalan atau timer penyelesaian yang tertahan, di mana pil
   tampil di luar kartu, terpotong, dua lapisan bertumpuk,
   atau celah terbuka; keadaan beku terburuk adalah gerakan
   berhenti di tengah dengan pil tampil utuh setengah pudar
   di dalam kartu.
   Penyelesaian transisi bersifat ATOMIK: satu-satunya jalur yang
   mengubah fase keluar dari membuka / menutup adalah
   selesaikanTransisiPilShift(id), yang membersihkan transisi
   dan fase dalam keadaan yang sama lalu menggambarnya dalam
   SATU render. Tidak ada callback yang boleh
   menyelesaikan transisi selain yang identitasnya masih
   tercatat sebagai transisi berjalan: setiap callback
   menangkap id transisinya dan berhenti tanpa efek bila id itu
   sudah bukan yang berjalan. Membuka lagi di tengah
   tutup (atau sebaliknya) MEMBALIK transisi dari TINGGI BAND
   aktual yang terukur di DOM, bukan dari awal dan bukan dari
   tebakan waktu. */
var FASE_PIL_TERTUTUP = "tertutup";
var FASE_PIL_MEMBUKA = "membuka";
var FASE_PIL_TERBUKA = "terbuka";
var FASE_PIL_MENUTUP = "menutup";
/* Garis waktu transisi MEKANISME BAND DALAM ALIRAN (lihat
   koreografi di blok CSS band): jendela transisi state machine
   SAMA PERSIS dengan durasi semua animasi koreografinya
   (300ms untuk buka DAN tutup — satu durasi, satu easing, satu
   titik awal untuk isi band, FLIP isi bawah, dan luncuran
   indikator). Cap waktu mulai transisi dijangkar ke frame
   pertama sesudah render pemasang (lihat jangkarMulaiPilShift
   / jangkarMulaiEditor), jadi titik nol garis waktu ini adalah
   titik nol gerakan yang benar-benar terlihat. Kelas animasi
   isi band + FLIP isi bawah dihitung dari cap waktu mulai yang
   sama — satu garis waktu, satu kesimpulan — dan karena
   keadaan akhir kedua animasi persis posisi layout akhirnya,
   render penyelesaian tidak lagi menentukan apa yang terlihat:
   ia hanya membersihkan fase & kelas, kapan pun ia berjalan. */
var DURASI_BAND_BUKA = 300;
var DURASI_BAND_TUTUP = 300;
/* Pembagian tahap garis waktu Pilihan A — dipakai HANYA pemetaan
   titik balik di mulaiTransisi* dan pengukuran keterbukaan di
   tinggiBandAktual (0,6 = bobot ruang vs opacity isi). Keyframes
   CSS-nya sendiri sejak optimasi anti-slop v4.16 SATU FASE tanpa
   hold 60%/40%: ruang dan isi bergerak serentak 0 → 100% dalam
   300ms. Pemetaan ini dipertahankan apa adanya supaya pembalikan
   arah di tengah gerak tetap mulus (kontinu, monoton) tanpa
   menulis ulang state machine. */
var PECAHAN_TAHAP_RUANG = 0.6;
var DURASI_PIL_BUKA = 300;
var DURASI_PIL_TUTUP = 300;
var DURASI_GESER_PIL = 300; /* luncuran indikator + denyut tekan: garis waktu yang sama */
var TINGGI_BAND_PIL = 52; /* margin-top pil 8px + pil 44px */
var TINGGI_BAND_EDITOR = 52; /* slot sama dengan pil Shift: margin-top isi 8px + baris editor 44px */
var fasePilShift = FASE_PIL_TERTUTUP;
/* Transisi yang sedang berjalan: { id, jenis: "buka"|"tutup",
   mulai } atau null. id naik terus; callback lama yang menangkap
   id lama tidak akan pernah cocok lagi. */
var transisiPilShift = null;
var pilShiftIdSeq = 0;
var pilShiftTimerSelesai = 0;
var pilShiftTimerTahap = 0;
var pilShiftTimerMulaiTutup = 0;
var pilShiftJadwalSeq = 0;
function pilShiftAdaRuang() { return fasePilShift !== FASE_PIL_TERTUTUP; }
function batalSemuaTimerPilShift() {
  pilShiftJadwalSeq++;
  if (pilShiftTimerSelesai) { clearTimeout(pilShiftTimerSelesai); pilShiftTimerSelesai = 0; }
  if (pilShiftTimerTahap) { clearTimeout(pilShiftTimerTahap); pilShiftTimerTahap = 0; }
  if (pilShiftTimerMulaiTutup) { clearTimeout(pilShiftTimerMulaiTutup); pilShiftTimerMulaiTutup = 0; }
}
/* Kurva gerak yang SAMA PERSIS dengan CSS cubic-bezier(0.42, 0,
   0.58, 1) keluarga band (lihat blok koreografi CSS-nya),
   diselesaikan secara numerik (bisection pada parameter bezier)
   untuk menghitung titik balik arah dari posisi terukur: karena
   kurvanya identik dengan yang digambar CSS dan titik awalnya
   sendiri diukur dari posisi aktual di DOM, arah balik
   melanjutkan progres aktual — tidak ada lompatan progres di
   tengah gerak. Titik kontrol X bezier (0.42, 0.58) untuk sumbu
   waktu, Y (0, 1) untuk sumbu progres. */
function bezierPilShift(t, p1, p2) {
  var u = 1 - t;
  return 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t;
}
function easePilShift(x) {
  if (x <= 0) return 0;
  if (x >= 1) return 1;
  var lo = 0, hi = 1, t = x;
  for (var i = 0; i < 24; i++) {
    t = (lo + hi) / 2;
    if (bezierPilShift(t, 0.42, 0.58) < x) lo = t; else hi = t;
  }
  return bezierPilShift(t, 0, 1);
}
function easePilShiftBalik(y) {
  if (y <= 0) return 0;
  if (y >= 1) return 1;
  var lo = 0, hi = 1, t = y;
  for (var i = 0; i < 24; i++) {
    t = (lo + hi) / 2;
    if (bezierPilShift(t, 0, 1) < y) lo = t; else hi = t;
  }
  return bezierPilShift(t, 0.42, 0.58);
}
/* Keterbukaan band yang sedang TERLIHAT, dikodekan sebagai
   "tinggi efektif" 0..52px — inilah "posisi aktual" untuk
   melanjutkan arah balik dan serah-terima antar pil / editor,
   bukan perkiraan dari cap waktu. Koreografi Pilihan A punya
   DUA tahap (ruang lalu pil), jadi satu angka tinggi saja
   tidak cukup: selama tahap pil bergerak ruangnya diam penuh
   dan yang berubah hanya opacity isi. Keterbukaan gabungan
   u = 60% × progres ruang + 40% × opacity isi — monoton pada
   kedua arah (buka: ruang 0→1 lalu opacity 0→1; tutup:
   opacity 1→0 lalu ruang 1→0) — dan fungsi ini mengembalikannya
   sebagai u × 52 supaya semua pemakai lama (dariTinggiPx di
   mulaiTransisi*, handler serah-terima) tetap menerima skala
   yang sama; mulaiTransisi* memetakan u kembali ke titik
   garis waktu tahap yang setara. Progres ruang dibaca dari
   matriks transform terhitung .bungkus-bawah (band selalu di
   dalam aliran layout selama tampil, jadi ruang terlihat =
   52 + translateY FLIP: membuka -52→0, menutup 0→-52; diam
   terbuka 52; tanpa bungkus band di DOM berarti tertutup, 0).
   Opacity isi dibaca dari gaya terhitung .pil-shift /
   .editor-konteks-isi (1 pada keadaan diam terbuka, nilai
   animasi band-pil-* di tengah tahap pil). */
function tinggiBandAktual() {
  var bungkus = document.querySelector(".pil-shift-bungkus, .editor-konteks-bungkus");
  if (!bungkus) return 0;
  var bawah = document.querySelector(".bungkus-bawah");
  var ty = 0;
  if (bawah) {
    var m = window.getComputedStyle(bawah).transform;
    if (m && m !== "none") {
      var bagian = m.match(/matrix(?:3d)?\(([^)]+)\)/);
      if (bagian) {
        var a = bagian[1].split(",");
        ty = parseFloat(a.length === 16 ? a[13] : a[5]) || 0;
      }
    }
  }
  var fracRuang = Math.min(1, Math.max(0, (TINGGI_BAND_PIL + ty) / TINGGI_BAND_PIL));
  var isi = document.querySelector(".pil-shift, .editor-konteks-isi");
  var op = 1;
  if (isi) {
    var oTerhitung = parseFloat(window.getComputedStyle(isi).opacity);
    if (!isNaN(oTerhitung)) op = Math.min(1, Math.max(0, oTerhitung));
  }
  return (PECAHAN_TAHAP_RUANG * fracRuang + (1 - PECAHAN_TAHAP_RUANG) * op) * TINGGI_BAND_PIL;
}
/* Memulai transisi baru (membuka / menutup) dengan identitas
   baru; timer penyelesaian menangkap id itu. dariTinggiPx
   (tinggi efektif keterbukaan dari tinggiBandAktual) dipakai
   saat membalik arah di tengah transisi lawan atau
   serah-terima dari band lain: keterbukaan gabungan u
   dipetakan ke titik garis waktu tahap yang setara pada
   transisi baru — di dalam tahap ruang lewat progres ruang,
   di dalam tahap pil lewat opacity — lalu cap waktu mulai
   digeser ke belakang sebesar titik itu, supaya animasi
   transisi baru MELEWATI keadaan visual (ruang DAN opacity)
   yang sedang terlihat pada saat ini juga: gerakan berlanjut
   dari posisi visual aktual, tanpa lompatan ruang, tanpa
   lompatan opacity, dan tanpa mengulang. Pemetaan tahap:
   buka menempati ruang pada 0..60% dan pil pada 60..100%;
   tutup menempati pil pada 0..40% dan ruang pada 40..100%
   (cermin persis keyframes CSS-nya); easing di dalam tiap
   tahap adalah kurva bezier yang sama, diselesaikan
   easePilShiftBalik pada progres tahapnya. */
function mulaiTransisiPilShift(jenis, dariTinggiPx) {
  batalSemuaTimerPilShift();
  var id = ++pilShiftIdSeq;
  var durasi = jenis === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP;
  var capAwal = performance.now();
  var mulai = capAwal;
  if (typeof dariTinggiPx === "number") {
    var uPil = Math.min(1, Math.max(0, dariTinggiPx / TINGGI_BAND_PIL));
    var tPil;
    if (jenis === "buka") {
      tPil = uPil <= PECAHAN_TAHAP_RUANG
        ? PECAHAN_TAHAP_RUANG * easePilShiftBalik(uPil / PECAHAN_TAHAP_RUANG)
        : PECAHAN_TAHAP_RUANG + (1 - PECAHAN_TAHAP_RUANG) * easePilShiftBalik((uPil - PECAHAN_TAHAP_RUANG) / (1 - PECAHAN_TAHAP_RUANG));
    } else {
      tPil = uPil > PECAHAN_TAHAP_RUANG
        ? (1 - PECAHAN_TAHAP_RUANG) * easePilShiftBalik(1 - (uPil - PECAHAN_TAHAP_RUANG) / (1 - PECAHAN_TAHAP_RUANG))
        : (1 - PECAHAN_TAHAP_RUANG) + PECAHAN_TAHAP_RUANG * easePilShiftBalik(1 - uPil / PECAHAN_TAHAP_RUANG);
    }
    mulai -= tPil * durasi;
  }
  if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
    /* Tanpa gerak: garis waktu dianggap SUDAH selesai — render
       pemasang menyelesaikan transisi ini di tempat lewat
       selesaikanTransisiPilShiftBilaLewat, jadi keadaan akhir
       tampil seketika: tanpa animasi (CSS-nya memang mati pada
       mode ini) dan tanpa band yang tertinggal menunggu timer. */
    mulai = capAwal - durasi;
  }
  transisiPilShift = { id: id, jenis: jenis, mulai: mulai };
  fasePilShift = jenis === "buka" ? FASE_PIL_MEMBUKA : FASE_PIL_MENUTUP;
  var sisa = Math.max(0, durasi - (performance.now() - mulai));
  pilShiftTimerSelesai = setTimeout(function () {
    pilShiftTimerSelesai = 0;
    selesaikanTransisiPilShift(id, true);
  }, sisa);
  jangkarMulaiPilShift(id, capAwal);
}
/* Jangkar cap waktu mulai transisi ke FRAME PERTAMA sesudah
   render pemasangnya (perbaikan laporan Mas 2026-12-04: gerak
   melar terasa telat): cap waktu dicatat pada saat ketukan,
   tetapi animasi CSS baru benar-benar berjalan pada frame
   pertama yang digambar sesudah render membangun DOM barunya —
   selisihnya (satu frame atau lebih di HP lambat, ditambah
   lamanya tugas render itu sendiri) membuat seluruh hitungan
   wall-clock (delay negatif, ekor jendela, timer penyelesaian)
   mendahului gerakan yang terlihat, jadi penyelesaian tiba
   sebelum gerakan tampak selesai. Pada frame pertama itu cap
   waktu digeser maju sebesar selisihnya dan timer penyelesaian
   dijadwal ulang ke batas akhir yang baru: titik nol cap
   waktu, animasi, dan penyelesaian menjadi satu. Jangkar
   beridentitas transisi — transisi yang sudah digantikan tidak
   disentuh. Bila frame tidak pernah datang (tab di latar),
   jangkar tidak terpasang dan garis waktu asal tetap berlaku. */
function jangkarMulaiPilShift(id, capAwal) {
  if (typeof window.requestAnimationFrame !== "function") return;
  window.requestAnimationFrame(function (cap) {
    if (transisiPilShift === null || transisiPilShift.id !== id) return;
    var geser = cap - capAwal;
    if (geser <= 0) return;
    transisiPilShift.mulai += geser;
    if (pilShiftTimerSelesai) { clearTimeout(pilShiftTimerSelesai); pilShiftTimerSelesai = 0; }
    var sisa = Math.max(0, batasAkhirTransisiPil(transisiPilShift) - performance.now());
    pilShiftTimerSelesai = setTimeout(function () {
      pilShiftTimerSelesai = 0;
      selesaikanTransisiPilShift(id, true);
    }, sisa);
  });
}
/* Batas akhir garis waktu transisi (ms performance.now()):
   sama persis dengan akhir animasi band (300ms), jadi
   render penyelesaian berjalan tepat saat gerak band selesai
   — posisi visual keadaan akhir animasi dan keadaan layout
   sesudah penyelesaian identik, jadi ketepatan ini tidak
   memotong gerak apa pun. */
function batasAkhirTransisiPil(tr) {
  return tr.mulai + (tr.jenis === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP);
}
/* SATU-SATUNYA penyelesaian transisi. Bila id bukan transisi yang
   sedang berjalan (callback lama / basi), tidak mengubah apa
   pun. Bila cocok: transisi dibersihkan dan fase berpindah dalam
   keadaan yang sama, lalu (dariRender=false) SATU render
   menggambar keadaan akhir itu — pada titik itu gerakan
   sudah berhenti tepat pada geometri akhirnya: untuk buka,
   isi band & isi bawah diam di posisi layout terbukanya;
   untuk tutup, isi bawah sudah naik 52px persis ke posisi
   layout ringkasnya dan isi band sudah memudar habis tidak
   terlihat, jadi render ini hanya melepas kelas animasi,
   membuang band, dan memulihkan tepi bawah kartu pada posisi
   visual yang sama (tampilannya tidak melompat, kapan pun
   render ini berjalan). Kedua invarian fase diam (tertutup /
   terbuka) karena itu selalu terpenuhi sesudah fungsi ini. */
function selesaikanTransisiPilShift(id, dariTimer) {
  if (transisiPilShift === null || transisiPilShift.id !== id) return false;
  if (pilShiftTimerSelesai) { clearTimeout(pilShiftTimerSelesai); pilShiftTimerSelesai = 0; }
  var jenis = transisiPilShift.jenis;
  transisiPilShift = null;
  fasePilShift = jenis === "buka" ? FASE_PIL_TERBUKA : FASE_PIL_TERTUTUP;
  if (jenis === "tutup") {
    animShiftGerak = null;
    /* Pil menutup: fokus keyboard kembali ke tombol konteks
       "Shift N" pemanggilnya pada render penyelesaian di bawah
       (DOM pil yang memegang fokus ikut dibuang render itu). */
    var btnPilKembali = document.querySelector('[data-aksi="buka-shift"]');
    if (btnPilKembali) fokusKembaliKunci = kunciFokusEl(btnPilKembali);
  }
  if (dariTimer) {
    /* Render penyelesaian sekaligus menjalankan render yang
       tertunda selama gerakan — penjaga dilepas dulu supaya
       render ini tidak menunda dirinya sendiri. */
    lepasJagaAnimShift();
    render();
  }
  return true;
}
/* Pengaman di dalam render(): bila jendela transisi SUDAH lewat
   tetapi timer penyelesaiannya belum sempat berjalan (mis.
   timer tertahan di latar), selesaikan SEKARANG sebelum HTML
   dibangun — tetap lewat jalur atomik yang sama, jadi render ini
   menggambar keadaan akhir yang konsisten, bukan keadaan
   setengah. Tidak pernah menyelesaikan transisi yang jendelanya
   belum habis. */
function selesaikanTransisiPilShiftBilaLewat() {
  if (transisiPilShift === null) return;
  if (performance.now() >= batasAkhirTransisiPil(transisiPilShift)) {
    selesaikanTransisiPilShift(transisiPilShift.id, false);
  }
}
/* Membalik arah di tengah transisi: mengukur tinggi band
   aktual, lalu memulai transisi arah lawan dari tinggi itu.
   Dipakai ketukan buka-shift saat fase menutup / membuka. */
function balikArahPilShift() {
  var tinggi = tinggiBandAktual();
  var jenisBaru = fasePilShift === FASE_PIL_MENUTUP ? "buka" : "tutup";
  mulaiTransisiPilShift(jenisBaru, tinggi);
  lepasJagaAnimShift();
  render();
  mulaiJagaAnimShift((jenisBaru === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP) + 40);
}
/* Memulai fase menutup dari keadaan terbuka (atau membalik dari
   membuka). Bila tutup SUDAH berjalan, tidak melakukan apa-apa:
   transisi dan timer penyelesaiannya yang tercatat tetap satu-
   satunya yang berlaku — tidak ada jadwal ulang yang bisa
   menggeser atau membatalkannya. */
function mulaiTutupPilShift() {
  if (fasePilShift === FASE_PIL_TERTUTUP || fasePilShift === FASE_PIL_MENUTUP) return;
  if (fasePilShift === FASE_PIL_MEMBUKA) { balikArahPilShift(); return; }
  mulaiTransisiPilShift("tutup", null);
  /* Render pemasang animasi tutup tidak boleh ditunda penjaga:
     lepas dulu, render, lalu pasang penjaga lagi untuk jendela
     tutup supaya render async lain tidak membangun ulang DOM di
     tengah animasi tutup. */
  lepasJagaAnimShift();
  render();
  mulaiJagaAnimShift(DURASI_PIL_TUTUP + 40);
}
/* Jadwal mulai tutup sesudah luncuran indikator (dipakai handler
   pilih-shift). Jadwal ini beridentitas sendiri: ketukan apa pun
   yang memulai transisi / jadwal lain menaikkan pilShiftJadwalSeq
   lewat batalSemuaTimerPilShift, sehingga jadwal lama yang
   terlanjur terantre berhenti tanpa efek. Jadwal ini SENGAJA
   tidak menyentuh timer penyelesaian transisi yang sedang
   berjalan: memilih shift di tengah animasi tutup tidak boleh
   mematikan satu-satunya penyelesaian tutup itu — fase harus
   tetap berpindah ke tertutup lewat jalur atomik yang sama,
   bukan menggantung di fase menutup selamanya. */
function jadwalTutupPilShift(tundaMulai) {
  pilShiftJadwalSeq++;
  if (pilShiftTimerMulaiTutup) { clearTimeout(pilShiftTimerMulaiTutup); pilShiftTimerMulaiTutup = 0; }
  var seq = pilShiftJadwalSeq;
  pilShiftTimerMulaiTutup = setTimeout(function () {
    pilShiftTimerMulaiTutup = 0;
    if (seq !== pilShiftJadwalSeq) return;
    mulaiTutupPilShift();
  }, tundaMulai);
}
/* Menutup pil Shift SEKETIKA tanpa animasi tutup: dipakai jalur yang
   mengganti isi header saat itu juga (membuka editor Tanggal/Mesin,
   numpad, laci, Reset) — pil tidak boleh tertinggal terbuka di
   belakang editor lain, dan animasi tutup tidak perlu dimainkan
   karena perhatian pengguna sudah pindah ke editor yang dibuka.
   Langsung ke fase tertutup: tanpa transisi, tanpa ruang
   cadangan, tanpa transform — invarian ringkas berlaku seketika
   pada render pemanggil berikutnya. */
function tutupPilShiftInstan() {
  /* Fokus sedang di dalam pil (tombol pilih-shift): render
     pemanggil membuang pil ini, jadi fokus diarahkan kembali ke
     tombol konteks "Shift N". Fokus di tempat lain tidak
     disentuh — jalur instan dipakai saat perhatian pengguna
     memang sudah pindah ke editor lain. */
  var aePil = document.activeElement;
  if (aePil && aePil.getAttribute && aePil.getAttribute("data-aksi") === "pilih-shift") {
    var btnPilInstan = document.querySelector('[data-aksi="buka-shift"]');
    if (btnPilInstan) fokusKembaliKunci = kunciFokusEl(btnPilInstan);
  }
  batalSemuaTimerPilShift();
  transisiPilShift = null;
  fasePilShift = FASE_PIL_TERTUTUP;
  lepasJagaAnimShift();
}
/* ===== State machine editor Tanggal / Mesin (preview Mas
   2026-12-04: "tanggal bikin tersembunyi juga, mesin juga bikin
   tersembunyi") =====
   Editor Tanggal dan Mesin kini berperilaku PERSIS seperti pil
   Shift: tersembunyi di dalam kartu header pada keadaan ringkas,
   dan hanya muncul saat bagiannya diketuk — kartu melar slow
   smooth lewat MEKANISME BAND DALAM ALIRAN + FLIP ISI BAWAH
   yang sama dengan pil Shift (band editor anak aliran kartu,
   koreografi Pilihan A dua tahap yang sama: ruang dibuka
   permukaan kartu + FLIP isi bawah lebih dulu, isi band
   memudar masuk utuh tanpa bergeser dan tanpa clip sesudah
   ruang penuh, isi bawah menjaga jaraknya, tidak pernah
   bertumpukan; menutup =
   baris editor TETAP di aliran selama tutup berjalan, isinya
   memudar keluar dan isi bawah meluncur naik menutup
   ruangnya, baris dibuang pada render penyelesaian). Mesin
   keadaannya mencerminkan state machine pil Shift di atas
   dengan garis waktu yang sama; yang beda hanya tinggi
   bandnya (52px, slot yang sama dengan pil Shift: baris
   editor 44px + margin-top 8px)
   dan sumber kebenaran tampilnya:
   faseEditor + S.editorKonteks (jenis yang sedang tampil).
   Keduanya ditulis bersamaan oleh fungsi-fungsi di blok ini
   saja — S.editorKonteks terisi tepat selama ruang editor ada
   (membuka / terbuka / menutup) dan dikosongkan oleh
   penyelesaian transisi tutup, atomik dengan hilangnya ruang.
   Pil Shift dan editor tidak pernah tampil bersamaan: membuka
   salah satu menutup yang lain seketika (jalur instan), jadi
   transform isi bawah selalu digerakkan SATU transisi saja. */
var FASE_ED_TERTUTUP = "tertutup";
var FASE_ED_MEMBUKA = "membuka";
var FASE_ED_TERBUKA = "terbuka";
var FASE_ED_MENUTUP = "menutup";
var faseEditor = FASE_ED_TERTUTUP;
var transisiEditor = null;
var editorIdSeq = 0;
var editorTimerSelesai = 0;
var editorTimerTahap = 0;
var editorTimerFokus = 0;
/* Kunci stabil (kunciFokusEl) tombol konteks pemanggil band yang
   BARU saja menutup (editor Tanggal / Mesin atau pil Shift):
   diisi jalur penutup band, lalu dipakai render() lewat
   pulihkanFokusUmum untuk mengembalikan fokus keyboard ke
   tombol itu sesudah DOM dibangun ulang — tanpa ini fokus jatuh
   ke <body> dan pengguna keyboard kehilangan tempatnya setiap
   editor / pil menutup (risiko fokus, temuan uji regresi
   2026-12-04). Dipakai satu kali lalu dikosongkan. */
var fokusKembaliKunci = null;
function editorAdaRuang() { return faseEditor !== FASE_ED_TERTUTUP; }
function batalTimerEditor() {
  if (editorTimerSelesai) { clearTimeout(editorTimerSelesai); editorTimerSelesai = 0; }
  if (editorTimerTahap) { clearTimeout(editorTimerTahap); editorTimerTahap = 0; }
}
function batalFokusEditor() {
  if (editorTimerFokus) { clearTimeout(editorTimerFokus); editorTimerFokus = 0; }
}
/* Fokus kolom editor dipasang MENJELANG gerak melar selesai:
   memfokuskan input yang masih tersembunyi (opacity 0) di awal
   geser membuka keyboard di saat kartu belum selesai
   melar. Timer beridentitas transisi: transisi yang lebih baru
   membatalkannya lewat batalFokusEditor di mulaiTransisiEditor /
   tutupEditorInstan. prefers-reduced-motion: tanpa animasi,
   fokus langsung seperti perilaku lama. */
function jadwalFokusEditor(id) {
  batalFokusEditor();
  var jenis = S.editorKonteks;
  if (!jenis) return;
  var gerakKurangi = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  var tunda = gerakKurangi ? 0 : Math.max(0, DURASI_PIL_BUKA - 60 - (performance.now() - (transisiEditor ? transisiEditor.mulai : performance.now())));
  editorTimerFokus = setTimeout(function () {
    editorTimerFokus = 0;
    if (transisiEditor !== null && transisiEditor.id !== id) return;
    if (S.editorKonteks !== jenis) return;
    var el = document.getElementById(jenis === "mesin" ? "mesin" : "tanggal");
    if (el) { el.focus(); kursorKeAkhir(el); }
  }, tunda);
}
function mulaiTransisiEditor(jenis, dariTinggiPx) {
  batalTimerEditor();
  batalFokusEditor();
  var id = ++editorIdSeq;
  var durasi = jenis === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP;
  var capAwal = performance.now();
  var mulai = capAwal;
  if (typeof dariTinggiPx === "number") {
    /* Pemetaan tahap yang sama persis dengan
       mulaiTransisiPilShift: keterbukaan gabungan u dipetakan
       ke titik garis waktu tahap yang setara (ruang 0..60% /
       pil 60..100% saat buka; pil 0..40% / ruang 40..100%
       saat tutup), jadi serah-terima dari pil Shift dan arah
       balik editor melanjutkan ruang DAN opacity aktual
       tanpa lompatan. */
    var uEd = Math.min(1, Math.max(0, dariTinggiPx / TINGGI_BAND_EDITOR));
    var tEd;
    if (jenis === "buka") {
      tEd = uEd <= PECAHAN_TAHAP_RUANG
        ? PECAHAN_TAHAP_RUANG * easePilShiftBalik(uEd / PECAHAN_TAHAP_RUANG)
        : PECAHAN_TAHAP_RUANG + (1 - PECAHAN_TAHAP_RUANG) * easePilShiftBalik((uEd - PECAHAN_TAHAP_RUANG) / (1 - PECAHAN_TAHAP_RUANG));
    } else {
      tEd = uEd > PECAHAN_TAHAP_RUANG
        ? (1 - PECAHAN_TAHAP_RUANG) * easePilShiftBalik(1 - (uEd - PECAHAN_TAHAP_RUANG) / (1 - PECAHAN_TAHAP_RUANG))
        : (1 - PECAHAN_TAHAP_RUANG) + PECAHAN_TAHAP_RUANG * easePilShiftBalik(1 - uEd / PECAHAN_TAHAP_RUANG);
    }
    mulai -= tEd * durasi;
  }
  if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
    /* Sama seperti transisi pil Shift: tanpa gerak, garis waktu
       dianggap sudah selesai dan render pemasang menyelesaikan
       transisi ini di tempat — keadaan akhir tampil seketika. */
    mulai = capAwal - durasi;
  }
  transisiEditor = { id: id, jenis: jenis, mulai: mulai };
  faseEditor = jenis === "buka" ? FASE_ED_MEMBUKA : FASE_ED_MENUTUP;
  var sisa = Math.max(0, durasi - (performance.now() - mulai));
  editorTimerSelesai = setTimeout(function () {
    editorTimerSelesai = 0;
    selesaikanTransisiEditor(id, true);
  }, sisa);
  jangkarMulaiEditor(id, capAwal);
}
/* Jangkar cap waktu mulai transisi editor ke frame pertama
   sesudah render pemasangnya — mekanisme dan alasannya sama
   persis dengan jangkarMulaiPilShift di atas: titik nol cap
   waktu disamakan dengan frame pertama gerakan terlihat, dan
   timer penyelesaian dijadwal ulang ke batas akhir yang baru. */
function jangkarMulaiEditor(id, capAwal) {
  if (typeof window.requestAnimationFrame !== "function") return;
  window.requestAnimationFrame(function (cap) {
    if (transisiEditor === null || transisiEditor.id !== id) return;
    var geser = cap - capAwal;
    if (geser <= 0) return;
    transisiEditor.mulai += geser;
    if (editorTimerSelesai) { clearTimeout(editorTimerSelesai); editorTimerSelesai = 0; }
    var sisa = Math.max(0, batasAkhirTransisiEditor(transisiEditor) - performance.now());
    editorTimerSelesai = setTimeout(function () {
      editorTimerSelesai = 0;
      selesaikanTransisiEditor(id, true);
    }, sisa);
  });
}
function batasAkhirTransisiEditor(tr) {
  return tr.mulai + (tr.jenis === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP);
}
function selesaikanTransisiEditor(id, dariTimer) {
  if (transisiEditor === null || transisiEditor.id !== id) return false;
  if (editorTimerSelesai) { clearTimeout(editorTimerSelesai); editorTimerSelesai = 0; }
  var jenis = transisiEditor.jenis;
  transisiEditor = null;
  faseEditor = jenis === "buka" ? FASE_ED_TERBUKA : FASE_ED_TERTUTUP;
  /* Keadaan akhir tutup selalu konsisten: ruang hilang DAN jenis
     editor kosong dalam keadaan yang sama, walau penyelesaian
     datang dari jalur pemulihan (timer tahap tertahan). */
  if (jenis === "tutup") {
    /* Editor menutup: fokus keyboard kembali ke tombol konteks
       Tanggal / Mesin pemanggilnya pada render penyelesaian
       (jenis dibaca sebelum dikosongkan). */
    if (S.editorKonteks) {
      var btnEdKembali = document.querySelector('[data-aksi="editor"][data-jenis="' + S.editorKonteks + '"]');
      if (btnEdKembali) fokusKembaliKunci = kunciFokusEl(btnEdKembali);
    }
    S.editorKonteks = null;
  }
  if (dariTimer) {
    lepasJagaAnimShift();
    render();
  }
  return true;
}
function selesaikanTransisiEditorBilaLewat() {
  if (transisiEditor === null) return;
  if (performance.now() >= batasAkhirTransisiEditor(transisiEditor)) {
    selesaikanTransisiEditor(transisiEditor.id, false);
  }
}
function balikArahEditor() {
  var tinggi = tinggiBandAktual();
  var jenisBaru = faseEditor === FASE_ED_MENUTUP ? "buka" : "tutup";
  if (jenisBaru === "buka" && !S.editorKonteks) return;
  mulaiTransisiEditor(jenisBaru, tinggi);
  lepasJagaAnimShift();
  render();
  mulaiJagaAnimShift((jenisBaru === "buka" ? DURASI_PIL_BUKA : DURASI_PIL_TUTUP) + 40);
  if (jenisBaru === "buka") jadwalFokusEditor(transisiEditor.id);
}
/* Memulai tutup slow smooth editor dari keadaan terbuka (atau
   membalik dari membuka): dipakai tombol Selesai, ketuk ulang
   tombol Tanggal / Mesin yang sama, Enter, dan Escape — kartu
   kembali ringkas dengan gerakan yang sama seperti pil Shift. */
function mulaiTutupEditor() {
  if (faseEditor === FASE_ED_TERTUTUP || faseEditor === FASE_ED_MENUTUP) return;
  if (faseEditor === FASE_ED_MEMBUKA) { balikArahEditor(); return; }
  batalFokusEditor();
  mulaiTransisiEditor("tutup", null);
  lepasJagaAnimShift();
  render();
  mulaiJagaAnimShift(DURASI_PIL_TUTUP + 40);
}
/* Menutup editor SEKETIKA tanpa animasi: dipakai jalur yang
   mengganti isi header saat itu juga (membuka pil Shift, numpad,
   laci, Reset) — sama seperti tutupPilShiftInstan di arah
   sebaliknya. */
function tutupEditorInstan() {
  /* Fokus sedang di dalam editor (kolom Tanggal / Mesin atau
     tombol Selesai-nya): render pemanggil membuang editor ini,
     jadi fokus diarahkan kembali ke tombol konteks pemanggilnya.
     Fokus di tempat lain tidak disentuh. */
  var aeEd = document.activeElement;
  if (S.editorKonteks && aeEd && (aeEd.id === "mesin" || aeEd.id === "tanggal" ||
      (aeEd.getAttribute && aeEd.getAttribute("data-aksi") === "editor-tutup"))) {
    var btnEdInstan = document.querySelector('[data-aksi="editor"][data-jenis="' + S.editorKonteks + '"]');
    if (btnEdInstan) fokusKembaliKunci = kunciFokusEl(btnEdInstan);
  }
  batalTimerEditor();
  batalFokusEditor();
  transisiEditor = null;
  faseEditor = FASE_ED_TERTUTUP;
  S.editorKonteks = null;
}
/* Penjaga kelancaran animasi pil Shift (perbaikan "gerakannya masih
   patah-patah", Mas 2026-12-04): selama animasi buka, tutup,
   atau luncuran indikator (semuanya 300ms, satu garis waktu)
   masih berjalan,
   render() lain DITUNDA — render membangun ulang innerHTML seluruh
   halaman dan frame panjangnya membuat gerakan tersendat di HP,
   persis alasan penjaga animasi laci di bawah. Pemicu nyatanya:
   handler pilih-shift memanggil muatSaran(), dan render dari
   jawaban async-nya mendarat di tengah luncuran. Render yang
   memulai animasi (di handler buka-shift / pilih-shift /
   mulaiTutupPilShift) TIDAK ditunda: penjaga dipasang SESUDAH
   render itu berjalan (pola render(); mulaiAnimLaci(); yang sama),
   dan jalur yang harus merender seketika melepaskannya dulu lewat
   lepasJagaAnimShift(). Render tertunda dijalankan satu kali saat
   penjaga lepas, jadi data segar tetap masuk begitu gerakan diam.
   Timer cadangan melepas penjaga bila jendela habis, jadi penjaga
   tidak pernah menggantung render selamanya. */
var shiftAnimJalan = false;
var renderTertundaShift = false;
var shiftAnimTimer = 0;
var shiftAnimGen = 0;
function mulaiJagaAnimShift(lama) {
  shiftAnimGen++;
  shiftAnimJalan = true;
  if (shiftAnimTimer) clearTimeout(shiftAnimTimer);
  var gen = shiftAnimGen;
  shiftAnimTimer = setTimeout(function () { akhiriJagaAnimShift(gen); }, lama);
}
function akhiriJagaAnimShift(gen) {
  if (gen !== undefined && gen !== shiftAnimGen) return;
  if (!shiftAnimJalan) return;
  /* Transisi pil Shift masih berjalan: penjaga DIPERPANJANG sampai
     jendela transisi habis, bukan dilepas di tengah jalan.
     Penyelesaian transisi adalah milik selesaikanTransisiPilShift
     semata — penjaga TIDAK PERNAH memaksa render penyelesaian
     sendiri (cara lama melakukan itu dan menjadi salah satu
     jalur yang bisa membuang ruang cadangan sementara transform
     tutup masih aktif). */
  if (transisiPilShift !== null) {
    var sisaTransisi = batasAkhirTransisiPil(transisiPilShift) + 40 - performance.now();
    if (sisaTransisi > 0) {
      if (shiftAnimTimer) clearTimeout(shiftAnimTimer);
      shiftAnimTimer = setTimeout(function () { akhiriJagaAnimShift(gen); }, sisaTransisi);
      return;
    }
  }
  /* Penjaga yang sama menahan render selama transisi editor
     Tanggal / Mesin berjalan (keduanya memakai mulaiJagaAnimShift):
     jangan lepas di tengah melar editor hanya karena transisi
     pil Shift tidak ada. */
  if (transisiEditor !== null) {
    var sisaEditor = batasAkhirTransisiEditor(transisiEditor) + 40 - performance.now();
    if (sisaEditor > 0) {
      if (shiftAnimTimer) clearTimeout(shiftAnimTimer);
      shiftAnimTimer = setTimeout(function () { akhiriJagaAnimShift(gen); }, sisaEditor);
      return;
    }
  }
  shiftAnimJalan = false;
  if (shiftAnimTimer) { clearTimeout(shiftAnimTimer); shiftAnimTimer = 0; }
  if (renderTertundaShift) {
    renderTertundaShift = false;
    render();
  }
}
function lepasJagaAnimShift() {
  shiftAnimGen++;
  shiftAnimJalan = false;
  renderTertundaShift = false;
  if (shiftAnimTimer) { clearTimeout(shiftAnimTimer); shiftAnimTimer = 0; }
}
function ambilAnim(kunci, kelas) {
  if (!animBaru[kunci]) return "";
  animBaru[kunci] = false;
  return kelas;
}
/* Penjaga kelancaran animasi laci: selama panel masih meluncur
   (360ms), render() lain DITUNDA — render membangun ulang innerHTML
   dan akan membunuh animasi di tengah jalan (panel melompat/patah).
   Render tertunda dijalankan satu kali sesudah panel diam, jadi data
   segar dari segarkan()/muatSaran() tetap masuk tanpa mengganggu
   gerakan. Timer cadangan menutup penjaga bila animationend tidak
   datang (mis. prefers-reduced-motion: animasi mati, tanpa event). */
var laciAnimJalan = false;
var renderTertundaLaci = false;
var laciAnimTimer = 0;
var laciAnimGen = 0;
function mulaiAnimLaci() {
  laciAnimGen++;
  laciAnimJalan = true;
  renderTertundaLaci = false;
  if (laciAnimTimer) clearTimeout(laciAnimTimer);
  var gen = laciAnimGen;
  laciAnimTimer = setTimeout(function () { akhiriAnimLaci(gen); }, 420);
}
function akhiriAnimLaci(gen) {
  if (gen !== undefined && gen !== laciAnimGen) return;
  if (!laciAnimJalan) return;
  laciAnimJalan = false;
  if (laciAnimTimer) { clearTimeout(laciAnimTimer); laciAnimTimer = 0; }
  var panelSisa = document.getElementById("panel-laci");
  if (panelSisa) panelSisa.classList.remove("anim-laci");
  /* Cadangan bila animationend latar tidak datang: lepas juga kelas
     animasi latar di sini. Blur latar bernilai sama dengan atau
     tanpa kelas ini, jadi pelepasannya tidak mengubah tampilan. */
  var latarSisa = document.querySelector(".anim-laci-latar");
  if (latarSisa) latarSisa.classList.remove("anim-laci-latar");
  if (renderTertundaLaci) {
    renderTertundaLaci = false;
    if (S.laci) render();
  }
}

function kunciKonteks() { return S.mesin.trim().toLowerCase() + "|" + S.shift; }

/* ---------- Turunan form (cermin blok validasi & hitungan App.tsx) ---------- */
function hitungForm() {
  var sisaKolom = S.sisa.map(function (s, i) { return i >= 1 ? nilaiKolomJumlah(s) : nilaiKolom(s); });
  /* Sisa Awal Palet (indeks 0) TIDAK punya kolom isian — selnya
     memang kosong di form dan Sisa Palet dianggap 0. Kosong di
     sana berarti nilai 0 yang SAH: dianggap terisi untuk
     hitungan & validitas, bukan "belum lengkap" (permintaan Mas
     2026-12-04: Sisa Awal boleh nol — nilai 0 pada Sisa Awal
     adalah isi yang sah). Isi warisan dari laporan sebelumnya
     (bila ada) tetap dipakai apa adanya; hanya keadaan kosong
     yang dinormalkan ke 0, dan hitungan tidak berubah karena
     kosong selama ini pun sudah dihitung sebagai 0. */
  if (sisaKolom[0].nilai === null && sisaKolom[0].galat === null) {
    sisaKolom[0] = { nilai: 0, galat: null };
  }
  var counterKolom = S.counterFlexlinkStr.trim() === "" ? { nilai: null, galat: null } : nilaiKolom(S.counterFlexlinkStr);
  var counterFlexlinkNum = counterKolom.nilai;
  var counterPrintingKolom = S.counterPrintingStr.trim() === "" ? { nilai: null, galat: null } : nilaiKolom(S.counterPrintingStr);
  var counterPrintingNum = counterPrintingKolom.nilai;
  var ballAktualKolom = S.ballAktualStr.trim() === "" ? { nilai: null, galat: null } : nilaiKolom(S.ballAktualStr);
  var pressAktualKolom = S.pressAktualStr.trim() === "" ? { nilai: null, galat: null } : nilaiKolom(S.pressAktualStr);
  var ballAktualNum = ballAktualKolom.nilai;
  var pressAktualNum = pressAktualKolom.nilai;
  var totalMentahNum = S.total.map(function (s, i) { return (i >= 1 ? nilaiKolomJumlah(s) : nilaiKolom(s)).nilai || 0; });
  if (S.akhirPekan) { totalMentahNum[2] = 0; totalMentahNum[3] = 0; }
  var paletDariFlexlink = counterFlexlinkNum !== null
    ? hitungPaletDariFlexlink(counterFlexlinkNum, sisaKolom.map(function (k) { return k.nilai || 0; }), totalMentahNum, S.akhirPekan, ballAktualNum, pressAktualNum)
    : null;
  var paletDariPrinting = counterPrintingNum !== null
    ? Math.floor((counterPrintingNum + (sisaKolom[1] ? sisaKolom[1].nilai || 0 : 0)) / DUS_PER_PALLET)
    : null;
  var paletData = S.paletDariFoto ? (nilaiKolom(S.total[0] || "").nilai || 0) : null;
  var paletSumber = paletDariFlexlink !== null && paletDariFlexlink !== undefined ? paletDariFlexlink : paletDariPrinting;
  var paletEfektif = (paletSumber !== null && paletSumber !== undefined ? paletSumber : (paletData !== null ? paletData : 0));
  var paletSiap = (paletSumber !== null && paletSumber !== undefined) || paletData !== null;
  var sisaCaseNum = sisaKolom[1] ? sisaKolom[1].nilai : null;
  var caseOtomatis = counterPrintingNum !== null && sisaCaseNum !== null
    ? sisaCaseNum + counterPrintingNum - DUS_PER_PALLET * (paletDariPrinting || 0)
    : null;
  var caseSig = caseOtomatis === null ? null : counterPrintingNum + "|" + sisaCaseNum;
  var totalEfektif = [String(paletEfektif), S.total[1] || "", S.total[2] || "", S.total[3] || ""];
  var totalKolomMentah = totalEfektif.map(function (s, i) { return i >= 1 ? nilaiKolomJumlah(s) : nilaiKolom(s); });
  var totalKolom = totalKolomMentah;
  if (S.akhirPekan) {
    totalKolom = totalKolom.map(function (k, i) { return i >= 2 ? { nilai: 0, galat: null } : k; });
  }
  var caseNilaiKolom = totalKolom[1] || { nilai: null, galat: null };
  var caseBedaOtomatis = caseOtomatis !== null && caseNilaiKolom.galat === null && caseNilaiKolom.nilai !== null && caseNilaiKolom.nilai !== caseOtomatis;
  var semuaKolom = sisaKolom.concat(totalKolom);
  var adaGalatKolom = semuaKolom.some(function (k) { return k.galat !== null; });
  var adaKosong = semuaKolom.some(function (k) { return k.nilai === null && k.galat === null; });
  var lengkap = !adaGalatKolom && !adaKosong;
  /* Akhir Pekan: Bal & Pres Aktual wajib terisi DUA-DUANYA (angka 0
     eksplisit sah) sebelum form bisa Valid. Tanpa syarat ini status
     bisa "valid" padahal sisa fisik akhir pekan belum diisi sama
     sekali, karena Palet dari Counter Printing tetap terhitung dan
     Ball/Press Total memang dipaksa 0 oleh mode ini. */
  var aktualKurang = S.akhirPekan && (ballAktualNum === null || pressAktualNum === null);
  if (aktualKurang) lengkap = false;
  var sisaNum = sisaKolom.map(function (k) { return k.nilai || 0; });
  var totalNum = totalKolom.map(function (k) { return k.nilai || 0; });
  var sisaEq = toPress(sisaNum);
  var totalEq = toPress(totalNum);
  var nettoEq = totalEq - sisaEq;
  var nettoUraian = uraianHasil(sisaNum, totalNum);
  var nettoPack = nettoEq * PACK_PER_PRESS;
  var lpm3 = hitungLpm3(sisaNum, totalNum);
  var sinkron = lpm3.nettoPack === nettoPack;
  /* Akhir Pekan: Netto Pres tampilan & cek Flexlink memakai Netto Pres cek
     (form + Ball/Press Aktual); uraian & LPM3 tetap angka form. */
  var aktualEq = S.akhirPekan ? (ballAktualNum || 0) * PRESS_PER_BALL + (pressAktualNum || 0) : 0;
  var nettoPresCek = nettoEq + aktualEq;
  /* Cek Flexlink ikut berjalan PROGRESIF (permintaan Mas 2026-12-05,
     menggantikan penahanan audit M-03): begitu Counter Flexlink
     terisi, selisih dihitung dari angka yang sudah ada — kolom yang
     masih kosong (termasuk Bal/Pres Aktual akhir pekan) dihitung 0,
     sama seperti tampilan Hasil Produksi yang kini juga tampil
     progresif. Status form tetap "Belum lengkap" sampai semua kolom
     wajib terisi dan Kirim WA tetap terkunci sampai status Valid,
     jadi angka transisi ini tidak pernah terkirim sebagai hasil
     final. */
  var flexTerperiksa = counterFlexlinkNum !== null;
  var flexSelisih = !flexTerperiksa ? null : nettoPresCek - (counterFlexlinkNum || 0);
  var tolLo = Math.min(PENGATURAN.tolBawah, PENGATURAN.tolAtas);
  var tolHi = Math.max(PENGATURAN.tolBawah, PENGATURAN.tolAtas);
  var flexStatus = flexSelisih === null
    ? "Belum diisi"
    : (flexSelisih >= tolLo && flexSelisih <= tolHi ? "Cocok" : "Periksa");
  var nettoPresTampil = nettoPresCek;
  /* Counter Case dihitung dari Netto Pres FORM (nettoEq), BUKAN Netto
     Pres cek/tampil: Ball/Press Aktual akhir pekan adalah sisa fisik
     yang diteruskan ke shift berikutnya, bukan hasil yang terhitung
     counter case. Memakai nettoPresCek menaikkan Counter Case satu
     angka — contoh laporan Mas 04/12/2026 G5 Shift 2: netto form
     24.129 -> 301 (benar), netto cek 24.225 -> 302 (keliru). Di luar
     akhir pekan nettoEq == nettoPresCek, jadi perilaku tidak berubah. */
  var counterCaseTampil = counterCaseDari(nettoEq);
  /* Baris "Sisa … Ball · … Press" hanya tampil sebagai angka final
     bila Bal DAN Pres Aktual sama-sama terisi (0 eksplisit sah).
     Bila baru satu yang terisi, baris final disembunyikan dan panel
     menampilkan catatan belum lengkap (aktualSebagian) — kolom yang
     kosong tidak boleh tampil sebagai 0 seolah sudah pasti
     (temuan audit M-03). */
  var sisaAktualTampil = S.akhirPekan && ballAktualNum !== null && pressAktualNum !== null
    ? { ball: ballAktualNum, press: pressAktualNum }
    : null;
  var aktualSebagian = S.akhirPekan && (ballAktualNum === null) !== (pressAktualNum === null);
  var selisihDusG = S.counterG !== null ? lpm3.g - S.counterG : null;
  var barisBaller = [
    { label: "Sisa Awal", nilai: sisaNum, gaya: "sisa" },
    { label: "Hasil Produksi", nilai: nettoUraian, gaya: "hasil" },
    { label: "Total Hasil", nilai: totalNum, gaya: "total" },
  ];
  var barisStamp = [
    { label: "Dus", awal: sisaNum[1] || 0, akhir: totalNum[1] || 0, selisih: lpm3.dDus, pack: lpm3.b },
    { label: "Ball", awal: sisaNum[2] || 0, akhir: totalNum[2] || 0, selisih: lpm3.dBall, pack: lpm3.c },
    { label: "Press", awal: sisaNum[3] || 0, akhir: totalNum[3] || 0, selisih: lpm3.dPress, pack: lpm3.d },
  ];
  var tanggalGalat = S.tanggal !== "" && !tanggalKalenderValid(S.tanggal);
  var adaGalatCounter = counterKolom.galat !== null || counterPrintingKolom.galat !== null ||
    (S.akhirPekan && (ballAktualKolom.galat !== null || pressAktualKolom.galat !== null));
  var status = (adaGalatKolom || adaGalatCounter || tanggalGalat) ? "tidak"
    : (!lengkap || S.tanggal === "" || !paletSiap) ? "belum"
    : (nettoEq < 0 || lpm3.g < 0) ? "tidak" : "valid";
  var pesanTidakValid = tanggalGalat
    ? "Tanggal tidak ada di kalender. Periksa lagi tanggalnya."
    : adaGalatKolom
      ? "Ada angka yang tidak valid. Perbaiki kolom yang bertanda."
      : counterPrintingKolom.galat
        ? "Counter Printing tidak valid: " + counterPrintingKolom.galat + ". Betulkan atau kosongkan."
        : counterKolom.galat
          ? "Counter Flexlink tidak valid: " + counterKolom.galat + ". Betulkan atau kosongkan."
          : S.akhirPekan && (ballAktualKolom.galat || pressAktualKolom.galat)
            ? "Bal/Pres Aktual tidak valid: " + (ballAktualKolom.galat || pressAktualKolom.galat) + ". Betulkan angkanya."
            : lpm3.g < 0
              ? "Counter g negatif (" + fmt(lpm3.g) + "). Periksa lagi Dus Sisa Awal dan Palet Total Hasil."
              : "Total Hasil lebih kecil dari Sisa Awal. Periksa lagi angkanya.";
  return {
    sisaKolom: sisaKolom, totalKolom: totalKolom, totalEfektif: totalEfektif,
    counterKolom: counterKolom, counterFlexlinkNum: counterFlexlinkNum,
    counterPrintingKolom: counterPrintingKolom, counterPrintingNum: counterPrintingNum,
    ballAktualKolom: ballAktualKolom, pressAktualKolom: pressAktualKolom,
    ballAktualNum: ballAktualNum, pressAktualNum: pressAktualNum,
    paletSumber: paletSumber, paletSiap: paletSiap,
    caseOtomatis: caseOtomatis, caseSig: caseSig, caseNilaiKolom: caseNilaiKolom, caseBedaOtomatis: caseBedaOtomatis,
    adaGalatKolom: adaGalatKolom, lengkap: lengkap,
    sisaNum: sisaNum, totalNum: totalNum, nettoEq: nettoEq, nettoUraian: nettoUraian,
    nettoPack: nettoPack, lpm3: lpm3, sinkron: sinkron,
    flexSelisih: flexSelisih, flexStatus: flexStatus,
    nettoPresTampil: nettoPresTampil, counterCaseTampil: counterCaseTampil,
    sisaAktualTampil: sisaAktualTampil, selisihDusG: selisihDusG,
    barisBaller: barisBaller, barisStamp: barisStamp,
    tanggalGalat: tanggalGalat, status: status, pesanTidakValid: pesanTidakValid,
    aktualKurang: aktualKurang, aktualSebagian: aktualSebagian,
  };
}
/* Case Total Hasil semi-otomatis (cermin effect tanda tangan sumber). */
function terapkanCaseOtomatis(h) {
  if (h.caseSig === null || h.caseOtomatis === null) { caseSigRef = null; return; }
  var kolomCaseKosong = (S.total[1] || "").trim() === "";
  var padCaseTerbuka = S.pad !== null && "grup" in S.pad && S.pad.grup === "total" && S.pad.i === 1;
  if (caseSigRef === h.caseSig && (!kolomCaseKosong || padCaseTerbuka)) return;
  caseSigRef = h.caseSig;
  var target = String(h.caseOtomatis);
  if (S.total[1] !== target) {
    S.total = [S.total[0] || "", target, S.total[2] || "", S.total[3] || ""];
  }
}
/* Draft lokal (cermin efek draft App.tsx, termasuk sidik simpan). */
function simpanDraft() {
  var d = {
    tanggal: S.tanggal, tanggalManual: S.tanggalManual, shift: S.shift, mesin: S.mesin,
    catatan: "", sisa: S.sisa, total: S.total,
    cepatSisa: "", cepatTotal: "",
    counterPrinting: S.counterPrintingStr, counterFlexlink: S.counterFlexlinkStr,
    akhirPekan: S.akhirPekan, ballAktual: S.ballAktualStr, pressAktual: S.pressAktualStr,
    counterG: S.counterG, editingId: S.editingId, editingUpdatedAt: S.editingUpdatedAt,
    sisaDari: S.sisaDari,
    /* Konteks yang sisa awalnya sudah ditentukan pemakai (diisi
       manual atau dikosongkan lewat Reset): saran laporan
       sebelumnya tidak diterapkan untuk konteks ini, juga
       sesudah aplikasi dibuka lagi. */
    sisaManualKonteks: Object.keys(sisaManualSet),
  };
  try {
    if (sidikSimpanRef === JSON.stringify(d)) {
      window.localStorage.removeItem(KUNCI_DRAFT);
      draftCache = null;
      return;
    }
    window.localStorage.setItem(KUNCI_DRAFT, JSON.stringify(d));
    draftCache = d;
  } catch (e) { /* abaikan */ }
}
