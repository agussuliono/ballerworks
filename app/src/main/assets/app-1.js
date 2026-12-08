
"use strict";
/* ---------- Lapisan data lokal: IndexedDB meniru aksi server ruang ---------- */
var DB_NAMA = "ballerworks-webapp";
var DB_VERSI = 1;
var dbJanji = null;
function dbBuka() {
  if (dbJanji) return dbJanji;
  dbJanji = new Promise(function (resolve, reject) {
    var req = indexedDB.open(DB_NAMA, DB_VERSI);
    req.onupgradeneeded = function () {
      var db = req.result;
      if (!db.objectStoreNames.contains("laporan")) {
        db.createObjectStore("laporan", { keyPath: "id", autoIncrement: true });
      }
    };
    req.onsuccess = function () { resolve(req.result); };
    req.onerror = function () { reject(req.error); };
  });
  return dbJanji;
}
function dbTx(mode, fn) {
  return dbBuka().then(function (db) {
    return new Promise(function (resolve, reject) {
      var tx = db.transaction("laporan", mode);
      var store = tx.objectStore("laporan");
      var hasil;
      Promise.resolve(fn(store)).then(function (h) { hasil = h; }).catch(reject);
      tx.oncomplete = function () { resolve(hasil); };
      tx.onerror = function () { reject(tx.error); };
      tx.onabort = function () { reject(tx.error || new Error("Transaksi dibatalkan")); };
    });
  });
}
function reqKeJanji(req) {
  return new Promise(function (resolve, reject) {
    req.onsuccess = function () { resolve(req.result); };
    req.onerror = function () { reject(req.error); };
  });
}
/* Pembacaan seluruh laporan DIGABUNG jadi satu potret bersama
   (pengurang kerja IndexedDB, perbaikan performa 2026-12-04):
   selama ini satu segarkan() menembak getAll() TIGA kali
   berurutan (listLaporan, ringkasanLaporan, saranSisaAwal) dan
   tambah/ubahLaporan menambah bacaan penuhnya sendiri — padahal
   datanya tidak berubah di antara bacaan-bacaan itu. Kini bacaan
   pertama dalam satu generasi tulis dipakai bersama oleh semua
   pemanggil berikutnya; SETIAP penulisan (tambah / simpan /
   hapus / ganti semua) menaikkan generasi dan membuang potret,
   jadi tidak ada jalur yang pernah membaca data basi sesudah
   tulisannya sendiri. Aman dibagi karena semua pemanggil hanya
   MEMBACA baris potret (salinan dibuat lewat Object.assign saat
   menggabung untuk disimpan), tidak pernah mengubahnya. */
