
"use strict";
/* ---------- Lembar konfirmasi Reset & Bantuan (cermin App.tsx) ---------- */
/* Konfirmasi sebelum Kirim WA: pratinjau isi pesan persis seperti yang
   akan dikirim, dengan peringatan bila status Flexlink masih "Periksa"
   (tombol berubah jadi "Tetap Kirim"). WhatsApp baru dibuka sesudah
   Mas menekan tombol kirim di lembar ini. */
function renderLembarKirimWA() {
  var h = hitungForm();
  var teks = teksHasilForm();
  var periksa = h.flexStatus === "Periksa";
  var cocok = h.flexStatus === "Cocok";
  var html = '<div class="fixed inset-0 z-50 flex items-end justify-center bg-black/60 sm:items-center" role="alertdialog" aria-modal="true" aria-label="Konfirmasi kirim ke WhatsApp">' +
    '<button type="button" aria-label="Batal kirim ke WhatsApp" data-aksi="kirim-wa-batal" class="absolute inset-0 h-full w-full cursor-default"></button>' +
    '<div class="glass-strong relative w-full max-w-3xl rounded-t-[12px] px-4 py-5 pb-8 sm:rounded-[12px]' + ambilAnim("lembar", " anim-naik") + '">' +
    '<p class="font-display text-lg font-extrabold">Kirim ke WhatsApp?</p>' +
    '<p class="mt-1 text-sm text-[var(--dim)]">Periksa dulu isi pesan di bawah sebelum dikirim.</p>';
  if (periksa) {
    html += '<p role="alert" class="mt-3 px-1 py-1 text-sm font-bold text-[var(--flex-periksa)]">Flexlink masih Periksa — selisih ' + fmtBertanda(h.flexSelisih || 0) + ' Pres dari Counter Flexlink. Pastikan Total Hasil sudah benar sebelum mengirim.</p>';
  } else if (cocok) {
    html += '<p class="flex-teks-ok mt-3 px-1 py-1 text-sm font-bold">Flexlink Cocok ' + fmtBertanda(h.flexSelisih || 0) + ' Pres.</p>';
  } else {
    html += '<p class="mt-3 rounded-[8px] bg-[var(--surface-2)] px-3 py-2 text-sm font-semibold text-[var(--dim)]">Counter Flexlink belum diisi, jadi status Flexlink belum diperiksa.</p>';
  }
  html += '<div class="mt-3 rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-3 py-3"><p class="text-[11px] font-bold text-[var(--dim)]">Isi pesan</p>' +
    '<p class="mt-1 text-sm font-semibold leading-relaxed" style="white-space:pre-line">' + esc(teks) + "</p></div>" +
    '<div class="mt-4 flex gap-2">' +
    '<button type="button" data-aksi="kirim-wa-batal" class="min-h-[48px] flex-1 rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-4 font-semibold">Batal</button>' +
    '<button type="button" data-aksi="kirim-wa-ya" class="min-h-[48px] flex-1 rounded-[8px] bg-[var(--accent)] px-4 font-bold text-[var(--on-accent)]">' + (periksa ? "Tetap Kirim" : "Kirim WA") + "</button>" +
    "</div></div></div>";
  return html;
}
function renderLembarReset() {
  return '<div class="fixed inset-0 z-50 flex items-end justify-center bg-black/60 sm:items-center" role="alertdialog" aria-modal="true" aria-label="Konfirmasi reset form">' +
    '<button type="button" aria-label="Batal reset" data-aksi="reset-batal" class="absolute inset-0 h-full w-full cursor-default"></button>' +
    '<div class="glass-strong relative w-full max-w-3xl rounded-t-[12px] px-4 py-5 pb-8 sm:rounded-[12px]' + ambilAnim("lembar", " anim-naik") + '">' +
    '<p class="font-display text-lg font-extrabold">Reset form?</p>' +
    '<p class="mt-1 text-sm text-[var(--dim)]">Angka yang sudah diisi akan hilang.</p>' +
    '<div class="mt-4 flex gap-2">' +
    '<button type="button" data-aksi="reset-batal" class="min-h-[48px] flex-1 rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-4 font-semibold">Batal</button>' +
    '<button type="button" data-aksi="reset-ya" class="min-h-[48px] flex-1 rounded-[8px] bg-[var(--warn)] px-4 font-bold text-white">Reset</button>' +
    "</div></div></div>";
}
/* (Pasang Aplikasi dihapus dari Pengaturan 2026-12-07 atas perintah Mas.) */

/* ---------- Pengaturan: semuanya jadi satu di halaman Setting
   terpisah (layar penuh). Panel geser kiri TIDAK lagi berisi isi
   pengaturan langsung — di panel hanya ada akses "Setting" di bagian
   bawah yang membuka halaman ini. ---------- */
