package id.ballerworks.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryActivity extends Activity {
    private static final int REQ_PERMISSION = 2001;
    private static final int MAX_SELECT = 10;
    /* Palet warna mengikuti tema (v4.16) — bukan lagi konstanta tetap.
       Nilai Gelap = token G7 yang sama seperti v4.15; Terang = Sky Glass.
       Pilihan dibaca dari SharedPreferences "ballerworks" (ditulis WebView
       lewat Bridge.simpanTema); "sistem" mengikuti mode gelap/terang HP.
       LIME/DARK di Terang = aksen ungu + teks putih, supaya tombol
       "Selesai" aktif tetap terbaca (dulu lime + hijau gelap).
       Gradasi Sky Glass (perbaikan v4.16, samakan gambar acuan):
       aksen utama bergradasi ungu CYAN #7C3AED → biru langit SKY
       #0284C7 HANYA untuk tombol Selesai aktif (satu aksi utama
       layar ini); lencana pilihan SATU warna solid (CYAN).
       Di Gelap, SKY = CYAN sehingga gradasinya rata cyan dan
       Gelap identik dengan v4.15. */
    private int BG, PANEL, SOFT, LINE, TEXT, MUTED, CYAN, CYAN_DARK, LIME, DARK, SKY;
    private String temaPilihan = "sistem";
    /* Murni (bisa diuji tanpa Android): terang bila pilihan "terang",
       gelap bila "gelap", bila "sistem" mengikuti night mask HP. */
    static boolean paletTerang(String tema, int nightMask) {
        if ("terang".equals(tema)) return true;
        if ("gelap".equals(tema)) return false;
        return nightMask != android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    private void terapkanPalet() {
        temaPilihan = getSharedPreferences("ballerworks", MODE_PRIVATE).getString("tema", "sistem");
        boolean terang = paletTerang(temaPilihan, getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK);
        if (terang) {
            BG = Color.rgb(232, 241, 254);       // #E8F1FE langit
            PANEL = Color.rgb(255, 255, 255);   // kaca putih
            SOFT = Color.rgb(228, 237, 251);    // #E4EDFB
            LINE = Color.rgb(203, 213, 225);    // #CBD5E1 garis
            TEXT = Color.rgb(15, 23, 42);       // #0F172A
            MUTED = Color.rgb(84, 103, 138);   // #54678A (v4.17: kontras >=4.5 di SOFT)
            CYAN = Color.rgb(124, 58, 237);     // #7C3AED ungu aksen
            CYAN_DARK = Color.rgb(255, 255, 255); // teks di atas aksen
            LIME = Color.rgb(124, 58, 237);     // tombol aktif = aksen
            DARK = Color.rgb(255, 255, 255);    // teks tombol aktif
            SKY = Color.rgb(2, 132, 199);       // #0284C7 ujung gradasi
        } else {
            BG = Color.rgb(6, 16, 31);
            PANEL = Color.rgb(13, 33, 56);
            SOFT = Color.rgb(16, 42, 71);
            LINE = Color.rgb(40, 87, 121);
            TEXT = Color.rgb(232, 244, 255);
            MUTED = Color.rgb(159, 195, 221);
            CYAN = Color.rgb(34, 211, 238);
            CYAN_DARK = Color.rgb(6, 32, 43);
            LIME = Color.rgb(163, 230, 53);
            DARK = Color.rgb(16, 36, 10);
            SKY = CYAN; // gradasi = cyan datar, Gelap identik v4.15
        }
    }

    private TextView totalLabel;
    private TextView sortButton;
    private TextView countLabel;
    private TextView selectedBadge;
    private TextView doneButton;
    private HorizontalScrollView chipsScroll;
    private TextView albumTitle;
    private LinearLayout chipsRow;
    private GridView photoGrid;
    private LinearLayout folderPanel;
    private ListView folderList;
    private final List<Album> filteredAlbums = new ArrayList<>();
    private android.widget.EditText folderSearch;
    private TextView folderEmpty;
    private View folderGrip;
    private TextView folderTitleView;
    private FrameLayout folderStage;
    /* Keadaan galeri v4.17: memuat / kosong / error / terisi. */
    private LinearLayout stateView;
    private android.widget.ProgressBar stateSpinner;
    private TextView stateJudul;
    private TextView stateSub;
    private TextView stateAksi;
    private String keadaanGaleri = "terisi";
    private int folderListHeightDp = 280;
    private float folderDragStartY;
    private int folderDragStartH;
    private boolean folderDragging;
    private android.animation.ValueAnimator folderHeightAnim;
    private LinearLayout sortPanel;
    private ListView sortList;
    private LinearLayout folderDock;
    private ImageView dockCover;
    private TextView dockName;
    private TextView dockCount;
    private boolean panelOpen = false;
    private boolean sortOpen = false;
    private int sortIndex = 0;
    private String pulihAlbumId = null;
    private int loadGeneration = 0;
    private int lastPrefetchPos = -99;
    private final String[] sortNames = new String[]{"Terbaru", "Terlama", "Nama A–Z", "Nama Z–A", "Terbesar", "Terkecil"};
    private final ExecutorService thumbExecutor = Executors.newFixedThreadPool(4);
    private final ExecutorService queryExecutor = Executors.newSingleThreadExecutor();
    private final Map<String, List<Uri>> photoCache = new LinkedHashMap<>();
    private final Map<String, Long> photoCacheAt = new LinkedHashMap<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> thumbPending = new HashSet<>();
    private final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final List<Album> albums = new ArrayList<>();
    private final List<Uri> photos = new ArrayList<>();
    private final ArrayList<Uri> selected = new ArrayList<>();
    private Album currentAlbum;

    private static class Album {
        String id;
        String name;
        int count;
        Uri cover;
        Album(String id, String name) { this.id = id; this.name = name; }
    }

    private static class SquareFrame extends FrameLayout {
        SquareFrame(Activity a) { super(a); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY));
            setMeasuredDimension(w, w);
        }
    }

    private static class ChevronView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ChevronView(Activity a, int color) {
            super(a);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            paint.setStrokeWidth(Math.max(3f, w * 0.12f));
            Path path = new Path();
            path.moveTo(w * 0.25f, h * 0.62f);
            path.lineTo(w * 0.5f, h * 0.38f);
            path.lineTo(w * 0.75f, h * 0.62f);
            canvas.drawPath(path, paint);
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        /* Pilihan foto harus selamat dari recreate (mis. ganti mode sistem
           saat tema "Sesuai Sistem" aktif, atau rotasi). */
        outState.putParcelableArrayList("selected", new ArrayList<>(selected));
        /* m-12: album + urutan juga dipulihkan — sebelumnya kembali ke
           "Terbaru"/Terbaru sesudah recreate. */
        outState.putString("albumId", currentAlbum == null ? null : currentAlbum.id);
        outState.putInt("sortIndex", sortIndex);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        /* Mode sistem berubah: bila tema mengikuti sistem, bangun ulang
           tampilan dengan palet baru (pilihan foto dipulihkan lewat
           onSaveInstanceState). Tema Gelap/Terang tetap tidak berubah. */
        if ("sistem".equals(temaPilihan)) recreate();
    }
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        terapkanPalet();
        if (savedInstanceState != null) {
            ArrayList<Uri> pulih = savedInstanceState.getParcelableArrayList("selected");
            if (pulih != null) { selected.clear(); selected.addAll(pulih); }
            pulihAlbumId = savedInstanceState.getString("albumId");
            sortIndex = savedInstanceState.getInt("sortIndex", 0);
            if (sortIndex < 0 || sortIndex >= sortNames.length) sortIndex = 0;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(10), dp(16), dp(10));
        header.setBackgroundColor(PANEL);
        header.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));

        FrameLayout back = new FrameLayout(this);
        back.setContentDescription("Kembali ke layar utama");
        back.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        ChevronView backChevron = new ChevronView(this, TEXT);
        backChevron.setRotation(-90f);
        FrameLayout.LayoutParams backChevronParams = new FrameLayout.LayoutParams(dp(22), dp(22));
        backChevronParams.gravity = Gravity.CENTER;
        back.addView(backChevron, backChevronParams);
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(12), 0, dp(8), 0);
        albumTitle = label("Pilih foto", 18, TEXT, true);
        titleBox.addView(albumTitle);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        root.addView(header);

        chipsScroll = new HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        chipsScroll.setFadingEdgeLength(dp(28));
        chipsScroll.setHorizontalFadingEdgeEnabled(false);
        chipsScroll.setBackgroundColor(PANEL);
        chipsScroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        chipsRow.setPadding(dp(16), dp(10), dp(24), dp(10));
        chipsScroll.addView(chipsRow);
        // Dropdown folder: chips geser tidak ditampilkan.

        folderStage = new FrameLayout(this);
        FrameLayout gridStage = folderStage;
        photoGrid = new GridView(this);
        photoGrid.setNumColumns(4);
        photoGrid.setHorizontalSpacing(dp(6));
        photoGrid.setVerticalSpacing(dp(6));
        photoGrid.setPadding(dp(8), dp(8), dp(8), dp(8));
        photoGrid.setClipToPadding(true);
        photoGrid.setBackgroundColor(BG);
        gridStage.addView(photoGrid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        /* Overlay keadaan galeri (v4.17): di atas grid, di bawah panel folder/
           sort — tiap keadaan (memuat/kosong/error/terisi) punya tampilan
           jelas, bukan grid kosong tanpa penjelasan. */
        stateView = new LinearLayout(this);
        stateView.setOrientation(LinearLayout.VERTICAL);
        stateView.setGravity(Gravity.CENTER);
        stateView.setBackgroundColor(BG);
        stateView.setPadding(dp(24), dp(24), dp(24), dp(24));
        stateView.setVisibility(View.GONE);
        stateSpinner = new android.widget.ProgressBar(this);
        LinearLayout.LayoutParams spinParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        spinParams.setMargins(0, 0, 0, dp(16));
        spinParams.gravity = Gravity.CENTER_HORIZONTAL;
        stateView.addView(stateSpinner, spinParams);
        stateJudul = label("", 16, TEXT, true);
        stateJudul.setGravity(Gravity.CENTER);
        stateView.addView(stateJudul, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        stateSub = label("", 13, MUTED, false);
        stateSub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.setMargins(0, dp(8), 0, 0);
        stateView.addView(stateSub, subParams);
        stateAksi = pill("Coba lagi", SOFT, TEXT);
        stateAksi.setMinHeight(dp(44));
        stateAksi.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams aksiParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aksiParams.setMargins(0, dp(16), 0, 0);
        aksiParams.gravity = Gravity.CENTER_HORIZONTAL;
        stateAksi.setOnClickListener(v -> {
            if ("kosong".equals(keadaanGaleri)) { if (!panelOpen) togglePanel(); }
            else if ("error".equals(keadaanGaleri)) { if (currentAlbum != null) openAlbum(currentAlbum); else loadAlbums(); }
        });
        stateView.addView(stateAksi, aksiParams);
        gridStage.addView(stateView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        folderPanel = new LinearLayout(this);
        folderPanel.setOrientation(LinearLayout.VERTICAL);
        folderPanel.setBackground(rounded(PANEL, 16, LINE));
        folderPanel.setPadding(dp(12), dp(10), dp(12), dp(12));
        folderPanel.setVisibility(View.GONE);
        folderGrip = new View(this);
        View grip = folderGrip;
        grip.setBackground(rounded(Color.argb(140, Color.red(CYAN), Color.green(CYAN), Color.blue(CYAN)), 999, 0));
        LinearLayout.LayoutParams gripParams = new LinearLayout.LayoutParams(dp(48), dp(5));
        gripParams.gravity = Gravity.CENTER_HORIZONTAL;
        gripParams.setMargins(0, 0, 0, dp(8));
        folderPanel.addView(grip, gripParams);
        folderTitleView = label("Folder", 16, TEXT, true);
        TextView folderTitle = folderTitleView;
        folderTitle.setPadding(dp(4), 0, dp(4), dp(8));
        folderPanel.addView(folderTitle);
        folderList = new ListView(this);
        folderList.setDivider(new android.graphics.drawable.ColorDrawable(Color.argb(38, 255, 255, 255)));
        folderList.setDividerHeight(dp(1));
        folderList.setClipToPadding(true);
        folderSearch = new android.widget.EditText(this);
        folderSearch.setHint("Cari folder…");
        folderSearch.setTextSize(13);
        folderSearch.setTextColor(TEXT);
        folderSearch.setHintTextColor(MUTED);
        folderSearch.setSingleLine(true);
        folderSearch.setBackground(rounded(SOFT, 10, LINE));
        folderSearch.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.setMargins(0, 0, 0, dp(6));
        folderPanel.addView(folderSearch, searchParams);
        folderSearch.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) { applyFolderFilter(s.toString()); }
        });
        folderPanel.addView(folderList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));
        folderEmpty = label("Tidak ada folder yang cocok", 13, MUTED, false);
        folderEmpty.setGravity(Gravity.CENTER);
        folderEmpty.setPadding(0, dp(14), 0, dp(14));
        folderEmpty.setVisibility(View.GONE);
        folderPanel.addView(folderEmpty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.BOTTOM;
        panelParams.setMargins(dp(8), dp(8), dp(8), dp(8));
        gridStage.addView(folderPanel, panelParams);
        attachFolderDrag();

        sortPanel = new LinearLayout(this);
        sortPanel.setOrientation(LinearLayout.VERTICAL);
        sortPanel.setBackground(rounded(PANEL, 16, LINE));
        sortPanel.setPadding(dp(12), dp(10), dp(12), dp(12));
        sortPanel.setVisibility(View.GONE);
        View sortGrip = new View(this);
        sortGrip.setBackground(rounded(LINE, 999, 0));
        LinearLayout.LayoutParams sortGripParams = new LinearLayout.LayoutParams(dp(48), dp(5));
        sortGripParams.gravity = Gravity.CENTER_HORIZONTAL;
        sortGripParams.setMargins(0, 0, 0, dp(8));
        sortPanel.addView(sortGrip, sortGripParams);
        TextView sortTitle = label("Urutan", 16, TEXT, true);
        sortTitle.setPadding(dp(4), 0, dp(4), dp(8));
        sortPanel.addView(sortTitle);
        sortList = new ListView(this);
        sortList.setDivider(null);
        sortList.setDividerHeight(dp(6));
        sortList.setClipToPadding(true);
        sortList.setAdapter(new SortAdapter());
        sortList.setOnItemClickListener((parent, view, position, id) -> {
            sortIndex = position;
            closeSortPanel();
            updateTotalLabel();
            if (currentAlbum != null) openAlbum(currentAlbum);
        });
        sortPanel.addView(sortList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)));
        FrameLayout.LayoutParams sortParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sortParams.gravity = Gravity.BOTTOM;
        sortParams.setMargins(dp(8), dp(8), dp(8), dp(8));
        gridStage.addView(sortPanel, sortParams);
        root.addView(gridStage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(16), dp(12), dp(16), dp(16));
        bottom.setBackgroundColor(PANEL);
        bottom.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76)));
        folderDock = new LinearLayout(this);
        folderDock.setOrientation(LinearLayout.HORIZONTAL);
        folderDock.setGravity(Gravity.CENTER_VERTICAL);
        folderDock.setPadding(dp(8), dp(7), dp(10), dp(7));
        folderDock.setBackground(rounded(SOFT, 13, LINE));
        folderDock.setContentDescription("Folder aktif, ketuk untuk ganti folder");
        folderDock.setOnClickListener(v -> togglePanel());
        folderDock.setOnLongClickListener(v -> { openSortPanel(); return true; });
        dockCover = new ImageView(this);
        dockCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        dockCover.setBackground(rounded(SOFT, 9, LINE));
        dockCover.setClipToOutline(true);
        LinearLayout.LayoutParams coverParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        coverParams.setMargins(0, 0, dp(9), 0);
        folderDock.addView(dockCover, coverParams);
        LinearLayout dockText = new LinearLayout(this);
        dockText.setOrientation(LinearLayout.VERTICAL);
        dockName = label("Terbaru", 15, TEXT, true);
        dockName.setSingleLine(true);
        dockName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        dockText.addView(dockName);
        dockCount = label("", 12, MUTED, false);
        dockText.addView(dockCount);
        folderDock.addView(dockText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        folderDock.addView(new ChevronView(this, CYAN), new LinearLayout.LayoutParams(dp(20), dp(20)));
        LinearLayout.LayoutParams fsParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        fsParams.setMargins(0, 0, dp(10), 0);
        bottom.addView(folderDock, fsParams);
        selectedBadge = label("0", 13, CYAN_DARK, true);
        selectedBadge.setGravity(Gravity.CENTER);
        selectedBadge.setBackground(rounded(CYAN, 999, 0));
        selectedBadge.setVisibility(View.GONE); // lencana "0" disembunyikan (anti-slop v4.16)
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        badgeParams.setMargins(0, 0, dp(10), 0);
        bottom.addView(selectedBadge, badgeParams);
        doneButton = pill("Selesai", SOFT, MUTED);
        doneButton.setMinHeight(dp(44)); // target sentuh 44dp (v4.17)
        doneButton.setOnClickListener(v -> finishWithSelection());
        bottom.addView(doneButton);
        root.addView(bottom);

        setContentView(root);
        WebView selfTestView = new WebView(this);
        WebSettings ws = selfTestView.getSettings(); ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true);
        selfTestView.addJavascriptInterface(new SelfTestBridge(this), "AndroidBridge");
        root.addView(selfTestView, new LinearLayout.LayoutParams(1, 1));
        selfTestView.loadUrl("file:///android_asset/index.html");
        updateSelectionUi();
        ensurePermission();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(null, 1);
        return t;
    }

    private TextView pill(String text, int bg, int fg) {
        TextView t = label(text, 14, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(22), dp(11), dp(22), dp(11));
        t.setBackground(rounded(bg, 999, 0));
        return t;
    }

    private GradientDrawable rounded(int color, int radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    /* Latar gradasi ungu → biru langit (Sky Glass, gambar acuan) HANYA
       untuk tombol Selesai aktif (satu aksi utama layar ini).
       Lencana pilihan memakai rounded(CYAN) solid — bukan gradasi.
       Di Gelap SKY = CYAN jadi hasilnya rata cyan — sama persis
       dengan rounded(CYAN) sebelumnya. */
    private GradientDrawable gradasi(int radius) {
        GradientDrawable d = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT, new int[]{CYAN, SKY});
        d.setCornerRadius(dp(radius));
        return d;
    }

    private void updateSelectionUi() {
        int n = selected.size();
        selectedBadge.setText(String.valueOf(n));
        selectedBadge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        doneButton.setText(n > 0 ? "Selesai (" + n + ")" : "Selesai");
        doneButton.setTextColor(n > 0 ? DARK : MUTED);
        doneButton.setBackground(n > 0 ? gradasi(999) : rounded(SOFT, 999, LINE));
    }

    private void renderChips() {
        if (dockName != null) {
            String name = currentAlbum != null ? currentAlbum.name : "Terbaru";
            dockName.setText(name);
        }
        if (dockCover != null) requestThumb(dockCover, currentAlbum != null ? currentAlbum.cover : null, 256);
        if (folderList != null) folderList.invalidateViews();
        if (sortList != null) sortList.invalidateViews();
    }

    private void togglePanel() {
        PathInterpolator smooth = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        folderPanel.animate().cancel();
        if (panelOpen) {
            closePanel();
        } else {
            closeSortPanel();
            renderChips();
            folderPanel.setVisibility(View.VISIBLE);
            folderPanel.setTranslationY(dp(80));
            folderPanel.setAlpha(0f);
            folderPanel.animate().translationY(0f).alpha(1f).setDuration(520).setInterpolator(smooth).start();
            if (folderSearch != null) folderSearch.setText("");
            staggerFolderRows();
            panelOpen = true;
        }
    }

    private void closePanel() {
        if (!panelOpen) return;
        PathInterpolator smooth = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        folderPanel.animate().cancel();
        folderPanel.animate().translationY(dp(80)).alpha(0f).setDuration(420).setInterpolator(smooth).withEndAction(() -> { folderPanel.setVisibility(View.GONE); setFolderListHeightDp(280); }).start();
        panelOpen = false;
    }

    /* ---------- v4.12: drag sheet Folder + cari folder ---------- */
    private void setFolderListHeightDp(int hDp) {
        int cap = 520;
        if (folderStage != null && folderStage.getHeight() > 0) {
            int availDp = Math.round(folderStage.getHeight() / getResources().getDisplayMetrics().density) - 140;
            cap = Math.max(280, Math.min(520, availDp));
        }
        folderListHeightDp = Math.max(160, Math.min(cap, hDp));
        ViewGroup.LayoutParams lp = folderList.getLayoutParams();
        lp.height = dp(folderListHeightDp);
        folderList.setLayoutParams(lp);
    }

    private void animateFolderListHeight(int toDp) {
        if (folderHeightAnim != null) folderHeightAnim.cancel();
        folderHeightAnim = android.animation.ValueAnimator.ofInt(folderListHeightDp, toDp);
        folderHeightAnim.setDuration(420);
        folderHeightAnim.setInterpolator(new android.view.animation.OvershootInterpolator(0.9f));
        folderHeightAnim.addUpdateListener(a -> setFolderListHeightDp((Integer) a.getAnimatedValue()));
        folderHeightAnim.start();
    }

    private void staggerFolderRows() {
        if (folderList == null) return;
        folderList.post(() -> {
            int n = folderList.getChildCount();
            for (int i = 0; i < n; i++) {
                View child = folderList.getChildAt(i);
                if (child == null) continue;
                child.setAlpha(0f);
                child.setTranslationY(dp(12));
                child.animate().alpha(1f).translationY(0f).setStartDelay(i * 35L).setDuration(320)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(0.9f)).start();
            }
        });
    }

    private void attachFolderDrag() {
        if (folderGrip == null) return;
        View.OnTouchListener dragTouch = (v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    if (folderHeightAnim != null) folderHeightAnim.cancel();
                    folderPanel.animate().cancel();
                    folderPanel.setTranslationY(0f);
                    folderPanel.setAlpha(1f);
                    folderDragStartY = event.getRawY();
                    folderDragStartH = folderListHeightDp;
                    folderDragging = true;
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (!folderDragging) return false;
                    int dyDp = Math.round((folderDragStartY - event.getRawY()) / getResources().getDisplayMetrics().density);
                    setFolderListHeightDp(Math.max(160, Math.min(520, folderDragStartH + dyDp)));
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (!folderDragging) return false;
                    folderDragging = false;
                    int h = folderListHeightDp;
                    if (h < 200) closePanel();
                    else if (h < 400) animateFolderListHeight(280);
                    else animateFolderListHeight(520);
                    return true;
            }
            return false;
        };
        folderGrip.setOnTouchListener(dragTouch);
        if (folderTitleView != null) folderTitleView.setOnTouchListener(dragTouch);
    }

    private void applyFolderFilter(String q) {
        String query = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        filteredAlbums.clear();
        for (Album a : albums) {
            if (query.isEmpty() || a.name.toLowerCase(java.util.Locale.ROOT).contains(query)) filteredAlbums.add(a);
        }
        if (folderEmpty != null) folderEmpty.setVisibility(filteredAlbums.isEmpty() ? View.VISIBLE : View.GONE);
        if (folderList != null && folderList.getAdapter() != null) ((BaseAdapter) folderList.getAdapter()).notifyDataSetChanged();
    }

    private void openSortPanel() {
        PathInterpolator smooth = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        closePanel();
        sortPanel.animate().cancel();
        sortList.setAdapter(new SortAdapter());
        sortPanel.setVisibility(View.VISIBLE);
        sortPanel.setTranslationY(dp(80));
        sortPanel.setAlpha(0f);
        sortPanel.animate().translationY(0f).alpha(1f).setDuration(520).setInterpolator(smooth).start();
        sortOpen = true;
    }

    private void closeSortPanel() {
        if (!sortOpen) return;
        PathInterpolator smooth = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
        sortPanel.animate().cancel();
        sortPanel.animate().translationY(dp(80)).alpha(0f).setDuration(420).setInterpolator(smooth).withEndAction(() -> sortPanel.setVisibility(View.GONE)).start();
        sortOpen = false;
    }

    private String sortOrder() {
        String dateExpr = "COALESCE(" + MediaStore.Images.Media.DATE_TAKEN + ", " + MediaStore.Images.Media.DATE_MODIFIED + "*1000)";
        switch (sortIndex) {
            case 1: return dateExpr + " ASC, " + MediaStore.Images.Media._ID + " ASC";
            case 2: return MediaStore.Images.Media.DISPLAY_NAME + " COLLATE NOCASE ASC, " + MediaStore.Images.Media._ID + " DESC";
            case 3: return MediaStore.Images.Media.DISPLAY_NAME + " COLLATE NOCASE DESC, " + MediaStore.Images.Media._ID + " DESC";
            case 4: return MediaStore.Images.Media.SIZE + " DESC, " + MediaStore.Images.Media._ID + " DESC";
            case 5: return MediaStore.Images.Media.SIZE + " ASC, " + MediaStore.Images.Media._ID + " DESC";
            default: return dateExpr + " DESC, " + MediaStore.Images.Media._ID + " DESC";
        }
    }

    private void updateTotalLabel() {
        int count = currentAlbum != null ? currentAlbum.count : photos.size();
        if (dockCount != null) dockCount.setText(count + " foto");
    }

    private boolean izinGaleriDiberikan() {
        if (Build.VERSION.SDK_INT >= 34
                && checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED) {
            return true; /* v4.23 bug hunt: izin foto terbatas Android 14 diterima */
        }
        String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void ensurePermission() {
        if (izinGaleriDiberikan()) { loadAlbums(); return; }
        if (Build.VERSION.SDK_INT >= 34) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED}, REQ_PERMISSION);
        } else {
            String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
            requestPermissions(new String[]{permission}, REQ_PERMISSION);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSION && izinGaleriDiberikan()) loadAlbums();
        else {
            Toast.makeText(this, "Izin galeri diperlukan", Toast.LENGTH_SHORT).show();
            setResult(RESULT_CANCELED);
            finish();
        }
    }

    /* Keadaan galeri (v4.17): "memuat" = spinner + "Memuat foto…"; "kosong" =
       "Belum ada foto" + tombol Pilih Folder; "error" = "Galeri tidak bisa
       dibaca" + tombol Coba lagi; "terisi" = overlay sembunyi, grid tampil. */
    private void tampilkanKeadaanGaleri(String mode) {
        keadaanGaleri = mode;
        if (stateView == null || photoGrid == null) return;
        if ("terisi".equals(mode)) {
            stateView.setVisibility(View.GONE);
            photoGrid.setVisibility(View.VISIBLE);
            return;
        }
        photoGrid.setVisibility(View.GONE);
        stateView.setVisibility(View.VISIBLE);
        stateSpinner.setVisibility("memuat".equals(mode) ? View.VISIBLE : View.GONE);
        if ("memuat".equals(mode)) {
            stateJudul.setText("Memuat foto…");
            stateSub.setVisibility(View.GONE);
            stateAksi.setVisibility(View.GONE);
        } else if ("kosong".equals(mode)) {
            stateJudul.setText("Belum ada foto");
            stateSub.setText("Folder ini kosong. Pilih folder lain atau tambah foto dulu.");
            stateSub.setVisibility(View.VISIBLE);
            stateAksi.setText("Pilih Folder");
            stateAksi.setVisibility(View.VISIBLE);
        } else if ("error".equals(mode)) {
            stateJudul.setText("Galeri tidak bisa dibaca");
            stateSub.setText("Periksa izin galeri, lalu coba lagi.");
            stateSub.setVisibility(View.VISIBLE);
            stateAksi.setText("Coba lagi");
            stateAksi.setVisibility(View.VISIBLE);
        }
    }

    private void loadAlbums() {
        /* m-12: bersihkan cache DATE_MODIFIED tiap muat ulang — bila tidak,
           foto yang diganti isinya (URI sama) keeps kunci lama dan
           thumbnail yang tampil bisa basi. */
        modifiedCache.clear();
        tampilkanKeadaanGaleri("memuat");
        queryExecutor.execute(() -> {
            final boolean[] gagal = new boolean[1];
            List<Album> loadedAlbums = new ArrayList<>();
            Map<String, Album> map = new LinkedHashMap<>();
            String[] projection = new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
            try (Cursor cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    int bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID);
                    int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME);
                    while (cursor.moveToNext()) {
                        String bucketId = cursor.getString(bucketCol);
                        String name = cursor.getString(nameCol);
                        if (bucketId == null) bucketId = "";
                        if (name == null || name.trim().isEmpty()) name = "Galeri";
                        Album album = map.get(bucketId);
                        if (album == null) {
                            album = new Album(bucketId, name);
                            album.cover = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(cursor.getLong(idCol)));
                            map.put(bucketId, album);
                        }
                        album.count++;
                    }
                } else { gagal[0] = true; }
            } catch (Exception ignored) { gagal[0] = true; }
            Album all = new Album(null, "Terbaru");
            for (Album a : map.values()) all.count += a.count;
            if (!map.isEmpty()) all.cover = map.values().iterator().next().cover;
            loadedAlbums.add(all);
            loadedAlbums.addAll(map.values());
            mainHandler.post(() -> {
                albums.clear();
                albums.addAll(loadedAlbums);
                filteredAlbums.clear();
                filteredAlbums.addAll(loadedAlbums);
                if (gagal[0]) {
                    tampilkanKeadaanGaleri("error");
                    return;
                }
                if (albums.isEmpty()) {
                    tampilkanKeadaanGaleri("kosong");
                    return;
                }
                currentAlbum = null;
                /* m-12: pulihkan album yang dipilih sebelum recreate;
                   "Terbaru" (id null) jatuh ke albums.get(0) yang memang
                   album "Terbaru". */
                if (pulihAlbumId != null) { for (Album a : albums) { if (pulihAlbumId.equals(a.id)) { currentAlbum = a; break; } } }
                if (currentAlbum == null && !albums.isEmpty()) currentAlbum = albums.get(0);
                if (currentAlbum == null) { tampilkanKeadaanGaleri("kosong"); return; }
                pulihAlbumId = null;
                updateTotalLabel();
                folderList.setAdapter(new AlbumAdapter());
                folderList.setOnItemClickListener((parent, view, position, id) -> { if (position < 0 || position >= filteredAlbums.size()) return; closePanel(); openAlbum(filteredAlbums.get(position)); });
                openAlbum(currentAlbum);
            });
        });
    }

    private void openAlbum(Album album) {
        currentAlbum = album;
        modifiedCache.clear(); /* m-12: lihat loadAlbums. */
        final int generation = ++loadGeneration;
        synchronized (thumbPending) { thumbPending.clear(); }
        renderChips();
        updateTotalLabel();
        String cacheKey = (album.id == null ? "all" : album.id) + "|" + sortIndex;
        List<Uri> cached = photoCache.get(cacheKey);
        Long cachedAt = photoCacheAt.get(cacheKey);
        if (cached != null && (cachedAt == null || System.currentTimeMillis() - cachedAt > 20000)) { photoCache.remove(cacheKey); photoCacheAt.remove(cacheKey); cached = null; }
        if (cached != null) {
            photos.clear();
            photos.addAll(cached);
            bindPhotoGrid();
            tampilkanKeadaanGaleri(photos.isEmpty() ? "kosong" : "terisi");
            return;
        }
        photos.clear();
        bindPhotoGrid();
        tampilkanKeadaanGaleri("memuat");
        queryExecutor.execute(() -> {
            final boolean[] gagal = new boolean[1];
            List<Uri> loaded = new ArrayList<>();
            String selection = album.id == null ? null : MediaStore.Images.Media.BUCKET_ID + "=?";
            String[] args = album.id == null ? null : new String[]{album.id};
            try (Cursor cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new String[]{MediaStore.Images.Media._ID}, selection, args, sortOrder())) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    while (cursor.moveToNext()) loaded.add(Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(cursor.getLong(idCol))));
                } else { gagal[0] = true; }
            } catch (Exception ignored) { gagal[0] = true; }
            mainHandler.post(() -> {
                if (generation != loadGeneration) return;
                if (gagal[0]) { tampilkanKeadaanGaleri("error"); return; }
                photoCache.put(cacheKey, new ArrayList<>(loaded)); photoCacheAt.put(cacheKey, System.currentTimeMillis());
                photos.clear();
                photos.addAll(loaded);
                bindPhotoGrid();
                tampilkanKeadaanGaleri(photos.isEmpty() ? "kosong" : "terisi");
            });
        });
    }

    private void bindPhotoGrid() {
        photoGrid.setAdapter(new PhotoAdapter());
        photoGrid.setOnItemClickListener((parent, view, position, id) -> {
            if (panelOpen) {
                closePanel();
                return;
            }
            if (sortOpen) {
                closeSortPanel();
                return;
            }
            if (position < 0 || position >= photos.size()) return;
            Uri uri = photos.get(position);
            if (selected.contains(uri)) selected.remove(uri);
            else {
                if (selected.size() >= MAX_SELECT) {
                    Toast.makeText(this, "Maksimal 10 foto", Toast.LENGTH_SHORT).show();
                    return;
                }
                selected.add(uri);
            }
            updateSelectionUi();
            photoGrid.invalidateViews();
        });
    }

    private void finishWithSelection() {
        if (selected.isEmpty()) {
            Toast.makeText(this, "Pilih foto dulu", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent result = new Intent();
        ClipData clip = ClipData.newUri(getContentResolver(), "Foto Grid Foto", selected.get(0));
        for (int i = 1; i < selected.size(); i++) clip.addItem(new ClipData.Item(selected.get(i)));
        result.setClipData(clip);
        result.setData(selected.get(0));
        result.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        setResult(RESULT_OK, result);
        finish();
    }

    @Override public void onBackPressed() {
        if (sortOpen) closeSortPanel();
        else if (panelOpen) closePanel();
        else {
            setResult(RESULT_CANCELED);
            finish();
        }
    }

    private void pruneThumbCache(File dir) {
        try {
            File[] files = dir.listFiles();
            if (files == null) return;
            long total = 0;
            for (File f : files) total += f.length();
            long max = 24L * 1024L * 1024L;
            if (total <= max) return;
            java.util.Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
            for (File f : files) {
                if (total <= max) break;
                long len = f.length();
                if (f.delete()) total -= len;
            }
        } catch (Exception ignored) { }
    }

    private Bitmap thumb(Uri uri, int size, CancellationSignal signal) {
        File cacheFile = null;
        try {
            File dir = new File(getCacheDir(), "thumbs");
            if (!dir.exists()) dir.mkdirs();
            cacheFile = new File(dir, Integer.toHexString(thumbKey(uri, size).hashCode()) + ".jpg"); /* #3 hunt: kunci cache memakai DATE_MODIFIED — thumbnail basi bila isi foto diganti di tempat. */
            if (cacheFile.exists() && cacheFile.length() > 0) {
                Bitmap cached = BitmapFactory.decodeFile(cacheFile.getAbsolutePath());
                if (cached != null) return cached;
            }
        } catch (Exception ignored) {
        }
        Bitmap b = null;
        try {
            if (Build.VERSION.SDK_INT >= 29) b = getContentResolver().loadThumbnail(uri, new Size(size, size), signal);
            else b = MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), Long.parseLong(uri.getLastPathSegment()), MediaStore.Images.Thumbnails.MINI_KIND, null);
        } catch (Exception ignored) {
        }
        if (b != null) {
            if (cacheFile != null) {
                try (FileOutputStream out = new FileOutputStream(cacheFile)) { b.compress(Bitmap.CompressFormat.JPEG, 80, out); } catch (Exception ignored) {}
                pruneThumbCache(cacheFile.getParentFile());
            }
            return b;
        }
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            int sample = 1;
            while ((bounds.outWidth / sample) > size * 2 || (bounds.outHeight / sample) > size * 2) sample *= 2;
            try (InputStream in2 = getContentResolver().openInputStream(uri)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                return BitmapFactory.decodeStream(in2, null, opts);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private final java.util.Map<String, Long> modifiedCache = new java.util.concurrent.ConcurrentHashMap<>();
    private String thumbKey(Uri uri, int size) {
        Long modified = modifiedCache.get(uri.toString());
        if (modified == null) {
            modified = 0L;
            try (Cursor c = getContentResolver().query(uri, new String[]{MediaStore.Images.Media.DATE_MODIFIED}, null, null, null)) {
                if (c != null && c.moveToFirst()) modified = c.getLong(0);
            } catch (Exception ignored) { }
            modifiedCache.put(uri.toString(), modified);
        }
        return uri.toString() + "|" + modified + "|" + size;
    }

    private void showPlaceholder(ImageView image) {
        image.setBackground(rounded(SOFT, 10, LINE));
        image.setImageResource(android.R.drawable.ic_menu_gallery);
        image.setColorFilter(MUTED);
    }

    private void requestThumb(ImageView image, Uri uri, int size) {
        if (uri == null) {
            image.setTag(null);
            showPlaceholder(image);
            return;
        }
        String key = thumbKey(uri, size);
        image.setTag(key);
        Bitmap cached = thumbCache.get(key);
        if (cached != null) {
            image.setColorFilter(null);
            image.setImageBitmap(cached);
            return;
        }
        showPlaceholder(image);
        synchronized (thumbPending) {
            if (thumbPending.contains(key)) return;
            thumbPending.add(key);
        }
        final int generation = loadGeneration;
        thumbExecutor.execute(() -> {
            Bitmap bitmap = null;
            CancellationSignal signal = new CancellationSignal();
            try {
                bitmap = thumb(uri, size, signal);
            } catch (Exception ignored) {
            }
            final Bitmap result = bitmap;
            synchronized (thumbPending) { thumbPending.remove(key); }
            if (result != null) thumbCache.put(key, result);
            mainHandler.post(() -> {
                if (generation != loadGeneration) return;
                if (key.equals(image.getTag())) {
                    if (result != null) {
                        image.setColorFilter(null);
                        image.setImageBitmap(result);
                    } else {
                        showPlaceholder(image);
                    }
                }
            });
        });
    }

    private void prefetchThumbs(int fromPosition, int size) {
        for (int i = fromPosition; i < Math.min(photos.size(), fromPosition + 8); i++) {
            Uri uri = photos.get(i);
            String key = thumbKey(uri, size);
            if (thumbCache.get(key) != null) continue;
            synchronized (thumbPending) {
                if (thumbPending.contains(key)) continue;
                thumbPending.add(key);
            }
            final int generation = loadGeneration;
            thumbExecutor.execute(() -> {
                Bitmap bitmap = null;
                try { bitmap = thumb(uri, size, new CancellationSignal()); } catch (Exception ignored) {}
                synchronized (thumbPending) { thumbPending.remove(key); }
                if (bitmap != null && generation == loadGeneration) thumbCache.put(key, bitmap);
            });
        }
    }

    @Override protected void onDestroy() {
        queryExecutor.shutdownNow();
        thumbExecutor.shutdownNow();
        thumbCache.evictAll();
        super.onDestroy();
    }

    private class SortAdapter extends BaseAdapter {
        @Override public int getCount() { return sortNames.length; }
        @Override public Object getItem(int position) { return sortNames[position]; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            boolean active = position == sortIndex;
            LinearLayout row = new LinearLayout(GalleryActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(rounded(active ? SOFT : PANEL, 12, active ? CYAN : LINE));
            row.setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
            TextView name = label(sortNames[position], 15, TEXT, true);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (active) row.addView(label("✓", 16, CYAN, true));
            return row;
        }
    }

    private class AlbumAdapter extends BaseAdapter {
        private class Holder {
            ImageView cover;
            TextView name;
            TextView meta;
            LinearLayout row;
            View chev;
        }
        @Override public int getCount() { return filteredAlbums.size(); }
        @Override public Object getItem(int position) { return filteredAlbums.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Album album = filteredAlbums.get(position);
            boolean active = album == currentAlbum;
            Holder holder;
            if (convertView == null) {
                holder = new Holder();
                LinearLayout row = new LinearLayout(GalleryActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(12), dp(8));
                row.setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
                holder.row = row;
                holder.cover = new ImageView(GalleryActivity.this);
                LinearLayout.LayoutParams coverParams = new LinearLayout.LayoutParams(dp(40), dp(40));
                coverParams.setMargins(0, 0, dp(12), 0);
                holder.cover.setLayoutParams(coverParams);
                holder.cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.cover.setClipToOutline(true);
                holder.cover.setBackground(rounded(SOFT, 10, 0));
                row.addView(holder.cover);
                holder.name = label("", 15, TEXT, true);
                holder.name.setSingleLine(true);
                holder.name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(holder.name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                holder.meta = label("", 12, MUTED, false);
                row.addView(holder.meta);
                holder.chev = new ChevronView(GalleryActivity.this, MUTED);
                holder.chev.setRotation(90f);
                LinearLayout.LayoutParams chevParams = new LinearLayout.LayoutParams(dp(18), dp(18));
                chevParams.setMargins(dp(8), 0, 0, 0);
                row.addView(holder.chev, chevParams);
                row.setTag(holder);
                convertView = row;
            } else {
                holder = (Holder) convertView.getTag();
            }
            holder.row.setBackground(active ? rounded(SOFT, 10, 0) : null);
            holder.name.setText(album.name);
            holder.name.setTextColor(TEXT);
            holder.meta.setText(active ? "Aktif · " + album.count + " foto" : album.count + " foto");
            holder.meta.setTextColor(active ? CYAN : MUTED);
            requestThumb(holder.cover, album.cover, 256);
            return convertView;
        }
    }

    private class PhotoAdapter extends BaseAdapter {
        private class Holder {
            SquareFrame tile;
            ImageView image;
            View border;
            TextView badge;
        }
        @Override public int getCount() { return photos.size(); }
        @Override public Object getItem(int position) { return (position >= 0 && position < photos.size()) ? photos.get(position) : null; }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Uri uri = (position >= 0 && position < photos.size()) ? photos.get(position) : null;
            Holder holder;
            if (convertView == null) {
                holder = new Holder();
                holder.tile = new SquareFrame(GalleryActivity.this);
                holder.tile.setBackground(rounded(SOFT, 10, LINE));
                holder.image = new ImageView(GalleryActivity.this);
                holder.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.image.setClipToOutline(true);
                holder.image.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                holder.tile.addView(holder.image);
                holder.border = new View(GalleryActivity.this);
                holder.border.setBackground(rounded(Color.TRANSPARENT, 10, CYAN));
                holder.tile.addView(holder.border, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                holder.badge = label("", 13, CYAN_DARK, true);
                holder.badge.setGravity(Gravity.CENTER);
                holder.badge.setBackground(rounded(CYAN, 999, 0));
                FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(28), dp(28));
                bp.gravity = Gravity.TOP | Gravity.END;
                bp.setMargins(0, dp(6), dp(6), 0);
                holder.tile.addView(holder.badge, bp);
                holder.tile.setTag(holder);
                convertView = holder.tile;
            } else {
                holder = (Holder) convertView.getTag();
            }
            requestThumb(holder.image, uri, 256);
            /* m-12: tile foto bisa dibaca TalkBack ("Foto N"). */
            holder.tile.setContentDescription("Foto " + (position + 1));
            if (Math.abs(position - lastPrefetchPos) >= 4) { lastPrefetchPos = position; prefetchThumbs(position + 1, 256); }
            int selectedIndex = selected.indexOf(uri);
            holder.border.setVisibility(selectedIndex >= 0 ? View.VISIBLE : View.GONE);
            holder.badge.setVisibility(selectedIndex >= 0 ? View.VISIBLE : View.GONE);
            if (selectedIndex >= 0) holder.badge.setText(String.valueOf(selectedIndex + 1));
            return convertView;
        }
    }

    public static class SelfTestBridge {
        private final GalleryActivity activity;
        public SelfTestBridge(GalleryActivity activity) { this.activity = activity; }
        @JavascriptInterface public String runSelfTest() { return SelfTest.run(activity); }
        @JavascriptInterface public boolean saveSelfTestReport(String json) { return SelfTest.save(activity, json); }
    }
}
