
"use strict";
/* =====================================================================
   Grid Foto — hasil penggabungan aplikasi Kolase v6.13 (nama final
   "Grid Foto") ke BallerWorks Web. Keadaan Grid Foto (GF) TERPISAH
   PENUH dari keadaan Laporan (S): kode di bawah tidak membaca atau
   menulis satu pun kolom draft laporan, jadi masuk/keluar Grid Foto
   tidak pernah mengubah draft. Foto hanya hidup di memori sesi ini —
   TIDAK disimpan ke penyimpanan apa pun, jadi membuka aplikasi lagi
   selalu mulai dari daftar foto kosong; yang tersimpan otomatis
   (autosave) hanya SETUP (tata letak, margin, tepi, latar, teks).
   Kanvas editor memakai konteks 2d biasa — TANPA desynchronized
   (konteks itu terbukti membuat kanvas tidak tampil di WebView).
   Preview dibangun dari salinan kerja foto (maks 2048px), bukan
   decode resolusi penuh, supaya SIMPAN → Preview tetap cepat.
   ===================================================================== */
var GF_KUNCI_SETUP = "ballerworks-gridfoto-setup-v1";
var GF_MAX_FOTO = 10;
var GF_KERJA_MAKS = 2048;
var GF = {
  step: 1,
  images: [],
  selected: -1,
  layout: "ref8",
  gridCols: 2,
  gridRows: 2,
  outW: 2400,
  outH: 2400,
  gap: 6,
  pad: 0,
  radius: 0,
  bg: "#000000",
  sheet: null,
  previewURL: null,
  previewBlob: null,
  waTampil: false,
  waSibuk: false,
  waLabel: "Kirim WA",
  waStatus: "",
  waDone: false,
  memuat: false,
  title: { show: true, text: "BCP G5", size: 11, color: "#ffffff", style: "shadow", tx: 0.5, ty: 0.85, rot: 0, moved: false, edgeColor: "#06101f", edgeThick: 15, edgeOn: false, shadowOn: true, shadowColor: "#06101f", shadowSet: false }
};
var GF_LAYOUTS = [
  { k: "ref8", n: "Acuan 8 Foto", s: 8 },
  { k: "single", n: "1 Foto", s: 1 },
  { k: "cols2", n: "2 Samping", s: 2 }, { k: "rows2", n: "2 Tumpuk", s: 2 },
  { k: "cols3", n: "3 Samping", s: 3 }, { k: "hero-left", n: "Besar+2", s: 3 }, { k: "hero-top", n: "Besar Atas", s: 3 },
  { k: "grid4", n: "Grid 2×2", s: 4 },
  { k: "five32", n: "3-2", s: 5 }, { k: "five14", n: "Besar+4", s: 5 },
  { k: "grid6", n: "Grid 3×2", s: 6 }, { k: "grid6b", n: "Grid 2×3", s: 6 },
  { k: "seven34", n: "3-4", s: 7 }, { k: "seven16", n: "Besar+6", s: 7 },
  { k: "grid8-2x4", n: "8 · 2×4", s: 8 }, { k: "grid8-4x2", n: "8 · 4×2", s: 8 }, { k: "eight332", n: "8 · 3-3-2", s: 8 }, { k: "hero8", n: "8 · Besar+7", s: 8 },
  { k: "grid9", n: "9 · 3×3", s: 9 }, { k: "nine18", n: "9 · Besar+8", s: 9 },
  { k: "grid10-2x5", n: "10 · 2×5", s: 10 }, { k: "grid10-5x2", n: "10 · 5×2", s: 10 }, { k: "ten334", n: "10 · 3-3-4", s: 10 },
  { k: "custom", n: "Kustom", s: 0 }
];
function gfLayoutSlots(k) {
  if (k === "custom") return GF.gridCols * GF.gridRows;
  for (var i = 0; i < GF_LAYOUTS.length; i++) if (GF_LAYOUTS[i].k === k) return GF_LAYOUTS[i].s;
  return 1;
}
function gfDefaultLayout(n) {
  var map = { 0: "ref8", 1: "single", 2: "cols2", 3: "hero-left", 4: "grid4", 5: "five32", 6: "grid6", 7: "seven34", 8: "ref8", 9: "grid9", 10: "grid10-5x2" };
  return map[n] || "custom";
}
/* Pola selalu PAS jumlah foto nyata: slot pola yang tidak sama dengan
   jumlah foto diganti pola bawaan jumlah itu; pola pilihan Mas yang
   slotnya sudah pas (mis. 3×2 vs 2×3 untuk 6 foto) dipertahankan. */