function barisPengaturan(judul, isi) {
  return '<section class="panel mt-pgap rounded-panel px-3 py-3"><h2 class="font-display text-sm font-bold">' + judul + "</h2>" + isi + "</section>";
}
function saklarPengaturan(nyala, aksi, label) {
  return '<button type="button" role="switch" aria-checked="' + nyala + '" aria-label="' + label + '" data-aksi="' + aksi + '" class="flex min-h-[44px] shrink-0 items-center px-1">' +
    '<span aria-hidden="true" style="position:relative;display:block;width:46px;height:26px;border-radius:9999px;transition:background-color 200ms ease;background-color:' + (nyala ? "var(--accent)" : "rgba(157,177,199,0.25)") + '">' +
    '<span class="saklar-kenop" style="position:absolute;top:3px;left:3px;width:20px;height:20px;border-radius:9999px;background-color:' + (nyala ? "#ffffff" : "#71879c") + ";transform:" + (nyala ? "translateX(20px)" : "translateX(0px)") + '"></span></span></button>';
}
function isiPengaturan() {
  var html = "";
  /* Tema: Gelap / Terang (Sky Glass) / Sesuai Sistem — pilihan tersimpan,
     berlaku di kalkulator, Grid Foto, dan galeri. Bawaan: Sesuai Sistem. */
  var tema = '<div class="mt-2 grid grid-cols-3 gap-2" role="group" aria-label="Tema tampilan">' +
    ["gelap", "terang", "sistem"].map(function (k) {
      var label = k === "gelap" ? "Gelap" : k === "terang" ? "Terang" : "Sesuai Sistem";
      var aktif = PENGATURAN.tema === k;
      return '<button type="button" data-aksi="tema-' + k + '" aria-pressed="' + aktif + '" class="min-h-[44px] rounded-[8px] border px-1 text-[13px] font-bold ' +
        (aktif ? 'border-[var(--accent)] bg-[var(--accent-soft)] text-[var(--accent-strong)]' : 'border-[var(--border)] bg-[var(--surface)] text-[var(--text)]') + '">' + label + '</button>';
    }).join("") + '</div>' +
    '<p class="mt-2 text-[13px] leading-relaxed text-[var(--dim)]">Sesuai Sistem mengikuti mode gelap/terang HP.</p>';
  html += barisPengaturan("Tema", tema);
  /* Tanggal otomatis */
  var tgl = '<div class="mt-2 flex items-center justify-between gap-3"><p class="text-[13px] leading-relaxed text-[var(--dim)]">Tanggal entry mengikuti hari ini dan berganti sendiri saat hari berganti.</p>' +
    saklarPengaturan(PENGATURAN.tanggalOtomatis, "tanggal-otomatis", "Tanggal otomatis") + "</div>";
  html += barisPengaturan("Tanggal Otomatis", tgl);
  /* Getar halus (v4.17): getar 8 ms saat tekan numpad, 18 ms saat simpan
     Grid Foto. Mati bila dimatikan; mode senyap HP dihormati jembatan. */
  var gtr = '<div class="mt-2 flex items-center justify-between gap-3"><p class="text-[13px] leading-relaxed text-[var(--dim)]">Getar halus saat tekan numpad dan simpan.</p>' +
    saklarPengaturan(PENGATURAN.getar, "getar", "Getar halus") + "</div>";
  html += barisPengaturan("Getar", gtr);
  /* Toleransi Flexlink: dua kolom angka ringkas, tanpa label tambahan. */
  var tol = '<div class="mt-2 grid grid-cols-2 gap-2">' +
    '<input id="tol-bawah" type="number" step="1" value="' + PENGATURAN.tolBawah + '" aria-label="Toleransi Flexlink bawah" class="tnum min-h-[44px] w-full rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-2 text-center text-base font-bold" data-input="tol-bawah">' +
    '<input id="tol-atas" type="number" step="1" value="' + PENGATURAN.tolAtas + '" aria-label="Toleransi Flexlink atas" class="tnum min-h-[44px] w-full rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-2 text-center text-base font-bold" data-input="tol-atas"></div>';
  html += barisPengaturan("Toleransi Flexlink", tol);
  /* (Baris Pasang Aplikasi dihapus 2026-12-07 atas perintah Mas.) */
  /* Tentang */
  html += barisPengaturan("Tentang", '<p class="mt-1 text-[13px] leading-relaxed text-[var(--dim)]">BallerWorks \u2014 laporan produksi Baller &amp; Stamp. Versi aplikasi v4.29.</p>');
  return html;
}
var IKON_TUTUP_LACI = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true" focusable="false"><path d="M6 6l12 12M18 6L6 18"/></svg>';
/* Ikon gir Setting: gaya Material "settings" terisi (fill), digambar
   rapi satu warna currentColor — di tombol akses Setting warnanya aksen
   cyan di dalam lingkaran lembut. */
var IKON_GIR = '<svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" focusable="false"><path d="M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.03-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z"/></svg>';
var IKON_CHEVRON_KIRI = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M15 4.5 7.5 12 15 19.5"/></svg>';
/* Ikon grid 2x2 untuk akses Grid Foto di panel samping (pilihan D2):
   empat kotak membulat, gaya garis yang sama dengan ikon lain. */
