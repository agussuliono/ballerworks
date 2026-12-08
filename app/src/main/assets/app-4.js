
"use strict";
/* ---------- Rincian layar penuh (Opsi B, cermin App.tsx) ---------- */
/* Lifecycle Transisi A terkunci pada siklusRincian (lihat deklarasi
   siklusnya): buka mencatat siklus "masuk" baru, tutup mencatat
   siklus "keluar" baru dan memasang SATU timer pelepasan yang
   terikat id siklus itu. Selama pudar keluar, renderRincian
   menggambar lembar sebagai layar yang keluar — inert,
   aria-hidden, pointer-events none, tanpa role dialog — jadi ia
   tidak menerima sentuhan / fokus / gulir dan jebakan fokus modal
   melepasnya sejak frame pertama; fokus pulang ke tombol Lihat
   Rincian pada render yang sama. Gerak dikurangi menutup seketika
   dan bersih, tanpa timer sama sekali. */
function catatSiklusRincian(fase) {
  idSiklusRincian += 1;
  siklusRincian = {
    id: idSiklusRincian,
    fase: fase,
    batasAkhir: performance.now() + (fase === "keluar" ? DURASI_RINCIAN_KELUAR : DURASI_RINCIAN_MASUK),
    timer: 0
  };
  return idSiklusRincian;
}
function batalkanSiklusRincian() {
  if (siklusRincian && siklusRincian.timer) clearTimeout(siklusRincian.timer);
  siklusRincian = null;
}
function bukaRincian() {
  /* Siklus lama — termasuk timer pelepasan pudar keluar yang masih
     menunggu — dibatalkan SEBELUM siklus masuk baru dicatat: timer
     basi tidak pernah bisa melepas lembar yang baru dibuka ini. */
  batalkanSiklusRincian();
  catatSiklusRincian("masuk");
  S.rincianMenutup = false;
  S.rincian = true;
  animBaru.rincian = true;
  render();
}
function tutupRincian() {
  if (!S.rincian) return;
  if (gerakDikurangi) {
    /* Seketika dan bersih: tidak ada siklus / timer yang tertinggal. */
    batalkanSiklusRincian();
    S.rincianMenutup = false;
    S.rincian = false;
    render();
    return;
  }
  if (S.rincianMenutup) return; /* Tutup sudah berjalan: jangan menumpuk timer kedua. */
  var id = catatSiklusRincian("keluar");
  S.rincianMenutup = true;
  /* Fokus pulang ke tombol Lihat Rincian sejak frame pertama pudar
     keluar (bukan menunggu lembar lepas): render di bawah memakai
     kunci ini lewat pulihkanFokusUmum, dan pengelola dialog juga
     mengembalikan fokus ke tombol pembuka yang sama. */
  var btnBuka = document.querySelector('[data-aksi="rincian-buka"]');
  if (btnBuka) fokusKembaliKunci = kunciFokusEl(btnBuka);
  render();
  if (siklusRincian && siklusRincian.id === id) {
    siklusRincian.timer = setTimeout(function () { selesaikanTutupRincian(id, true); }, DURASI_RINCIAN_KELUAR);
  }
}
/* SATU-SATUNYA penyelesaian tutup Rincian. Id yang tidak cocok
   dengan siklus berjalan (timer basi dari siklus lama) tidak
   mengubah apa pun. */
function selesaikanTutupRincian(id, dariTimer) {
  if (siklusRincian === null || siklusRincian.id !== id || siklusRincian.fase !== "keluar") return false;
  if (siklusRincian.timer) clearTimeout(siklusRincian.timer);
  siklusRincian = null;
  S.rincianMenutup = false;
  S.rincian = false;
  if (dariTimer) render();
  return true;
}
/* Pengaman di dalam render(): jendela pudar keluar SUDAH lewat
   tetapi timernya belum sempat berjalan (timer tertahan saat
   aplikasi di latar) — selesaikan sekarang lewat jalur atomik
   yang sama sebelum HTML dibangun, jadi tidak ada lembar hantu
   yang tertinggal menggantung di DOM. */