function gfFitLayout() {
  var n = GF.images.length;
  if (!n) return;
  if (GF.layout === "custom") { gfGuardCustom(); return; }
  if (gfLayoutSlots(GF.layout) !== n) GF.layout = gfDefaultLayout(n);
}
function gfGuardCustom() {
  if (GF.layout !== "custom") return;
  var n = GF.images.length;
  if (!n || GF.gridCols * GF.gridRows >= n) return;
  while (GF.gridCols * GF.gridRows < n) {
    if (GF.gridRows < 5) GF.gridRows++;
    else if (GF.gridCols < 5) GF.gridCols++;
    else break;
  }
}
function gfSimpanSetup() {
  try {
    var t = GF.title;
    window.localStorage.setItem(GF_KUNCI_SETUP, JSON.stringify({
      layout: GF.layout, gridCols: GF.gridCols, gridRows: GF.gridRows,
      gap: GF.gap, pad: GF.pad, radius: GF.radius, bg: GF.bg,
      title: { show: t.show, text: t.text, size: t.size, color: t.color, style: t.style, tx: t.tx, ty: t.ty, rot: t.rot, moved: t.moved, edgeColor: t.edgeColor, edgeThick: t.edgeThick, edgeOn: t.edgeOn, shadowOn: t.shadowOn, shadowColor: t.shadowColor, shadowSet: t.shadowSet }
    }));
  } catch (e) { /* abaikan */ }
}
function gfMuatSetup() {
  try {
    var mentah = window.localStorage.getItem(GF_KUNCI_SETUP);
    if (!mentah) return;
    var d = JSON.parse(mentah);
    if (!d || typeof d !== "object") return;
    if (typeof d.layout === "string" && gfLayoutSlots(d.layout) >= 0) GF.layout = d.layout;
    if (isFinite(d.gridCols)) GF.gridCols = Math.min(5, Math.max(1, Math.trunc(d.gridCols)));
    if (isFinite(d.gridRows)) GF.gridRows = Math.min(5, Math.max(1, Math.trunc(d.gridRows)));
    if (isFinite(d.gap)) GF.gap = Math.min(60, Math.max(0, d.gap));
    if (isFinite(d.pad)) GF.pad = Math.min(80, Math.max(0, d.pad));
    if (isFinite(d.radius)) GF.radius = Math.min(60, Math.max(0, d.radius));
    if (typeof d.bg === "string" && /^#[0-9a-f]{6}$/i.test(d.bg)) GF.bg = d.bg;
    if (d.title && typeof d.title === "object") {
      var t = GF.title, s = d.title;
      if (typeof s.text === "string") t.text = s.text.slice(0, 40);
      if (isFinite(s.size)) t.size = Math.min(22, Math.max(4, s.size));
      if (typeof s.color === "string") t.color = s.color;
      if (["polos", "tepi", "shadow", "kustom"].indexOf(s.style) >= 0) t.style = s.style;
      if (isFinite(s.tx)) t.tx = Math.min(1, Math.max(0, s.tx));
      if (isFinite(s.ty)) t.ty = Math.min(1, Math.max(0, s.ty));
      if (isFinite(s.rot)) t.rot = s.rot;
      t.moved = !!s.moved;
      if (typeof s.edgeColor === "string") t.edgeColor = s.edgeColor;
      if (isFinite(s.edgeThick)) t.edgeThick = Math.min(30, Math.max(6, s.edgeThick));
      t.edgeOn = !!s.edgeOn;
      t.shadowOn = s.shadowOn !== false;
      if (typeof s.shadowColor === "string") t.shadowColor = s.shadowColor;
      t.shadowSet = !!s.shadowSet;
    }
  } catch (e) { /* abaikan */ }
}
gfMuatSetup();

/* ---------- Geometri sel (port dari Grid Foto v6.13) ---------- */
function gfComputeCells(W, H, key) {
  var p = GF.pad, g = GF.gap;
  var ix = p, iy = p, iw = Math.max(10, W - 2 * p), ih = Math.max(10, H - 2 * p), cells = [];
  function cell(x, y, w, h) { cells.push({ x: x, y: y, w: w, h: h, imgIdx: -1 }); }
  function grid(cols, rows) { var cw = (iw - g * (cols - 1)) / cols, ch = (ih - g * (rows - 1)) / rows; for (var r = 0; r < rows; r++) for (var c = 0; c < cols; c++) cell(ix + c * (cw + g), iy + r * (ch + g), cw, ch); }
  function rowsOf(counts) { var rh = (ih - g * (counts.length - 1)) / counts.length; counts.forEach(function (n, ri) { var cw = (iw - g * (n - 1)) / n; for (var c = 0; c < n; c++) cell(ix + c * (cw + g), iy + ri * (rh + g), cw, rh); }); }
  switch (key) {
    case "single": cell(ix, iy, iw, ih); break;
    case "cols2": grid(2, 1); break;
    case "rows2": grid(1, 2); break;
    case "cols3": grid(3, 1); break;
    case "grid4": grid(2, 2); break;
    case "grid6": grid(3, 2); break;
    case "grid6b": grid(2, 3); break;
    case "grid8-2x4": grid(2, 4); break;
    case "grid8-4x2": grid(4, 2); break;
    case "grid9": grid(3, 3); break;
    case "grid10-2x5": grid(2, 5); break;
    case "grid10-5x2": grid(5, 2); break;
    case "five32": rowsOf([3, 2]); break;
    case "seven34": rowsOf([3, 4]); break;
    case "eight332": rowsOf([3, 3, 2]); break;
    case "ten334": rowsOf([3, 3, 4]); break;
    case "custom": grid(GF.gridCols, GF.gridRows); break;
    case "ref8": {
      var avail = iw - 2 * g, lw = avail * 0.298, mw = avail * 0.404, rw = avail - lw - mw;
      var lx = ix, mx = ix + lw + g, rx = mx + mw + g;
      var rh = (ih - 2 * g) / 3, th = (ih - g) * 0.51, bh = (ih - g) - th;
      cell(lx, iy, lw, rh); cell(mx, iy, mw, th); cell(rx, iy, rw, rh);
      cell(lx, iy + rh + g, lw, rh); cell(rx, iy + rh + g, rw, rh);
      cell(lx, iy + 2 * (rh + g), lw, rh); cell(mx, iy + th + g, mw, bh); cell(rx, iy + 2 * (rh + g), rw, rh);
      break;
    }
    case "hero-left": { var hlw = (iw - g) * 0.58, hrw = iw - g - hlw, hrh = (ih - g) / 2; cell(ix, iy, hlw, ih); cell(ix + hlw + g, iy, hrw, hrh); cell(ix + hlw + g, iy + hrh + g, hrw, hrh); break; }
    case "hero-top": { var hth = (ih - g) * 0.58, hbh = ih - g - hth, hbw = (iw - g) / 2; cell(ix, iy, iw, hth); cell(ix, iy + hth + g, hbw, hbh); cell(ix + hbw + g, iy + hth + g, hbw, hbh); break; }
    case "five14": { var flw = (iw - g) * 0.55, frw = iw - g - flw, frh = (ih - g * 3) / 4; cell(ix, iy, flw, ih); for (var fi = 0; fi < 4; fi++) cell(ix + flw + g, iy + fi * (frh + g), frw, frh); break; }
    case "seven16": { var slw = (iw - g) * 0.5, srw = iw - g - slw, scw = (srw - g) / 2, srh = (ih - g * 2) / 3; cell(ix, iy, slw, ih); for (var sr = 0; sr < 3; sr++) for (var sc = 0; sc < 2; sc++) cell(ix + slw + g + sc * (scw + g), iy + sr * (srh + g), scw, srh); break; }
    case "hero8": { var elw = (iw - g) * 0.52, erw = iw - g - elw, ecw = (erw - g) / 2, erh = (ih - g * 3) / 4; cell(ix, iy, elw, ih); var eidx = 0; for (var er = 0; er < 4 && eidx < 7; er++) for (var ec = 0; ec < 2 && eidx < 7; ec++) { cell(ix + elw + g + ec * (ecw + g), iy + er * (erh + g), ecw, erh); eidx++; } break; }
    case "nine18": { var nlw = (iw - g) * 0.5, nrw = iw - g - nlw, ncw = (nrw - g) / 2, nrh = (ih - g * 3) / 4; cell(ix, iy, nlw, ih); for (var nr = 0; nr < 4; nr++) for (var nc = 0; nc < 2; nc++) cell(ix + nlw + g + nc * (ncw + g), iy + nr * (nrh + g), ncw, nrh); break; }
    default: cell(ix, iy, iw, ih);
  }
  for (var i = 0; i < cells.length; i++) cells[i].imgIdx = i;
  return cells;
}
function gfRR(c, x, y, w, h, r) {
  r = Math.max(0, Math.min(r, w / 2, h / 2));
  c.beginPath();
  c.moveTo(x + r, y);
  c.arcTo(x + w, y, x + w, y + h, r);
  c.arcTo(x + w, y + h, x, y + h, r);
  c.arcTo(x, y + h, x, y, r);
  c.arcTo(x, y, x + w, y, r);
  c.closePath();
}
function gfRotatedCorners(cell, th) {
  var cs = Math.cos(th), sn = Math.sin(th), pts = [];
  var corners = [[-cell.w / 2, -cell.h / 2], [cell.w / 2, -cell.h / 2], [cell.w / 2, cell.h / 2], [-cell.w / 2, cell.h / 2]];
  for (var i = 0; i < 4; i++) pts.push([corners[i][0] * cs + corners[i][1] * sn, -corners[i][0] * sn + corners[i][1] * cs]);
  return pts;
}
function gfCoverScale(img, cell) {
  var th = (img.rot || 0) * Math.PI / 180, cor = gfRotatedCorners(cell, th), s = 0;
  for (var i = 0; i < 4; i++) s = Math.max(s, Math.abs(cor[i][0]) / (img.w / 2), Math.abs(cor[i][1]) / (img.h / 2));
  return s * 1.003;
}
function gfFitScale(img, cell) {
  var th = (img.rot || 0) * Math.PI / 180, cs = Math.abs(Math.cos(th)), sn = Math.abs(Math.sin(th));
  var rw = img.w * cs + img.h * sn, rh = img.w * sn + img.h * cs;
  return Math.min(cell.w / rw, cell.h / rh);
}
function gfClampOffset(img, cell, sT) {
  var th = (img.rot || 0) * Math.PI / 180, cs = Math.cos(th), sn = Math.sin(th), cor = gfRotatedCorners(cell, th);
  var minX = 1e18, maxX = -1e18, minY = 1e18, maxY = -1e18;
  for (var i = 0; i < 4; i++) { minX = Math.min(minX, cor[i][0]); maxX = Math.max(maxX, cor[i][0]); minY = Math.min(minY, cor[i][1]); maxY = Math.max(maxY, cor[i][1]); }
  var Hw = sT * img.w / 2, Hh = sT * img.h / 2;
  var oxp = img.ox * cs + img.oy * sn, oyp = -img.ox * sn + img.oy * cs;
  if (img.fit === "contain") {
    var cLoX = minX + Hw, cHiX = maxX - Hw, cLoY = minY + Hh, cHiY = maxY - Hh;
    oxp = cLoX > cHiX ? (cLoX + cHiX) / 2 : Math.min(cHiX, Math.max(cLoX, oxp));
    oyp = cLoY > cHiY ? (cLoY + cHiY) / 2 : Math.min(cHiY, Math.max(cLoY, oyp));
  } else {
    var loX = maxX - Hw, hiX = minX + Hw, loY = maxY - Hh, hiY = minY + Hh;
    oxp = loX > hiX ? (loX + hiX) / 2 : Math.min(hiX, Math.max(loX, oxp));
    oyp = loY > hiY ? (loY + hiY) / 2 : Math.min(hiY, Math.max(loY, oyp));
  }
  img.ox = oxp * cs - oyp * sn;
  img.oy = oxp * sn + oyp * cs;
}
function gfDrawImageInCell(c, img, cell) {
  var s = (img.fit === "cover" ? gfCoverScale(img, cell) : gfFitScale(img, cell)) * img.zoom;
  gfClampOffset(img, cell, s);
  var th = (img.rot || 0) * Math.PI / 180;
  c.save();
  gfRR(c, cell.x, cell.y, cell.w, cell.h, GF.radius);
  c.clip();
  c.imageSmoothingEnabled = true;
  if ("imageSmoothingQuality" in c) c.imageSmoothingQuality = "high";
  c.translate(cell.x + cell.w / 2 + img.ox, cell.y + cell.h / 2 + img.oy);
  c.rotate(th);
  c.drawImage(img.work, -img.w * s / 2, -img.h * s / 2, img.w * s, img.h * s);
  c.restore();
}
/* Kotak teks terakhir yang digambar — dipakai uji sentuh judul. */
var gfTitleBox = null;
function gfTitleStroke(px) { return Math.max(1.5, px * ((GF.title.edgeThick || 15) / 100)); }
function gfHexRgba(hex, a) {
  var n = parseInt(String(hex || "").replace("#", ""), 16);
  if (!isFinite(n)) return "rgba(6,16,31," + a + ")";
  return "rgba(" + ((n >> 16) & 255) + "," + ((n >> 8) & 255) + "," + (n & 255) + "," + a + ")";
}
function gfDrawStyledText(c, text, x, y, px, weight) {
  var t = GF.title;
  var st = t.style || "tepi";
  var darkText = (t.color || "").toLowerCase() === "#111111";
  var edgeCol = darkText ? "#F4F9FF" : "#06101F";
  if (st === "kustom" || ((st === "tepi" || st === "shadow") && (t.edgeOn || st === "kustom"))) edgeCol = t.edgeColor || "#06101f";
  if (st === "tepi" || st === "kustom") edgeCol = t.edgeColor || "#06101f";
  var shadowRGB = t.shadowSet ? (t.shadowColor || "#06101f") : (darkText ? "#F4F9FF" : "#06101F");
  c.font = weight + " " + px + "px Inter, system-ui, sans-serif";
  var useEdge = st === "tepi" || st === "kustom";
  var useShadow = (st === "shadow" && t.shadowOn) || st === "kustom";
  if (useShadow) {
    var blur = Math.max(4, px * 0.16), off = Math.max(1, px * 0.03);
    c.fillStyle = t.color;
    c.shadowColor = gfHexRgba(shadowRGB, 0.26);
    c.shadowBlur = blur * 1.6; c.shadowOffsetX = 0; c.shadowOffsetY = off * 1.5;
    c.fillText(text, x, y);
    c.shadowColor = gfHexRgba(shadowRGB, 0.5);
    c.shadowBlur = blur * 0.7; c.shadowOffsetY = off;
    c.fillText(text, x, y);
    c.shadowColor = "transparent"; c.shadowBlur = 0; c.shadowOffsetX = 0; c.shadowOffsetY = 0;
  }
  if (useEdge) {
    c.lineJoin = "round"; c.miterLimit = 2;
    var w = gfTitleStroke(px);
    c.strokeStyle = edgeCol;
    c.save();
    c.globalAlpha = 0.14; c.lineWidth = w * 1.22; c.strokeText(text, x, y);
    c.globalAlpha = 0.28; c.lineWidth = w * 1.1; c.strokeText(text, x, y);
    c.restore();
    c.lineWidth = w; c.strokeText(text, x, y);
  }
  c.fillStyle = t.color;
  c.fillText(text, x, y);
}
function gfDrawTitle(c, cells) {
  var t = GF.title;
  gfTitleBox = null;
  if (!t.show || !t.text.trim()) return;
  var W = GF.outW, H = GF.outH;
  var px = W * t.size / 100;
  c.save();
  c.font = "800 " + px + "px Inter, system-ui, sans-serif";
  var tw = c.measureText(t.text).width;
  var cx, cy;
  if (t.moved) { cx = t.tx * W; cy = t.ty * H; }
  else if (GF.layout === "ref8" && cells && cells[1]) {
    var hero = cells[1];
    var maxTw = hero.w * 0.94;
    if (tw > maxTw) { px = px * maxTw / tw; tw = maxTw; }
    cx = hero.x + hero.w / 2; cy = hero.y + hero.h - px * 0.32;
    gfTitleBox = { cx: cx, cy: cy - px * 0.55, w: tw, h: px * 1.3, px: px };
    c.textAlign = "center";
    gfDrawStyledText(c, t.text, cx, cy, px, "800");
    c.restore();
    return;
  } else { cx = W / 2; cy = H - px * 0.55; }
  gfTitleBox = { cx: cx, cy: cy - px * 0.55, w: tw, h: px * 1.3, px: px };
  c.textAlign = "center";
  gfDrawStyledText(c, t.text, cx, cy, px, "800");
  c.restore();
}
/* Satu fungsi komposisi untuk editor, Preview, dan ekspor. guides=true
   hanya untuk editor (tempat kosong, garis pilihan, kotak judul). */
var gfCellsNow = null;
function gfDrawCollage(c, guides) {
  var W = GF.outW, H = GF.outH;
  c.fillStyle = GF.bg;
  c.fillRect(0, 0, W, H);
  var cells = gfComputeCells(W, H, GF.layout);
  if (guides) gfCellsNow = cells;
  for (var i = 0; i < cells.length; i++) {
    var cell = cells[i];
    var img = GF.images[cell.imgIdx];
    if (img && img.work) gfDrawImageInCell(c, img, cell);
    else if (guides) {
      c.save();
      gfRR(c, cell.x, cell.y, cell.w, cell.h, GF.radius);
      c.fillStyle = "rgba(255,255,255,0.05)"; c.fill();
      c.setLineDash([10, 8]); c.lineWidth = 2; c.strokeStyle = "rgba(255,255,255,0.28)"; c.stroke(); c.setLineDash([]);
      c.fillStyle = "rgba(255,255,255,0.55)"; c.textAlign = "center";
      var fs = Math.max(12, Math.min(60, cell.w * 0.06));
      c.font = "800 " + fs + "px Inter, system-ui, sans-serif";
      c.fillText("+", cell.x + cell.w / 2, cell.y + cell.h / 2 + fs * 0.35);
      c.restore();
    }
  }
  if (guides && GF.selected >= 0 && cells[GF.selected]) {
    var sc = cells[GF.selected];
    c.save();
    gfRR(c, sc.x + 3, sc.y + 3, sc.w - 6, sc.h - 6, Math.max(0, GF.radius - 2));
    c.lineWidth = 5; c.strokeStyle = aksenGF(); c.stroke();
    c.restore();
  }
  gfDrawTitle(c, cells);
}

/* Warna aksen kanvas mengikuti tema (v4.16): garis seleksi editor memakai
   --cyan (cyan di Gelap, ungu di Terang Sky Glass). */
function aksenGF() {
  try { var v = (window.getComputedStyle(document.documentElement).getPropertyValue("--cyan") || "").trim(); return v || "#22d3ee"; } catch (e) { return "#22d3ee"; }
}

/* ---------- Render lapisan Grid Foto ---------- */
var GF_SVG_KEMBALI = '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m15 18-6-6 6-6"/></svg>';
var GF_SVG_TUTUP = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>';
var GF_SVG_SAMPAH = '<svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 6h18"/><path d="M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/></svg>';
var GF_SVG_KIRIM = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m22 2-7 20-4-9-9-4Z"/><path d="M22 2 11 13"/></svg>';
function renderGridFoto() {
  var html = '<div class="gf-root" id="gfRoot" role="dialog" aria-modal="true" aria-label="Grid Foto">';
  /* Langkah 1: Pilih Foto */
  html += '<section class="gf-step" id="gfStep1">' +
    '<div class="gf-head">' +
    '<button type="button" class="gf-icon-btn" data-aksi="gf-tutup" aria-label="Kembali ke layar utama">' + GF_SVG_TUTUP + "</button>" +
    "<h2>Pilih Foto</h2>" +
    '<button type="button" class="gf-btn alt" id="gfBtnLanjut" data-gf="lanjut" hidden>LANJUT</button>' +
    "</div>" +
    '<div class="gf-scroll"><div class="gf-wrap">' +
    '<button type="button" class="gf-cta" data-gf="pilih" aria-label="Pilih foto dari galeri HP">' +
    '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="9" cy="9" r="2"/><path d="m21 15-4.5-4.5a1.5 1.5 0 0 0-2 0L6 19"/></svg>' +
    '<span class="cta-txt"><b>Pilih Foto</b></span></button>' +
    '<div class="gf-prog" id="gfProg" hidden><div class="lp-txt" id="gfProgTxt">Memuat foto…</div><div class="lp-bar"><div class="lp-fill" id="gfProgFill"></div></div></div>' +
    '<div class="gf-grid" id="gfPickGrid"></div>' +
    '<p class="gf-kosong" id="gfPickEmpty">Belum ada foto dipilih.<br>Isi galeri tidak tampil langsung di sini — foto muncul sesudah dipilih lewat tombol Pilih Foto di atas.</p>' +
    "</div></div>" +
    '<div class="gf-strip"><span class="cnt" id="gfPickCount">Pilih 1–10 foto</span>' +
    '<button type="button" class="gf-icon-btn" data-gf="hapus-semua" aria-label="Hapus semua foto">' + GF_SVG_SAMPAH + "</button></div>" +
    '<input type="file" id="gfFile" accept="image/*" multiple hidden>' +
    "</section>";
  /* Langkah 3: Editor */
  html += '<section class="gf-step" id="gfStep3">' +
    '<div class="gf-head">' +
    '<button type="button" class="gf-icon-btn" data-gf="kembali-pilih" aria-label="Kembali ke pilih foto">' + GF_SVG_KEMBALI + "</button>" +
    "<h2>Grid Foto</h2>" +
    '<button type="button" class="gf-btn utama" data-gf="simpan">SIMPAN</button>' +
    "</div>" +
    '<div class="gf-stage" id="gfStage"><canvas class="gf-board" id="gfBoard" tabindex="0" aria-label="Editor grid foto. Geser foto untuk mengatur posisinya, cubit untuk memperbesar, ketuk dua kali untuk berganti penuh atau pas ke sel."></canvas></div>' +
    '<nav class="gf-tabbar" aria-label="Menu editor">' +
    '<button type="button" class="gf-tab" data-gf-tab="tata"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3.5" y="3.5" width="7" height="17" rx="1"/><rect x="13.5" y="3.5" width="7" height="7" rx="1"/><rect x="13.5" y="13.5" width="7" height="7" rx="1"/></svg>Tata letak</button>' +
    '<button type="button" class="gf-tab" data-gf-tab="margin"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3.5" y="3.5" width="17" height="17" rx="1"/><rect x="8" y="8" width="8" height="8" rx="1"/></svg>Margin</button>' +
    '<button type="button" class="gf-tab" data-gf-tab="tepi"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3.5" y="3.5" width="17" height="17" rx="5"/></svg>Tepi</button>' +
    '<button type="button" class="gf-tab" data-gf-tab="teks"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 6V4.5h14V6"/><path d="M12 4.5v15"/><path d="M9.5 19.5h5"/></svg>Teks</button>' +
    "</nav>" +
    '<div class="gf-sheet-wrap" id="gfSheetWrap"><div class="gf-sheet-bg" data-gf="sheet-tutup"></div>' +
    '<div class="gf-sheet" role="dialog" aria-label="Pengaturan editor"><div class="gf-sheet-handle" aria-hidden="true"></div>' +
    '<div class="gf-sheet-head"><h3 id="gfSheetTitle">Tata letak</h3><span class="gf-badge" id="gfSheetBadge" hidden></span><button type="button" class="gf-btn alt" data-gf="sheet-tutup">Selesai</button></div>' +
    '<div id="gfSheetBody"></div></div></div>' +
    "</section>";
  /* Langkah 4: Preview Grid Foto */
  html += '<section class="gf-step" id="gfStep4">' +
    '<div class="gf-head">' +
    '<button type="button" class="gf-icon-btn" data-gf="kembali-edit" aria-label="Kembali mengedit">' + GF_SVG_KEMBALI + "</button>" +
    "<h2>Preview Grid Foto</h2>" +
    "</div>" +
    '<div class="gf-preview-area"><img id="gfFinalImg" alt="Preview grid foto final"><p class="gf-preview-info" id="gfPreviewInfo"></p></div>' +
    '<div class="gf-wa-bar" id="gfWaBar" hidden><a class="gf-btn-wa" href="https://wa.me/?text=Grid%20Foto">' + GF_SVG_KIRIM + 'Buka WhatsApp</a><p class="wa-hint">Gambar grid foto sudah terunduh. Di WhatsApp: pilih chat, ketuk ikon lampiran (klip), lalu pilih gambar yang baru tersimpan ini dari galeri.</p></div>' +
    '<div class="gf-actions"><div class="pa-row">' +
    '<button type="button" class="gf-btn-wa grow" id="gfBtnWA" data-gf="wa"><span class="wa-ikon" aria-hidden="true">' + GF_SVG_KIRIM + '</span><span class="wa-spinner" aria-hidden="true" hidden></span><span class="wa-label">Kirim WA</span></button>' +
    "</div>" +
    '<div class="wa-sibuk-status" id="gfWaStatus" role="status"></div>' +
    '<button type="button" class="gf-btn" data-gf="kembali-edit">Kembali Mengedit</button></div>' +
    "</section>";
  html += '<div class="gf-toast" id="gfToast" role="status"></div>';
  html += "</div>";
  return html;
}

/* ---------- Sinkronisasi tampilan dari keadaan GF ---------- */
var gfToastTimer = 0;
function gfToast(msg) {
  var t = document.getElementById("gfToast");
  if (!t) return;
  t.textContent = msg;
  t.classList.add("show");
  if (gfToastTimer) clearTimeout(gfToastTimer);
  gfToastTimer = setTimeout(function () { t.classList.remove("show"); }, 2800);
}
function gfRenderPick() {
  var grid = document.getElementById("gfPickGrid");
  if (!grid) return;
  var html = "";
  GF.images.forEach(function (img, i) {
    html += '<div class="gf-tile"><img src="' + img.thumb + '" alt="Foto terpilih ' + (i + 1) + '"><span class="num">' + (i + 1) + '</span>' +
      '<button type="button" class="del" data-gf="del" data-idx="' + i + '" aria-label="Hapus foto ' + (i + 1) + '">×</button></div>';
  });
  grid.innerHTML = html;
  var cnt = document.getElementById("gfPickCount");
  if (cnt) cnt.textContent = GF.images.length > 0 ? "Pilih 1–10 foto (" + GF.images.length + ")" : "Pilih 1–10 foto";
  var kosong = document.getElementById("gfPickEmpty");
  if (kosong) kosong.style.display = GF.images.length ? "none" : "";
  var lanjut = document.getElementById("gfBtnLanjut");
  if (lanjut) lanjut.hidden = GF.images.length === 0;
}
function gfSinkronView() {
  var s1 = document.getElementById("gfStep1");
  var s3 = document.getElementById("gfStep3");
  var s4 = document.getElementById("gfStep4");
  if (!s1 || !s3 || !s4) return;
  s1.classList.toggle("on", GF.step === 1);
  s3.classList.toggle("on", GF.step === 3);
  s4.classList.toggle("on", GF.step === 4);
  gfRenderPick();
  var waBar = document.getElementById("gfWaBar");
  if (waBar) waBar.hidden = !GF.waTampil;
  var btnWA = document.getElementById("gfBtnWA");
  if (btnWA) {
    btnWA.disabled = GF.waSibuk;
    btnWA.classList.toggle("busy", GF.waSibuk);
    var ikonWA = btnWA.querySelector(".wa-ikon");
    var spinWA = btnWA.querySelector(".wa-spinner");
    var labelWA = btnWA.querySelector(".wa-label");
    if (ikonWA) ikonWA.hidden = GF.waSibuk;
    if (spinWA) spinWA.hidden = !GF.waSibuk;
    if (labelWA) labelWA.textContent = GF.waLabel;
  }
  var statusWA = document.getElementById("gfWaStatus");
  if (statusWA) {
    statusWA.textContent = GF.waStatus;
    statusWA.classList.toggle("show", !!GF.waStatus);
    statusWA.classList.toggle("done", GF.waDone);
  }
  if (GF.step === 4 && GF.previewURL) {
    var img = document.getElementById("gfFinalImg");
    if (img && img.getAttribute("src") !== GF.previewURL) img.src = GF.previewURL;
    var info = document.getElementById("gfPreviewInfo");
    if (info) info.textContent = "Hasil akhir " + GF.outW + " × " + GF.outH + " px · " + GF.images.length + " foto.";
  }
  if (GF.sheet) gfIsiSheet(GF.sheet);
  if (GF.step === 3) requestAnimationFrame(function () { gfUkuranDanGambar(); });
}
function gfSesudahRender() {
  var root = document.getElementById("gfRoot");
  if (!root) return;
  gfBind(root);
  gfSinkronView();
}

/* ---------- Editor: ukuran kanvas + gambar ---------- */
var gfBoardRect = null; /* rect papan per gestur (v4.17 item 10): dibaca sekali
  di pointerdown, dipakai tiap pointermove — tanpa getBoundingClientRect
  per event (forced sync layout). Dihapus saat semua jari terangkat. */
var gfSisiCache = { w: 0, h: 0, sisi: 0, dpr: 0 };
var gfSisiDirty = true; /* true = ukuran papan wajib diukur ulang (resize) */
function gfUkuranDanGambar() {
  var area = document.getElementById("gfStage");
  var board = document.getElementById("gfBoard");
  if (!area || !board || GF.step !== 3) return;
  var dpr = Math.min(2, window.devicePixelRatio || 1);
  var sisi = gfSisiCache.sisi;
  if (!gfSisiDirty && sisi > 0 && gfSisiCache.dpr === dpr) {
    /* Ukuran papan sudah benar: jangan baca layout dan jangan tulis style
       tiap frame (drag memakai jalur ini) — langsung gambar ulang. */
  } else {
    var r = area.getBoundingClientRect();
    sisi = Math.max(120, Math.floor(Math.min(r.width - 24, r.height - 24)));
    if (sisi <= 0) return;
    board.style.width = sisi + "px";
    board.style.height = sisi + "px";
    gfSisiCache = { w: r.width, h: r.height, sisi: sisi, dpr: dpr };
    gfSisiDirty = false;
  }
  var target = Math.round(sisi * dpr);
  if (board.width !== target) { board.width = target; board.height = target; }
  var ctx = board.getContext("2d");
  if (!ctx) return;
  ctx.setTransform(board.width / GF.outW, 0, 0, board.height / GF.outH, 0, 0);
  gfDrawCollage(ctx, true);
}
var gfGambarJadwal = false;
function gfGambar() {
  if (gfGambarJadwal) return;
  gfGambarJadwal = true;
  requestAnimationFrame(function () { gfGambarJadwal = false; gfUkuranDanGambar(); });
}

/* ---------- Sheet editor ---------- */
/* Judul sheet saja (tanpa subjudul — subjudul sheet dihapus
   optimasi anti-slop v4.16; judul cukup "Tata letak"/"Teks"). */
var GF_SHEET_INFO = {
  tata: "Tata letak",
  margin: "Margin",
  tepi: "Tepi",
  teks: "Teks"
};
function gfMiniHTML(key) {
  /* Miniatur memakai skala 120x90: pad/gap diskalakan sebanding supaya
     pola tetap terbaca walau setup memakai margin besar. */
  var padAsli = GF.pad, gapAsli = GF.gap;
  GF.pad = padAsli * 120 / 2400;
  GF.gap = Math.max(1, gapAsli * 120 / 2400);
  var cells = gfComputeCells(120, 90, key);
  GF.pad = padAsli; GF.gap = gapAsli;
  var html = '<span class="gf-mini" aria-hidden="true">';
  cells.forEach(function (c) {
    html += '<i style="left:' + (c.x / 120 * 100) + "%;top:" + (c.y / 90 * 100) + "%;width:" + (c.w / 120 * 100) + "%;height:" + (c.h / 90 * 100) + '%"></i>';
  });
  return html + "</span>";
}
function gfFilteredLayouts() {
  var n = GF.images.length;
  var list = GF_LAYOUTS.filter(function (L) { return L.k === "custom" || L.s === n; });
  list.sort(function (a, b) {
    if (a.k === "ref8") return -1;
    if (b.k === "ref8") return 1;
    if (a.k === "custom") return 1;
    if (b.k === "custom") return -1;
    return 0;
  });
  return list;
}
function gfSheetHTML(name) {
  var html = "";
  if (name === "tata") {
    html += '<h4 class="gf-sec-h">Pola</h4><div class="gf-layouts">';
    gfFilteredLayouts().forEach(function (L) {
      html += '<button type="button" class="gf-lay' + (GF.layout === L.k ? " on" : "") + '" data-gf="layout" data-k="' + L.k + '">' + gfMiniHTML(L.k) + "<span>" + L.n + "</span></button>";
    });
    html += "</div>";
    html += '<div class="gf-panel"><div class="gf-grid2">' +
      '<div class="gf-field"><label class="gf-lbl" for="gfCols">Kolom (Kustom)</label><input type="number" id="gfCols" class="gf-num" min="1" max="5" value="' + GF.gridCols + '" data-gf-num="gridCols"></div>' +
      '<div class="gf-field"><label class="gf-lbl" for="gfRows">Baris (Kustom)</label><input type="number" id="gfRows" class="gf-num" min="1" max="5" value="' + GF.gridRows + '" data-gf-num="gridRows"></div>' +
      '</div><p style="margin:8px 0 0;font-size:12px;color:var(--dim)">Dipakai saat pola <b style="color:var(--text)">Kustom</b> dipilih.</p></div>';
  } else if (name === "margin") {
    html += '<div class="gf-panel">' +
      '<div class="gf-field"><label class="gf-lbl">Jarak antar foto</label><div class="gf-slider-row"><input type="range" min="0" max="60" step="1" value="' + GF.gap + '" data-gf-range="gap" aria-label="Jarak antar foto"><span class="gf-slider-val" data-gf-val="gap">' + GF.gap + " px</span></div></div>" +
      '<div class="gf-field"><label class="gf-lbl">Margin tepi</label><div class="gf-slider-row"><input type="range" min="0" max="80" step="1" value="' + GF.pad + '" data-gf-range="pad" aria-label="Margin tepi"><span class="gf-slider-val" data-gf-val="pad">' + GF.pad + " px</span></div></div>" +
      "</div>";
  } else if (name === "tepi") {
    html += '<div class="gf-panel">' +
      '<div class="gf-field"><label class="gf-lbl">Sudut membulat</label><div class="gf-slider-row"><input type="range" min="0" max="60" step="1" value="' + GF.radius + '" data-gf-range="radius" aria-label="Sudut membulat"><span class="gf-slider-val" data-gf-val="radius">' + GF.radius + " px</span></div></div>" +
      '<div class="gf-field"><span class="gf-lbl">Warna latar</span><div class="gf-color-row"><input type="color" value="' + GF.bg + '" data-gf-color="bg" aria-label="Warna latar"><span style="color:var(--dim);font-size:12px">Di sela &amp; tepi foto.</span></div></div>' +
      "</div>";
  } else if (name === "teks") {
    var t = GF.title;
    var warna = ["#ffffff", "#e5e7eb", "#9ca3af", "#374151", "#111111", "#fecaca", "#f87171", "#22d3ee", "#a3e635", "#facc15", "#f472b6"];
    html += '<div style="display:flex;flex-direction:column;gap:12px">' +
      '<input type="text" class="gf-txt" value="' + esc(t.text) + '" maxlength="40" placeholder="Tulis teks…" aria-label="Isi teks" data-gf-text="title">' +
      '<div class="gf-seg" role="group" aria-label="Gaya teks">' +
      '<button type="button" class="gf-chip' + (t.style === "polos" ? " on" : "") + '" data-gf="tstyle" data-k="polos">Warna</button>' +
      '<button type="button" class="gf-chip' + (t.style === "tepi" ? " on" : "") + '" data-gf="tstyle" data-k="tepi">Tepi</button>' +
      '<button type="button" class="gf-chip' + (t.style === "shadow" ? " on" : "") + '" data-gf="tstyle" data-k="shadow">Bayangan</button>' +
      '<button type="button" class="gf-chip' + (t.style === "kustom" ? " on" : "") + '" data-gf="tstyle" data-k="kustom">Kustom</button>' +
      "</div>" +
      '<div><div class="gf-lbl">Warna teks</div><div class="gf-swatches">' +
      '<label class="gf-color-row" aria-label="Warna teks kustom"><input type="color" value="' + t.color + '" data-gf-color="titleColor"></label>';
    warna.forEach(function (w) {
      html += '<button type="button" class="gf-sw' + (t.color.toLowerCase() === w ? " on" : "") + '" style="--sw:' + w + '" data-gf="tcolor" data-k="' + w + '" aria-label="Warna ' + w + '"></button>';
    });
    html += "</div></div>" +
      '<div class="gf-color-row"><span style="flex:1">Warna tepi</span><input type="color" value="' + t.edgeColor + '" data-gf-color="edgeColor" aria-label="Warna tepi teks"></div>' +
      '<div class="gf-color-row"><span style="flex:1">Warna bayangan</span><input type="color" value="' + t.shadowColor + '" data-gf-color="shadowColor" aria-label="Warna bayangan teks"></div>' +
      '<div class="gf-field"><label class="gf-lbl">Tebal tepi</label><div class="gf-slider-row"><input type="range" min="6" max="30" step="1" value="' + t.edgeThick + '" data-gf-range="edgeThick" aria-label="Tebal tepi"><span class="gf-slider-val" data-gf-val="edgeThick">' + t.edgeThick + "</span></div></div>" +
      '<div class="gf-field"><label class="gf-lbl">Ukuran teks</label><div class="gf-slider-row"><input type="range" min="4" max="22" step="0.5" value="' + t.size + '" data-gf-range="tsize" aria-label="Ukuran teks"><span class="gf-slider-val" data-gf-val="tsize">' + t.size + "</span></div></div>" +
      '<button type="button" class="gf-btn" data-gf="title-reset">Posisi Awal</button>' +
      "</div>";
  }
  return html;
}
function gfIsiSheet(name) {
  var wrap = document.getElementById("gfSheetWrap");
  if (!wrap) return;
  var info = GF_SHEET_INFO[name] || GF_SHEET_INFO.tata;
  var judul = document.getElementById("gfSheetTitle");
  if (judul) judul.textContent = info;
  var badge = document.getElementById("gfSheetBadge");
  if (badge) { badge.textContent = GF.images.length + " foto"; badge.hidden = GF.images.length === 0; }
  var body = document.getElementById("gfSheetBody");
  if (body) body.innerHTML = gfSheetHTML(name);
  wrap.classList.add("open");
  document.querySelectorAll("[data-gf-tab]").forEach(function (b) {
    b.classList.toggle("on", b.getAttribute("data-gf-tab") === name);
  });
}
function gfBukaSheet(name) {
  GF.sheet = name;
  gfIsiSheet(name);
}
function gfTutupSheet() {
  GF.sheet = null;
  var wrap = document.getElementById("gfSheetWrap");
  if (wrap) wrap.classList.remove("open");
  document.querySelectorAll("[data-gf-tab]").forEach(function (b) { b.classList.remove("on"); });
}

/* ---------- Memuat foto ---------- */
function gfFileKey(f) { return f ? (f.name || "") + "|" + (f.size || 0) + "|" + (f.lastModified || 0) : ""; }
function gfDecode(file) {
  if (window.createImageBitmap) {
    try {
      return createImageBitmap(file, { imageOrientation: "from-image" }).catch(function () { return createImageBitmap(file); })
        .then(function (bmp) { return { src: bmp, w: bmp.width, h: bmp.height }; });
    } catch (e) { /* lanjut ke jalur Image */ }
  }
  return new Promise(function (res, rej) {
    var url = URL.createObjectURL(file);
    var im = new Image();
    im.onload = function () { URL.revokeObjectURL(url); res({ src: im, w: im.naturalWidth || im.width, h: im.naturalHeight || im.height }); };
    im.onerror = function () { URL.revokeObjectURL(url); rej(new Error("decode gagal")); };
    im.src = url;
  });
}
function gfSalinanKerja(src, w, h) {
  var sc = Math.min(1, GF_KERJA_MAKS / Math.max(w, h));
  var cv = document.createElement("canvas");
  cv.width = Math.max(1, Math.round(w * sc));
  cv.height = Math.max(1, Math.round(h * sc));
  var cx = cv.getContext("2d");
  cx.imageSmoothingEnabled = true;
  cx.drawImage(src, 0, 0, cv.width, cv.height);
  return cv;
}
function gfThumb(work) {
  var sc = Math.min(1, 256 / Math.max(work.width, work.height));
  var cv = document.createElement("canvas");
  cv.width = Math.max(1, Math.round(work.width * sc));
  cv.height = Math.max(1, Math.round(work.height * sc));
  cv.getContext("2d").drawImage(work, 0, 0, cv.width, cv.height);
  try { return cv.toDataURL("image/jpeg", 0.72); } catch (e) { return ""; }
}
function gfAddFiles(files) {
  var provided = files ? files.length : 0;
  var raw = Array.prototype.slice.call(files || []).filter(function (f) {
    return (f.type && f.type.indexOf("image/") === 0) || (!f.type && /\.(jpe?g|png|gif|webp|bmp|heic|heif|avif)$/i.test(f.name || ""));
  });
  if (!raw.length) {
    if (provided > 0) gfToast("Tidak ada gambar yang bisa dibaca dari pilihan itu — formatnya mungkin tidak didukung HP ini.");
    return;
  }
  var room = GF_MAX_FOTO - GF.images.length;
  if (room <= 0) { gfToast("Batas 10 foto sudah tercapai."); return; }
  var seen = {};
  GF.images.forEach(function (im) { if (im.key) seen[im.key] = true; });
  var dup = 0, list = [];
  raw.forEach(function (f) {
    var k = gfFileKey(f);
    if (k && seen[k]) { dup++; return; }
    if (k) seen[k] = true;
    list.push(f);
  });
  if (!list.length) { if (dup > 0) gfToast(dup + " foto sudah ada, tidak ditambahkan lagi."); return; }
  var dropped = 0;
  if (list.length > room) { dropped = list.length - room; list = list.slice(0, room); }
  var prog = document.getElementById("gfProg");
  var progTxt = document.getElementById("gfProgTxt");
  var progFill = document.getElementById("gfProgFill");
  var total = list.length, done = 0, failed = 0;
  GF.memuat = true;
  if (prog) { prog.hidden = false; progTxt.textContent = "Memuat foto 0 dari " + total + "…"; progFill.style.transform = "scaleX(0)"; }
  var chain = Promise.resolve();
  list.forEach(function (f) {
    chain = chain.then(function () {
      return gfDecode(f).then(function (d) {
        var work = gfSalinanKerja(d.src, d.w, d.h);
        if (d.src && d.src.close) { try { d.src.close(); } catch (e) { /* abaikan */ } }
        GF.images.push({ work: work, thumb: gfThumb(work), blob: f, w: work.width, h: work.height, zoom: 1, ox: 0, oy: 0, rot: 0, fit: "cover", key: gfFileKey(f) });
      }).catch(function () { failed++; }).then(function () {
        done++;
        if (prog) { progTxt.textContent = "Memuat foto " + done + " dari " + total + "…"; progFill.style.transform = "scaleX(" + (done / total) + ")"; }
        gfRenderPick();
      });
    });
  });
  chain.then(function () {
    GF.memuat = false;
    if (prog) prog.hidden = true;
    gfFitLayout();
    gfRenderPick();
    gfSimpanSetup();
    if (failed > 0) gfToast(failed + " foto gagal dimuat (format tidak didukung peramban ini).");
    else if (dropped > 0) gfToast("Batas 10 foto: " + dropped + " foto terakhir tidak ditambahkan.");
    else if (dup > 0) gfToast(dup + " foto sudah ada, tidak ditambahkan lagi.");
  });
}
function gfHapusFoto(idx) {
  var img = GF.images[idx];
  if (!img) return;
  img.work = null; img.thumb = null;
  GF.images.splice(idx, 1);
  if (GF.selected >= GF.images.length) GF.selected = GF.images.length - 1;
  gfFitLayout();
  gfRenderPick();
}

/* ---------- Gestur kanvas editor ---------- */
var gfPtrs = {};
var gfGest = null;
var gfTapTerakhir = { t: 0, idx: -1 };
var gfFitJaga = { t: 0, idx: -1 };
function gfPosCanvas(e) {
  var board = document.getElementById("gfBoard");
  var r = gfBoardRect || board.getBoundingClientRect();
  return { x: (e.clientX - r.left) * GF.outW / r.width, y: (e.clientY - r.top) * GF.outH / r.height };
}
function gfCellAt(pt) {
  var cells = gfCellsNow || gfComputeCells(GF.outW, GF.outH, GF.layout);
  for (var i = 0; i < cells.length; i++) {
    var c = cells[i];
    if (pt.x >= c.x && pt.x <= c.x + c.w && pt.y >= c.y && pt.y <= c.y + c.h) return i;
  }
  return -1;
}
function gfTitleHit(pt) {
  if (!gfTitleBox) return false;
  var pad = Math.max(60, gfTitleBox.px * 0.4);
  return Math.abs(pt.x - gfTitleBox.cx) <= gfTitleBox.w / 2 + pad && Math.abs(pt.y - gfTitleBox.cy) <= gfTitleBox.h / 2 + pad;
}
function gfResetTransform(img) { if (!img) return; img.ox = 0; img.oy = 0; img.zoom = 1; img.rot = 0; }
function gfToggleFit(img) {
  var idx = GF.images.indexOf(img);
  var now = Date.now();
  if (gfFitJaga.idx === idx && now - gfFitJaga.t < 700) return;
  gfFitJaga = { t: now, idx: idx };
  var targetFit = img.fit === "cover" ? "contain" : "cover";
  if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
    img.fit = targetFit; gfResetTransform(img); gfGambar(); return;
  }
  var s = { ox: img.ox, oy: img.oy, rot: img.rot || 0, zoom: img.zoom };
  img.fit = targetFit;
  var t0 = performance.now();
  var langkah = function () {
    var p = Math.min(1, (performance.now() - t0) / 320), e = 1 - Math.pow(1 - p, 3);
    img.ox = s.ox * (1 - e); img.oy = s.oy * (1 - e); img.rot = s.rot * (1 - e); img.zoom = s.zoom + (1 - s.zoom) * e;
    gfGambar();
    if (p < 1) requestAnimationFrame(langkah);
    else { gfResetTransform(img); gfGambar(); }
  };
  requestAnimationFrame(langkah);
}
function gfPtrDown(e) {
  var board = document.getElementById("gfBoard");
  if (!board) return;
  try { board.setPointerCapture(e.pointerId); } catch (err) { /* abaikan */ }
  gfBoardRect = board.getBoundingClientRect(); /* cache rect per gestur (item 10) */
  var pt = gfPosCanvas(e);
  gfPtrs[e.pointerId] = pt;
  var jumlah = Object.keys(gfPtrs).length;
  if (jumlah === 2) {
    var pts = Object.keys(gfPtrs).map(function (k) { return gfPtrs[k]; });
    var mid = { x: (pts[0].x + pts[1].x) / 2, y: (pts[0].y + pts[1].y) / 2 };
    var ci = gfCellAt(mid);
    var img2 = ci >= 0 ? GF.images[(gfCellsNow || [])[ci] ? (gfCellsNow || [])[ci].imgIdx : -1] : null;
    if (!img2 && GF.selected >= 0) img2 = GF.images[GF.selected];
    gfGest = {
      jenis: "cubit", img: img2 || null, ci: ci,
      d0: Math.max(1, Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y)),
      a0: Math.atan2(pts[1].y - pts[0].y, pts[1].x - pts[0].x),
      zoom0: img2 ? img2.zoom : 1, rot0: img2 ? (img2.rot || 0) : 0,
      ox0: img2 ? img2.ox : 0, oy0: img2 ? img2.oy : 0, mid0: mid
    };
    return;
  }
  if (jumlah !== 1) return;
  if (gfTitleHit(pt) && GF.title.text.trim()) {
    gfGest = { jenis: "judul", x0: pt.x, y0: pt.y, tx0: GF.title.tx, ty0: GF.title.ty, gerak: false };
    return;
  }
  var idx = gfCellAt(pt);
  var cells = gfCellsNow || gfComputeCells(GF.outW, GF.outH, GF.layout);
  var cell = idx >= 0 ? cells[idx] : null;
  var img = cell ? GF.images[cell.imgIdx] : null;
  if (img) {
    GF.selected = cell.imgIdx;
    gfGest = { jenis: "foto", img: img, cell: cell, idx: cell.imgIdx, x0: pt.x, y0: pt.y, ox0: img.ox, oy0: img.oy, gerak: false, t0: Date.now() };
    gfGambar();
  } else {
    gfGest = null;
  }
}
function gfPtrMove(e) {
  if (!gfPtrs[e.pointerId]) return;
  var pt = gfPosCanvas(e);
  gfPtrs[e.pointerId] = pt;
  if (!gfGest) return;
  if (gfGest.jenis === "cubit") {
    var pts = Object.keys(gfPtrs).map(function (k) { return gfPtrs[k]; });
    if (pts.length !== 2 || !gfGest.img) return;
    var mid = { x: (pts[0].x + pts[1].x) / 2, y: (pts[0].y + pts[1].y) / 2 };
    var d = Math.max(1, Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y));
    var a = Math.atan2(pts[1].y - pts[0].y, pts[1].x - pts[0].x);
    var img = gfGest.img;
    img.zoom = Math.min(5, Math.max(0.3, gfGest.zoom0 * d / gfGest.d0));
    var rot = gfGest.rot0 + (a - gfGest.a0) * 180 / Math.PI;
    var snap = [-180, -90, 0, 90, 180];
    for (var i = 0; i < snap.length; i++) if (Math.abs(rot - snap[i]) <= 6) { rot = snap[i]; break; }
    img.rot = rot;
    img.ox = gfGest.ox0 + (mid.x - gfGest.mid0.x);
    img.oy = gfGest.oy0 + (mid.y - gfGest.mid0.y);
    gfGambar();
    return;
  }
  if (gfGest.jenis === "judul") {
    var dxj = pt.x - gfGest.x0, dyj = pt.y - gfGest.y0;
    if (Math.abs(dxj) + Math.abs(dyj) > 3) gfGest.gerak = true;
    GF.title.tx = Math.min(1, Math.max(0, gfGest.tx0 + dxj / GF.outW));
    GF.title.ty = Math.min(1, Math.max(0, gfGest.ty0 + dyj / GF.outH));
    GF.title.moved = true;
    gfGambar();
    return;
  }
  if (gfGest.jenis === "foto") {
    var dx = pt.x - gfGest.x0, dy = pt.y - gfGest.y0;
    if (Math.abs(dx) + Math.abs(dy) > 3) gfGest.gerak = true;
    gfGest.img.ox = gfGest.ox0 + dx;
    gfGest.img.oy = gfGest.oy0 + dy;
    gfGambar();
  }
}
function gfPtrUp(e) {
  var ada = !!gfPtrs[e.pointerId];
  delete gfPtrs[e.pointerId];
  if (Object.keys(gfPtrs).length === 0) gfBoardRect = null; /* akhir gestur (item 10) */
  if (!ada) return;
  if (Object.keys(gfPtrs).length > 0) { gfGest = null; return; }
  var g = gfGest;
  gfGest = null;
  if (!g) return;
  if (g.jenis === "judul") { if (g.gerak) gfSimpanSetup(); return; }
  if (g.jenis !== "foto") return;
  if (!g.gerak && Date.now() - g.t0 < 350) {
    var now = Date.now();
    if (gfTapTerakhir.idx === g.idx && now - gfTapTerakhir.t < 400) {
      gfTapTerakhir = { t: 0, idx: -1 };
      gfToggleFit(g.img);
    } else {
      gfTapTerakhir = { t: now, idx: g.idx };
    }
  }
}