var IKON_GRID = '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><rect x="3.5" y="3.5" width="7" height="7" rx="1.8"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.8"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.8"/><rect x="13.5" y="13.5" width="7" height="7" rx="1.8"/></svg>';
/* Panel jendela melayang ¾ layar di sisi kiri (dark blur glass,
   tinggi 75dvh, posisi sedikit turun dari tepi atas layar,
   sudut membulat): pengganti akses titik tiga. Dibuka dengan
   menyentuh tulisan BallerWorks di header.
   Panel TIDAK lagi berisi isi pengaturan langsung dan TANPA
   tombol X maupun judul di dalamnya — di bagian ATAS panel ada
   akses Grid Foto bergaya garis (ikon grid 2x2 + teks, TANPA
   keterangan, garis pemisah di bawah barisnya), dan di bagian
   BAWAH panel akses "Pengaturan" tanpa kartu (ikon gir +
   chevron ›, garis pemisah di atasnya) yang membuka halaman
   Pengaturan terpisah. Tutup lewat latar, tombol Escape, atau
   geser panel ke kiri. Animasi masuk tetap mulus tanpa
   pantulan (easeOutQuint, tanpa overshoot). */
function renderLaci() {
  var kelasAnim = ambilAnim("laci", " anim-laci");
  var html = '<div class="fixed inset-0 z-50" role="dialog" aria-modal="true" aria-label="Menu">' +
    '<button type="button" aria-label="Tutup menu" data-aksi="tutup-laci" class="' + (kelasAnim ? "anim-laci-latar " : "") + 'laci-latar absolute inset-0 h-full w-full cursor-default"></button>' +
    '<aside id="panel-laci" class="laci-panel' + kelasAnim + '">' +
    '<div aria-hidden="true" style="padding-top:max(8px, calc(var(--twsa-safe-area-inset-top, 0px) + 6px))"></div>' +
    /* Akses Grid Foto (pilihan D2, digeser ke ATAS panel, gaya garis —
       Mas 2026-12-05): baris ikon grid 2x2 + teks "Grid Foto" TANPA
       keterangan di bagian atas jendela panel, dengan garis pemisah
       tipis di BAWAH barisnya (lihat .laci-atas); Pengaturan di kaki
       panel tetap dengan garis di atasnya. Bukan pil, bukan kotak. */
    '<div class="laci-atas">' +
    '<button type="button" data-aksi="buka-grid" class="akses-setting" aria-label="Grid Foto — buka Grid Foto">' +
    '<span class="akses-setting-ikon" aria-hidden="true">' + IKON_GRID + "</span>" +
    '<span class="akses-setting-teks">Grid Foto</span>' +
    '<span class="akses-setting-chevron" aria-hidden="true">' + IKON_CHEVRON + "</span></button></div>" +
    '<div class="laci-isi">';
  if (S.info) html += '<p role="status" class="mt-2 rounded-[8px] bg-[var(--accent-soft)] px-3 py-2 text-[13px] font-medium text-[var(--accent-strong)]">' + esc(S.info) + "</p>";
  if (S.galat) html += '<p role="alert" class="mt-2 rounded-[8px] bg-[var(--warn-soft)] px-3 py-2 text-[13px] font-medium text-[var(--warn)]">' + esc(S.galat) + "</p>";
  html += "</div>" +
    '<div class="laci-kaki">' +
    '<button type="button" data-aksi="buka-setting" class="akses-setting" aria-label="Pengaturan — buka halaman Pengaturan">' +
    '<span class="akses-setting-ikon" aria-hidden="true">' + IKON_GIR + "</span>" +
    '<span class="akses-setting-teks">Pengaturan</span>' +
    '<span class="akses-setting-chevron" aria-hidden="true">' + IKON_CHEVRON + "</span></button></div>" +
    "</aside></div>";
  return html;
}
/* Halaman Setting terpisah (layar penuh): semua pengaturan jadi satu —
   Tema, Tanggal Otomatis, Toleransi Flexlink, dan Tentang.
   Kembali lewat tombol Kembali atau Escape. */
function renderHalamanSetting() {
  var html = '<div class="lembar-setting" role="dialog" aria-modal="true" aria-label="Halaman Pengaturan">' +
    '<div class="glass-strong lembar-setting-dalam' + ambilAnim("setting", " anim-setting-masuk") + '">' +
    '<div class="mx-auto w-full max-w-3xl px-4 pb-16" style="padding-top:max(18px, calc(var(--twsa-safe-area-inset-top, 0px) + 12px))">' +
    '<div class="flex items-center gap-3">' +
    '<button type="button" data-aksi="tutup-setting" class="btn-kembali-setting" aria-label="Kembali dari Pengaturan">' + IKON_CHEVRON_KIRI + "<span>Kembali</span></button>" +
    '<h2 class="font-display text-xl font-extrabold">Pengaturan</h2></div>';
  if (S.info) html += '<p role="status" class="mt-2 rounded-[8px] bg-[var(--accent-soft)] px-4 py-3 text-sm font-medium text-[var(--accent-strong)]">' + esc(S.info) + "</p>";
  if (S.galat) html += '<p role="alert" class="mt-2 rounded-[8px] bg-[var(--warn-soft)] px-4 py-3 text-sm font-medium text-[var(--warn)]">' + esc(S.galat) + "</p>";
  html += isiPengaturan();
  html += "</div></div></div>";
  return html;
}