var dbPotret = null;
var dbPotretGenerasi = -1;
var dbGenerasiTulis = 0;
function dbTandaiTulis() {
  dbGenerasiTulis++;
  dbPotret = null;
  dbPotretGenerasi = -1;
}
function dbSemuaMentah() {
  if (dbPotret && dbPotretGenerasi === dbGenerasiTulis) return dbPotret;
  var janji = dbTx("readonly", function (store) { return reqKeJanji(store.getAll()); });
  dbPotret = janji;
  dbPotretGenerasi = dbGenerasiTulis;
  /* Bacaan yang gagal tidak diingat: pemanggil berikutnya mencoba lagi. */
  janji.then(null, function () { if (dbPotret === janji) { dbPotret = null; dbPotretGenerasi = -1; } });
  return janji;
}
function dbTambahMentah(row) {
  dbTandaiTulis();
  return dbTx("readwrite", function (store) { return reqKeJanji(store.add(row)); }).then(function (id) {
    row.id = id;
    return row;
  });
}
function dbSimpanMentah(row) {
  dbTandaiTulis();
  return dbTx("readwrite", function (store) { return reqKeJanji(store.put(row)); }).then(function () { return row; });
}
function dbHapusMentah(id) {
  dbTandaiTulis();
  return dbTx("readwrite", function (store) { return reqKeJanji(store.delete(id)); });
}
function dbGantiSemua(rows) {
  dbTandaiTulis();
  return dbTx("readwrite", function (store) {
    return reqKeJanji(store.clear()).then(function () {
      var rantai = Promise.resolve();
      rows.forEach(function (r) {
        rantai = rantai.then(function () { return reqKeJanji(store.put(r)); });
      });
      return rantai;
    });
  });
}
function urutLaporan(rows) {
  return rows.slice().sort(function (a, b) {
    if (a.tanggal !== b.tanggal) return a.tanggal < b.tanggal ? 1 : -1;
    return b.id - a.id;
  });
}
/* Aksi-aksi lokal (nama dan bentuk hasil meniru server ruang). */
var apiLokal = {
  listLaporan: function (limit, offset) {
    return dbSemuaMentah().then(function (rows) {
      var urut = urutLaporan(rows);
      var potong = urut.slice(offset, offset + limit);
      return { laporan: potong.map(keBaris), total: urut.length, hasMore: offset + potong.length < urut.length };
    });
  },
  ringkasanLaporan: function () {
    return dbSemuaMentah().then(function (rows) {
      var total = 0;
      rows.forEach(function (r) {
        var aktualEq = r.akhirPekan ? (r.ballAktual || 0) * PRESS_PER_BALL + (r.pressAktual || 0) : 0;
        total += (r.nettoPressEq + aktualEq) * PACK_PER_PRESS;
      });
      return { jumlah: rows.length, totalNettoPack: total, rataRataPack: rows.length > 0 ? Math.round(total / rows.length) : 0 };
    });
  },
  saranSisaAwal: function (mesin, shift) {
    return dbSemuaMentah().then(function (rows) {
      var cocok = urutLaporan(rows.filter(function (r) { return r.mesin === mesin && r.shift === shift; }));
      var valid = null;
      for (var i = 0; i < cocok.length && i < 20; i++) {
        var r = cocok[i];
        var l = hitungLpm3([r.sisaPallet, r.sisaDus, r.sisaBall, r.sisaPress], [r.totalPallet, r.totalDus, r.totalBall, r.totalPress]);
        if (r.nettoPressEq >= 0 && l.g >= 0) { valid = r; break; }
      }
      if (!valid) return { saran: null };
      return {
        saran: {
          dariLaporanId: valid.id, dariTanggal: valid.tanggal, dariShift: valid.shift, dariAkhirPekan: !!valid.akhirPekan,
          pallet: valid.totalNormPallet, dus: valid.totalNormDus,
          ball: valid.akhirPekan && valid.ballAktual !== null && valid.ballAktual !== undefined ? valid.ballAktual : valid.totalNormBall,
          press: valid.akhirPekan && valid.pressAktual !== null && valid.pressAktual !== undefined ? valid.pressAktual : valid.totalNormPress,
        },
      };
    });
  },
  tambahLaporan: function (payload) {
    var norm = normalisasiInput(payload);
    validasiHitunganSimpan(norm);
    return dbSemuaMentah().then(function (rows) {
      var kunci = kunciLaporan(norm);
      var kembar = null;
      for (var i = 0; i < rows.length; i++) { if (kunciLaporan(rows[i]) === kunci) { kembar = rows[i]; break; } }
      var sekarang = new Date().toISOString();
      if (kembar) {
        /* Kunci anti-duplikasi: baris yang sama diperbarui kolom lainnya,
           tidak pernah menjadi laporan kedua (cermin server). */
        var beda = kembar.catatan !== norm.catatan || kembar.counterG !== norm.counterG ||
          kembar.counterFlexlink !== norm.counterFlexlink || kembar.counterPrinting !== norm.counterPrinting ||
          !!kembar.akhirPekan !== norm.akhirPekan || kembar.ballAktual !== norm.ballAktual ||
          kembar.pressAktual !== norm.pressAktual;
        if (!beda) return { laporan: keBaris(kembar) };
        var gabung = Object.assign({}, kembar, norm, { updated_at: sekarang });
        return dbSimpanMentah(simpanMentahDari(gabung)).then(function (r) { return { laporan: keBaris(r) }; });
      }
      var row = simpanMentahDari(Object.assign({}, norm, { created_at: sekarang, updated_at: sekarang }));
      delete row.id;
      return dbTambahMentah(row).then(function (r) { return { laporan: keBaris(r) }; });
    });
  },
  ubahLaporan: function (payload) {
    var id = payload.id;
    var baseUpdatedAt = payload.baseUpdatedAt;
    return dbSemuaMentah().then(function (rows) {
      var lama = null;
      for (var i = 0; i < rows.length; i++) { if (rows[i].id === id) { lama = rows[i]; break; } }
      if (!lama) throw new Error("Laporan tidak ditemukan, mungkin sudah dihapus.");
      if (baseUpdatedAt && lama.updated_at !== baseUpdatedAt) {
        throw new Error("Laporan ini sudah berubah sejak dibuka. Muat ulang, lalu coba lagi — perubahanmu belum disimpan.");
      }
      var norm = normalisasiInput(payload);
      validasiHitunganSimpan(norm);
      var kunciBaru = kunciLaporan(norm);
      for (var j = 0; j < rows.length; j++) {
        if (rows[j].id !== id && kunciLaporan(rows[j]) === kunciBaru) {
          throw new Error("Sudah ada laporan lain dengan tanggal, shift, mesin, dan angka yang persis sama. Perubahan tidak disimpan.");
        }
      }
      var gabung = Object.assign({}, lama, norm, { updated_at: new Date().toISOString() });
      return dbSimpanMentah(simpanMentahDari(gabung)).then(function (r) { return { laporan: keBaris(r) }; });
    });
  },
  hapusLaporan: function (id) {
    return dbHapusMentah(id).then(function () { return { ok: true }; });
  },
};
/* Bentuk baris mentah yang disimpan di IndexedDB: kolom input + hitungan
   tersimpan (sama seperti kolom tabel server) + cap waktu. */
function simpanMentahDari(r) {
  var sisa = [r.sisaPallet, r.sisaDus, r.sisaBall, r.sisaPress];
  var total = [r.totalPallet, r.totalDus, r.totalBall, r.totalPress];
  var netto = uraianHasil(sisa, total);
  var norm = fromPress(toPress(total));
  return {
    id: r.id, tanggal: r.tanggal, shift: r.shift, mesin: r.mesin, catatan: r.catatan,
    sisaPallet: r.sisaPallet, sisaDus: r.sisaDus, sisaBall: r.sisaBall, sisaPress: r.sisaPress,
    totalPallet: r.totalPallet, totalDus: r.totalDus, totalBall: r.totalBall, totalPress: r.totalPress,
    counterG: r.counterG, counterFlexlink: r.counterFlexlink, counterPrinting: r.counterPrinting,
    akhirPekan: !!r.akhirPekan, ballAktual: r.ballAktual, pressAktual: r.pressAktual,
    sisaPressEq: toPress(sisa), totalPressEq: toPress(total), nettoPressEq: toPress(total) - toPress(sisa),
    nettoPallet: netto[0], nettoDus: netto[1], nettoBall: netto[2], nettoPressUnit: netto[3],
    nettoPack: (toPress(total) - toPress(sisa)) * PACK_PER_PRESS,
    totalNormPallet: norm[0], totalNormDus: norm[1], totalNormBall: norm[2], totalNormPress: norm[3],
    created_at: r.created_at, updated_at: r.updated_at,
  };
}