/* ---------- Preview & Kirim WA (Unduh dihapus v4.17 item 9) ---------- */
function gfBuildBlob(px, fmt) {
  return new Promise(function (res, rej) {
    var cv = document.createElement("canvas");
    cv.width = px; cv.height = px;
    var ctx = cv.getContext("2d");
    if (!ctx) { rej(new Error("kanvas tidak tersedia")); return; }
    ctx.setTransform(px / GF.outW, 0, 0, px / GF.outH, 0, 0);
    gfDrawCollage(ctx, false);
    if (cv.toBlob) cv.toBlob(function (b) { if (b) res(b); else rej(new Error("gagal membuat gambar")); }, fmt, 0.92);
    else rej(new Error("toBlob tidak didukung"));
  });
}
function gfStamp() {
  var d = new Date(), p = function (v) { return String(v).padStart(2, "0"); };
  return d.getFullYear() + p(d.getMonth() + 1) + p(d.getDate()) + "-" + p(d.getHours()) + p(d.getMinutes()) + p(d.getSeconds());
}
function gfNamaBerkas(ext) {
  var base = (GF.title.text || "kolase").trim().toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "") || "kolase";
  return "grid-foto-" + base + "-" + gfStamp() + "." + ext;
}
/* Jembatan native Android (APK): hanya dipakai bila APK menyuntikkan
   window.AndroidBridge. Di web biasa jembatan tidak ada dan semua
   alur di bawah berjalan persis seperti sebelumnya. */