/* ---------- Render utama ---------- */
/* Kelas band-bergerak di <html> selama transisi band (pil Shift /
   editor Tanggal-Mesin) berjalan: mematikan backdrop-filter kartu
   header & dock dan memindah gradasi latar ke lapisan fixed
   selama gerak melar, supaya beban gambar per frame turun dan
   melarnya slow smooth (lihat blok CSS KELANCARAN MELAR KARTU).
   Disinkronkan dari render(): render yang memasang transisi
   menyalakan kelasnya, render penyelesaian (transisi sudah null)
   mematikannya — satu sumber kebenaran, tanpa jalur lepas
   sendiri yang bisa tertinggal menyala. */
function sinkronKelasBandBergerak() {
  var bergerak = transisiPilShift !== null || transisiEditor !== null;
  document.documentElement.classList.toggle("band-bergerak", bergerak);
}
/* Kelas FLIP transform untuk isi di bawah header
   (.bungkus-bawah) selama transisi band berjalan, dibaca dari
   garis waktu transisi yang sama dengan yang dibaca
   renderHeader untuk isi band-nya (pil Shift lebih dulu, lalu
   editor — keduanya tidak pernah berjalan bersamaan): buka =
   anim-bawah-flip-buka (dari -52px ke 0) dengan delay negatif
   sebesar waktu yang sudah berjalan; tutup =
   anim-bawah-flip-tutup (dari 0 ke -52px, karena band tetap
   di aliran selama tutup). Sesudah jendela animasi lewat
   tidak ada kelas lanjutan yang dibutuhkan: keadaan akhir
   animasi (fill both) persis posisi layout sesudah render
   penyelesaian, jadi render penyelesaian yang tertahan timer
   tidak meninggalkan perbedaan visual apa pun. */