function selesaikanTutupRincianBilaLewat() {
  if (siklusRincian === null || siklusRincian.fase !== "keluar") return;
  if (performance.now() >= siklusRincian.batasAkhir) {
    selesaikanTutupRincian(siklusRincian.id, false);
  }
}
function renderRincian(h) {
  var kelasPudar = S.rincianMenutup ? " anim-rincian-keluar" : ambilAnim("rincian", " anim-rincian-masuk");
  /* Selama pudar keluar lembar adalah layar yang KELUAR: inert +
     aria-hidden + pointer-events none (tidak menerima sentuhan,
     fokus, maupun gulir) dan TANPA role dialog / aria-modal —
     jebakan fokus modal melepasnya sejak frame pertama keluar,
     jadi fokus bisa pulang ke tombol Lihat Rincian sementara
     pudarnya masih berjalan, dan tidak ada sisa dialog hantu
     yang ditahan pengelola fokus sesudah lembar lepas. */
  var pembukaLembar = S.rincianMenutup
    ? '<div class="fixed inset-0 z-50" aria-hidden="true" inert style="pointer-events:none">'
    : '<div class="fixed inset-0 z-50" role="dialog" aria-modal="true" aria-label="Lembar Rincian Laporan">';
  var html = pembukaLembar +
    '<div class="glass-rincian h-full w-full' + kelasPudar + '">' +
    '<div id="rincian-scroll" class="h-full overflow-y-auto">' +
    '<div id="rincian-isi" class="mx-auto flex geser-mini-isi w-full max-w-3xl flex-col px-4 pb-6 pt-3 sm:px-5">' +
    '<div class="flex items-start justify-between gap-3"><div>' +
    '<h2 class="font-display text-xl font-extrabold">Rincian Laporan</h2>' +
    '<p class="mt-0.5 text-sm text-[var(--dim)]">' + formatTanggal(S.tanggal) + " · Shift " + S.shift + " · Mesin " + esc(S.mesin.trim() || "—") + "</p></div>" +
    '<button type="button" data-aksi="rincian-tutup" aria-label="Tutup Rincian" class="shrink-0 rounded-[8px] bg-[var(--surface-2)] px-4 text-sm font-bold min-h-[44px]">Tutup</button></div>';
  if (S.catatan.trim() !== "") {
    html += '<p class="mt-2 text-sm text-[var(--dim)]">Catatan: ' + esc(S.catatan.trim()) + "</p>";
  }
  if (h.status === "tidak") {
    html += '<p class="mt-2 rounded-[8px] bg-[var(--warn-soft)] px-3 py-2 text-sm font-semibold text-[var(--warn)]">' + esc(h.pesanTidakValid) + "</p>";
  }
  html += '<div class="mt-2 grid grid-cols-3 gap-2 border-y border-[var(--border)] py-3" style="grid-template-columns:minmax(0,1fr) minmax(0,1fr) minmax(0,1.18fr)">' +
    '<div class="min-w-0 px-1 text-center"><p class="text-[11px] font-semibold text-[var(--dim)]">Counter Case</p>' +
    (h.status !== "tidak"
      ? '<p class="font-display tnum mt-1 whitespace-nowrap text-[20px] font-extrabold leading-tight text-[var(--cyan)]">' + fmtRincian(h.counterCaseTampil) + "</p>"
      : '<p class="font-display tnum mt-1 whitespace-nowrap text-[20px] font-extrabold leading-tight text-[var(--cyan)]">–</p>') + "</div>" +
    '<div class="min-w-0 border-l border-[var(--border)] px-1 text-center"><p class="text-[11px] font-semibold text-[var(--dim)]">Netto Pres</p>' +
    (h.status !== "tidak"
      ? '<p class="font-display tnum mt-1 whitespace-nowrap text-[20px] font-extrabold leading-tight text-[var(--cyan)]">' + fmtRincian(h.nettoPresTampil) + "</p>"
      : '<p class="font-display tnum mt-1 whitespace-nowrap text-[20px] font-extrabold leading-tight text-[var(--cyan)]">–</p>') + "</div>" +
    '<div class="min-w-0 border-l border-[var(--border)] px-1 text-center"><p class="text-[11px] font-semibold text-[var(--dim)]">Flexlink</p>' +
    '<p class="mt-1.5">' + PillStatusFlexlink(h.flexSelisih !== null, h.flexStatus === "Cocok", h.flexSelisih, true) + "</p></div></div>";
  /* Kepala (judul + strip Counter Case/Netto/Flexlink) dan kedua form
     berada di dalam rincian-isi yang sama: satu wadah gulir, satu gerakan
     gulir & pantul untuk seluruh lembar, tidak lagi kepala diam terpisah
     sementara isi di bawahnya yang bergerak sendiri. */
  /* Form Baller */
  html += '<section aria-label="Rincian Form Baller" class="mt-4">' +
    '<h3 class="text-[13px] font-extrabold uppercase tracking-[0.14em] text-[var(--hasil)]">Form Baller</h3>' +
    '<div role="table" aria-label="Tabel Sisa Awal, Hasil Produksi, dan Total Hasil Form Baller">' +
    '<div role="row" class="grid min-h-[44px] items-center border-b border-[var(--border)]" style="grid-template-columns:' + GRID_RINCIAN + '">' +
    '<span role="columnheader" class="py-1 pl-1 pr-1 text-[11px] font-bold leading-[1.25] text-[var(--dim)]">Keterangan</span>';
  SATUAN_URAIAN.forEach(function (s) {
    html += '<span role="columnheader" class="py-1 pl-1 pr-1 text-center text-[11px] font-bold leading-[1.25] text-[var(--dim)]">' + s + "</span>";
  });
  html += "</div>";
  h.barisBaller.forEach(function (b) {
    html += '<div role="row" class="grid min-h-[56px] items-center ' + (b.gaya === "total" ? "border-t border-[var(--border-strong)]" : "border-b border-[var(--border)]") + '" style="grid-template-columns:' + GRID_RINCIAN + '">' +
      '<span role="rowheader" class="py-1 pl-1 pr-1 text-[13px] leading-[1.25] ' + (b.gaya === "sisa" ? "font-semibold" : "font-bold") + '">' + b.label + "</span>";
    if (b.gaya === "hasil" && h.status === "tidak") {
      /* Baris hasil saat TIDAK valid: satu teks penanda belum-dihitung
         merentang, bukan garis "—" di tiap sel (perbaikan P0
         audit). Selama belum lengkap baris ini ikut tampil
         progresif seperti panel utama (permintaan Mas 2026-12-05). */
      html += '<span role="cell" class="py-1 pl-1 pr-1 text-[13px] font-semibold text-[var(--dim)]" style="grid-column:2 / -1">Belum dihitung</span>';
    } else {
      b.nilai.forEach(function (n, i) {
        html += '<span role="cell" class="tnum py-1 pl-1 pr-1 text-center text-sm ' +
          (b.gaya === "hasil" ? "font-bold text-[var(--hasil)]" : b.gaya === "sisa" ? "font-medium" : "font-bold") + '">' +
          (b.gaya === "sisa" && i === 0 ? "" : fmtRincian(n)) + "</span>";
      });
    }
    html += "</div>";
  });
  html += "</div></section>";
  /* Form Stamp */
  html += '<section aria-label="Rincian Form Stamp" class="mt-6 flex flex-1 flex-col">' +
    '<h3 class="mb-1.5 text-[13px] font-extrabold uppercase tracking-[0.14em] text-[var(--hasil)]">Form Stamp</h3>' +
    '<div class="grid grid-cols-3 border-y border-[var(--border)] py-3.5">';
  var strip = [
    /* Ringkasan pertama Form Stamp adalah Counter Case (permintaan Mas
       2026-12-04), memakai nilai Counter Case yang sama dengan strip
       kepala Rincian & panel Hasil Produksi — BUKAN Counter Printing. */
    { label: "Counter Case", nilai: h.status !== "tidak" ? fmtRincian(h.counterCaseTampil) : null },
    { label: "Output Palet", nilai: h.status !== "tidak" ? fmtRincian(h.lpm3.pallet) : null },
    { label: "Konversi ke Pack (bagian Palet)", nilai: h.status !== "tidak" ? fmtRincian(h.lpm3.a) : null },
  ];
  strip.forEach(function (s, i) {
    html += '<div class="min-w-0 px-2 text-center ' + (i > 0 ? "border-l border-[var(--border)]" : "") + '">' +
      '<p class="text-[11px] font-semibold leading-[1.25] text-[var(--dim)]">' + s.label + "</p>" +
      (s.nilai !== null
        ? '<p class="font-display tnum mt-1 whitespace-nowrap text-[17px] font-extrabold leading-none">' + s.nilai + "</p>"
        : '<p class="font-display tnum mt-1 whitespace-nowrap text-[17px] font-extrabold leading-none">–</p>') + "</div>";
  });
  html += '</div><div role="table" aria-label="Tabel Sisa Form Stamp" class="mb-3 mt-2 flex flex-1 flex-col">' +
    '<div role="row" class="grid min-h-[44px] items-center border-b border-[var(--border)]" style="grid-template-columns:' + GRID_STAMP + '">' +
    '<span role="columnheader" class="py-1 pl-1 pr-1 text-[11px] font-bold leading-[1.25] text-[var(--dim)]">Satuan</span>';
  ["Sisa Awal", "Sisa Akhir", "Sisa", "Pack"].forEach(function (hd) {
    html += '<span role="columnheader" class="py-1 pl-1 pr-1 text-[11px] font-bold leading-[1.25] text-[var(--dim)] ' + (hd === "Pack" ? "text-right" : "text-center") + '">' + hd + "</span>";
  });
  html += "</div>";
  h.barisStamp.forEach(function (b) {
    html += '<div role="row" class="grid flex-1 min-h-[56px] items-center border-b border-[var(--border)]" style="grid-template-columns:' + GRID_STAMP + '">' +
      '<span role="rowheader" class="py-1 pl-1 pr-1 text-[13px] font-semibold leading-[1.25]">' + b.label + "</span>" +
      '<span role="cell" class="tnum py-1 pl-1 pr-1 text-center text-sm font-medium">' + fmtRincian(b.awal) + "</span>" +
      '<span role="cell" class="tnum py-1 pl-1 pr-1 text-center text-sm font-medium">' + fmtRincian(b.akhir) + "</span>" +
      '<span role="cell" class="tnum py-1 pl-1 pr-1 text-center text-sm font-bold text-[var(--accent-strong)]">' + (h.status !== "tidak" ? fmtBertandaRincian(b.selisih) : "–") + "</span>" +
      '<span role="cell" class="tnum py-1 pl-1 pr-1 text-right text-sm font-semibold text-[var(--hasil)]">' + (h.status !== "tidak" ? fmtRincian(b.pack) : "–") + "</span></div>";
  });
  html += "</div>" +
    '<div class="strip-netto mt-auto flex items-baseline justify-between gap-3 rounded-[10px] border border-[var(--glass-border)] px-4 py-3.5">' +
    '<span class="font-bold">Netto Hasil Produksi</span>' +
    (h.status !== "tidak"
      ? '<span class="netto-pack tnum shrink-0 whitespace-nowrap text-[var(--lime-soft)]"><span class="font-display text-[25px] font-extrabold leading-none">' + fmtRincian(h.lpm3.nettoPack) + '</span><span class="ml-1.5 text-sm font-bold">Pack</span></span>'
      : '<span class="shrink-0 text-sm font-semibold text-[var(--dim)]">–</span>') +
    "</div>";
  /* m-14: peringatan "Netto Pack berbeda dari Form Baller" dihapus —
     sinkron selalu benar secara aljabar, jadi peringatan itu tidak
     pernah tampil. */
  if (h.selisihDusG !== null && h.selisihDusG !== 0) {
    html += '<p class="mt-2 text-sm font-semibold text-[var(--warn)]">Counter g asli dan g hitungan berbeda ' + fmt(h.selisihDusG) + " Dus. Periksa Sisa Akhir Dus. g asli tidak diubah.</p>";
  }
  html += "</section></div></div></div></div>";
  return html;
}