function gfAndroidBridge() {
  try {
    if (typeof window !== "undefined" && window.AndroidBridge) return window.AndroidBridge;
  } catch (e) { /* abaikan: tanpa jembatan */ }
  return null;
}
function gfBlobKeBase64(blob) {
  return new Promise(function (res, rej) {
    var r = new FileReader();
    r.onload = function () {
      var s = String(r.result || "");
      var i = s.indexOf(",");
      res(i >= 0 ? s.slice(i + 1) : s);
    };
    r.onerror = function () { rej(new Error("gagal membaca gambar")); };
    r.readAsDataURL(blob);
  });
}
function gfUnduhBlob(blob, nama) {
  var url = URL.createObjectURL(blob);
  var a = document.createElement("a");
  a.href = url;
  a.download = nama;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(function () { URL.revokeObjectURL(url); }, 60000); /* m-09: 60 detik (bukan 4) — unduhan lambat bisa batal bila URL dicabut terlalu cepat. */
}
function gfGoPreview() {
  if (!GF.images.length) return;
  GF.sheet = null;
  /* Preview dari salinan kerja pada ukuran tampilan (1080px): tanpa
     decode resolusi penuh, jadi SIMPAN berpindah ke Preview cepat. */
  gfBuildBlob(1080, "image/jpeg").then(function (blob) {
    if (GF.previewURL) URL.revokeObjectURL(GF.previewURL);
    GF.previewBlob = blob;
    GF.previewURL = URL.createObjectURL(blob);
    GF.waTampil = false;
    GF.step = 4;
    gfSinkronView();
  }).catch(function () { gfToast("Gagal membuat preview, coba lagi."); });
}
/* Indikator sibuk Kirim WA v4.19: label tombol + status di bawahnya
   diikat tahap nyata proses (siapkan -> bangun 4096 -> buka WA),
   bukan timer. Kunci GF.waSibuk tetap pemilik anti-ketuk-ganda. */
