
"use strict";
/* =====================================================================
   BallerWorks Web App — port langsung dari BallerWorks ruang terbaru
   (client/src/App.tsx + theme.css + server/src/actions.ts). Struktur
   komponen, kelas, token warna, ukuran, jarak, dan perilaku UI disalin
   sedekat mungkin; hanya lapisan data server diganti IndexedDB lokal
   yang meniru aksi ruang: tambah/ubah/hapus permanen/list berpaginasi/
   ringkasan semua laporan/saran sisa awal/kunci anti-duplikasi.
   ===================================================================== */

/* ---------- Konstanta & hitungan (cermin App.tsx + actions.ts) ---------- */
var PRESS_PER_BALL = 20;
var PRESS_PER_DUS = 80;
var PRESS_PER_PALLET = 2400;
var PACK_PER_PRESS = 10;
var PACK_PER_BALL = 200;
var PACK_PER_DUS = 800;
var PACK_PER_PALLET = 24000;
var DUS_PER_PALLET = 30;
var BALL_PER_DUS = 4;
var MAKS_KOLOM = 999999;

var SATUAN = ["Palet", "Dus", "Ball", "Press"];
var SATUAN_INPUT = ["Palet", "Case", "Bal", "Pres"];
var SATUAN_URAIAN = ["Palet", "Case", "Bal", "Pres"];
var GRID_RINCIAN = "1.7fr 1fr 1fr 1.1fr 1.2fr";
var GRID_STAMP = "64px 1fr 1fr 1fr 76px";
var NAMA_PAD_KOLOM = { cp: "Counter Printing", cf: "Counter Flexlink", ball: "Bal", press: "Pres" };

function toPress(v) {
  return (v[0] || 0) * PRESS_PER_PALLET + (v[1] || 0) * PRESS_PER_DUS + (v[2] || 0) * PRESS_PER_BALL + (v[3] || 0);
}
function fromPress(totalPress) {
  if (totalPress < 0) return [0, 0, 0, 0];
  var pallet = Math.floor(totalPress / PRESS_PER_PALLET);
  var sisa1 = totalPress - pallet * PRESS_PER_PALLET;
  var dus = Math.floor(sisa1 / PRESS_PER_DUS);
  var sisa2 = sisa1 - dus * PRESS_PER_DUS;
  var ball = Math.floor(sisa2 / PRESS_PER_BALL);
  var press = sisa2 - ball * PRESS_PER_BALL;
  return [pallet, dus, ball, press];
}
/* Uraian Hasil Produksi: selisih per komponen, pinjam hanya bila negatif;
   Press >= 20 tetap Press, Ball >= 4 tetap Ball, Dus >= 30 naik Palet. */
function uraianHasil(sisa, total) {
  var pallet = (total[0] || 0) - (sisa[0] || 0);
  var dus = (total[1] || 0) - (sisa[1] || 0);
  var ball = (total[2] || 0) - (sisa[2] || 0);
  var press = (total[3] || 0) - (sisa[3] || 0);
  if (press < 0) { var p1 = Math.ceil(-press / PRESS_PER_BALL); press += p1 * PRESS_PER_BALL; ball -= p1; }
  if (ball < 0) { var p2 = Math.ceil(-ball / BALL_PER_DUS); ball += p2 * BALL_PER_DUS; dus -= p2; }
  if (dus < 0) { var p3 = Math.ceil(-dus / DUS_PER_PALLET); dus += p3 * DUS_PER_PALLET; pallet -= p3; }
  if (dus >= DUS_PER_PALLET) { var naik = Math.floor(dus / DUS_PER_PALLET); pallet += naik; dus -= naik * DUS_PER_PALLET; }
  return [pallet, dus, ball, press];
}
function hitungLpm3(sisa, total) {
  var pallet = (total[0] || 0) - (sisa[0] || 0);
  var dDus = (total[1] || 0) - (sisa[1] || 0);
  var dBall = (total[2] || 0) - (sisa[2] || 0);
  var dPress = (total[3] || 0) - (sisa[3] || 0);
  var g = DUS_PER_PALLET * pallet + dDus;
  var a = pallet * PACK_PER_PALLET;
  var b = dDus * PACK_PER_DUS;
  var c = dBall * PACK_PER_BALL;
  var d = dPress * PACK_PER_PRESS;
  var e = 0;
  return { pallet: pallet, dDus: dDus, dBall: dBall, dPress: dPress, g: g, a: a, b: b, c: c, d: d, e: e, nettoPack: a + b + c + d + e };
}
var angkaFmt = new Intl.NumberFormat("id-ID");
function fmt(n) { return angkaFmt.format(n); }
function fmtBertanda(n) { return n > 0 ? "+" + fmt(n) : fmt(n); }
/* Tampilan angka hasil (permintaan Mas 2026-12-05): nilai yang
   persis 0 tampil "-" — sama di semua tampilan hasil: kolom entry
   layar utama, panel Hasil Produksi, dan lembar Rincian, termasuk
   Palet Total Hasil. Angka yang mengandung digit 0 seperti 40 / 20 /
   105 tetap tampil biasa. HANYA tampilan: state, rumus, dan teks WA
   tetap memakai fmt / fmtBertanda apa adanya, jadi helper ini hanya
   dipanggil dari renderHasil, renderRincian, dan pill Flexlink
   versi Rincian. */