/* ---------- Dock dasar layar ---------- */
function renderDock() {
  var gayaDock = "padding-bottom:env(safe-area-inset-bottom)" + (S.kbTerbuka || S.pad !== null ? ";display:none" : "");
  var html = '<div class="glass-bar fixed inset-x-0 bottom-0 z-40" style="' + gayaDock + '">' +
    '<div class="mx-auto w-full max-w-3xl px-4 pb-2 pt-2">';
  if (S.editingId) {
    html += '<button type="button" data-aksi="batal-ubah" class="tekan-utama mb-2 w-full rounded-[8px] border border-[var(--border)] bg-[var(--surface)] px-4 text-sm font-semibold min-h-[44px]">Batal Ubah</button>';
  }
  html += '<button type="button" aria-expanded="' + S.rincian + '" data-aksi="rincian-buka" class="flex min-h-[44px] w-full items-center justify-center px-1 py-0.5">' +
    '<span class="tekan-utama flex h-10 w-full items-center justify-center rounded-[8px] border border-[var(--glass-border)] bg-[var(--glass)] px-4 text-sm font-bold text-[var(--text)]">Lihat Rincian</span></button>' +
    '<div class="grid grid-cols-2 gap-2" role="group" aria-label="Kirim hasil ke WhatsApp atau reset form">' +
    '<button type="button" data-aksi="kirim-wa" class="flex min-h-[44px] items-center justify-center px-0.5 py-[2px]">' +
    '<span class="tekan-utama aksi-gradasi flex h-[36px] w-full items-center justify-center rounded-[8px] border border-[var(--glass-border)] bg-[var(--glass)] px-3 text-[12.5px] font-semibold text-[var(--text)]">Kirim ke WA</span></button>' +
    '<button type="button" data-aksi="reset-buka" class="flex min-h-[44px] items-center justify-center px-0.5 py-[2px]">' +
    '<span class="tekan-utama flex h-[36px] w-full items-center justify-center rounded-[8px] border border-[var(--glass-border)] bg-[var(--glass)] px-3 text-[12.5px] font-bold text-[var(--text)]">Reset</span></button></div>' +
    "</div></div>";
  return html;
}