var gfWaStatusTimer = 0;
function gfWaTahap(label, status) {
  if (gfWaStatusTimer) { clearTimeout(gfWaStatusTimer); gfWaStatusTimer = 0; }
  GF.waLabel = label;
  GF.waStatus = status;
  GF.waDone = false;
  gfSinkronView();
}
function gfWaReset() {
  if (gfWaStatusTimer) { clearTimeout(gfWaStatusTimer); gfWaStatusTimer = 0; }
  GF.waLabel = "Kirim WA";
  GF.waStatus = "";
  GF.waDone = false;
}
function gfWaSelesai() {
  GF.waLabel = "Kirim WA";
  GF.waStatus = "Selesai — WhatsApp terbuka";
  GF.waDone = true;
  if (gfWaStatusTimer) clearTimeout(gfWaStatusTimer);
  gfWaStatusTimer = setTimeout(function () {
    gfWaStatusTimer = 0;
    GF.waStatus = "";
    GF.waDone = false;
    gfSinkronView();
  }, 2600);
}
function gfShareWA() {
  if (GF.waSibuk || !GF.images.length) return;
  GF.waSibuk = true;
  gfWaTahap("Menyiapkan…", "Mengumpulkan foto…");
  /* Blob kirim WA 4096 (bukan GF.outW 2400): patokan HD WhatsApp adalah
     4096 — berkas 2400 ditolak HD ("Resolusi media ini bukan HD").
     Kirim WA TIDAK menyimpan ke galeri (v4.17 item 8): berkas hanya di
     cache FileProvider; sesudah kirim, kolase tidak ada di galeri.
     Tombol Unduh dihapus (v4.17 item 9); preview (1080) tetap seperti
     semula. Kanvas 4096 ≈ 67 MB hanya dialokasikan saat kirim WA. */
  /* Satu frame untuk mengecat label "Menyiapkan…" sebelum kanvas
     4096 yang berat dibangun; tahap berikutnya dipasang tepat
     sebelum pembangunan nyata dimulai. */
  requestAnimationFrame(function () {
  gfWaTahap("Membangun foto…", "Membangun gambar 4096 × 4096…");
  gfBuildBlob(4096, "image/jpeg").then(function (blob) {
    var nama = gfNamaBerkas("jpg");
    var selesai = function (berhasil) {
      GF.waSibuk = false;
      if (berhasil) gfWaSelesai(); else gfWaReset();
      gfSinkronView();
    };
    var jalurWeb = function () {
      gfWaTahap("Membuka WA…", "Membuka WhatsApp…");
      var berkas = null;
      try { berkas = new File([blob], nama, { type: "image/jpeg" }); } catch (e) { berkas = null; }
      if (berkas && navigator.canShare && navigator.share) {
        var data = { files: [berkas] };
        if (navigator.canShare(data)) {
          navigator.share(data).then(function () { selesai(true); }).catch(function () { selesai(false); });
          return;
        }
      }
      /* Panel berbagi tidak mendukung berkas: unduh gambarnya lalu
         tampilkan tautan Buka WhatsApp asli untuk dilampirkan manual —
         gambar tidak dijanjikan masuk WhatsApp secara langsung. */
      gfUnduhBlob(blob, nama);
      GF.waTampil = true;
      selesai(false);
      gfToast("Gambar terunduh — lampirkan dari galeri di WhatsApp.");
    };
    /* Di APK: serahkan gambar ke jembatan native untuk dibagikan ke
       WhatsApp. Bila jembatan menolak (mengembalikan false) atau
       melempar error, lanjutkan jalur web yang sudah ada. */
    var bridge = gfAndroidBridge();
    if (bridge && typeof bridge.shareWhatsApp === "function") {
      gfWaTahap("Membuka WA…", "Membuka WhatsApp…");
      gfBlobKeBase64(blob).then(function (b64) {
        var hasil;
        try { hasil = bridge.shareWhatsApp(b64, "image/jpeg", nama); } catch (e) { hasil = false; }
        if (hasil === false) { jalurWeb(); return; }
        selesai(true);
      }).catch(function () { jalurWeb(); });
      return;
    }
    jalurWeb();
  }).catch(function () {
    GF.waSibuk = false;
    gfWaReset();
    gfSinkronView();
    gfToast("Gagal membuat gambar, coba lagi.");
  });
  });
}

