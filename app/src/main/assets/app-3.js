
"use strict";
/* ---------- Komponen render (struktur & kelas disalin dari App.tsx) ---------- */
function PillStatusFlexlink(sudahDiperiksa, cocok, selisih, gayaRincian) {
  /* TANPA whitespace-nowrap: teks panjang ("Periksa Total Hasil -234 Pres")
     harus bisa membungkus ke baris berikutnya. Dengan nowrap, lebar
     min-content pill memaksa kolom Flexlink di strip Rincian melebar
     melewati layar dan seluruh lembar ikut bergeser menyamping
     (bug yang dilaporkan Mas 2026-12-03). Di form utama ruangnya cukup,
     jadi pill tetap tampil satu baris seperti sebelumnya. */
  if (!sudahDiperiksa || selisih === null) {
    return '<span class="pill-status inline-block px-1 py-1.5 text-xs font-bold text-[var(--dim)]">Belum diperiksa</span>';
  }
  /* Cocok = teks polos kecil hijau (var --ok), TANPA pil, TANPA glow,
     TANPA gradasi (optimasi anti-slop v4.16). Di Rincian disingkat
     "Cocok +7" — tanpa " Pres" — karena kolomnya sudah berjudul
     Flexlink. Periksa = SATU-SATUNYA pil (oranye). */
  if (cocok) {
    var teksCocok = "Cocok " + (gayaRincian ? fmtBertandaRincian(selisih) : fmtBertanda(selisih));
    if (!gayaRincian) teksCocok += " Pres";
    return '<span class="pill-status tnum inline-block px-1 py-1.5 text-center text-xs font-bold flex-teks-ok">' + teksCocok + "</span>";
  }
  return '<span class="pill-status tnum inline-block px-1 py-1.5 text-center text-xs font-bold flex-pil-periksa">' +
    "Periksa Total Hasil " + (gayaRincian ? fmtBertandaRincian(selisih) : fmtBertanda(selisih)) + " Pres</span>";
}

/* Template lebar kolom grid angka: normalnya empat kolom sama
   lebar. Saat satu kolom (Case, Bal, atau Pres — di Sisa Awal
   maupun Total Hasil) sedang diedit lewat numpad, kolom aktif
   melebar mengikuti PANJANG ekspresi mentahnya, dengan ARAH
   MELAR BERBEDA per kolom (permintaan & klarifikasi Mas
   2026-12-04):
   - Case (indeks 1): melar ke KIRI dulu seperti sebelumnya —
     ruang diambil dari geseran ke kiri; kalau masih kurang,
     barulah kolom di sebelah kanan ikut menyesuaikan.
   - Bal (indeks 2): melar ke KIRI DAN KANAN — arahnya tetap
     dua sisi, tetapi ruangnya diambil berurutan (lihat URUTAN
     MELAR): geser ke kiri dulu sampai mentok, sisa kebutuhan
     barulah dibagi ke dua sisi (Case di kiri, Pres di kanan).
   - Pres (indeks 3): melar ke KIRI saja — kolom-kolom di
     sebelah kirinya ikut BERGESER ke kiri mengikutinya.
   URUTAN MELAR (klarifikasi Mas 2026-12-04, berlaku untuk
   semua arah): tulisan & angka Palet TIDAK ikut mengecil,
   kolom Palet Total Hasil TIDAK menyempit dan TIDAK ikut
   bergeser — tepi kirinya adalah BATAS GESER yang tetap.
   Yang terjadi lebih dulu adalah GESERAN ke kiri: di baris
   Sisa Awal sel Palet memang kosong (tanpaPalet), jadi
   ruang gesernya adalah lebar sel kosong itu sendiri —
   kolom aktif (dan kolom-kolom di antaranya) bergeser ke
   kiri memakan sel kosong itu sampai tepi kiri kolom aktif
   SEJAJAR tepi kiri kolom Palet Total Hasil; BUKAN berhenti
   di lebar teks label baris — label "Sisa Awal" / "Total
   Hasil" sekarang TETAP 78px dan tidak menyempit sama
   sekali, dan lebar & font Palet utuh (label 11px, angka
   23px). Sesudah geseran sejajar Palet Total Hasil dan
   ruang masih kurang, barulah kolom-kolom LAINNYA (bukan
   Palet, bukan kolom aktif) ikut menyempit, dari yang
   terdekat ke Palet lebih dulu — tetangga terdekat kolom
   aktif menyempit paling akhir karena ia yang paling lama
   bisa bergeser. Di baris Total Hasil tidak ada sel kosong
   dan Palet tidak boleh bergerak, jadi kapasitas gesernya
   nol dan kebutuhan melar langsung masuk fase menyempit.
   BATAS MENTOK untuk ketiganya sama: melar berhenti saat
   semua kolom donor sudah di lantainya; kolom tetangga lain
   lantainya 0.28fr. Hitungan dikerjakan dalam piksel dari
   lebar grid perkiraan (lebar jendela saat render), lalu
   diubah ke fr untuk template; selesai input, padAktif
   kosong dan lebar kembali normal. lebarKolomSimpan &
   labelLebarSimpan menyimpan keadaan terakhir tiap grup
   supaya render berikutnya bisa MEMULAI dari keadaan
   sebelumnya — titik awal transisi slow smooth di
   pasLebarKolom, yang tetap mengikuti tiap ketikan. */
var lebarKolomSimpan = {};
var labelLebarSimpan = {};
var TEMPLATE_KOLOM_NORMAL = "1fr 1fr 1fr 1fr";
var LEBAR_LABEL_NORMAL = 78; /* px, sama dengan w-[78px] lama */
var MIN_TETANGGA = 0.28; /* lantai kolom tetangga bukan Palet */
function lantaiKolom(idx) { return MIN_TETANGGA; }
/* Lebar kolom label baris sekarang SELALU LEBAR_LABEL_NORMAL
   (78px): label tidak lagi menyempit sebagai ruang geser
   (pengukur lebar teks label lama sudah dihapus — batas geser
   sekarang adalah tepi kiri kolom Palet Total Hasil, bukan
   lebar teks "Sisa Awal" / "Total Hasil"). */
/* Lebar grid angka perkiraan saat render (px): jendela dibatasi
   max-w-3xl, dikurangi padding main (px-4 = 32), padding panel
   (px-ppad = 18), kolom label normal, dan celah flex 6px. Hanya
   dipakai mengubah kebutuhan melar fr <-> px; selisih kecil
   dari lebar sebenarnya tidak mengubah urutan geser/menyempit. */