function fmtRincian(n) { return n === 0 ? "-" : fmt(n); }
function fmtBertandaRincian(n) { return n === 0 ? "-" : fmtBertanda(n); }
function teksUraian(v) {
  return SATUAN_URAIAN.map(function (s, i) { return fmt(v[i] || 0) + " " + s; }).join(" · ");
}
function counterCaseDari(nettoPressEq) { return Math.floor(nettoPressEq / PRESS_PER_DUS); }
/* Palet dari Counter Flexlink — aturan Case saja (cermin server). */
function hitungPaletDariFlexlink(flexlink, sisa, total, akhirPekan, ballAktual, pressAktual) {
  var flex = flexlink;
  if (akhirPekan) {
    if (ballAktual === null || pressAktual === null) return null;
    flex = flexlink - (ballAktual * PRESS_PER_BALL + pressAktual);
  }
  var sisaSetara = (sisa[1] || 0) * PRESS_PER_DUS;
  var nonPalet = (total[1] || 0) * PRESS_PER_DUS + (akhirPekan ? 0 : (total[2] || 0) * PRESS_PER_BALL + (total[3] || 0));
  return Math.max(0, Math.round((sisaSetara + flex - nonPalet) / PRESS_PER_PALLET));
}
function teksSisaAktual(ball, press) { return "Sisa " + fmt(ball) + " Ball · " + fmt(press) + " Press"; }
function teksSalinRingkas(a) {
  var baris = [a.mesin, teksUraian(a.uraian)];
  if (a.sisaAktual) baris.push(teksSisaAktual(a.sisaAktual.ball, a.sisaAktual.press));
  baris.push(fmt(a.nettoPres) + " Pres");
  if (a.catatan.trim() !== "") baris.push("Catatan: " + a.catatan.trim());
  return baris.join("\n");
}
/* Validasi kolom (cermin nilaiKolom / nilaiKolomJumlah sumber). */
function nilaiKolom(s) {
  var t = String(s).trim();
  if (t === "") return { nilai: null, galat: null };
  if (t === "-") return { nilai: null, galat: "Tidak boleh negatif" };
  if (/^-?\d+$/.test(t)) {
    var n = parseInt(t, 10);
    if (n < 0) return { nilai: null, galat: "Tidak boleh negatif" };
    if (n > MAKS_KOLOM) return { nilai: null, galat: "Terlalu besar (maks " + fmt(MAKS_KOLOM) + ")" };
    return { nilai: n, galat: null };
  }
  if (/[.,]/.test(t) && /^-?[\d.,]+$/.test(t)) return { nilai: null, galat: "Bilangan bulat saja, tanpa desimal" };
  return { nilai: null, galat: "Isi dengan angka saja" };
}
function nilaiKolomJumlah(s) {
  var t = String(s).trim();
  if (t === "") return { nilai: null, galat: null };
  if (t.indexOf("+") === -1) return nilaiKolom(t);
  if (t.indexOf("-") !== -1) return { nilai: null, galat: "Tidak boleh negatif" };
  if (/[.,]/.test(t)) return { nilai: null, galat: "Bilangan bulat saja, tanpa desimal" };
  if (!/^[\d+]+$/.test(t)) return { nilai: null, galat: "Isi dengan angka dan tanda + saja" };
  var bagian = t.split("+");
  if (bagian.some(function (b) { return b === ""; })) return { nilai: null, galat: "Penjumlahan belum lengkap" };
  var total = 0;
  for (var i = 0; i < bagian.length; i++) {
    total += parseInt(bagian[i], 10);
    if (total > MAKS_KOLOM) return { nilai: null, galat: "Terlalu besar (maks " + fmt(MAKS_KOLOM) + ")" };
  }
  return { nilai: total, galat: null };
}
function bentukTotalEkspresi(s) {
  if (String(s).indexOf("+") === -1) return s;
  var k = nilaiKolomJumlah(s);
  return k.nilai !== null ? String(k.nilai) : s;
}
function tanggalHariIni() {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Jakarta", year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date());
}
function tanggalKalenderValid(iso) {
  var cocok = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso);
  if (!cocok) return false;
  var y = Number(cocok[1]), m = Number(cocok[2]), d = Number(cocok[3]);
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  var dt = new Date(Date.UTC(y, m - 1, d));
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}
function formatTanggal(iso, panjang) {
  var d = new Date(iso + "T00:00:00");
  if (isNaN(d.getTime())) return iso;
  return d.toLocaleDateString("id-ID", { weekday: "long", day: "numeric", month: panjang ? "long" : "short", year: "numeric" });
}
function formatTanggalRingkas(iso) {
  var d = new Date(iso + "T00:00:00");
  if (isNaN(d.getTime())) return iso;
  return d.toLocaleDateString("id-ID", { day: "numeric", month: "short", year: "numeric" });
}
function formatTanggalSingkat(iso) {
  var p = String(iso).split("-");
  if (!p[0] || !p[1] || !p[2]) return iso;
  return p[2] + "/" + p[1] + "/" + p[0];
}
function salinTeks(teks) {
  if (navigator.clipboard && navigator.clipboard.writeText) {
    return navigator.clipboard.writeText(teks).catch(function () { salinFallback(teks); });
  }
  salinFallback(teks);
  return Promise.resolve();
}
function salinFallback(teks) {
  var ta = document.createElement("textarea");
  ta.value = teks;
  document.body.appendChild(ta);
  ta.select();
  try { document.execCommand("copy"); } catch (e) { /* abaikan */ }
  document.body.removeChild(ta);
}
function esc(s) {
  return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) {
    return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
  });
}