/* ---------- Ikatan peristiwa lapisan ---------- */
function gfKlik(e) {
  var tab = e.target && e.target.closest ? e.target.closest("[data-gf-tab]") : null;
  if (tab) {
    var nama = tab.getAttribute("data-gf-tab");
    if (GF.sheet === nama) gfTutupSheet(); else gfBukaSheet(nama);
    return;
  }
  var t = e.target && e.target.closest ? e.target.closest("[data-gf]") : null;
  if (!t) return;
  var a = t.getAttribute("data-gf");
  if (a === "pilih") { var f = document.getElementById("gfFile"); if (f) f.click(); return; }
  if (a === "lanjut") { if (GF.images.length) { GF.step = 3; GF.waTampil = false; gfSinkronView(); } return; }
  if (a === "hapus-semua") {
    GF.images.forEach(function (im) { im.work = null; im.thumb = null; });
    GF.images = [];
    GF.selected = -1;
    gfRenderPick();
    return;
  }
  if (a === "del") { gfHapusFoto(parseInt(t.getAttribute("data-idx"), 10)); return; }
  if (a === "kembali-pilih") { gfTutupSheet(); GF.step = 1; gfSinkronView(); return; }
  if (a === "simpan") { getar(18); gfTutupSheet(); gfGoPreview(); return; }
  if (a === "sheet-tutup") { gfTutupSheet(); return; }
  if (a === "layout") {
    GF.layout = t.getAttribute("data-k");
    gfGuardCustom();
    gfSimpanSetup();
    gfIsiSheet("tata");
    gfGambar();
    return;
  }
  if (a === "tstyle") { GF.title.style = t.getAttribute("data-k"); gfSimpanSetup(); gfIsiSheet("teks"); gfGambar(); return; }
  if (a === "tcolor") { GF.title.color = t.getAttribute("data-k"); gfSimpanSetup(); gfIsiSheet("teks"); gfGambar(); return; }
  if (a === "title-reset") { GF.title.moved = false; GF.title.rot = 0; GF.title.tx = 0.5; GF.title.ty = 0.85; gfSimpanSetup(); gfGambar(); return; }
  if (a === "kembali-edit") { GF.step = 3; gfSinkronView(); return; }
  if (a === "wa") { gfShareWA(); return; }
}
function gfInput(e) {
  var el = e.target;
  if (!el || !el.getAttribute) return;
  var rg = el.getAttribute("data-gf-range");
  if (rg) {
    var v = parseFloat(el.value);
    if (!isFinite(v)) return;
    if (rg === "gap") GF.gap = v;
    else if (rg === "pad") GF.pad = v;
    else if (rg === "radius") GF.radius = v;
    else if (rg === "tsize") GF.title.size = v;
    else if (rg === "edgeThick") GF.title.edgeThick = v;
    var lbl = document.querySelector('[data-gf-val="' + rg + '"]');
    if (lbl) lbl.textContent = (rg === "gap" || rg === "pad" || rg === "radius") ? (v + " px") : String(v);
    gfSimpanSetup();
    gfGambar();
    return;
  }
  var nm = el.getAttribute("data-gf-num");
  if (nm) {
    var nv = Math.min(5, Math.max(1, parseInt(el.value, 10) || 1));
    if (nm === "gridCols") GF.gridCols = nv; else GF.gridRows = nv;
    gfGuardCustom();
    gfSimpanSetup();
    gfGambar();
    return;
  }
  if (el.getAttribute("data-gf-text") === "title") {
    GF.title.text = el.value.slice(0, 40);
    gfSimpanSetup();
    gfGambar();
    return;
  }
  var cl = el.getAttribute("data-gf-color");
  if (cl) {
    if (cl === "bg") GF.bg = el.value;
    else if (cl === "titleColor") GF.title.color = el.value;
    else if (cl === "edgeColor") { GF.title.edgeColor = el.value; GF.title.edgeOn = true; }
    else if (cl === "shadowColor") { GF.title.shadowColor = el.value; GF.title.shadowSet = true; }
    gfSimpanSetup();
    gfGambar();
  }
}
function gfBind(root) {
  if (root._gfBound) return;
  root._gfBound = true;
  root.addEventListener("click", gfKlik);
  root.addEventListener("input", gfInput);
  var file = document.getElementById("gfFile");
  if (file) file.addEventListener("change", function () {
    if (file.files && file.files.length) gfAddFiles(file.files);
    file.value = "";
  });
  var board = document.getElementById("gfBoard");
  if (board) {
    board.addEventListener("pointerdown", gfPtrDown);
    board.addEventListener("pointermove", gfPtrMove);
    board.addEventListener("pointerup", gfPtrUp);
    board.addEventListener("pointercancel", gfPtrUp);
    board.addEventListener("dblclick", function (e) {
      var pt = gfPosCanvas(e);
      if (gfTitleHit(pt)) { GF.title.moved = false; GF.title.rot = 0; gfSimpanSetup(); gfGambar(); return; }
      var idx = gfCellAt(pt);
      var cells = gfCellsNow || [];
      var cell = idx >= 0 ? cells[idx] : null;
      var img = cell ? GF.images[cell.imgIdx] : null;
      if (img) gfToggleFit(img);
    });
    board.addEventListener("wheel", function (e) {
      if (GF.selected < 0 || !GF.images[GF.selected]) return;
      e.preventDefault();
      var img = GF.images[GF.selected];
      img.zoom = Math.min(5, Math.max(0.3, img.zoom * (e.deltaY < 0 ? 1.08 : 0.92)));
      gfGambar();
    }, { passive: false });
  }
}
var gfResizeTimer = 0;
window.addEventListener("resize", function () {
  gfSisiDirty = true; /* ukuran papan wajib diukur ulang (v4.17 item 10) */
  if (!S.gridFoto || GF.step !== 3) return;
  if (gfResizeTimer) clearTimeout(gfResizeTimer);
  gfResizeTimer = setTimeout(gfUkuranDanGambar, 120);
});