function lebarGridPerkiraan() {
  var vw = typeof window !== "undefined" && window.innerWidth ? window.innerWidth : 360;
  return Math.max(120, Math.min(vw, 768) - 32 - 18 - LEBAR_LABEL_NORMAL - 6);
}
var ctxUkurTpl = null;
function lebarTeks23px(teks) {
  if (!teks) return 0;
  try {
    if (!ctxUkurTpl) {
      var kanvasTpl = document.createElement("canvas");
      ctxUkurTpl = kanvasTpl.getContext("2d");
    }
    if (ctxUkurTpl) {
      ctxUkurTpl.font = "700 23px Manrope, Inter, sans-serif";
      return ctxUkurTpl.measureText(teks).width;
    }
  } catch (e) { /* jatuh ke perkiraan di bawah */ }
  /* Perkiraan cadangan bila canvas tidak tersedia: digit/plus
     Inter bold 23px tabular selebar +-14px per karakter. */
  return String(teks).length * 14;
}
function templateKolomTarget(o) {
  var i = o.padAktif;
  if (i === null || i === undefined) return { tpl: TEMPLATE_KOLOM_NORMAL, labelW: LEBAR_LABEL_NORMAL };
  /* Hitungan dalam piksel: satu kolom normal selebar satuan
     (lebar grid tanpa 3 celah 6px, dibagi 4). Kolom aktif
     meminta tambahan SEBESAR KEBUTUHAN NYATA teksnya pada
     ukuran normal 23px (diukur, bukan ditebak dari jumlah
     karakter), dibatasi total ruang yang bisa diberikan
     geseran + semua donor. Dengan begitu kolom selalu melar
     cukup untuk menampung ekspresi pada 23px selama ruang
     masih ada — font tidak mengecil dulu — dan pengecilan
     font (pasUkuranEkspresi) hanya tersisa untuk keadaan
     sesudah melar maksimum pun masih belum muat. */
  var satuan = (lebarGridPerkiraan() - 18) / 4;
  /* Kapasitas GESER (fase 1): hanya baris Sisa Awal yang punya
     ruang geser — sel Paletnya kosong (tanpaPalet), selebar
     satu kolom penuh, dan bisa dimakan sampai nol hingga tepi
     kiri kolom aktif sejajar tepi kiri kolom Palet Total
     Hasil. Baris Total Hasil kapasitas gesernya nol: Palet di
     sana kolom asli yang tidak bergerak dan tidak menyempit. */
  var geserKapasitas = o.tanpaPalet && i !== 0 ? satuan : 0;
  var lantaiPx = MIN_TETANGGA * satuan;
  var kapasitasDonor = 0;
  for (var b = 0; b < 4; b++) if (b !== i && b !== 0) kapasitasDonor += satuan - lantaiPx;
  /* Kebutuhan melar = lebar teks pada 23px + ruang dalam sel
     (padding px-0.5 2px x2 + border 1px x2 + cadangan 4px =
     10px, selaras pengurangan 8px di lebarRuangEkspresi
     ditambah margin aman 2px) dikurangi lebar kolom normal.
     Dibawah kebutuhan itu perluPx nol: kolom tidak melar dan
     angka tetap 23px di kolom normalnya. */
  var teksAktif = String(o.nilai[i] || "");
  var perluMentah = Math.max(0, lebarTeks23px(teksAktif) + 10 - satuan);
  var perluPx = Math.min(perluMentah, geserKapasitas + kapasitasDonor);
  var lebar = [satuan, satuan, satuan, satuan];
  var labelW = LEBAR_LABEL_NORMAL;
  if (perluPx > 0) {
    /* Ambil ruang dari daftar kolom donor sesuai urutan yang
       diberikan, TERJAUH lebih dulu, masing-masing hanya sampai
       lantainya: kolom di antara kolom aktif dan donor yang
       sedang menyerap ikut bergeser dengan lebar utuh, dan baru
       menyempit sesudah gilirannya tiba. Kolom Palet Total Hasil
       (indeks 0) TIDAK pernah jadi donor fase menyempit; sel
       Palet kosong baris Sisa Awal sudah dimakan lebih dulu di
       fase geser. Mengembalikan sisa ruang yang belum
       terpenuhi. */
    function ambilDari(daftar, jumlah) {
      var sisa = jumlah;
      for (var d = 0; d < daftar.length && sisa > 0; d++) {
        var idx = daftar[d];
        var bisa = Math.max(0, lebar[idx] - lantaiPx);
        var ambil = Math.min(sisa, bisa);
        lebar[idx] -= ambil;
        sisa -= ambil;
      }
      return sisa;
    }
    var kapasitas = function (daftar) {
      var total = 0;
      for (var d = 0; d < daftar.length; d++) total += Math.max(0, lebar[daftar[d]] - lantaiPx);
      return total;
    };
    /* FASE 1 — GESER: sel Palet kosong di baris Sisa Awal
       menyempit sebesar kebutuhan (paling jauh sampai nol),
       kolom aktif & kolom-kolom di antaranya bergeser ke kiri
       dengan lebar utuh sampai tepi kiri kolom aktif sejajar
       tepi kiri kolom Palet Total Hasil. Kolom label baris
       tidak berubah (tetap 78px) dan kolom Palet Total Hasil
       tidak bergerak sama sekali. */
    var geser = Math.min(perluPx, geserKapasitas);
    if (geser > 0) lebar[0] -= geser;
    var sisaPerlu = perluPx - geser;
    /* FASE 2 — MENYEMPIT: geseran sudah sejajar Palet Total
       Hasil; kolom lain (bukan Palet) baru menyempit, urutan
       per arah melar. */
    if (sisaPerlu > 0) {
      if (i === 2) {
        /* Bal — sisa kebutuhan dibagi ke dua sisi: Case di
           kiri dan Pres di kanan menyempit seimbang, dan sisi
           yang lantainya tercapai lebih dulu digantikan sisi
           lainnya. */
        var kiriBal = [1], kananBal = [3];
        var jatahKiriBal = Math.min(sisaPerlu / 2, kapasitas(kiriBal));
        var jatahKananBal = Math.min(sisaPerlu - jatahKiriBal, kapasitas(kananBal));
        var kurangBal = sisaPerlu - jatahKiriBal - jatahKananBal;
        if (kurangBal > 0) jatahKiriBal += Math.min(kurangBal, kapasitas(kiriBal) - jatahKiriBal);
        ambilDari(kiriBal, jatahKiriBal);
        ambilDari(kananBal, jatahKananBal);
      } else if (i === 3) {
        /* Pres — ke kiri saja, terjauh dulu: Case menyempit
           (Bal tetap bergeser), Bal menyempit paling akhir. */
        ambilDari([1, 2], sisaPerlu);
      } else if (i === 1) {
        /* Case — sesudah geser mentok, kolom kanan menyesuaikan
           dengan urutan yang sama: Pres menyerap dulu supaya
           Bal bergeser utuh, Bal menyempit paling akhir. */
        ambilDari([3, 2], sisaPerlu);
      } else {
        /* Palet sendiri aktif: cerminan arah kiri — ambil dari
           kanan terjauh dulu (Pres menyerap, Bal dan Case
           bergeser utuh ke kanan), yang terdekat menyempit
           paling akhir. Tanpa geseran label. */
        ambilDari([3, 2, 1], sisaPerlu);
      }
    }
    /* Kolom aktif menerima ruang geseran (sel Palet kosong
       Sisa Awal yang menyempit di fase 1) + semua ruang yang
       berhasil diambil dari donor fase 2; lebar kolom Palet
       Total Hasil tidak berubah sama sekali dan total lebar
       grid tetap (label baris tidak lagi melepas lebar). */
    var jumlahLain = 0;
    for (var k = 0; k < 4; k++) if (k !== i) jumlahLain += lebar[k];
    lebar[i] = satuan * 4 - jumlahLain;
  }
  return {
    tpl: lebar.map(function (w) { return (w / satuan).toFixed(3) + "fr"; }).join(" "),
    labelW: Math.round(labelW * 10) / 10,
  };
}