function kelasGeserBawah() {
  var tr = transisiPilShift !== null ? transisiPilShift : transisiEditor;
  if (tr === null) return { kelas: "", gaya: "" };
  var lewat = performance.now() - tr.mulai;
  if (tr.jenis === "buka") {
    if (lewat < DURASI_BAND_BUKA) {
      return { kelas: " anim-bawah-flip-buka", gaya: ' style="animation-delay: -' + Math.round(lewat) + 'ms"' };
    }
    return { kelas: "", gaya: "" };
  }
  if (lewat < DURASI_BAND_TUTUP) {
    return { kelas: " anim-bawah-flip-tutup", gaya: ' style="animation-delay: -' + Math.round(lewat) + 'ms"' };
  }
  return { kelas: "", gaya: "" };
}
function render() {
  /* Panel laci masih meluncur: tunda render ini sampai panel diam,
     jangan bangun ulang DOM di tengah animasi (lihat mulaiAnimLaci). */
  if (laciAnimJalan && S.laci) { renderTertundaLaci = true; return; }
  /* Animasi pil Shift masih berjalan (buka / luncur / tutup): tunda
     render ini sampai gerakan selesai, jangan bangun ulang DOM di
     tengah luncuran (lihat mulaiJagaAnimShift). Render tertunda
     dijalankan satu kali oleh akhiriJagaAnimShift / penyelesaian
     transisi pil Shift, dengan keadaan terbaru. */
  if (shiftAnimJalan) { renderTertundaShift = true; return; }
  /* Fokus kolom teks yang sedang diedit (Mesin / Tanggal) dijaga
     melewati pembangunan ulang DOM: tanpa ini, render apa pun di
     tengah mengetik menghancurkan elemen input yang sedang
     difokuskan — keyboard HP tertutup dan nama mesin tidak bisa
     diganti (laporan Mas 2026-12-04). Posisi kursor ikut dijaga. */
  var elFokus = document.activeElement;
  var idFokus = elFokus && (elFokus.id === "mesin" || elFokus.id === "tanggal") ? elFokus.id : null;
  /* Kunci identitas elemen yang sedang difokuskan SEBELUM DOM lama
     dibongkar: dipakai pengelola fokus dialog (kelolaFokusDialog)
     untuk mencatat tombol pembuka dialog dan mengembalikan fokus
     ke sana sesudah dialog ditutup. */
  var kunciFokusAwal = kunciFokusEl(elFokus);
  var kursorFokus = null;
  if (idFokus === "mesin") {
    try { kursorFokus = elFokus.selectionStart; } catch (e) { kursorFokus = null; }
  }
  var h = hitungForm();
  terapkanCaseOtomatis(h);
  h = hitungForm();
  /* Palet Sisa Awal selalu "0" (cermin effect sumber). */
  if (S.sisa[0] !== "0") S.sisa = ["0", S.sisa[1] || "", S.sisa[2] || "", S.sisa[3] || ""];
  var akar = document.getElementById("akar");
  if (S.layar !== "entry") S.layar = "entry";
  /* Transisi pil Shift yang jendelanya sudah lewat diselesaikan
     DULU lewat jalur atomik state machine, sebelum satu baris
     HTML pun dibangun: render ini lalu menggambar keadaan akhir
     yang konsisten (fase tertutup = tanpa band; fase terbuka =
     band pada tinggi penuh tanpa kelas animasi). Tidak ada lagi
     "penyembuhan" terpisah yang membuang band di satu tempat dan
     membersihkan keadaan di tempat lain — pemisahan itulah yang
     dulu membuat isi bawah tertinggal bergeser menimpa kartu
     header. */
  selesaikanTransisiPilShiftBilaLewat();
  /* Pudar keluar Rincian yang jendelanya sudah lewat (timer
     tertahan di latar) diselesaikan dengan jalur atomik yang
     sama sebelum HTML dibangun — render ini menggambar keadaan
     akhir (lembar sudah lepas), bukan lembar hantu setengah
     keluar yang membeku di DOM. */
  selesaikanTutupRincianBilaLewat();
  /* Penyelesaian transisi editor Tanggal / Mesin dibaca dengan
     jalur atomik yang sama seperti pil Shift, sebelum HTML
     dibangun — satu render tidak pernah menggambar band editor
     dan keadaan fasenya dari dua kesimpulan berbeda. */
  selesaikanTransisiEditorBilaLewat();
  /* Isi di bawah header (.bungkus-bawah) meluncur dengan FLIP
     transform SATU garis waktu dengan transisi band header
     (MEKANISME BAND DALAM ALIRAN): kompensasinya selalu persis
     52px = tinggi band, jadi jarak antar kartu selalu benar
     pada setiap frame tanpa properti layout yang dianimasikan,
     dan sesudah render penyelesaian melepas kelas FLIP ini
     posisi layoutnya sama persis dengan posisi visual
     terakhirnya — tidak ada lompatan, kapan pun render itu
     berjalan. */
  var geserBawah = kelasGeserBawah();
  var html = '<div class="app-bg min-h-dvh text-[var(--text)]">';
  html += '<main class="mx-auto flex geser-mini w-full max-w-3xl flex-col pb-[116px]">' +
    '<section aria-label="Entry laporan produksi" class="flex flex-1 flex-col">' +
    '<div id="wadah-scroll" class="entry-top-pad flex flex-1 flex-col px-4 pb-4"' + (S.pad !== null ? ' style="padding-bottom:320px"' : "") + ">" +
    renderHeader(h) +
    '<div class="bungkus-bawah flex min-h-0 flex-1 flex-col' + geserBawah.kelas + '"' + geserBawah.gaya + '>' +
    renderPanelEntry(h) + renderHasil(h) + "</div>" +
    (S.rincian ? renderRincian(h) : "") +
    (S.setting ? renderHalamanSetting() : "") +
    "</div>" + renderDock() +
    (S.konfirmasiReset ? renderLembarReset() : "") +
    (S.konfirmasiWA ? renderLembarKirimWA() : "") +
    (S.laci ? renderLaci() : "") +
    (S.gridFoto ? renderGridFoto() : "") +
    (S.pad !== null ? renderNumpad(h) : "") +
    "</section></main>";
  html += "</div>";
  /* Posisi visual grid angka ditangkap SEBELUM DOM lama dibongkar
     dan dipasang kembali ke grid baru tepat sesudahnya (lihat
     tangkapPosisiVisualGrid): render penuh yang datang di tengah
     transisi melar — numpad dibuka / pindah kolom / ditutup,
     keyboard bawaan, aksi header — tidak lagi menyentakkan kolom
     mundur ke template target lama. Tangkapan yang sama memasok
     lebar grid untuk pasUkuranEkspresi tanpa bacaan layout
     sesudah innerHTML. */
  tangkapPosisiVisualGrid(document.querySelector(".bungkus-bawah"));
  akar.innerHTML = html;
  pasangPosisiVisualGrid(document.querySelector(".bungkus-bawah"));
  simpanDraft();
  pasUkuranEkspresi();
  pasLebarKolom();
  if (idFokus) {
    var elBaru = document.getElementById(idFokus);
    if (elBaru) {
      elBaru.focus({ preventScroll: true });
      if (idFokus === "mesin" && kursorFokus !== null) {
        try { elBaru.setSelectionRange(kursorFokus, kursorFokus); } catch (e) { /* abaikan */ }
      }
    }
  }
  if (S.pad !== null && S.layar === "entry") posisikanKolomPad();
  /* Fokus umum dipulihkan SEBELUM pengelola dialog: dialog yang
     terbuka mengambil alih fokus sesudahnya lewat jalurnya
     sendiri, dan pulihkanFokusUmum sendiri mundur bila ada
     dialog di DOM baru. */
  pulihkanFokusUmum(kunciFokusAwal);
  kelolaFokusDialog(kunciFokusAwal);
  /* Sinkron kelas band + jaminan blur pulih (lihat
     sinkronBlurPulih): render adalah jalur yang pasti dilewati
     sesudah transisi selesai, jadi kelas gerak tidak bisa
     tertinggal menyala dari jalur ini. */
  sinkronBlurPulih();
  /* Grid Foto: render ulang apa pun yang terjadi selagi lapisannya
     terbuka (mis. segarkan asinkron) membangun DOM-nya dari nol —
     sinkronkan kembali isi, ikatan peristiwa, dan kanvas editornya
     dari keadaan GF di memori. Keadaan Laporan tidak disentuh. */
  if (S.gridFoto && typeof gfSesudahRender === "function") gfSesudahRender();
}
/* Ekspresi penjumlahan yang sedang tampil ("9+15+30+45") harus
   terlihat PENUH TANPA mengecil dulu (permintaan Mas 2026-12-04):
   kolom aktifnya melebar sementara mengikuti kebutuhan nyata
   teksnya pada 23px (lihat templateKolomTarget — geser sejajar
   Palet Total Hasil dulu, lalu kolom lain menyesuaikan sampai
   lantainya), dan selama lebar TARGET kolomnya — yaitu lebar
   sesudah melar, dihitung dari template grid tujuan, bukan
   lebar sesaat di tengah animasi — masih menampung teks pada
   23px, fungsi ini memasang TETAP 23px. Font kolom itu BARU
   dikecilkan secukupnya (paling kecil 10px) bila sesudah melar
   MAKSIMUM ekspresi masih belum muat pada 23px di lebar target
   maksimumnya. Hanya kolom bertanda data-ekspresi yang
   disentuh; angka biasa dan total akhir tetap 23px terkunci
   (.sel-angka) seperti aturan Mas. Inline !important diperlukan
   karena .sel-angka mengunci 23px dengan !important. Ukuran font
   dipasang dari ukuran sebelumnya lalu ditransisikan ke target
   pada frame berikutnya, seirama melebar/menyempitnya kolom —
   mengikuti ketikan tanpa lompatan. */