/* ---------- Hitungan baris laporan (cermin hitung + periksaFlexlink server) ---------- */
function periksaFlexlink(counter, nettoPres) {
  if (counter === null) return { selisih: null, status: "Belum diisi", nettoPresCek: nettoPres };
  var s2 = nettoPres - counter;
  /* Batas dipakai sebagai rentang min..max: walau nilai tersimpan
     terbalik, status tidak pernah mustahil tercapai. */
  var lo = Math.min(PENGATURAN.tolBawah, PENGATURAN.tolAtas);
  var hi = Math.max(PENGATURAN.tolBawah, PENGATURAN.tolAtas);
  return { selisih: s2, status: s2 >= lo && s2 <= hi ? "Cocok" : "Periksa", nettoPresCek: nettoPres };
}
/* Normalisasi input sebelum disimpan (cermin normalisasiInput server):
   akhir pekan memaksa Total Ball/Press 0 dan aktual di luar mode itu null;
   Palet dipaksa dari sumber prioritas Flexlink -> Counter Printing ->
   nilai data payload. */
function normalisasiInput(a) {
  var dasar = {
    tanggal: a.tanggal, shift: a.shift, mesin: a.mesin, catatan: a.catatan,
    sisaPallet: a.sisaPallet, sisaDus: a.sisaDus, sisaBall: a.sisaBall, sisaPress: a.sisaPress,
    totalPallet: a.totalPallet, totalDus: a.totalDus, totalBall: a.totalBall, totalPress: a.totalPress,
    counterG: a.counterG, counterFlexlink: a.counterFlexlink, counterPrinting: a.counterPrinting,
    akhirPekan: !!a.akhirPekan, ballAktual: a.ballAktual, pressAktual: a.pressAktual,
  };
  if (dasar.akhirPekan) {
    /* Akhir Pekan: Ball/Press Total Hasil dihitung 0 seperti form;
       Ball/Press Aktual fisik disimpan terpisah. */
    dasar.totalBall = 0;
    dasar.totalPress = 0;
  } else {
    dasar.ballAktual = null;
    dasar.pressAktual = null;
  }
  if (dasar.counterFlexlink !== null) {
    dasar.totalPallet = hitungPaletDariFlexlink(dasar.counterFlexlink,
      [dasar.sisaPallet, dasar.sisaDus, dasar.sisaBall, dasar.sisaPress],
      [dasar.totalPallet, dasar.totalDus, dasar.totalBall, dasar.totalPress],
      dasar.akhirPekan, dasar.ballAktual, dasar.pressAktual);
    return dasar;
  }
  if (dasar.counterPrinting !== null) {
    dasar.totalPallet = Math.floor((dasar.counterPrinting + dasar.sisaDus) / DUS_PER_PALLET);
  }
  return dasar;
}
/* Bangun baris laporan lengkap dari input ternormalisasi (cermin keBaris). */
function keBaris(row) {
  var sisa = [row.sisaPallet, row.sisaDus, row.sisaBall, row.sisaPress];
  var total = [row.totalPallet, row.totalDus, row.totalBall, row.totalPress];
  var sisaPressEq = toPress(sisa);
  var totalPressEq = toPress(total);
  var nettoPressEq = totalPressEq - sisaPressEq;
  var netto = uraianHasil(sisa, total);
  var norm = fromPress(totalPressEq);
  var lpm3 = hitungLpm3(sisa, total);
  /* Netto Pres cek: di akhir pekan, Ball/Press Aktual ikut dihitung untuk
     tampilan & cek Flexlink; netto tersimpan & Form Baller/Stamp tetap
     angka form (tanpa aktual). */
  var nettoCek = nettoPressEq + (row.akhirPekan ? (row.ballAktual || 0) * PRESS_PER_BALL + (row.pressAktual || 0) : 0);
  var flex = periksaFlexlink(row.counterFlexlink, nettoCek);
  return {
    id: row.id, tanggal: row.tanggal, shift: row.shift, mesin: row.mesin, catatan: row.catatan,
    sisaPallet: row.sisaPallet, sisaDus: row.sisaDus, sisaBall: row.sisaBall, sisaPress: row.sisaPress,
    totalPallet: row.totalPallet, totalDus: row.totalDus, totalBall: row.totalBall, totalPress: row.totalPress,
    sisaPressEq: sisaPressEq, totalPressEq: totalPressEq, nettoPressEq: nettoPressEq,
    nettoPallet: netto[0], nettoDus: netto[1], nettoBall: netto[2], nettoPressUnit: netto[3],
    nettoPack: nettoPressEq * PACK_PER_PRESS,
    totalNormPallet: norm[0], totalNormDus: norm[1], totalNormBall: norm[2], totalNormPress: norm[3],
    lpm3Pallet: lpm3.pallet, lpm3AkhirDus: total[1], lpm3AkhirBall: total[2], lpm3AkhirPress: total[3],
    lpm3SelisihDus: lpm3.dDus, lpm3SelisihBall: lpm3.dBall, lpm3SelisihPress: lpm3.dPress,
    lpm3GTurunan: lpm3.g, lpm3CounterGAsli: row.counterG,
    lpm3A: lpm3.a, lpm3B: lpm3.b, lpm3C: lpm3.c, lpm3D: lpm3.d, lpm3E: lpm3.e, lpm3NettoPack: lpm3.nettoPack,
    counterFlexlink: row.counterFlexlink, counterPrinting: row.counterPrinting,
    flexlinkSelisih: flex.selisih, flexlinkStatus: flex.status,
    akhirPekan: !!row.akhirPekan, ballAktual: row.ballAktual, pressAktual: row.pressAktual,
    nettoPresCek: flex.nettoPresCek,
    status: nettoPressEq < 0 || lpm3.g < 0 ? "Periksa" : "OK",
    created_at: row.created_at, updated_at: row.updated_at,
  };
}
function validasiHitunganSimpan(norm) {
  var sisa = [norm.sisaPallet, norm.sisaDus, norm.sisaBall, norm.sisaPress];
  var total = [norm.totalPallet, norm.totalDus, norm.totalBall, norm.totalPress];
  var lpm3 = hitungLpm3(sisa, total);
  if (lpm3.g < 0) throw new Error("Counter turunan (g) negatif (" + lpm3.g + ") — angka Sisa Awal dan Total Hasil tidak konsisten. Periksa lagi Dus dan Pallet-nya.");
  if (toPress(total) - toPress(sisa) < 0) throw new Error("Total Hasil lebih kecil dari Sisa Awal — periksa lagi angkanya.");
}
function kunciLaporan(a) {
  return [a.tanggal, a.shift, a.mesin, a.sisaPallet, a.sisaDus, a.sisaBall, a.sisaPress,
    a.totalPallet, a.totalDus, a.totalBall, a.totalPress].join("|");
}