function GrupAngka(o) {
  var target = templateKolomTarget(o);
  var tplTarget = target.tpl;
  var tplAwal = lebarKolomSimpan[o.grup] || tplTarget;
  lebarKolomSimpan[o.grup] = tplTarget;
  var labelAwal = labelLebarSimpan[o.grup] !== undefined ? labelLebarSimpan[o.grup] : target.labelW;
  labelLebarSimpan[o.grup] = target.labelW;
  var atributLabel = 'class="label-kolom-anim shrink-0" data-label-w="' + target.labelW + '" style="width:' + labelAwal + 'px"';
  var atributGrid = 'class="grid flex-1 grid-cols-4 gap-[6px] grid-angka-anim" data-tpl="' + tplTarget + '" style="grid-template-columns:' + tplAwal + '"';
  /* Baris label satuan (Palet/Case/Bal/Pres) di atas Sisa Awal
     memakai template NORMAL yang tetap, bukan template melar:
     label-label itu adalah patokan posisi kolom — sejajar
     kolom Palet Total Hasil — dan tidak ikut bergeser atau
     menyempit saat kolom angka di bawahnya melar. */
  var atributGridKepala = 'class="grid flex-1 grid-cols-4 gap-[6px]" style="grid-template-columns:' + TEMPLATE_KOLOM_NORMAL + '"';
  var html = "<div>";
  if (o.denganLabel) {
    html += '<div class="mb-1 flex gap-[6px]" aria-hidden="true"><div ' + atributLabel + '></div><div ' + atributGridKepala + '>';
    SATUAN_INPUT.forEach(function (s) {
      html += '<span class="text-center text-[11px] font-semibold text-[var(--dim)]">' + s + "</span>";
    });
    html += "</div></div>";
  }
  html += '<div class="flex gap-[6px]"><div class="label-kolom-anim flex shrink-0 items-center" data-label-w="' + target.labelW + '" style="width:' + labelAwal + 'px"><h3 class="font-display whitespace-nowrap text-[14.5px] font-bold leading-tight">' + o.judul + '</h3></div><div ' + atributGrid + '>';
  SATUAN.forEach(function (s, i) {
    var label = SATUAN_INPUT[i] || s;
    var pesan = o.kolom[i] ? o.kolom[i].galat : null;
    var terkunci = o.kunci ? !!o.kunci[i] : false;
    var nilaiKunci = o.kunciNilai ? o.kunciNilai[i] : null;
    var selaluTerkunci = o.kunciSelalu ? !!o.kunciSelalu[i] : false;
    var modePad = (o.kolomPad ? !!o.kolomPad[i] : false) && !terkunci;
    if (modePad) {
      var isiMentah = o.nilai[i] || "";
      /* Ekspresi penjumlahan ("23+15+10") disimpan MENTAH di state dan
         tidak pernah dihancurkan menjadi totalnya: kolom yang SEDANG
         diedit menampilkan ekspresi apa adanya supaya bisa diubah,
         kolom lain menampilkan TOTALNYA (bentukTotalEkspresi). Semua
         hitungan selalu memakai total lewat nilaiKolomJumlah, dan
         menyentuh kolomnya lagi menampilkan ekspresi mentah kembali.
         Sel yang menampilkan ekspresi ditandai data-ekspresi supaya
         pasUkuranEkspresi bisa memeriksanya sesudah render — tetapi
         fontnya HANYA dikecilkan bila sesudah melar maksimum
         ekspresi masih belum muat pada 23px; selama kolom masih
         bisa melar / bergeser / kolom lain menyesuaikan, font
         tetap 23px (lihat templateKolomTarget & pasUkuranEkspresi);
         angka biasa dan total tetap 23px terkunci seperti aturan lama. */
      var isi = o.padAktif === i ? isiMentah : bentukTotalEkspresi(isiMentah);
      /* Tanda strip untuk NOL PERSIS (permintaan Mas 2026-12-05):
         isi yang tampil persis "0" diganti "-" — HANYA tampilan;
         nilai di state tetap "0" dan tetap sah untuk hitungan
         (aturan "angka 0 boleh" tidak berubah). Angka yang
         mengandung digit 0 seperti "40" / "20" / "105" TIDAK
         berubah, dan kolom yang sedang diedit (padAktif) tetap
         menampilkan isi mentahnya apa adanya. */
      if (o.padAktif !== i && isi === "0") isi = "-";
      var tandaEkspresi = isi.indexOf("+") !== -1 ? ' data-ekspresi="1"' : "";
      html += '<div class="flex bungkus-sel items-center"><input id="' + o.awalan + "-" + label + '" type="text" inputmode="none" readonly data-kolom-pad=""' + tandaEkspresi + ' value="' + esc(isi) + '" placeholder="-" aria-label="' + o.judul + " " + label + '"' +
        (pesan ? ' aria-invalid="true"' : "") +
        ' class="num-cell tnum sel-angka w-full min-w-0 rounded-[8px] border px-0.5 text-center font-bold outline-none placeholder:text-[var(--dim)] text-[23px] ' +
        (pesan ? "border-[var(--warn)] bg-[var(--surface)]" : o.padAktif === i ? "border-[var(--accent)] bg-[var(--surface)]" : "border-transparent bg-[var(--surface)]") +
        '" data-aksi="buka-pad" data-grup="' + o.grup + '" data-i="' + i + '"></div>';
      return;
    }
    if (o.tanpaPalet && i === 0) {
      html += '<div class="bungkus-sel" aria-hidden="true"></div>';
      return;
    }
    var nilaiTampil = terkunci ? "0" : (nilaiKunci !== null && nilaiKunci !== undefined ? String(nilaiKunci) : (o.nilai[i] || ""));
    /* Nol persis tampil "-" juga di jalur ini (sel terkunci Palet
       Total Hasil, sel Bal/Pres terkunci mode Akhir Pekan, dan
       nilai kunci otomatis) — tampilan saja; nilai yang dipakai
       hitungan tetap 0 seperti sebelumnya. */
    if (nilaiTampil === "0") nilaiTampil = "-";
    /* Tanda "-" Palet Total Hasil (selaluTerkunci) digambar lewat
       PLACEHOLDER, bukan value (koreksi Mas 2026-12-05 "masih
       kelihatan beda"): sebagai value, stripnya memakai warna teks
       penuh & font-bold input sehingga tampak lebih terang, lebih
       tebal, dan lebih tinggi dari strip kolom Case/Bal/Pres
       sebelahnya yang kosong — strip mereka adalah placeholder
       (.sel-angka::placeholder: --dim, bobot 500, opacity 0.55).
       Dengan value dikosongkan, placeholder "-" yang sudah ada di
       markup menggambar strip Palet lewat jalur render yang PERSIS
       sama dengan kolom sebelahnya: ukuran, ketebalan, warna, dan
       posisi vertikalnya identik piksel demi piksel. Angka Palet
       asli (bukan nol) tetap tampil sebagai value terang & tebal
       seperti angka kolom lain, dan rumus / nilai Palet di state
       tidak berubah sama sekali — ini murni cara menggambar. */
    var stripViaPlaceholder = selaluTerkunci && nilaiTampil === "-";
    /* Sel terkunci permanen (Palet Total Hasil) memakai ukuran angka,
       latar, dan kecerahan yang persis sama dengan sel Case/Bal/Pres —
       tidak pernah diberi opacity redup. Ukuran angka TETAP
       text-[23px] untuk semua sel, tanpa tangga panjang angka. */
    html += '<div class="flex bungkus-sel items-center"><input id="' + o.awalan + "-" + label + '" type="text" inputmode="none" readonly' + (selaluTerkunci ? ' tabindex="-1"' : "") + ' value="' + (stripViaPlaceholder ? "" : esc(nilaiTampil)) + '" placeholder="-" aria-label="' + o.judul + " " + label + (selaluTerkunci ? ", otomatis dari rumus, tidak bisa diedit" : "") + '"' +
      (pesan ? ' aria-invalid="true"' : "") +
      ' class="num-cell tnum sel-angka w-full min-w-0 rounded-[8px] border px-0.5 text-center font-bold outline-none placeholder:text-[var(--dim)] text-[23px] ' +
      (terkunci && !selaluTerkunci ? "opacity-60 " : "") +
      (pesan ? "border-[var(--warn)] bg-[var(--surface)]" : "border-transparent bg-[var(--surface)]") + '"></div>';
  });
  html += "</div></div>";
  if (o.kolom.some(function (k) { return k.galat !== null; })) {
    html += '<div class="mt-1.5 space-y-0.5">';
    SATUAN_INPUT.forEach(function (s, i) {
      if (o.kolom[i] && o.kolom[i].galat) {
        html += '<p role="alert" class="text-xs font-semibold text-[var(--warn)]">' + s + ": " + esc(o.kolom[i].galat) + "</p>";
      }
    });
    html += "</div>";
  }
  html += "</div>";
  return html;
}

