package id.ballerworks.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.ExifInterface;
import android.provider.OpenableColumns;
import android.webkit.WebResourceResponse;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.view.View;
import android.view.GestureDetector;
import android.view.MotionEvent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private static final int REQ_FILE = 1001;
    private static final int REQ_INITIAL = 1002;
    private final java.util.List<Uri> initialPhotos = Collections.synchronizedList(new ArrayList<Uri>()); /* v4.23 bug hunt: aman thread intercept */
    private final Map<Integer, byte[]> workCache = new ConcurrentHashMap<>();
    private final Map<Integer, int[]> workDims = new ConcurrentHashMap<>();
    private final ArrayList<String> initialNames = new ArrayList<>();
    private final ArrayList<String> initialMimes = new ArrayList<>();
    private final ExecutorService copyExecutor = Executors.newSingleThreadExecutor();
    private boolean initialInjected = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        /* v4.29: splash Cincin Cahaya beranimasi halus (fade + skala) */
        FrameLayout root = new FrameLayout(this);
        root.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        final ImageView splash = new ImageView(this);
        splash.setImageResource(R.drawable.splash);
        splash.setScaleType(ImageView.ScaleType.CENTER_CROP);
        splash.setClickable(false); splash.setFocusable(false);
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        splash.setAlpha(0f);
        splash.animate().alpha(1f).setDuration(280).withEndAction(new Runnable() {
            @Override public void run() {
                splash.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setStartDelay(520).setDuration(420)
                    .withEndAction(new Runnable() { @Override public void run() { splash.setVisibility(View.GONE); ((FrameLayout) splash.getParent()).removeView(splash); } }).start();
            }
        }).start();
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return openExternal(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return openExternal(Uri.parse(url));
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && "kolase.local".equals(uri.getHost())) {
                    try {
                        String path = uri.getPath();
                        if (path != null && path.startsWith("/work/")) {
                            int index = Integer.parseInt(path.substring("/work/".length()));
                            if (index >= 0 && index < initialPhotos.size()) {
                                byte[] hit = workCache.get(index);
                                int[] hitDims = workDims.get(index);
                                if (hit != null && hitDims != null) {
                                    Map<String, String> headers = new HashMap<>();
                                    headers.put("Access-Control-Allow-Origin", "*");
                                    headers.put("Cache-Control", "no-store");
                                    headers.put("X-Orig-W", String.valueOf(hitDims[0]));
                                    headers.put("X-Orig-H", String.valueOf(hitDims[1]));
                                    return new WebResourceResponse("image/jpeg", "UTF-8", 200, "OK", headers, new ByteArrayInputStream(hit));
                                }
                                Uri workUri = initialPhotos.get(index);
                                BitmapFactory.Options bounds = new BitmapFactory.Options();
                                bounds.inJustDecodeBounds = true;
                                try (InputStream in = getContentResolver().openInputStream(workUri)) { BitmapFactory.decodeStream(in, null, bounds); }
                                int sample = 1;
                                int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
                                while (maxSide / (sample * 2) >= 1600) sample *= 2;
                                BitmapFactory.Options opts = new BitmapFactory.Options();
                                opts.inSampleSize = sample;
                                Bitmap bmp;
                                try (InputStream in = getContentResolver().openInputStream(workUri)) { bmp = BitmapFactory.decodeStream(in, null, opts); }
                                int origW = bounds.outWidth, origH = bounds.outHeight;
                                if (bmp != null) {
                                    try (InputStream ein = getContentResolver().openInputStream(workUri)) {
                                        int ori = new ExifInterface(ein).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                                        Matrix m = new Matrix();
                                        if (ori == ExifInterface.ORIENTATION_ROTATE_90) { m.postRotate(90); int t = origW; origW = origH; origH = t; }
                                        else if (ori == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
                                        else if (ori == ExifInterface.ORIENTATION_ROTATE_270) { m.postRotate(270); int t = origW; origW = origH; origH = t; }
                                        else if (ori == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) m.postScale(-1, 1);
                                        else if (ori == ExifInterface.ORIENTATION_FLIP_VERTICAL) m.postScale(1, -1);
                                        if (!m.isIdentity()) {
                                            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                                            if (rotated != bmp) { bmp.recycle(); bmp = rotated; }
                                        }
                                    } catch (Exception ignoredExif) { }
                                }
                                if (bmp != null) {
                                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, baos);
                                    bmp.recycle();
                                    workCache.put(index, baos.toByteArray());
                                    workDims.put(index, new int[]{origW, origH});
                                    Map<String, String> headers = new HashMap<>();
                                    headers.put("Access-Control-Allow-Origin", "*");
                                    headers.put("Cache-Control", "no-store");
                                    headers.put("X-Orig-W", String.valueOf(origW));
                                    headers.put("X-Orig-H", String.valueOf(origH));
                                    return new WebResourceResponse("image/jpeg", "UTF-8", 200, "OK", headers, new ByteArrayInputStream(baos.toByteArray()));
                                }
                            }
                            return null;
                        }
                        if (path != null && path.startsWith("/photos/")) {
                            int index = Integer.parseInt(path.substring("/photos/".length()));
                            if (index >= 0 && index < initialPhotos.size()) {
                                InputStream in = getContentResolver().openInputStream(initialPhotos.get(index));
                                if (in != null) {
                                    Map<String, String> headers = new HashMap<>();
                                    headers.put("Access-Control-Allow-Origin", "*");
                                    headers.put("Cache-Control", "no-store");
                                    return new WebResourceResponse(initialMimes.get(index), "UTF-8", 200, "OK", headers, in);
                                }
                            }
                        }
                    } catch (Exception ignored) { }
                }
                return super.shouldInterceptRequest(view, request);
            }
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                /* Dorong tema dari konfigurasi native (perbaikan run #38):
                   skrip awal di <head> membaca matchMedia yang masih beku
                   pada nilai saat WebView dibuat, jadi halaman yang baru
                   dimuat bisa memakai tema yang salah bila mode sistem
                   berubah sementara activity berhenti. */
                terapkanTemaKeWebView();
                if (url != null && url.contains("gridfoto.html") && !initialPhotos.isEmpty() && !initialInjected) {
                    initialInjected = true;
                    view.evaluateJavascript("window.__loadInitialAndroidPhotos && window.__loadInitialAndroidPhotos();", null);
                }
            }
            private boolean openExternal(Uri uri) {
                if (uri == null) return false;
                String scheme = uri.getScheme();
                if ("file".equals(scheme) || "about".equals(scheme) || "blob".equals(scheme) || "data".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException e) {
                    toast("Aplikasi tujuan tidak ditemukan");
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                startActivityForResult(new Intent(MainActivity.this, GalleryActivity.class), REQ_FILE);
                return true;
            }
        });
        /* v4.35: GestureDetector.onDoubleTap DIKEMBALIKAN — jalur ini yang
           terbukti jalan di HP Mas (versi kemarin malam); deteksi JS saja
           tidak pernah terbukti. Penjaga bersama di JS (lastFitToggleAt)
           mencegah toggle dobel dari jalur JS. Koordinat CSS = px / density. */
        final float dens = getResources().getDisplayMetrics().density;
        final GestureDetector tapDetector = new GestureDetector(this,
            new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDoubleTap(MotionEvent e) {
                    float x = e.getX() / dens, y = e.getY() / dens;
                    webView.evaluateJavascript(
                        "window.__toggleFitAt && window.__toggleFitAt(" + x + "," + y + ")", null);
                    return true;
                }
            });
        webView.setOnTouchListener((v, e) -> { tapDetector.onTouchEvent(e); return false; });
        try {
            File sharedDir = new File(getCacheDir(), "shared");
            File[] sharedOld = sharedDir.listFiles();
            long sharedCutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L;
            if (sharedOld != null) {
                for (File f : sharedOld) {
                    if (f.isFile() && f.lastModified() < sharedCutoff) f.delete();
                }
            }
        } catch (Exception ignored) { }
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.loadUrl("file:///android_asset/index.html");
    }

    /* Tema WebView mengikuti pilihan tersimpan + mode sistem (v4.16,
       perbaikan run emulator #38): WebView TIDAK memperbarui
       prefers-color-scheme sendiri saat mode sistem berubah sementara
       MainActivity berhenti — configChanges uiMode mencegah recreate
       tetapi tidak ada yang memberi tahu WebView, sehingga matchMedia
       di JS tetap beku pada nilai saat WebView dibuat (gelap) dan
       listener "change"-nya tidak pernah terpanggil. Jadi dorong
       data-tema dari konfigurasi native (yang otoritatif) ke WebView:
       pilihan dibaca dari SharedPreferences yang sama dengan yang
       ditulis Bridge.simpanTema, "sistem" diselesaikan dari uiMode
       saat ini. Dipanggil tiap konfigurasi berubah, tiap activity
       kembali aktif, dan tiap halaman selesai dimuat. */
    private void terapkanTemaKeWebView() {
        if (webView == null) return;
        String tema = getSharedPreferences("ballerworks", MODE_PRIVATE).getString("tema", "sistem");
        if (!"terang".equals(tema) && !"gelap".equals(tema)) tema = "sistem";
        boolean terang;
        if ("terang".equals(tema)) terang = true;
        else if ("gelap".equals(tema)) terang = false;
        else terang = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        final String t = terang ? "terang" : "gelap";
        final String warna = terang ? "#e8f1fe" : "#0b1220";
        webView.evaluateJavascript("document.documentElement.setAttribute('data-tema','" + t + "');var m=document.querySelector('meta[name=\"theme-color\"]');if(m)m.setAttribute('content','" + warna + "');", null);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        terapkanTemaKeWebView();
    }

    @Override protected void onResume() {
        super.onResume();
        terapkanTemaKeWebView();
    }

    private boolean isInstalled(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private ArrayList<Uri> urisFrom(Intent data) {
        ArrayList<Uri> uris = new ArrayList<>();
        if (data == null) return uris;
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri u = clip.getItemAt(i).getUri();
                if (u != null) uris.add(u);
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        return uris;
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_INITIAL) {
            ArrayList<Uri> uris = resultCode == RESULT_OK ? urisFrom(data) : new ArrayList<>();
            if (uris.isEmpty()) { initialPhotos.clear(); workCache.clear(); workDims.clear(); initialInjected = false; webView.loadUrl("file:///android_asset/index.html"); return; }
            initialPhotos.clear();
            initialPhotos.addAll(uris);
            workCache.clear();
            workDims.clear();
            initialInjected = false;
            prepareInitialPhotos(uris);
            return;
        }
        if (requestCode != REQ_FILE) return;
        ArrayList<Uri> uris = resultCode == RESULT_OK ? urisFrom(data) : new ArrayList<>();
        Uri[] result = uris.isEmpty() ? null : uris.toArray(new Uri[0]);
        if (fileCallback != null) { fileCallback.onReceiveValue(result); fileCallback = null; }
    }

    private void prepareInitialPhotos(final ArrayList<Uri> uris) {
        copyExecutor.execute(() -> {
            ArrayList<String> names = new ArrayList<>();
            ArrayList<String> mimes = new ArrayList<>();
            for (Uri uri : uris) {
                String mime = getContentResolver().getType(uri);
                if (mime == null || mime.trim().isEmpty()) mime = "image/jpeg";
                names.add(displayName(uri));
                mimes.add(mime);
            }
            runOnUiThread(() -> {
                initialNames.clear(); initialNames.addAll(names);
                initialMimes.clear(); initialMimes.addAll(mimes);
                webView.loadUrl("file:///android_asset/gridfoto.html");
            });
        });
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String name = c.getString(0);
                if (name != null && !name.trim().isEmpty()) return name;
            }
        } catch (Exception ignored) { }
        String last = uri.getLastPathSegment();
        return last == null ? "foto.jpg" : last;
    }

    @Override protected void onDestroy() {
        copyExecutor.shutdownNow();
        super.onDestroy();
    }

    private Uri saveToGallery(byte[] bytes, String mime, String filename) throws Exception {
        String safeName = (filename == null || filename.trim().isEmpty()) ? "grid-foto.jpg" : filename;
        String safeMime = (mime == null || mime.trim().isEmpty()) ? "image/jpeg" : mime;
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, safeName);
        values.put(MediaStore.Images.Media.MIME_TYPE, safeMime);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth > 0) values.put(MediaStore.Images.Media.WIDTH, bounds.outWidth);
        if (bounds.outHeight > 0) values.put(MediaStore.Images.Media.HEIGHT, bounds.outHeight);
        values.put(MediaStore.Images.Media.SIZE, bytes.length);
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BallerWorks");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
        }
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new Exception("insert failed");
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new Exception("open failed");
            out.write(bytes);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
        }
        return uri;
    }

    private void toast(final String msg) {
        runOnUiThread(new Runnable() { @Override public void run() { Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show(); } });
    }

    @Override public void onBackPressed() {
        webView.evaluateJavascript("window.__handleBack ? window.__handleBack() : false", new ValueCallback<String>() {
            @Override public void onReceiveValue(String value) {
                if ("true".equals(value)) return;
                String url = webView.getUrl();
                if (url != null && url.contains("gridfoto.html")) {
                    initialPhotos.clear();
                    workCache.clear();
                    workDims.clear();
                    webView.loadUrl("file:///android_asset/index.html");
                } else {
                    finish();
                }
            }
        });
    }

    public class Bridge {
        private final AtomicBoolean galleryOpening = new AtomicBoolean(false);
        @JavascriptInterface public void openGallery() {
            if (!galleryOpening.compareAndSet(false, true)) return; /* v4.23: anti ketuk ganda */
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    try {
                        startActivityForResult(new Intent(MainActivity.this, GalleryActivity.class), REQ_INITIAL);
                    } finally {
                        galleryOpening.set(false);
                    }
                }
            });
        }
        @JavascriptInterface public void simpanTema(String tema) {
            /* Pilihan tema dari WebView (gelap/terang/sistem) — disimpan
               supaya galeri foto native bisa memakai palet yang sama
               (v4.16). Dipanggil tiap terapkanTema() di app-2.js. */
            if (tema == null) tema = "sistem";
            if (!tema.equals("gelap") && !tema.equals("terang") && !tema.equals("sistem")) tema = "sistem";
            getSharedPreferences("ballerworks", MODE_PRIVATE).edit().putString("tema", tema).commit();
        }
        @JavascriptInterface public void clearInitialPhotos() {
            initialPhotos.clear();
            workCache.clear();
            workDims.clear();
            initialInjected = false;
        }
        @JavascriptInterface public int initialPhotoCount() {
            return initialPhotos.size();
        }
        @JavascriptInterface public String initialPhotoName(int index) {
            if (index < 0 || index >= initialNames.size()) return "foto.jpg";
            return initialNames.get(index);
        }
        @JavascriptInterface public String initialPhotoMime(int index) {
            if (index < 0 || index >= initialMimes.size()) return "image/jpeg";
            return initialMimes.get(index);
        }
        @JavascriptInterface public String initialPhotoWorkUrl(int index) {
            if (index < 0 || index >= initialPhotos.size()) return "";
            return "https://kolase.local/work/" + index;
        }
        @JavascriptInterface public String initialPhotoUrl(int index) {
            if (index < 0 || index >= initialPhotos.size()) return "";
            return "https://kolase.local/photos/" + index;
        }
        @JavascriptInterface public String runSelfTest() { return "{}"; }
        @JavascriptInterface public boolean saveSelfTestReport(String json) { return true; }
        @JavascriptInterface public void copyText(String text) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("BallerWorks", text));
            toast("Hasil disalin");
        }
        @JavascriptInterface public void vibrate() {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE));
        }
        /* Getar halus v4.17: durasi dari JS (8 ms numpad, 18 ms simpan).
           Diam saat HP mode senyap (hormati mode senyap sistem); durasi
           dijepit 1-50 ms supaya tidak ada getar panjang/beruntun. */
        @JavascriptInterface public void vibrateMs(int ms) {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null && am.getRingerMode() == AudioManager.RINGER_MODE_SILENT) return;
            int durasi = Math.max(1, Math.min(50, ms));
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(durasi, VibrationEffect.DEFAULT_AMPLITUDE));
        }
        @JavascriptInterface public boolean saveImage(String base64, String mime, String filename) {
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                saveToGallery(bytes, mime, filename);
                toast("Gambar tersimpan di galeri");
                return true;
            } catch (Exception e) {
                toast("Gambar gagal disimpan");
                return false;
            }
        }
        @JavascriptInterface public boolean shareWhatsApp(String base64, String mime, String filename) {
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                final String safeMime = (mime == null || mime.trim().isEmpty()) ? "image/jpeg" : mime;
                File dir = new File(getCacheDir(), "shared");
                if (!dir.exists()) dir.mkdirs();
                File[] oldFiles = dir.listFiles();
                long cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L;
                if (oldFiles != null) {
                    for (File oldFile : oldFiles) {
                        if (oldFile.isFile() && oldFile.lastModified() < cutoff) oldFile.delete();
                    }
                }
                String ext = "image/png".equals(safeMime) ? ".png" : ".jpg";
                File outFile = new File(dir, "grid-foto-" + System.currentTimeMillis() + ext);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                }
                final Uri cacheUri = new Uri.Builder().scheme("content").authority("id.ballerworks.app.share").appendPath("shared").appendPath(outFile.getName()).build();
                /* v4.17 item 8: Kirim WA TANPA menyimpan ke galeri — berkas
                   hanya ditulis ke cache dan dibagikan lewat URI FileProvider
                   (cacheUri). Konsekuensi: sesudah kirim, kolase TIDAK muncul
                   di galeri (tidak bisa dilampirkan ulang manual dari galeri);
                   Unduh (saveImage -> saveToGallery) tetap menyimpan ke galeri
                   seperti biasa. Byte yang dibagikan adalah blob 4096 dari
                   jalur Kirim WA pemanggil (gridfoto.html shareWAPreview /
                   app-8.js gfShareWA); jembatan ini tidak mengubah ukuran
                   gambar. */
                final Uri uri = cacheUri;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Intent intent = new Intent(Intent.ACTION_SEND);
                        intent.setType(safeMime);
                        intent.putExtra(Intent.EXTRA_STREAM, uri);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        intent.setClipData(ClipData.newUri(getContentResolver(), "Grid Foto", uri));
                        if (isInstalled("com.whatsapp")) intent.setPackage("com.whatsapp");
                        else if (isInstalled("com.whatsapp.w4b")) intent.setPackage("com.whatsapp.w4b");
                        try {
                            startActivity(intent);
                        } catch (ActivityNotFoundException e) {
                            /* m-20: chooser kedua juga bisa tidak ada (sangat langka) —
                               tangkap supaya tidak crash di UI thread. */
                            try {
                                startActivity(Intent.createChooser(intent, "Kirim Grid Foto"));
                            } catch (Exception e2) {
                                toast("Kirim WA gagal");
                            }
                        }
                    }
                });
                return true;
            } catch (Exception e) {
                toast("Kirim WA gagal");
                return false;
            }
        }
    }
}