var ctxUkurEkspresi = null;
var ukuranFontSimpan = {};
function lebarRuangEkspresi(el) {
  var grid = el.closest ? el.closest(".grid-angka-anim") : null;
  if (grid) {
    var tpl = (grid.getAttribute("data-tpl") || "").split(/\s+/);
    var bungkus = el.parentElement;
    var idx = bungkus ? Array.prototype.indexOf.call(grid.children, bungkus) : -1;
    if (tpl.length === 4 && idx >= 0) {
      var frs = tpl.map(function (s) { return parseFloat(s) || 1; });
      var jumlah = frs.reduce(function (a, b) { return a + b; }, 0);
      /* Lebar grid diambil dari TANGKAPAN posisi visual bila ada
         (jumlah piksel kolom terhitung + celah, setara clientWidth
         karena grid tanpa padding/tepi): membaca clientWidth di
         sini — tepat sesudah innerHTML dibangun ulang — memaksa
         layout sinkron KEDUA pada ketukan yang sama (forced
         reflow). Lebar wadah tidak berubah antar ketukan, jadi
         hasil hitungnya identik; bacaan langsung hanya jadi
         cadangan bila belum ada tangkapan (render pertama). */
      var lebarMentah = lebarGridTertangkap(grid);
      if (lebarMentah === null) lebarMentah = grid.clientWidth;
      var lebarGrid = lebarMentah - 18; /* 3 x gap 6px antar kolom */
      if (lebarGrid > 0 && jumlah > 0) return lebarGrid * frs[idx] / jumlah - 8;
    }
  }
  /* Ruang teks di dalam kolom: lebar elemen dikurangi padding
     (px-0.5 = 2px x2) dan border (1px x2), plus cadangan 2px. */
  return el.clientWidth - 8;
}
function pasUkuranEkspresi() {
  var els = document.querySelectorAll("input[data-ekspresi]");
  if (!els.length) return;
  if (!ctxUkurEkspresi) {
    var kanvas = document.createElement("canvas");
    ctxUkurEkspresi = kanvas.getContext("2d");
    if (!ctxUkurEkspresi) return;
  }
  ctxUkurEkspresi.font = "700 23px Manrope, Inter, sans-serif";
  /* Pola BACA-LALU-TULIS (pengurang forced reflow, perbaikan
     performa 2026-12-04): selama ini putaran ini membaca ruang
     teks (bacaan layout lewat lebarRuangEkspresi) lalu langsung
     menulis font-size, bergantian per kolom — tulisan kolom
     pertama memaksa layout ulang sebelum bacaan kolom kedua,
     jadi tiap ketukan membayar layout sinkron berulang. Kini
     SEMUA ukuran dihitung dulu (fase baca murni: ukur kanvas +
     baca ruang), baru SEMUA font-size dipasang (fase tulis
     murni). Hasil ukuran dan jalur animasinya tidak berubah. */
  var rencana = [];
  els.forEach(function (el) {
    var teks = el.value || "";
    if (!teks) return;
    var lebarTeks = ctxUkurEkspresi.measureText(teks).width;
    var ruang = lebarRuangEkspresi(el);
    if (ruang <= 0) return;
    var ukuran = lebarTeks <= ruang ? 23 : Math.max(10, Math.floor(23 * ruang / lebarTeks));
    rencana.push({ el: el, ukuran: ukuran });
  });
  rencana.forEach(function (r) {
    var el = r.el, ukuran = r.ukuran;
    var id = el.id || "";
    var sebelum = ukuranFontSimpan[id];
    ukuranFontSimpan[id] = ukuran;
    if (sebelum !== undefined && sebelum !== ukuran) {
      el.classList.add("anim-font-ekspresi");
      el.style.setProperty("font-size", sebelum + "px", "important");
      requestAnimationFrame(function () {
        if (el.isConnected) el.style.setProperty("font-size", ukuran + "px", "important");
      });
    } else {
      el.style.setProperty("font-size", ukuran + "px", "important");
    }
  });
}
/* Tangkapan posisi visual grid angka — DIBAGI dua jalur render
   (perluasan perbaikan 2026-12-04 "performa gerak masih kurang
   halus"): selama ini hanya renderLokalPad yang menangkap
   posisi visual (template piksel terhitung + ukuran font
   ekspresi) sebelum DOM dibongkar. Jalur render PENUH yang
   terjadi selagi numpad terbuka / animasi melar berjalan —
   bukaPad & pindahPad (panah), selesaiPad, keyboard bawaan,
   aksi header — memulai grid barunya dari template TARGET
   sebelumnya (lebarKolomSimpan), jadi kolom yang sedang di
   tengah transisi 600ms menyentak mundur ke target lama lalu
   mulai lagi: itulah sisa patahnya. Kini render() menangkap
   dan memasang kembali posisi yang sama persis lewat dua
   fungsi ini, jadi SEMUA jalur melanjutkan transisi dari
   tempatnya terlihat. Urutan grid di DOM tidak berubah antar
   render (struktur panel tetap), jadi pemasangan per indeks
   aman. Tangkapan yang sama juga menyimpan LEBAR grid
   (piksel) untuk lebarRuangEkspresi, supaya jalur ketukan
   tidak membaca clientWidth sesudah innerHTML (forced reflow
   kedua per ketukan). */