function kolomCounter(o) {
  /* Satu kolom counter/aktual: label + input baca-saja pembuka numpad. */
  var aktif = S.pad !== null && "kolom" in S.pad && S.pad.kolom === o.kolom;
  /* Nol persis tampil "-" (aturan yang sama dengan GrupAngka,
     permintaan Mas 2026-12-05) — tampilan saja, nilai state dan
     hitungan tidak berubah; saat kolom sedang diedit numpad, isi
     mentahnya tampil apa adanya. */
  var nilaiTampil = !aktif && o.nilai === "0" ? "-" : o.nilai;
  var html = '<div class="min-w-0"><label for="' + o.id + '" data-kolom-pad="" class="' + o.kelasLabel + '">' + o.label + "</label>" +
    '<div class="' + (o.bungkusMt ? "mt-1 " : "") + 'flex min-h-[44px] items-center">' +
    '<input id="' + o.id + '" type="text" inputmode="none" readonly data-kolom-pad="" value="' + esc(nilaiTampil) + '" placeholder="Opsional"' +
    (o.galat ? ' aria-invalid="true"' : "") +
    ' class="num-cell tnum ' + o.kelasInput + " " +
    (o.galat ? "border-[var(--warn)]" : aktif ? "border-[var(--accent)]" : (o.tepiNormal || "border-[var(--border)]")) +
    '" data-aksi="buka-pad-kolom" data-kolom="' + o.kolom + '"></div>';
  if (o.galat) html += '<p role="alert" class="mt-1 text-xs font-semibold text-[var(--warn)]">' + esc(o.galat) + "</p>";
  html += "</div>";
  return html;
}

/* Tanda kecil di sebelah tulisan BallerWorks: chevron > (sesuai permintaan
   Mas) sebagai petunjuk menu Pengaturan yang terbuka dari sisi kiri. */