/* ---------- Numpad dalam aplikasi (layout H9c2, cermin App.tsx) ---------- */
var SVG_HAPUS = '<svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M10.6 4.6H19.9a1.6 1.6 0 0 1 1.6 1.6v11.6a1.6 1.6 0 0 1-1.6 1.6h-9.3a2 2 0 0 1-1.62-.84L4.1 13.05a1.5 1.5 0 0 1 0-2.1l4.88-5.51a2 2 0 0 1 1.62-.84Z" /><path d="m12 9.2 5.6 5.6M17.6 9.2l-5.6 5.6" /></svg>';
var SVG_TAMBAH = '<svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true" focusable="false"><path d="M12 5v14M5 12h14" /></svg>';
function svgPanah(kiri) {
  return '<svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="' + (kiri ? "m14.5 5.5-6.5 6.5 6.5 6.5" : "m9.5 5.5 6.5 6.5-6.5 6.5") + '" /></svg>';
}
function galatPadAktif(h) {
  var t = S.pad;
  if (!t) return null;
  if ("grup" in t) return (t.grup === "sisa" ? h.sisaKolom : h.totalKolom)[t.i] ? (t.grup === "sisa" ? h.sisaKolom : h.totalKolom)[t.i].galat : null;
  if (t.kolom === "cp") return h.counterPrintingKolom.galat;
  if (t.kolom === "ball") return h.ballAktualKolom.galat;
  if (t.kolom === "press") return h.pressAktualKolom.galat;
  return h.counterKolom.galat;
}
function renderNumpad(h) {
  var pad = S.pad;
  var labelPad = "grup" in pad
    ? "Numpad " + (pad.grup === "sisa" ? "Sisa Awal" : "Total Hasil") + " " + (SATUAN_INPUT[pad.i] || "")
    : "Numpad " + NAMA_PAD_KOLOM[pad.kolom];
  var html = '<div id="panel-pad" role="group" aria-label="' + labelPad + '" class="glass-pad fixed inset-x-0 bottom-0 z-40 px-2 pt-2' + ambilAnim("pad", " anim-naik") + '" style="padding-bottom:max(0.5rem, env(safe-area-inset-bottom))">' +
    '<div class="mx-auto w-full max-w-3xl">';
  var g = galatPadAktif(h);
  if (g !== null) {
    var sumberStr = "grup" in pad ? (pad.grup === "sisa" ? S.sisa : S.total)[pad.i] || "" : "";
    html += '<p role="alert" class="mt-1 px-1 text-xs font-semibold text-[var(--warn)]">' + esc(g) +
      ("grup" in pad && sumberStr.endsWith("+") ? " — ketik angka lanjutannya atau hapus tanda +." : "") + "</p>";
  }
  html += '<div class="mt-2 grid grid-cols-4 gap-1.5">';
  /* v4.24 (Mas): hapus di atas, + di bawahnya; entry tanpa + hapus tetap di atas. */
  var tombol = "kolom" in pad
    ? ["1", "2", "3", "hapus", "4", "5", "6", "", "7", "8", "9", "kiri", "", "0", "", "kanan"]
    : ["1", "2", "3", "hapus", "4", "5", "6", "+", "7", "8", "9", "kiri", "", "0", "", "kanan"];
  tombol.forEach(function (t, idx) {
    if (t === "") {
      html += '<div aria-hidden="true"></div>';
      return;
    }
    if (t === "kiri" || t === "kanan") {
      html += '<button type="button" aria-label="' + (t === "kiri" ? "Pindah ke kolom sebelumnya" : "Pindah ke kolom berikutnya") + '" data-aksi="pad-panah" data-arah="' + (t === "kiri" ? "-1" : "1") + '" class="tnum flex min-h-[56px] items-center justify-center rounded-[8px] ' +
        (t === "kanan"
          ? "bg-[var(--accent)] text-[var(--on-accent)] shadow-[inset_0_1px_0_rgba(255,255,255,0.25)]"
          : "border border-[rgba(148,197,248,0.1)] text-[var(--text)] shadow-[inset_0_1px_0_rgba(255,255,255,0.07)]") + '"' +
        (t === "kiri" ? ' style="background:rgba(41, 56, 82, 0.55)"' : "") + ">" + svgPanah(t === "kiri") + "</button>";
      return;
    }
    html += '<button type="button" aria-label="' + (t === "+" ? "Tanda tambah" : t === "hapus" ? "Hapus angka terakhir" : "Angka " + t) + '" data-aksi="pad-tekan" data-tombol="' + t + '" class="tnum flex min-h-[56px] items-center justify-center rounded-[8px] border border-[rgba(148,197,248,0.1)] text-[24px] font-semibold text-[var(--text)] shadow-[inset_0_1px_0_rgba(255,255,255,0.07)]" style="background:' +
      (t === "+" || t === "hapus" ? "rgba(41, 56, 82, 0.55)" : "rgba(15, 23, 38, 0.5)") + '">' +
      (t === "hapus" ? SVG_HAPUS : t === "+" ? SVG_TAMBAH : t) + "</button>";
  });
  html += "</div></div></div>";
  return html;
}