var tplVisualGrid = null;
var lebarVisualGrid = null;
function tangkapPosisiVisualGrid(wadah) {
  tplVisualGrid = null;
  lebarVisualGrid = null;
  if (!wadah) return;
  var tpl = [];
  var lebar = [];
  wadah.querySelectorAll(".grid-angka-anim").forEach(function (g) {
    var cs = window.getComputedStyle(g).gridTemplateColumns || "";
    tpl.push(cs);
    var jumlah = 0;
    cs.split(/\s+/).forEach(function (s) { var v = parseFloat(s); if (v > 0) jumlah += v; });
    lebar.push(jumlah > 0 ? jumlah + 18 : 0); /* + 3 celah 6px = lebar isi grid */
  });
  if (tpl.length) { tplVisualGrid = tpl; lebarVisualGrid = lebar; }
  wadah.querySelectorAll("input[data-ekspresi]").forEach(function (el) {
    if (el.id) {
      var fs = parseFloat(window.getComputedStyle(el).fontSize);
      if (fs > 0) ukuranFontSimpan[el.id] = fs;
    }
  });
}
function pasangPosisiVisualGrid(wadah) {
  if (!wadah || !tplVisualGrid) return;
  wadah.querySelectorAll(".grid-angka-anim").forEach(function (g, idx) {
    var cs = tplVisualGrid[idx];
    if (!cs) return;
    /* Grid yang sedang DIAM tepat di targetnya (selisih tiap
       kolom <= 1px dari proporsi data-tpl pada lebar tertangkap)
       TIDAK dipasangi apa pun: markup barunya sudah mulai dari
       template target itu sendiri, jadi pasLebarKolom selesai
       tanpa menjadwalkan transisi kosong dan tanpa menyalakan
       kelas melar-bergerak. Hanya grid yang benar-benar sedang
       bergerak yang dilanjutkan dari posisi visualnya. */
    var frs = (g.getAttribute("data-tpl") || "").split(/\s+/).map(function (s) { return parseFloat(s) || 0; });
    var pxs = cs.split(/\s+/).map(function (s) { return parseFloat(s) || 0; });
    if (frs.length === 4 && pxs.length === 4) {
      var jFr = frs.reduce(function (a, b) { return a + b; }, 0);
      var jPx = pxs.reduce(function (a, b) { return a + b; }, 0);
      var diam = jFr > 0 && jPx > 0;
      for (var k = 0; k < 4 && diam; k++) {
        if (Math.abs(pxs[k] - jPx * frs[k] / jFr) > 1) diam = false;
      }
      if (diam) return;
    }
    g.style.gridTemplateColumns = cs;
  });
}
function lebarGridTertangkap(grid) {
  if (!lebarVisualGrid) return null;
  var semua = document.querySelectorAll(".grid-angka-anim");
  var idx = Array.prototype.indexOf.call(semua, grid);
  var w = idx >= 0 ? lebarVisualGrid[idx] : 0;
  return w > 0 ? w : null;
}
/* Penanda gerak melar untuk kelas melar-bergerak di <html>
   (lihat blok CSS KELANCARAN MELAR KOLOM): dipanggil
   pasLebarKolom tiap kali benar-benar menjadwalkan perubahan
   template; timer tunggal digabung — ketukan berikutnya
   memperpanjang masa menyala — dan kelas lepas +-680ms
   sesudah jadwal terakhir (transisi 600ms + margin), tepat
   saat kolom diam. */