var IKON_CHEVRON = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M9 4.5 16.5 12 9 19.5"/></svg>';
function renderHeader(h) {
  /* Penanda animasi saklar Akhir Pekan satu kali: dipakai di sini, lalu
     dibersihkan, supaya render ulang lain tidak memutar animasinya. */
  var kelasPekan = "";
  if (animBaru.pekan) {
    animBaru.pekan = false;
    kelasPekan = S.akhirPekan ? " anim-pekan-nyala" : " anim-pekan-mati";
  }
  /* Permukaan kartu header digambar SATU lapisan utuh di
     belakang isi kartu (lihat blok CSS PERMUKAAN KARTU
     ATAS): .kartu-permukaan setinggi penuh kartu, tanpa
     potongan dan tanpa garis sambung. Band pil / editor
     tetap anak aliran kartu ini sendiri (MEKANISME BAND
     DALAM ALIRAN), dan selama transisi band berjalan
     lapisan permukaan memakai animasi isi band yang SAMA
     dari garis waktu transisi yang sama (pil Shift lebih
     dulu, lalu editor — keduanya tidak pernah berjalan
     bersamaan), jadi tepi bawah permukaan kartu bergerak
     bersama pil sejak frame pertama dan pil selalu tampil
     sebagai bagian kartu atas itu, bukan lapisan terpisah
     di atas panel bawah. Lapisan hanya meluncur tegak
     sebagai isian datar polos — wilayah atas kartu tidak
     membawa gambar apa pun yang bisa ikut bergeser. */
  var kelasPermukaan = "", gayaPermukaan = "";
  var trPermukaan = transisiPilShift !== null ? transisiPilShift : transisiEditor;
  if (trPermukaan !== null) {
    var lewatPermukaan = performance.now() - trPermukaan.mulai;
    if (trPermukaan.jenis === "buka" && lewatPermukaan < DURASI_BAND_BUKA) {
      kelasPermukaan = " anim-band-isi-buka";
      gayaPermukaan = ' style="animation-delay: -' + Math.round(lewatPermukaan) + 'ms"';
    } else if (trPermukaan.jenis === "tutup" && lewatPermukaan < DURASI_BAND_TUTUP) {
      kelasPermukaan = " anim-band-isi-tutup";
      gayaPermukaan = ' style="animation-delay: -' + Math.round(lewatPermukaan) + 'ms"';
    }
  }
  var html = '<div class="kartu-atas rounded-panel px-[9px] pb-1.5 pt-1.5">' +
    '<div aria-hidden="true" class="glass kartu-permukaan' + kelasPermukaan + '"' + gayaPermukaan + '></div>' +
    '<div class="flex items-start justify-between gap-2">' +
    '<h1 class="font-display min-w-0 pt-[7px] text-xl font-extrabold"><button type="button" data-aksi="buka-laci" aria-haspopup="dialog" aria-expanded="' + !!S.laci + '" aria-label="' + (S.editingId ? "Ubah Laporan" : "BallerWorks") + ' — sentuh untuk membuka menu Pengaturan" class="btn-judul">' + (S.editingId ? "Ubah Laporan" : "BallerWorks") + '<span class="tanda-judul">' + IKON_CHEVRON + "</span></button></h1>" +
    '<div class="flex shrink-0 items-center gap-1">' +
    '<button type="button" role="switch" aria-checked="' + S.akhirPekan + '" aria-label="Akhir Pekan ' + (S.akhirPekan ? "nyala" : "mati") + '" data-aksi="akhir-pekan" class="flex min-h-[44px] items-center px-0.5">' +
    '<span aria-hidden="true" class="kapsul-pekan' + (S.akhirPekan ? " nyala" : "") + kelasPekan + '"><span>Akhir Pekan</span><span class="kapsul-trek"><span class="kapsul-kenop"></span></span></span></button></div></div>' +
    '<div class="mt-0.5 flex items-center">' +
    '<div class="flex min-w-0 flex-wrap items-center text-sm" role="group" aria-label="Tanggal dan mesin">' +
    '<button type="button" aria-expanded="' + (editorAdaRuang() && S.editorKonteks === "tanggal") + '" aria-label="Tanggal ' + formatTanggalSingkat(S.tanggal) + ' — ketuk untuk mengubah" data-aksi="editor" data-jenis="tanggal" class="tnum min-h-[44px] px-1 font-semibold">' + formatTanggalSingkat(S.tanggal) + "</button>" +
    '<span aria-hidden="true" class="text-[var(--dim)]">·</span>' +
    '<button type="button" aria-expanded="' + (editorAdaRuang() && S.editorKonteks === "mesin") + '" aria-label="Mesin ' + esc(S.mesin.trim() || "belum diisi") + ' — ketuk untuk mengubah" data-aksi="editor" data-jenis="mesin" class="min-h-[44px] px-1 font-semibold">' + esc(S.mesin.trim() || "Mesin") + "</button>" +
    '<span aria-hidden="true" class="text-[var(--dim)]">·</span>' +
    '<button type="button" aria-expanded="' + pilShiftAdaRuang() + '" aria-label="Shift ' + S.shift + ' — ketuk untuk mengganti shift" data-aksi="buka-shift" class="btn-shift-ringkas min-h-[44px] px-1 font-semibold">Shift ' + S.shift + "</button></div>" +
    '</div>';
  /* Pil Shift RINGKAS: tampil selama fasePilShift membuka /
     terbuka / menutup di bawah baris konteks, sebagai anak
     aliran kartu header itu sendiri — state machine menjamin
     band ini ada tepat selama fase-fase itu, tidak lebih dan
     tidak kurang. Pada fase menutup band TETAP dirender: isi
     band memudar keluar lebih dulu (utuh, tanpa clip, tanpa
     bergeser), lalu isi di bawah header meluncur naik
     menutup ruangnya lewat FLIP pada garis waktu yang sama,
     dan band baru dibuang pada render penyelesaian.
     Keadaan sehari-hari header (fase tertutup) TIDAK memuat pil
     ini sama sekali — hanya teks "Shift N" di baris konteks.
     Satu ketukan pada pil memindahkan shift, indikator cyan
     bergeser slow smooth dari posisi lama ke posisi baru. Selama
     gerakan 300ms berjalan (animShiftGerak), render ulang apa pun
     memasang animasinya lagi dengan animation-delay negatif
     sebesar waktu yang sudah lewat — luncuran berlanjut dari
     posisi terakhir, tidak snap balik ke posisi akhir sebelum
     transisi selesai. Pil yang baru aktif ikut memainkan denyut
     tekan (anim-pil-tekan) yang tersinkron sama. Animasi masuk
     pil dibaca dari transisiPilShift yang SAMA dengan yang
     dibaca render() untuk FLIP isi bawah — fungsi ini hanya
     MEMBACA keadaan; menyelesaikan transisi adalah urusan
     selesaikanTransisiPilShift semata, jadi renderHeader tidak
     pernah lagi membersihkan penanda di tengah render dan
     membuat kedua sisi (band vs FLIP) berbeda kesimpulan. */
  var idxShift = parseInt(S.shift, 10) - 1;
  if (!(idxShift >= 0 && idxShift <= 2)) idxShift = 0;
  var kelasGeser = "";
  var gayaIndikator = ' style="transform: translate3d(' + (idxShift * 100) + '%, 0, 0)"';
  var tekanAktif = -1;
  var gayaAnimShift = "";
  if (animShiftGerak !== null) {
    var lewatShift = performance.now() - animShiftGerak.mulai;
    if (animShiftGerak.dari === idxShift || lewatShift >= DURASI_GESER_PIL) {
      animShiftGerak = null;
    } else {
      var dariShift = animShiftGerak.dari;
      gayaAnimShift = ' style="animation-delay: -' + Math.round(lewatShift) + 'ms"';
      kelasGeser = " anim-pil-geser";
      gayaIndikator = ' style="transform: translate3d(' + (idxShift * 100) + '%, 0, 0); --dari: ' + (dariShift * 100) + '%; --ke: ' + (idxShift * 100) + '%; animation-delay: -' + Math.round(lewatShift) + 'ms"';
      tekanAktif = idxShift;
    }
  }
  /* Kelas isi pil dibaca dari garis waktu transisi yang sama
     dengan yang dipakai state machine (SATU GARIS WAKTU DUA
     TAHAP — Pilihan A): band dirender sebagai aliran biasa di
     dalam kartu selama fase membuka / terbuka / menutup;
     isinya hanya memainkan opacity per tahap (kelas
     anim-band-pil-*: diam tak terlihat selama tahap ruang,
     memudar masuk utuh TANPA bergeser pada tahap muncul;
     menutup cerminnya) dengan delay negatif sebesar waktu
     yang sudah berjalan, jadi render di tengah jalan
     melanjutkannya dari titik yang sama, bukan mengulang
     atau memotongnya. Isi di bawah header meluncur dengan
     FLIP pada tahap ruang garis waktu yang sama lewat
     kelasGeserBawah di render(): panel bawah menjaga
     jaraknya dari kartu sepanjang gerakan, dua arah. */
  var kelasIsiPil = "", gayaIsiPil = "";
  if (transisiPilShift !== null) {
    var lewatIsiPil = performance.now() - transisiPilShift.mulai;
    if (transisiPilShift.jenis === "buka" && lewatIsiPil < DURASI_BAND_BUKA) {
      kelasIsiPil = " anim-band-pil-buka";
      gayaIsiPil = ' style="animation-delay: -' + Math.round(lewatIsiPil) + 'ms"';
    } else if (transisiPilShift.jenis === "tutup" && lewatIsiPil < DURASI_BAND_TUTUP) {
      kelasIsiPil = " anim-band-pil-tutup";
      gayaIsiPil = ' style="animation-delay: -' + Math.round(lewatIsiPil) + 'ms"';
    }
  }
  if (fasePilShift === FASE_PIL_MEMBUKA || fasePilShift === FASE_PIL_TERBUKA || fasePilShift === FASE_PIL_MENUTUP) {
    html += '<div class="pil-shift-bungkus">' +
      '<div class="pil-shift' + kelasIsiPil + '" role="group" aria-label="Pilih shift"' + gayaIsiPil + '>' +
      '<span aria-hidden="true" class="pil-shift-indikator' + kelasGeser + '"' + gayaIndikator + '></span>';
    ["1", "2", "3"].forEach(function (s, i) {
      html += '<button type="button" aria-pressed="' + (S.shift === s) + '" data-aksi="pilih-shift" data-shift="' + s + '" class="' +
        (S.shift === s ? "aktif" : "") + (i === tekanAktif ? " anim-pil-tekan" : "") + '"' +
        (i === tekanAktif ? gayaAnimShift : "") + '>Shift ' + s + "</button>";
    });
    html += "</div></div>";
  }
  /* Editor Tanggal / Mesin TERSEMBUNYI di kartu (preview Mas
     2026-12-04): pada keadaan ringkas (faseEditor tertutup) baris
     ini TIDAK ada di DOM sama sekali — hanya teks tanggal / nama
     mesin di baris konteks. Baris editor tampil selama fase
     membuka / terbuka / menutup, sebagai anak aliran kartu yang
     sama seperti pil Shift (SATU GARIS WAKTU DUA TAHAP —
     Pilihan A): buka = ruang dibuka dulu oleh permukaan
     kartu + FLIP isi bawah, isi lalu memudar masuk utuh
     tanpa bergeser; tutup = isi memudar keluar lebih dulu,
     isi bawah lalu meluncur naik menutup ruangnya lewat FLIP
     yang sama, baris baru dibuang pada render penyelesaian —
     editor tidak pernah menggambar keluar kartu dan tidak
     pernah terpotong pada keadaan apa pun. */
  var kelasIsiEd = "", gayaIsiEd = "";
  if (transisiEditor !== null) {
    var lewatIsiEd = performance.now() - transisiEditor.mulai;
    if (transisiEditor.jenis === "buka" && lewatIsiEd < DURASI_BAND_BUKA) {
      kelasIsiEd = " anim-band-pil-buka";
      gayaIsiEd = ' style="animation-delay: -' + Math.round(lewatIsiEd) + 'ms"';
    } else if (transisiEditor.jenis === "tutup" && lewatIsiEd < DURASI_BAND_TUTUP) {
      kelasIsiEd = " anim-band-pil-tutup";
      gayaIsiEd = ' style="animation-delay: -' + Math.round(lewatIsiEd) + 'ms"';
    }
  }
  var editorTampil = faseEditor === FASE_ED_MEMBUKA || faseEditor === FASE_ED_TERBUKA || faseEditor === FASE_ED_MENUTUP;
  if (editorTampil && S.editorKonteks === "tanggal") {
    html += '<div class="editor-konteks-bungkus">' +
      '<div class="editor-konteks-isi mt-2 flex items-center gap-2' + kelasIsiEd + '"' + gayaIsiEd + '>' +
      '<div class="pil-editor"><label for="tanggal" class="pil-editor-label">Tanggal</label>' +
      '<input id="tanggal" type="date" value="' + esc(S.tanggal) + '" data-input="tanggal"></div>' +
      (S.tanggalManual ? '<button type="button" data-aksi="hari-ini" class="pil-hari-ini">Hari ini</button>' : "") +
      '<button type="button" data-aksi="editor-tutup" class="pil-selesai">Selesai</button></div></div>';
  }
  if (editorTampil && S.editorKonteks === "mesin") {
    html += '<div class="editor-konteks-bungkus">' +
      '<div class="editor-konteks-isi mt-2 flex items-center gap-2' + kelasIsiEd + '"' + gayaIsiEd + '>' +
      '<div class="pil-editor"><label for="mesin" class="pil-editor-label">Mesin</label>' +
      '<input id="mesin" type="text" value="' + esc(S.mesin) + '" placeholder="Nama mesin" data-input="mesin"></div>' +
      '<button type="button" data-aksi="editor-tutup" class="pil-selesai">Selesai</button></div></div>';
  }
  html += "</div>";
  if (S.info) html += '<p role="status" class="mt-pgap rounded-[8px] bg-[var(--accent-soft)] px-4 py-3 text-sm font-medium text-[var(--accent-strong)]">' + esc(S.info) + "</p>";
  if (S.galat) html += '<p role="alert" class="mt-pgap rounded-[8px] bg-[var(--warn-soft)] px-4 py-3 text-sm font-medium text-[var(--warn)]">' + esc(S.galat) + "</p>";
  return html;
}

function renderPanelEntry(h) {
  var html = '<div class="panel mt-pgap flex flex-1 flex-col justify-between gap-3 rounded-panel px-ppad py-3">';
  html += GrupAngka({
    judul: "Sisa Awal", grup: "sisa", nilai: S.sisa, kolom: h.sisaKolom, awalan: "sisa",
    tanpaPalet: true, denganLabel: true, kolomPad: [false, true, true, true],
    padAktif: S.pad !== null && "grup" in S.pad && S.pad.grup === "sisa" ? S.pad.i : null,
  });
  if (S.sisaDari) {
    html += '<p class="mt-2 text-xs font-medium text-[var(--dim)]">Dari laporan sebelumnya (' +
      formatTanggal(S.sisaDari.tanggal) + ", Shift " + S.sisaDari.shift + ").</p>";
  }
  html += GrupAngka({
    judul: "Total Hasil", grup: "total", nilai: h.totalEfektif, kolom: h.totalKolom, awalan: "total",
    kunci: S.akhirPekan ? [false, false, true, true] : null,
    kunciNilai: [h.paletSumber, null, null, null], kunciSelalu: [true, false, false, false],
    kolomPad: [false, true, true, true],
    padAktif: S.pad !== null && "grup" in S.pad && S.pad.grup === "total" ? S.pad.i : null,
  });
  if (h.caseBedaOtomatis) {
    html += '<p role="alert" class="mt-1.5 text-xs font-semibold text-[var(--warn)]">Case terisi ' + fmt(h.caseNilaiKolom.nilai || 0) +
      " — dari Counter Printing seharusnya " + fmt(h.caseOtomatis || 0) + ". Biarkan hanya bila hitungan fisik memang beda.</p>";
  }
  /* Area counter di dalam panel entry yang sama (cermin App.tsx).
     Counter Flexlink tampil berformat ribuan (30.560) selama tidak sedang
     diedit lewat numpad; nilai mentah di state tidak berubah. */
  var padCfAktif = S.pad !== null && "kolom" in S.pad && S.pad.kolom === "cf";
  var cfTampil = !padCfAktif && h.counterKolom.galat === null && h.counterFlexlinkNum !== null ? fmt(h.counterFlexlinkNum) : S.counterFlexlinkStr;
  /* Counter Printing berformat ribuan yang sama (20.504, bukan
     20504 mentah) selama tidak sedang diedit lewat numpad. */
  var padCpAktif = S.pad !== null && "kolom" in S.pad && S.pad.kolom === "cp";
  var cpTampil = !padCpAktif && h.counterPrintingKolom.galat === null && h.counterPrintingNum !== null ? fmt(h.counterPrintingNum) : S.counterPrintingStr;
  /* Empat kolom terakhir SAMA UKURAN DENGAN SISA AWAL / TOTAL
     HASIL (permintaan Mas 2026-12-03): Counter Printing, Counter
     Flexlink, Bal, dan Pres memakai kotak yang sama persis lewat
     kelas kolom-akhir-seragam (56px terkunci, sama dengan
     .sel-angka Sisa Awal & Total Hasil) + sel-angka, labelnya
     lewat label-akhir-seragam, dan kedua baris grid memakai
     grid-cols-2 gap-3 yang sama.
     UKURAN ANGKA — KOREKSI FINAL dari screenshot HP Mas
     2026-12-03 22:13 ("masih gak seragam"): dua cara lama sama-
     sama gagal — ukuran bersama dari angka terpanjang menyeret
     semua kolom ke 16px, dan tangga per angka (13/16/19/23px
     menurut panjang) tetap membuat "30.120" tampil 16px
     sementara angka lain 23px. Sekarang TIDAK ADA tangga dan
     TIDAK ADA hitungan ukuran dari panjang angka: semua kolom
     memakai kelas yang sama persis dengan text-[23px] tetap,
     diperkuat aturan terkunci .sel-angka { font-size: 23px
     !important } yang berlaku untuk semua input angka entry.
     Placeholder "Opsional" / "-" kini REDUP & RINGAN (perbaikan
     P0 audit): warna redup, bobot medium, opacity rendah lewat
     aturan .sel-angka::placeholder — jelas beda dari nilai asli
     (nilai yang terisi tetap terang & tebal; nilai persis 0
     tampil "-" terang), tidak lagi tertukar seperti saat
     placeholder sama terangnya. */
  function kelasKotakAkhir() {
    return "sel-angka kolom-akhir-seragam w-full min-w-0 rounded-[8px] border bg-[var(--surface)] px-0.5 text-center font-bold outline-none placeholder:font-medium placeholder:text-[var(--dim)] text-[23px]";
  }
  var kelasLabelAkhir = "label-akhir-seragam text-[14.5px] font-bold";
  html += '<div class="border-t border-[var(--border)] pt-3"><div class="grid grid-cols-2 gap-3">';
  html += kolomCounter({ id: "counter-printing", kolom: "cp", label: "Counter Printing", nilai: cpTampil, galat: h.counterPrintingKolom.galat, kelasLabel: kelasLabelAkhir, kelasInput: kelasKotakAkhir(), tepiNormal: "border-transparent", bungkusMt: true });
  html += kolomCounter({ id: "counter-flexlink", kolom: "cf", label: "Counter Flexlink", nilai: cfTampil, galat: h.counterKolom.galat, kelasLabel: kelasLabelAkhir, kelasInput: kelasKotakAkhir(), tepiNormal: "border-transparent", bungkusMt: true });
  html += '</div><div class="mt-2 flex items-center gap-2"><span class="text-[11px] font-semibold text-[var(--dim)]">Flexlink</span>' + PillStatusFlexlink(h.flexSelisih !== null, h.flexStatus === "Cocok", h.flexSelisih) + "</div>";
  html += "</div>";
  /* Kolom Ball/Press Aktual: hanya tampil saat mode Akhir Pekan aktif.
     Saklarnya kini kapsul di header; di panel tinggal kolom aktualnya. */
  if (S.akhirPekan) {
    /* Tanpa judul "Ball & Press Aktual" (permintaan Mas 2026-12-03):
       label kolom cukup "Bal" dan "Pres". Kedua kolom ini memakai
       kelas kotak & label yang sama persis dengan Counter Printing
       & Counter Flexlink di atas (kelasKotakAkhir / kelasLabelAkhir)
       — ukuran angka TETAP 23px, sama besar dengan angka Sisa Awal
       & Total Hasil, tanpa pengecilan apa pun. */
    html += '<div class="border-t border-[var(--border)] pt-3">' +
      '<div class="grid grid-cols-2 gap-3">';
    html += kolomCounter({ id: "ball-aktual", kolom: "ball", label: "Bal", nilai: S.ballAktualStr, galat: h.ballAktualKolom.galat, kelasLabel: kelasLabelAkhir, kelasInput: kelasKotakAkhir(), tepiNormal: "border-transparent", bungkusMt: true });
    html += kolomCounter({ id: "press-aktual", kolom: "press", label: "Pres", nilai: S.pressAktualStr, galat: h.pressAktualKolom.galat, kelasLabel: kelasLabelAkhir, kelasInput: kelasKotakAkhir(), tepiNormal: "border-transparent", bungkusMt: true });
    html += "</div></div>";
  }
  html += "</div>";
  return html;
}