var timerMelarBergerak = null;
var melarJadwalTerakhir = 0;
function tandaiMelarBergerak() {
  document.documentElement.classList.add("melar-bergerak");
  melarJadwalTerakhir = performance.now();
  if (timerMelarBergerak) clearTimeout(timerMelarBergerak);
  timerMelarBergerak = setTimeout(function () {
    timerMelarBergerak = null;
    document.documentElement.classList.remove("melar-bergerak");
  }, 680);
}
/* Jaminan blur pulih IDENTIK sesudah transisi (perbaikan
   2026-12-04): kelas melar-bergerak / band-bergerak hanya
   mematikan backdrop-filter LEWAT kelas di <html> — nilai blur
   aslinya tidak pernah ditulis ulang di mana pun, jadi melepas
   kelas mengembalikan nilai @supports yang persis sama. Yang
   dijaga di sini adalah KEPASTIAN kelasnya lepas: timer pelepas
   melar bisa tertahan lama saat tab tidak aktif (browser
   menahan timer latar), jadi setiap render dan setiap kembali
   terlihat memeriksa tenggatnya dari cap waktu jadwal terakhir
   — lewat 700ms tanpa jadwal baru, kelas dilepas di tempat.
   Kelas band disinkronkan ulang dari keadaan transisinya
   dengan fungsi yang sama seperti di render(). */
function sinkronBlurPulih() {
  if (document.documentElement.classList.contains("melar-bergerak") &&
      performance.now() - melarJadwalTerakhir > 700) {
    if (timerMelarBergerak) { clearTimeout(timerMelarBergerak); timerMelarBergerak = null; }
    document.documentElement.classList.remove("melar-bergerak");
  }
  sinkronKelasBandBergerak();
}
/* Sesudah render: geser tiap grid angka dari template awalnya
   (keadaan lebar sebelumnya) ke template target (data-tpl), dan
   kolom label baris dari lebar awalnya ke lebar target
   (data-label-w) — transisi CSS .grid-angka-anim &
   .label-kolom-anim memainkan gerak slow smooth bergeser /
   melebar / menyempitnya, mengikuti tiap ketukan numpad termasuk
   saat kolom dibuka, dipindah, ditutup, dan saat digit dihapus.
   Tulisan & angka Palet tidak disentuh sama sekali: ukurannya
   selalu penuh dan kolom Palet Total Hasil tidak bergerak —
   geseran ke kiri terjadi di baris Sisa Awal, memakan sel
   Paletnya yang kosong sampai sejajar tepi kiri kolom Palet
   Total Hasil. Lebar kolom label baris kini selalu tetap
   78px, jadi bagian label di bawah ini tidak pernah benar-
   benar menggeser apa pun. */
function pasLebarKolom() {
  var grids = document.querySelectorAll(".grid-angka-anim");
  grids.forEach(function (g) {
    var target = g.getAttribute("data-tpl");
    if (!target) return;
    if (g.style.gridTemplateColumns === target) return;
    /* Transisi melar benar-benar akan berjalan: nyalakan kelas
       melar-bergerak SEBELUM frame pertamanya supaya beban
       gambar per frame sudah ringan dari awal gerak. */
    tandaiMelarBergerak();
    requestAnimationFrame(function () {
      if (g.isConnected) g.style.gridTemplateColumns = target;
    });
  });
  var labels = document.querySelectorAll("[data-label-w]");
  labels.forEach(function (el) {
    var targetW = el.getAttribute("data-label-w");
    if (!targetW) return;
    if (el.style.width === targetW + "px") return;
    requestAnimationFrame(function () {
      if (el.isConnected) el.style.width = targetW + "px";
    });
  });
}
/* Kolom aktif pad terlihat penuh di atas panel numpad (cermin effect sumber).
   Pemeriksaannya DIGABUNG (pengurang forced reflow per ketukan,
   perbaikan 2026-12-04): selama ini setiap panggilan — termasuk
   setiap ketukan numpad lewat renderLokalPad — menjadwalkan
   timeout sendiri dan masing-masing membaca dua
   getBoundingClientRect, menumpuk layout paksa sesudah render.
   Kini hanya SATU pemeriksaan yang menunggu dan berjalan 90ms
   sesudah panggilan TERAKHIR dalam satu rangkaian: posisi
   vertikal kolom aktif tidak berubah antar ketukan (yang
   berubah hanya lebar kolomnya), jadi keputusan gulirnya
   identik, dan bacaan layout turun jadi paling banyak satu
   kali per rangkaian ketukan. */
var timerPosisiPad = null;
function posisikanKolomPad() {
  var pad = S.pad;
  if (!pad) return;
  var id = "kolom" in pad
    ? (pad.kolom === "cp" ? "counter-printing" : pad.kolom === "cf" ? "counter-flexlink" : pad.kolom === "ball" ? "ball-aktual" : "press-aktual")
    : pad.grup + "-" + (SATUAN_INPUT[pad.i] || "");
  if (timerPosisiPad) clearTimeout(timerPosisiPad);
  timerPosisiPad = setTimeout(function () {
    timerPosisiPad = null;
    var el = document.getElementById(id);
    var panel = document.getElementById("panel-pad");
    if (!el || !panel) return;
    var r = el.getBoundingClientRect();
    var batasBawah = panel.getBoundingClientRect().top - 12;
    if (r.bottom > batasBawah) window.scrollBy({ top: r.bottom - batasBawah, behavior: "smooth" });
    else if (r.top < 8) window.scrollBy({ top: r.top - 8, behavior: "smooth" });
  }, 90);
}