function renderHasil(h) {
  /* Pil status hanya untuk "Belum lengkap" (abu-abu) dan "Tidak valid"
     (oranye); saat hitungan cocok TIDAK ada pil hijau
     (optimasi anti-slop v4.16). */
  var html = '<div class="panel mt-pgap flex flex-1 flex-col rounded-panel px-[9px] py-3">' +
    '<div class="flex items-center justify-between gap-3"><h2 class="font-display text-sm font-bold">Hasil Produksi</h2>' +
    (h.status === "valid" ? "" :
    '<span role="status" class="rounded-[6px] px-2 py-1 text-[11px] font-bold ' +
    (h.status === "belum" ? "bg-[var(--surface-2)] text-[var(--dim)]" : "bg-[var(--warn-soft)] text-[var(--warn)]") + '">' +
    (h.status === "belum" ? "Belum lengkap" : "Tidak valid") + "</span>") + "</div>";
  if (h.status === "tidak") {
    html += '<p class="mt-2 rounded-[8px] bg-[var(--warn-soft)] px-3 py-2 text-sm font-semibold text-[var(--warn)]">' + esc(h.pesanTidakValid) + "</p>";
  }
  if (h.status === "belum") {
    html += '<p class="mt-1.5 text-xs text-[var(--dim)]">' +
      (h.aktualKurang
        ? "Isi Bal & Pres Aktual dulu (boleh 0)."
        : !h.paletSiap && h.lengkap
          ? "Palet Total Hasil menunggu Counter Flexlink atau Counter Printing — Palet otomatis, tidak diisi manual."
          : "Isi Sisa Awal dan Total Hasil dulu. Angka 0 boleh — hasil muncul otomatis.") + "</p>";
  }
  /* Hitungan PROGRESIF (permintaan Mas 2026-12-05): hasil tampil
     sejak angka pertama masuk — kolom yang masih kosong dihitung 0,
     jadi uraian, Counter Case, dan Netto Pres terisi bertahap.
     Status pill tetap "Belum lengkap" sampai kolom wajib lengkap
     dan Kirim WA tetap terkunci sampai hitungannya lengkap.
     Teks penanda belum-dihitung hanya tampil 1× di baris uraian
     saat status TIDAK valid (ada galat / hasil negatif), supaya
     angka dari input yang keliru tidak terbaca sebagai hasil;
     Counter Case dan Netto Pres berisi "–" saat belum dihitung.
     Nilai persis 0 tampil "-" lewat fmtRincian,
     sama seperti kolom entry dan Rincian. */
  html += '<div class="mt-auto grid grid-cols-4 gap-1.5 pt-5">';
  if (h.status !== "tidak") {
    SATUAN_URAIAN.forEach(function (s, i) {
      html += '<div class="text-center"><p class="hasil-gradasi font-display tnum font-extrabold leading-none text-[var(--hasil)] text-[30px]">' +
        fmtRincian(h.nettoUraian[i] || 0) + '</p><p class="mt-1 text-[11px] font-semibold text-[var(--dim)]">' + s + "</p></div>";
    });
  } else {
    html += '<p class="py-1 text-center text-[15px] font-semibold text-[var(--dim)]" style="grid-column:1 / -1">Belum dihitung</p>';
  }
  html += "</div>";
  if (h.sisaAktualTampil) {
    html += '<p class="mt-3 text-center text-[13px] font-bold">' + teksSisaAktual(h.sisaAktualTampil.ball, h.sisaAktualTampil.press) + "</p>";
  } else if (h.aktualSebagian) {
    html += '<p class="mt-3 text-center text-[13px] font-semibold text-[var(--dim)]">Sisa akhir pekan belum lengkap — isi Bal &amp; Pres Aktual.</p>';
  }
  html += '<div class="mt-auto grid grid-cols-2 pt-5">' +
    '<div class="min-w-0 pr-3 text-center"><p class="text-[11px] font-semibold text-[var(--dim)]">Counter Case</p>' +
    (h.status !== "tidak"
      ? '<p class="font-display tnum mt-0.5 whitespace-nowrap font-extrabold leading-none text-[var(--cyan)] text-[24px]">' + fmtRincian(h.counterCaseTampil) + "</p>"
      : '<p class="font-display tnum mt-0.5 whitespace-nowrap font-extrabold leading-none text-[var(--cyan)] text-[24px]">–</p>') + "</div>" +
    '<div class="min-w-0 border-l border-[var(--border-strong)] pl-3 text-center"><p class="text-[11px] font-semibold text-[var(--dim)]">Netto Pres</p>' +
    (h.status !== "tidak"
      ? '<p class="font-display tnum mt-0.5 whitespace-nowrap font-extrabold leading-none text-[var(--cyan)] text-[24px]">' + fmtRincian(h.nettoPresTampil) + "</p>"
      : '<p class="font-display tnum mt-0.5 whitespace-nowrap font-extrabold leading-none text-[var(--cyan)] text-[24px]">–</p>') + "</div></div>";
  html += "</div>";
  return html;
}
