package app.mfilm.darkroom;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * M-Film Darkroom: develops the CR2s a Magic Lantern M-Film camera shot, on
 * the phone, with the camera's own open engine and the release's film colour
 * tables. A frame takes seconds here instead of the camera's minute.
 */
public class MainActivity extends Activity {

    private static final int PICK_RAWS = 42;
    private static final int PICK_ROLL_FOLDER = 43;
    private static final int ROLL_FRAMES = 44;
    private static final int PICK_GALLERY = 45;

    /* what a roll's folder is called under Pictures/M-Film, and what it records */
    private static final String MANIFEST = "manifest.csv";
    private static final String MANIFEST_HEADER =
            "frame,developed,film,shadows,style,amount,range,spread,warmth,grain,sharpen,size,stamp,shot,seconds";

    private final List<Uri> picked = new ArrayList<>();
    private Uri shared;                      // a frame opened or shared into us
    private Film[] films = new Film[0];
    private int filmIndex = -1;
    private String currentGroup = "COLOUR";
    private boolean busy = true;

    private TextView filesView, logView, statusView, versionView;
    private TextView filmBrandView, filmNameView, filmDescView, previewNote, shelfNote;
    private EditText searchView;
    private LinearLayout tabs, canisters, chips;

    /* the films kept by hand (hold a canister), and the shelf's star tab */
    private final LinkedHashSet<String> favourites = new LinkedHashSet<>();
    private static final String FAVOURITES = "\u2605";
    private HorizontalScrollView canisterScroll;
    private PreviewView previewImage;
    private Spinner sizeSpinner;
    private Switch stampSwitch, losslessSwitch;
    private ProgressBar progressBar;
    private Button pickButton, developButton, galleryButton, rollButton, shareButton;
    private Button pickGalleryButton, stopButton, updateButton;
    private LinearLayout adjust, tonesBox, bloomBox, previewBox, frameStrip;
    private LinearLayout panelTones, panelFilms, panelBloom, panelPreview, panelSettings, mainTabs;
    private final List<SliderRow> allSliders = new ArrayList<>();
    private final List<SliderRow> toneSliders = new ArrayList<>();
    private TextView exportCountView;
    private final java.util.LinkedHashSet<Uri> exportSel = new java.util.LinkedHashSet<>();
    private final List<String> recent = new ArrayList<>();

    /* preview options: the three layers, the compare mode, the resolution and the histogram */
    private boolean showColor = true, showFilm = true, showBloom = true, showHist = true, zoomEnabled = true;
    private int previewRes;                  // 0 default 720x480, 1 medium, 2 large, 3 full
    private int compareMode = PreviewView.MODE_HOLD;
    private TextView[] tabViews;
    private LinearLayout[] panels;
    private int currentTab;
    private TextView[] compareButtons;
    private boolean updateChecking;
    private HistogramView histogram;
    private SliderRow shadowsRow, amountRow, rangeRow, spreadRow, warmthRow, directionRow, softnessRow,
            grainRow, sharpenRow, qualityRow;
    private SliderRow exposureRow, contrastRow, highlightsRow, blacksRow, whitesRow, vibranceRow, bwRow;
    private SliderRow straightenRow, zoomRow;
    private Spinner styleSpinner;

    /* the strip under the preview: one small copy of every picked frame */
    private final java.util.HashMap<String, Bitmap> thumbCache = new java.util.HashMap<>();
    private final ExecutorService thumbsExec = Executors.newSingleThreadExecutor();
    private int stripSeq;

    /* the batch in flight: STOP, or a duplicate's Cancel all, sets this */
    private volatile boolean cancelled;

    /* an update found on GitHub: its version and its APK */
    private String latestVersion, latestApkUrl;

    /* the print as the knobs leave it, and the same print without them, held side by side */
    private Bitmap previewBitmap, plainBitmap;
    private String plainOf;                  // the frame and film the plain print belongs to
    private boolean holding;
    private String heldNote;
    private long pressedAt;                 // when the finger went down on the preview

    /* straighten and crop: the same window on the preview and on the print */
    private Bitmap framedPreview, framedPlain;
    private TextView frameNote;
    private int straighten;                 // tenths of a degree, -100..100
    private int cropShape;                  // 0: the whole frame
    private int cropZoom = 100;             // percent of the biggest crop of that shape

    /* the print DEVELOP last wrote, for the share sheet */
    private volatile Uri lastPrint;
    private volatile String lastPrintName = "";

    /* the darkrooms kept by name, and the row of them above the sliders */
    private final List<Preset> presets = new ArrayList<>();
    private LinearLayout presetRow;
    private boolean applyingPreset;

    /* the roll the frames came from: its prints go in their own folder */
    private String rollFolder;

    /* the darkroom's knobs, as the phone's sliders leave them */
    private int shadows;
    /* the picture's own tone, applied before the film: all 0 is the frame as it is */
    private int exposure, contrast, highlights, blacks, whites, vibrance, bw;
    private int bloomStyle;
    private int bloomAmount = 50;
    private int bloomRange = 50;
    private int bloomSpread = 50;
    private int bloomWarmth;
    private int bloomDirection;         // motion and streak only, as Lightroom shows them
    private int bloomSoftness = 50;
    private int grain = 100;                 // percent of the stock's own grain: 0..200
    private int sharpen;                     // 0..100, the print sharpened after it is developed
    private int quality = 92;                // the JPEG's: 40..100
    private boolean lossless;                // a PNG instead: nothing of a JPEG's on the grain

    /* what to do with a print that is already exported (the dialog in a batch) */
    private enum Dup { REPLACE, SKIP, KEEP, CANCEL }
    private Dup dupAll;                      // set by "do this to all"

    private static final class DupAnswer {
        final Dup choice;
        final boolean all;
        DupAnswer(Dup c, boolean a) { choice = c; all = a; }
    }

    /* which of the picked frames the preview shows */
    private int previewIndex;

    /* the film, the knobs and the frames the last session left: a roll shot on
     * Gold 200 stays on Gold 200, and its trail values stay where they were put */
    private SharedPreferences prefs;

    /* the frame the preview has copied out of its URI (the kept decode is keyed by it) */
    private String previewFileKey;

    /* previews run one at a time; a newer request makes an older one stale */
    private final ExecutorService previews = Executors.newSingleThreadExecutor();
    private final AtomicInteger previewSeq = new AtomicInteger();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("darkroom", MODE_PRIVATE);
        shadows = prefs.getInt("shadows", 0);
        exposure = prefs.getInt("exposure", 0);
        contrast = prefs.getInt("contrast", 0);
        highlights = prefs.getInt("highlights", 0);
        blacks = prefs.getInt("blacks", 0);
        whites = prefs.getInt("whites", 0);
        vibrance = prefs.getInt("vibrance", 0);
        bw = prefs.getInt("bw", 0);
        bloomStyle = prefs.getInt("style", 0);
        bloomAmount = prefs.getInt("amount", 50);
        bloomRange = prefs.getInt("range", 50);
        bloomSpread = prefs.getInt("spread", 50);
        bloomWarmth = prefs.getInt("warmth", 0);
        bloomDirection = prefs.getInt("direction", 0);
        bloomSoftness = prefs.getInt("softness", 50);
        MfilmNative.glowShape(bloomDirection, bloomSoftness);
        grain = prefs.getInt("grain", 100);
        sharpen = prefs.getInt("sharpen", 0);
        quality = prefs.getInt("quality", 92);
        lossless = prefs.getBoolean("lossless", false);
        String kept = prefs.getString("favourites", "");
        if (kept != null) {
            for (String key : kept.split(",")) if (!key.isEmpty()) favourites.add(key);
        }
        straighten = prefs.getInt("straighten", 0);
        cropShape = prefs.getInt("shape", 0);
        cropZoom = prefs.getInt("zoom", 100);
        showColor = prefs.getBoolean("showColor", true);
        showFilm = prefs.getBoolean("showFilm", true);
        showBloom = prefs.getBoolean("showBloom", true);
        showHist = prefs.getBoolean("showHist", true);
        zoomEnabled = prefs.getBoolean("zoomEnabled", true);
        previewRes = clamp(prefs.getInt("previewRes", 0), 0, 3);
        compareMode = clamp(prefs.getInt("compareMode", PreviewView.MODE_HOLD), 0, 2);
        String recentSaved = prefs.getString("recent", "");
        if (recentSaved != null) {
            for (String key : recentSaved.split(",")) if (!key.isEmpty()) recent.add(key);
        }

        filesView = findViewById(R.id.files);
        logView = findViewById(R.id.log);
        statusView = findViewById(R.id.status);
        versionView = findViewById(R.id.version);
        sizeSpinner = findViewById(R.id.size);
        stampSwitch = findViewById(R.id.stamp);
        losslessSwitch = findViewById(R.id.lossless);
        progressBar = findViewById(R.id.progress);
        pickButton = findViewById(R.id.pick);
        developButton = findViewById(R.id.develop);
        galleryButton = findViewById(R.id.gallery);
        rollButton = findViewById(R.id.roll);
        shareButton = findViewById(R.id.share);
        pickGalleryButton = findViewById(R.id.pickGallery);
        stopButton = findViewById(R.id.stop);
        updateButton = findViewById(R.id.update);
        frameStrip = findViewById(R.id.frameStrip);
        previewImage = findViewById(R.id.preview);
        previewNote = findViewById(R.id.previewNote);
        filmBrandView = findViewById(R.id.filmBrand);
        filmNameView = findViewById(R.id.filmName);
        filmDescView = findViewById(R.id.filmDesc);
        tabs = findViewById(R.id.tabs);
        canisters = findViewById(R.id.canisters);
        chips = findViewById(R.id.chips);
        searchView = findViewById(R.id.search);
        shelfNote = findViewById(R.id.shelfNote);
        searchView.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (films.length > 0) buildShelf();
            }
        });
        canisterScroll = findViewById(R.id.canisterScroll);
        exportCountView = findViewById(R.id.exportCount);
        mainTabs = findViewById(R.id.mainTabs);
        panelTones = findViewById(R.id.panelTones);
        panelFilms = findViewById(R.id.panelFilms);
        panelBloom = findViewById(R.id.panelBloom);
        panelPreview = findViewById(R.id.panelPreview);
        panelSettings = findViewById(R.id.panelSettings);
        tonesBox = findViewById(R.id.tonesBox);
        bloomBox = findViewById(R.id.bloomBox);
        previewBox = findViewById(R.id.previewBox);
        histogram = findViewById(R.id.histogram);
        loadPresets();

        ArrayAdapter<String> sizes = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"Medium · a third of the sensor", "Large · half the sensor",
                        "Full · the whole frame, 5184 x 3456"});
        sizes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sizeSpinner.setAdapter(sizes);
        sizeSpinner.setSelection(Math.max(0, Math.min(2, prefs.getInt("size", 1))));
        sizeSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                prefs.edit().putInt("size", pos).apply();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        stampSwitch.setChecked(prefs.getBoolean("stamp", false));
        losslessSwitch.setChecked(lossless);
        losslessSwitch.setOnCheckedChangeListener((b, on) -> {
            lossless = on;
            prefs.edit().putBoolean("lossless", on).apply();
        });

        buildTabs();
        buildTones();
        buildBloom();
        buildPreviewSettings();
        previewImage.setMode(compareMode);
        previewImage.setZoomEnabled(zoomEnabled);
        previewImage.setOnHoldListener(on ->
                previewNote.setText(on ? getString(R.string.compare_note)
                        : heldNote != null ? heldNote : ""));
        final Button fullButton = findViewById(R.id.previewFull);
        fullButton.setOnClickListener(v -> showFullscreen());
        final Button selectAllButton = findViewById(R.id.selectAll);
        final Button selectNoneButton = findViewById(R.id.selectNone);
        selectAllButton.setOnClickListener(v -> {
            exportSel.clear();
            exportSel.addAll(picked);
            updateFiles();
            updateStrip();
        });
        selectNoneButton.setOnClickListener(v -> {
            exportSel.clear();
            updateFiles();
            updateStrip();
        });
        final Button resetTonesButton = findViewById(R.id.resetTones);
        resetTonesButton.setOnClickListener(v -> resetToneSliders());
        pickButton.setOnClickListener(v -> pickRaws());
        pickGalleryButton.setOnClickListener(v -> pickGallery());
        stopButton.setOnClickListener(v -> {
            if (!busy) return;
            cancelled = true;
            MfilmNative.stop();
            stopButton.setEnabled(false);
            statusView.setText(getString(R.string.stopping));
        });
        updateButton.setOnClickListener(v -> onUpdateClick());
        rollButton.setOnClickListener(v -> pickRollFolder());
        developButton.setOnClickListener(v -> developAll());
        galleryButton.setOnClickListener(v -> openGallery());
        shareButton.setOnClickListener(v -> sharePrint());
        versionView.setOnClickListener(v -> showLicences());
        stampSwitch.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean("stamp", on).apply();
            if (!applyingPreset) refreshPreview();
        });

        shared = uriFrom(getIntent());
        restoreFrames();
        updateFiles();

        setBusy(true);
        sweepCache();
        new Thread(this::prepareEngine).start();
        checkForUpdate();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        addFrame(uriFrom(intent));
    }

    /* ------------------------------------------------ opened from elsewhere */

    /** A CR2 a file manager opens us with, or one shared to us from a gallery. */
    private Uri uriFrom(Intent intent) {
        if (intent == null) return null;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action)) return intent.getData();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri u = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            return u != null ? u : intent.getData();
        }
        return null;
    }

    private void addFrame(Uri uri) {
        if (uri == null) return;
        if (uri.equals(shared)) shared = null;
        grant(uri);
        if (!picked.contains(uri)) {
            picked.add(uri);
            exportSel.add(uri);
        }
        updateFiles();
        refreshPreview();
        if (films.length == 0) shared = uri;   // still loading the shelf
    }

    /* ------------------------------------------------------------ the engine */

    /** Copies the film list and colour tables out of the APK, then loads them. */
    private void prepareEngine() {
        try {
            File base = new File(getFilesDir(), "mfilm");
            File tables = new File(base, "tables");
            if (!tables.isDirectory() && !tables.mkdirs()) throw new IOException("no " + tables);
            String[] luts = getAssets().list("mfilm/tables");
            if (luts != null) {
                for (String lut : luts) {
                    File f = new File(tables, lut);
                    if (!f.exists()) copyAsset("mfilm/tables/" + lut, f);
                }
            }
            File bin = new File(base, "FOSFILMS.BIN");
            if (!bin.exists()) copyAsset("mfilm/FOSFILMS.BIN", bin);

            final int n = MfilmNative.loadFilms(bin.getAbsolutePath());
            if (n <= 0) throw new IOException(MfilmNative.lastError());
            MfilmNative.setTables(tables.getAbsolutePath());

            final Film[] shelf = new Film[n];
            for (int i = 0; i < n; i++) {
                shelf[i] = new Film(i, MfilmNative.filmInfo(i), MfilmNative.filmDetail(i));
            }
            final String version = MfilmNative.version();
            runOnUiThread(() -> {
                films = shelf;
                filmIndex = indexOfKey(prefs.getString("film", "portra400"));
                if (filmIndex < 0) filmIndex = indexOfKey("portra400");
                if (filmIndex < 0 && films.length > 0) filmIndex = 0;
                if (filmIndex >= 0 && !films[filmIndex].group.isEmpty()) currentGroup = films[filmIndex].group;
                versionView.setText(getString(R.string.version, version));
                statusView.setText(getString(R.string.ready, films.length));
                buildShelf();
                setBusy(false);
                log(getString(R.string.engine_ready, films.length));
                if (shared != null) addFrame(shared);
                else refreshPreview();
            });
        } catch (Exception e) {
            final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
            runOnUiThread(() -> {
                setBusy(true);
                statusView.setText(getString(R.string.engine_failed, msg));
                log(getString(R.string.engine_failed, msg));
            });
        }
    }

    private void copyAsset(String name, File dst) throws IOException {
        try (InputStream in = getAssets().open(name);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private int indexOfKey(String key) {
        if (key == null || key.isEmpty()) return -1;
        for (int i = 0; i < films.length; i++) {
            if (films[i].key.equalsIgnoreCase(key)) return i;
        }
        return -1;
    }

    /* ---------------------------------------------------------- film shelf */

    /**
     * The camera's shelf: the search box, the group tabs (and the star the
     * films kept by hand stand on), the canisters, then the film's name and
     * numbers. A search looks through every group at once.
     */
    private void buildShelf() {
        final String query = searchView == null ? ""
                : searchView.getText().toString().trim().toLowerCase(Locale.US);
        tabs.removeAllViews();
        final String recentTab = getString(R.string.recent_tab);
        for (final String g : new String[]{recentTab, "COLOUR", "SLIDE", "B&W", "CINE", FAVOURITES}) {
            TextView t = new TextView(this);
            t.setText(g);
            t.setTextSize(11);
            t.setLetterSpacing(0.18f);
            t.setPadding((int) dp(9), (int) dp(6), (int) dp(9), (int) dp(6));
            t.setTextColor(!query.isEmpty() ? 0xFF6E5A4C
                    : g.equalsIgnoreCase(currentGroup) ? 0xFFE0A33E : 0xFF6E5A4C);
            t.setOnClickListener(v -> {
                if (busy) return;
                searchView.setText("");
                currentGroup = g;
                buildShelf();
            });
            tabs.addView(t);
        }

        canisters.removeAllViews();
        List<Film> showList = new ArrayList<>();
        if (!query.isEmpty()) {
            for (Film f : films) if (matches(f, query)) showList.add(f);
        } else if (recentTab.equalsIgnoreCase(currentGroup)) {
            for (String key : recent) {
                int idx = indexOfKey(key);
                if (idx >= 0) showList.add(films[idx]);
            }
        } else if (FAVOURITES.equals(currentGroup)) {
            for (Film f : films) if (favourites.contains(f.key)) showList.add(f);
        } else {
            for (Film f : films) {
                String group = f.group.isEmpty() ? "COLOUR" : f.group;
                if (group.equalsIgnoreCase(currentGroup)) showList.add(f);
            }
        }
        int shown = 0;
        for (Film f : showList) {
            CanisterView c = new CanisterView(this);
            c.setFilm(f);
            c.setChosen(f.index == filmIndex);
            c.setFavourite(favourites.contains(f.key));
            c.setTag(f.index);
            c.setOnClickListener(v -> {
                if (busy) return;
                chooseFilm((Integer) v.getTag());
            });
            c.setOnLongClickListener(v -> {
                if (!busy) toggleFavourite((Integer) v.getTag());
                return true;
            });
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams((int) dp(74), (int) dp(126));
            lp.rightMargin = (int) dp(8);
            lp.leftMargin = (int) dp(8);
            canisters.addView(c, lp);
            shown++;
        }
        if (shelfNote != null) {
            if (shown > 0) {
                shelfNote.setVisibility(View.GONE);
            } else {
                shelfNote.setVisibility(View.VISIBLE);
                if (!query.isEmpty()) {
                    shelfNote.setText(getString(R.string.shelf_no_match,
                            searchView.getText().toString().trim()));
                } else if (recentTab.equalsIgnoreCase(currentGroup)) {
                    shelfNote.setText(getString(R.string.shelf_no_recent));
                } else if (FAVOURITES.equals(currentGroup)) {
                    shelfNote.setText(getString(R.string.shelf_no_favourites));
                } else {
                    shelfNote.setText(getString(R.string.shelf_empty));
                }
            }
        }
        scrollToChosen();

        chips.removeAllViews();
        if (filmIndex < 0 || filmIndex >= films.length) {
            filmBrandView.setText("");
            filmNameView.setText("");
            filmDescView.setText("");
            return;
        }
        Film f = films[filmIndex];
        filmBrandView.setText(f.brand.toUpperCase(Locale.US));
        filmNameView.setText(f.name);
        filmDescView.setText(f.desc);
        chips.addView(chip(getString(R.string.chip_iso), f.boxSpeed(), false));
        chips.addView(chip(getString(R.string.chip_process), f.process, false));
        chips.addView(chip(getString(R.string.chip_exp), "36", true));
    }

    /** a search word: a film's name, brand, key, process or speed */
    private static boolean matches(Film f, String q) {
        return f.name.toLowerCase(Locale.US).contains(q)
                || f.brand.toLowerCase(Locale.US).contains(q)
                || f.key.toLowerCase(Locale.US).contains(q)
                || f.process.toLowerCase(Locale.US).contains(q)
                || String.valueOf(f.iso).contains(q);
    }

    /** hold a canister: it goes on the star tab, or comes off it */
    private void toggleFavourite(int index) {
        if (index < 0 || index >= films.length) return;
        Film f = films[index];
        if (!favourites.remove(f.key)) favourites.add(f.key);
        StringBuilder sb = new StringBuilder();
        for (String key : favourites) {
            if (sb.length() > 0) sb.append(',');
            sb.append(key);
        }
        prefs.edit().putString("favourites", sb.toString()).apply();
        buildShelf();
        toast(getString(favourites.contains(f.key) ? R.string.shelf_favourite : R.string.shelf_unfavourite,
                f.name));
    }

    private void scrollToChosen() {
        if (filmIndex < 0) return;
        canisterScroll.post(() -> {
            for (int i = 0; i < canisters.getChildCount(); i++) {
                View v = canisters.getChildAt(i);
                if (v.getTag() instanceof Integer && (Integer) v.getTag() == filmIndex) {
                    int x = v.getLeft() - (canisterScroll.getWidth() - v.getWidth()) / 2;
                    canisterScroll.smoothScrollTo(Math.max(0, x), 0);
                    return;
                }
            }
        });
    }

    private TextView chip(String label, String value, boolean accent) {
        TextView t = new TextView(this);
        t.setText(label + "  " + value);
        t.setTextSize(11);
        t.setLetterSpacing(0.06f);
        t.setTextColor(accent ? 0xFFE0A33E : 0xFFF1DFC0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(0x00000000);
        bg.setStroke(Math.max(1, (int) dp(1)), accent ? 0xFFE0A33E : 0x66DDBB90);
        t.setBackground(bg);
        t.setPadding((int) dp(11), (int) dp(5), (int) dp(11), (int) dp(5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) dp(3);
        lp.rightMargin = (int) dp(3);
        t.setLayoutParams(lp);
        return t;
    }

    private void chooseFilm(int i) {
        if (i < 0 || i >= films.length) return;
        filmIndex = i;
        String recentTab = getString(R.string.recent_tab);
        if (!films[i].group.isEmpty() && !recentTab.equalsIgnoreCase(currentGroup)
                && !FAVOURITES.equals(currentGroup)) {
            currentGroup = films[i].group;
        }
        prefs.edit().putString("film", films[i].key).apply();
        noteRecent(films[i].key);
        buildShelf();
        refreshPreview();
    }

    /** a film just used goes to the front of the recently used shelf */
    private void noteRecent(String key) {
        if (key == null || key.isEmpty()) return;
        recent.remove(key);
        recent.add(0, key);
        while (recent.size() > 12) recent.remove(recent.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (String k : recent) {
            if (sb.length() > 0) sb.append(',');
            sb.append(k);
        }
        prefs.edit().putString("recent", sb.toString()).apply();
    }

    /* ---------------------------------------------------------- the session */

    private void saveKnobs() {
        prefs.edit().putInt("shadows", shadows).putInt("style", bloomStyle)
                .putInt("amount", bloomAmount).putInt("range", bloomRange)
                .putInt("spread", bloomSpread).putInt("warmth", bloomWarmth)
                .putInt("direction", bloomDirection).putInt("softness", bloomSoftness)
                .putInt("grain", grain).putInt("sharpen", sharpen)
                .putInt("exposure", exposure).putInt("contrast", contrast)
                .putInt("highlights", highlights).putInt("blacks", blacks)
                .putInt("whites", whites).putInt("vibrance", vibrance).putInt("bw", bw)
                .putInt("quality", quality).apply();
        MfilmNative.glowShape(bloomDirection, bloomSoftness);
    }

    /** the frames last session had, if Android still lets us read them */
    private void restoreFrames() {
        String saved = prefs.getString("frames", "");
        if (saved == null || saved.isEmpty()) return;
        for (String s : saved.split("\n")) {
            if (s.isEmpty()) continue;
            try {
                Uri u = Uri.parse(s);
                grant(u);
                if (!picked.contains(u)) {
                    picked.add(u);
                    exportSel.add(u);
                }
            } catch (Exception ignored) {
                // a frame the card no longer has
            }
        }
    }

    private void saveFrames() {
        StringBuilder sb = new StringBuilder();
        for (Uri u : picked) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(u.toString());
        }
        prefs.edit().putString("frames", sb.toString()).apply();
    }

    /* ------------------------------------------------------------- preview */

    /**
     * The frame with the chosen film on it, at the engine's 720 x 480 print.
     * Same code path as a finished JPEG, just smaller, so what you see is
     * what DEVELOP writes. Tapping the preview goes to the next picked frame,
     * so a roll can be looked through with one film on it.
     */
    private void refreshPreview() {
        final int seq = previewSeq.incrementAndGet();
        updateStrip();
        if (picked.isEmpty() || filmIndex < 0) {
            previewBitmap = null;
            plainBitmap = null;
            framedPreview = null;
            framedPlain = null;
            previewImage.setBitmaps(null, null);
            previewNote.setText(getString(R.string.preview_empty));
            return;
        }
        final int count = picked.size();
        final int at = Math.floorMod(previewIndex, count);
        final Uri src = picked.get(at);
        final String name = displayName(src);
        final int film = filmIndex;
        final boolean stamp = stampSwitch.isChecked();
        final String filmName = films[film].name;
        final int res = previewRes;
        final String when = when(lastModified(src));
        previewBitmap = null;                 // the old frame's prints are not this one's
        plainBitmap = null;
        framedPreview = null;
        framedPlain = null;
        heldNote = null;
        previewNote.setText(getString(R.string.preview_working));

        previews.execute(() -> {
            File dir = new File(getCacheDir(), "preview");
            if (!dir.isDirectory() && !dir.mkdirs()) {
                ui(() -> previewNote.setText(getString(R.string.preview_failed, "no cache dir")));
                return;
            }
            File jpeg = new File(dir, "frame.jpg");
            final String key = src.toString();
            File work = new File(dir, name);
            try {
                int r;
                if (res == 0) {
                    if (!key.equals(previewFileKey) || !work.isFile()) {
                        cleanDirExcept(dir, work.getName());   // the last frame's copy, not kept
                        copy(src, work);          // once a frame: the decode is kept after this
                        previewFileKey = key;
                        plainOf = null;
                    }
                    if (PictureLoader.isCr2(name)) {
                        r = MfilmNative.previewOpen(work.getAbsolutePath(), film, when, key);
                        if (r == 0) r = renderKept(film, stamp, jpeg);
                        if (r != 0) r = developOneWith(src, dir, jpeg, film, 0, stamp, 92, false,
                                when, null, layerShadows(), layerStyle(), layerAmount(), layerRange(),
                                layerSpread(), layerWarmth(), layerGrain(), layerExposure(),
                                layerContrast(), layerHighlights(), layerBlacks(), layerWhites(),
                                layerVibrance(), layerBw(), layerNoFilm());
                    } else {
                        r = previewPicture(key, work, name, jpeg, film, stamp, when);
                        if (r != 0) r = developOneWith(src, dir, jpeg, film, 0, stamp, 92, false,
                                when, null, layerShadows(), layerStyle(), layerAmount(), layerRange(),
                                layerSpread(), layerWarmth(), layerGrain(), layerExposure(),
                                layerContrast(), layerHighlights(), layerBlacks(), layerWhites(),
                                layerVibrance(), layerBw(), layerNoFilm());
                    }
                } else {
                    /* a bigger preview: a full develop at the chosen size, down to the preview's JPEG */
                    plainOf = null;
                    r = developOneWith(src, dir, jpeg, film, res, stamp, 92, false,
                            when, null, layerShadows(), layerStyle(), layerAmount(), layerRange(),
                            layerSpread(), layerWarmth(), layerGrain(), layerExposure(),
                            layerContrast(), layerHighlights(), layerBlacks(), layerWhites(),
                            layerVibrance(), layerBw(), layerNoFilm());
                }
                if (seq != previewSeq.get()) return;         // a newer frame or film won
                if (r != 0 || !jpeg.isFile()) {
                    final String err = MfilmNative.lastError();
                    ui(() -> previewNote.setText(getString(R.string.preview_failed,
                            err.isEmpty() ? "engine" : err)));
                    return;
                }
                Bitmap b = BitmapFactory.decodeFile(jpeg.getAbsolutePath());
                if (b == null) return;
                final Bitmap plain = plainFor(key, dir, stamp, res, when, at);
                final String note = count > 1
                        ? getString(R.string.preview_ready_tap, filmName, name, at + 1, count)
                        : getString(R.string.preview_ready, filmName, name);
                ui(() -> {
                    if (seq != previewSeq.get()) return;
                    previewBitmap = b;
                    plainBitmap = plain;
                    heldNote = note;
                    previewImage.setHolding(false);
                    renderFramed();
                    previewNote.setText(note);
                });
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                ui(() -> previewNote.setText(getString(R.string.preview_failed, msg)));
            }
        });
    }

    /* the preview's three layers: colour adjustments, the film, the bloom */
    private int layerShadows() { return showColor ? shadows : 0; }
    private int layerStyle() { return showBloom ? bloomStyle : 0; }
    private int layerAmount() { return showBloom ? bloomAmount : 0; }
    private int layerRange() { return showBloom ? bloomRange : 0; }
    private int layerSpread() { return showBloom ? bloomSpread : 0; }
    private int layerWarmth() { return showBloom ? bloomWarmth : 0; }
    private int layerGrain() { return showFilm ? grain : 100; }
    private int layerExposure() { return showColor ? exposure : 0; }
    private int layerContrast() { return showColor ? contrast : 0; }
    private int layerHighlights() { return showColor ? highlights : 0; }
    private int layerBlacks() { return showColor ? blacks : 0; }
    private int layerWhites() { return showColor ? whites : 0; }
    private int layerVibrance() { return showColor ? vibrance : 0; }
    private int layerBw() { return showColor ? bw : 0; }
    private int layerNoFilm() { return showFilm ? 0 : 1; }

    /** the kept frame with the knobs on screen: seconds of work, not a RAW read */
    private int renderKept(int film, boolean stamp, File jpeg) {
        return MfilmNative.previewRender(film, showFilm ? 1 : 0, layerShadows(), layerStyle(),
                layerAmount(), layerRange(), layerSpread(), layerWarmth(), layerGrain(),
                layerExposure(), layerContrast(), layerHighlights(), layerBlacks(), layerWhites(),
                layerVibrance(), layerBw(), stamp ? 1 : 0, jpeg.getAbsolutePath());
    }

    /** a picture's preview: its pixels go to the engine once, which keeps them */
    private int previewPicture(String key, File work, String name, File jpeg, int film,
                               boolean stamp, String when) throws IOException {
        if (MfilmNative.previewCached(key) == 0) {
            Bitmap b = PictureLoader.load(work, name);
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            b.recycle();
            if (MfilmNative.previewOpenImage(px, w, h, film, when, key) != 0) return -1;
        }
        return renderKept(film, stamp, jpeg);
    }

    /**
     * The original picture: the same frame with the film, the colour
     * adjustments and the bloom all taken off. It is rendered once per frame,
     * so a compare gesture only draws from two bitmaps.
     */
    private Bitmap plainFor(String key, File dir, boolean stamp, int res, String when, int at) {
        File out = new File(dir, res == 0 ? "plain.jpg" : "plain_hi.jpg");
        String tag = key + "|" + res + "|" + (stamp ? 1 : 0);
        if (!tag.equals(plainOf) || !out.isFile()) {
            int r;
            if (res == 0) {
                r = MfilmNative.previewRender(filmIndex < 0 ? 0 : filmIndex, 0,
                        0, 0, 0, 50, 50, 0, 100,
                        0, 0, 0, 0, 0, 0, 0,
                        stamp ? 1 : 0, out.getAbsolutePath());
            } else {
                try {
                    Uri src = picked.get(Math.floorMod(at, picked.size()));
                    r = developOneWith(src, dir, out, filmIndex < 0 ? 0 : filmIndex, res, stamp,
                            92, false, when, null,
                            0, 0, 0, 50, 50, 0, 100,
                            0, 0, 0, 0, 0, 0, 0, 1);
                } catch (Exception e) {
                    return null;
                }
            }
            if (r != 0) return null;
            plainOf = tag;
        }
        return BitmapFactory.decodeFile(out.getAbsolutePath());
    }

    /** the tones the preview came out with: 64 bins of luma, for the bar under it */
    private static int[] histogramOf(Bitmap b) {
        int[] bins = new int[64];
        int w = b.getWidth(), h = b.getHeight();
        if (w <= 0 || h <= 0) return bins;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int p : px) {
            int l = (((p >> 16) & 0xFF) * 77 + ((p >> 8) & 0xFF) * 150 + (p & 0xFF) * 29) >> 8;
            bins[Math.min(63, Math.max(0, l >> 2))]++;
        }
        return bins;
    }

    /* ---------------------------------------------------- straighten · crop */

    /**
     * The frame turned and cut to the crop, from the bitmaps already in hand:
     * dragging the angle costs a rotation, not a develop. The print gets the
     * same window, in Geometry.rewrite, once the engine has written it.
     */
    private void renderFramed() {
        if (previewBitmap == null) {
            previewImage.setBitmaps(null, null);
            return;
        }
        previewImage.setBitmaps(null, null);
        /* the last framed copies go; the frames themselves never do */
        if (framedPreview != null && framedPreview != previewBitmap) framedPreview.recycle();
        if (framedPlain != null && framedPlain != plainBitmap && framedPlain != framedPreview)
            framedPlain.recycle();
        if (Geometry.isSet(straighten, cropShape, cropZoom)) {
            framedPreview = Geometry.apply(previewBitmap, straighten, cropShape, cropZoom);
            framedPlain = plainBitmap == null ? null
                    : Geometry.apply(plainBitmap, straighten, cropShape, cropZoom);
        } else {
            framedPreview = previewBitmap;
            framedPlain = plainBitmap;
        }
        /* the same unsharp mask the print gets, on the preview */
        if (sharpen > 0) {
            Bitmap s = Finish.sharpen(framedPreview, sharpen);
            if (s != framedPreview) {
                if (framedPreview != previewBitmap) framedPreview.recycle();
                framedPreview = s;
            }
        }
        previewImage.setBitmaps(framedPreview, framedPlain);
        histogram.setVisibility(showHist ? View.VISIBLE : View.GONE);
        if (showHist && framedPreview != null) histogram.setBins(histogramOf(framedPreview));
    }

    /** the crop the phone is on, as the line under its title says */
    private String shapeName(int shape) {
        switch (shape) {
            case 1: return getString(R.string.shape_square);
            case 2: return getString(R.string.shape_portrait);
            case 3: return getString(R.string.shape_three_two);
            case 4: return getString(R.string.shape_wide);
            default: return getString(R.string.shape_whole);
        }
    }

    private String[] shapeNames() {
        String[] all = new String[Geometry.SHAPES];
        for (int i = 0; i < all.length; i++) all[i] = shapeName(i);
        return all;
    }

    private String frameText() {
        if (!Geometry.isSet(straighten, cropShape, cropZoom)) return getString(R.string.frame_none);
        StringBuilder sb = new StringBuilder();
        if (straighten != 0) sb.append(String.format(Locale.US, "%+.1f\u00B0", straighten / 10.0));
        if (cropShape > 0) {
            if (sb.length() > 0) sb.append(" \u00B7 ");
            sb.append(shapeName(cropShape));
        }
        if (cropZoom != 100) {
            if (sb.length() > 0) sb.append(" \u00B7 ");
            sb.append(getString(R.string.frame_zoom_line, cropZoom));
        }
        return sb.toString();
    }

    /** the angle or the zoom moved: the preview again, and what it is on the line */
    private void framePreview() {
        if (frameNote != null) frameNote.setText(frameText());
        renderFramed();
    }

    private void saveFrame() {
        prefs.edit().putInt("straighten", straighten).putInt("shape", cropShape)
                .putInt("zoom", cropZoom).apply();
        framePreview();
    }

    /**
     * Straighten and crop: all in the Tones tab. They cost no develop -- the
     * preview's bitmaps are rotated as the finger moves -- and DEVELOP cuts
     * the print with the same window.
     */
    private void buildFrame() {
        TextView title = new TextView(this);
        title.setText(getString(R.string.frame_title));
        title.setTextSize(11);
        title.setLetterSpacing(0.16f);
        title.setTextColor(0xFFDDBB90);
        title.setPadding(0, (int) dp(14), 0, 0);
        tonesBox.addView(title);

        frameNote = new TextView(this);
        frameNote.setTextSize(11);
        frameNote.setTextColor(0xFF9A7F6B);
        frameNote.setText(frameText());
        tonesBox.addView(frameNote);

        straightenRow = addSlider(tonesBox, getString(R.string.frame_straighten), -100, 100, 0,
                straighten, 1, true, v -> straighten = v, this::saveFrame);
        addChoice(tonesBox, getString(R.string.frame_crop), shapeNames(), cropShape,
                v -> cropShape = v, this::saveFrame);
        zoomRow = addSlider(tonesBox, getString(R.string.frame_zoom), 100, 200, 100,
                cropZoom, 0, true, v -> cropZoom = v, this::saveFrame);
    }

    /** the next picked frame, for the preview: a roll, one film at a time */
    private void nextPreview() {
        if (picked.size() < 2) return;
        previewIndex = Math.floorMod(previewIndex + 1, picked.size());
        refreshPreview();
    }

    /**
     * One frame through the engine: a CR2 as it comes, and anything else as
     * the picture inside it (an image, or the JPEG a RAW of another make
     * carries). Leaves the finished JPEG at jpeg and says where the engine
     * went wrong, if it did.
     */
    private int developOne(Uri src, File dir, File jpeg, int film, int size, boolean stamp,
                           int quality, boolean png, String when, MfilmNative.Progress progress)
            throws IOException {
        return developOneWith(src, dir, jpeg, film, size, stamp, quality, png, when, progress,
                shadows, bloomStyle, bloomAmount, bloomRange, bloomSpread, bloomWarmth, grain,
                exposure, contrast, highlights, blacks, whites, vibrance, bw, 0);
    }

    private int developOneWith(Uri src, File dir, File jpeg, int film, int size, boolean stamp,
                               int quality, boolean png, String when, MfilmNative.Progress progress,
                               int sh, int st, int amt, int rng, int spr, int wrm, int gr,
                               int ex, int con, int hi, int bl, int wh, int vib, int bwv,
                               int noFilm) throws IOException {
        String name = displayName(src);
        File work = new File(dir, name);
        try {
            copy(src, work);
            if (PictureLoader.isCr2(name)) {
                return MfilmNative.develop(work.getAbsolutePath(), jpeg.getAbsolutePath(), film, size,
                        stamp ? 1 : 0, sh, st, amt, rng, spr, wrm, gr,
                        ex, con, hi, bl, wh, vib, bwv, noFilm,
                        quality, png ? 1 : 0, when, progress);
            }
            Bitmap b = PictureLoader.load(work, name);
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            b.recycle();
            return MfilmNative.developImage(px, w, h, jpeg.getAbsolutePath(), film, size,
                    stamp ? 1 : 0, sh, st, amt, rng, spr, wrm, gr,
                    ex, con, hi, bl, wh, vib, bwv, noFilm,
                    quality, png ? 1 : 0, when, progress);
        } finally {
            work.delete();
        }
    }

    /* -------------------------------------------------------------- the knobs */

    /** the five tabs, and which one is open */
    private void buildTabs() {
        panels = new LinearLayout[]{panelTones, panelFilms, panelBloom, panelPreview, panelSettings};
        String[] names = {getString(R.string.tab_tones), getString(R.string.tab_films),
                getString(R.string.tab_bloom), getString(R.string.tab_preview),
                getString(R.string.tab_settings)};
        tabViews = new TextView[names.length];
        mainTabs.removeAllViews();
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setTextSize(10);
            t.setLetterSpacing(0.12f);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, (int) dp(9), 0, (int) dp(9));
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            t.setOnClickListener(v -> selectTab(idx));
            mainTabs.addView(t);
            tabViews[i] = t;
        }
        selectTab(0);
    }

    private void selectTab(int idx) {
        currentTab = idx;
        for (int i = 0; i < panels.length; i++) {
            panels[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            tabViews[i].setTextColor(i == idx ? 0xFFE0A33E : 0xFF9A7F6B);
            tabViews[i].setTypeface(null, i == idx ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(8));
            bg.setColor(i == idx ? 0xFF2A1A16 : 0x00000000);
            tabViews[i].setBackground(bg);
        }
    }

    /**
     * Shadows and the picture's own tone, before the film: exposure, contrast,
     * highlights, blacks, whites, vibrance and black-and-white. Each slider has
     * a number box and a reset button, and a double tap puts it back.
     */
    private void buildTones() {
        tonesBox.removeAllViews();
        allSliders.clear();
        toneSliders.clear();
        buildPresets();

        exposureRow = addSlider(tonesBox, getString(R.string.tone_exposure), -100, 100, 0,
                exposure, v -> exposure = v);
        toneSliders.add(exposureRow);
        contrastRow = addSlider(tonesBox, getString(R.string.tone_contrast), -100, 100, 0,
                contrast, v -> contrast = v);
        toneSliders.add(contrastRow);
        highlightsRow = addSlider(tonesBox, getString(R.string.tone_highlights), -100, 100, 0,
                highlights, v -> highlights = v);
        toneSliders.add(highlightsRow);
        blacksRow = addSlider(tonesBox, getString(R.string.tone_blacks), -100, 100, 0,
                blacks, v -> blacks = v);
        toneSliders.add(blacksRow);
        whitesRow = addSlider(tonesBox, getString(R.string.tone_whites), -100, 100, 0,
                whites, v -> whites = v);
        toneSliders.add(whitesRow);
        vibranceRow = addSlider(tonesBox, getString(R.string.tone_vibrance), -100, 100, 0,
                vibrance, v -> vibrance = v);
        toneSliders.add(vibranceRow);
        bwRow = addSlider(tonesBox, getString(R.string.tone_bw), 0, 100, 0,
                bw, v -> bw = v);
        toneSliders.add(bwRow);
        shadowsRow = addSlider(tonesBox, getString(R.string.shadow), 0, 100, 0,
                shadows, v -> shadows = v);
        toneSliders.add(shadowsRow);

        buildFrame();
    }

    /** the BLOOM tab: the glow, the stock's grain, the sharpening and the JPEG's quality */
    private void buildBloom() {
        bloomBox.removeAllViews();
        styleSpinner = addChoice(bloomBox, getString(R.string.bloom_style),
                new String[]{ getString(R.string.bloom_off), getString(R.string.bloom_bloom),
                        getString(R.string.bloom_diffusion), getString(R.string.bloom_halation),
                        getString(R.string.bloom_motion), getString(R.string.bloom_streak) },
                bloomStyle, v -> { bloomStyle = v; showGlowShape(); });
        amountRow = addSlider(bloomBox, getString(R.string.bloom_amount), 0, 100, 50,
                bloomAmount, v -> bloomAmount = v);
        rangeRow = addSlider(bloomBox, getString(R.string.bloom_range), 0, 100, 50,
                bloomRange, v -> bloomRange = v);
        spreadRow = addSlider(bloomBox, getString(R.string.bloom_spread), 0, 100, 50,
                bloomSpread, v -> bloomSpread = v);
        warmthRow = addSlider(bloomBox, getString(R.string.bloom_warmth), -100, 100, 0,
                bloomWarmth, v -> bloomWarmth = v);
        directionRow = addSlider(bloomBox, getString(R.string.bloom_direction), -180, 180, 0,
                bloomDirection, v -> bloomDirection = v);
        softnessRow = addSlider(bloomBox, getString(R.string.bloom_softness), 0, 100, 50,
                bloomSoftness, v -> bloomSoftness = v);
        showGlowShape();
        grainRow = addSlider(bloomBox, getString(R.string.grain), 0, 200, 100,
                grain, v -> grain = v);
        sharpenRow = addSlider(bloomBox, getString(R.string.sharpen), 0, 100, 0,
                sharpen, v -> sharpen = v);
        /* the JPEG's quality changes only what is written, not the preview */
        qualityRow = addSlider(bloomBox, getString(R.string.quality), 40, 100, 92,
                quality, v -> quality = v, this::saveKnobs);
    }

    /** Direction and Softness belong to motion and streak only, as in Lightroom */
    private void showGlowShape() {
        if (directionRow == null) return;
        int vis = bloomStyle == 4 || bloomStyle == 5 ? View.VISIBLE : View.GONE;
        directionRow.row.setVisibility(vis);
        softnessRow.row.setVisibility(vis);
    }

    /** the PREVIEW tab: how to compare, which layers to show, and how big */
    private void buildPreviewSettings() {
        previewBox.removeAllViews();

        TextView compareTitle = new TextView(this);
        compareTitle.setText(getString(R.string.compare_title));
        compareTitle.setTextSize(11);
        compareTitle.setLetterSpacing(0.16f);
        compareTitle.setTextColor(0xFFDDBB90);
        compareTitle.setPadding(0, (int) dp(4), 0, (int) dp(6));
        previewBox.addView(compareTitle);

        String[] labels = { getString(R.string.compare_hold),
                "\u21C6  " + getString(R.string.compare_slide),
                "\u21C5  " + getString(R.string.compare_top) };
        compareButtons = new TextView[labels.length];
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView b = new TextView(this);
            b.setText(labels[i]);
            b.setTextSize(11);
            b.setGravity(Gravity.CENTER);
            b.setPadding((int) dp(6), (int) dp(10), (int) dp(6), (int) dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.rightMargin = i < labels.length - 1 ? (int) dp(6) : 0;
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                compareMode = idx;
                prefs.edit().putInt("compareMode", idx).apply();
                previewImage.setMode(idx);
                updateCompareButtons();
            });
            row.addView(b);
            compareButtons[i] = b;
        }
        previewBox.addView(row);
        updateCompareButtons();

        addCheck(previewBox, getString(R.string.show_color), showColor, (b, on) -> {
            showColor = on;
            prefs.edit().putBoolean("showColor", on).apply();
            refreshPreview();
        });
        addCheck(previewBox, getString(R.string.show_film), showFilm, (b, on) -> {
            showFilm = on;
            prefs.edit().putBoolean("showFilm", on).apply();
            refreshPreview();
        });
        addCheck(previewBox, getString(R.string.show_bloom), showBloom, (b, on) -> {
            showBloom = on;
            prefs.edit().putBoolean("showBloom", on).apply();
            refreshPreview();
        });

        TextView resTitle = new TextView(this);
        resTitle.setText(getString(R.string.preview_resolution));
        resTitle.setTextSize(11);
        resTitle.setLetterSpacing(0.08f);
        resTitle.setTextColor(0xFFDDBB90);
        resTitle.setPadding(0, (int) dp(12), 0, (int) dp(2));
        previewBox.addView(resTitle);

        Spinner resSpinner = new Spinner(this);
        ArrayAdapter<String> ra = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{ getString(R.string.prev_res_default),
                        getString(R.string.prev_res_medium),
                        getString(R.string.prev_res_large),
                        getString(R.string.prev_res_full) });
        ra.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        resSpinner.setAdapter(ra);
        resSpinner.setSelection(previewRes);
        resSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                if (pos == previewRes) return;
                previewRes = pos;
                prefs.edit().putInt("previewRes", pos).apply();
                refreshPreview();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        previewBox.addView(resSpinner);

        addCheck(previewBox, getString(R.string.show_histogram), showHist, (b, on) -> {
            showHist = on;
            prefs.edit().putBoolean("showHist", on).apply();
            histogram.setVisibility(on ? View.VISIBLE : View.GONE);
            if (on && framedPreview != null) histogram.setBins(histogramOf(framedPreview));
        });
        addCheck(previewBox, getString(R.string.pinch_zoom), zoomEnabled, (b, on) -> {
            zoomEnabled = on;
            prefs.edit().putBoolean("zoomEnabled", on).apply();
            previewImage.setZoomEnabled(on);
        });
    }

    private void updateCompareButtons() {
        if (compareButtons == null) return;
        for (int i = 0; i < compareButtons.length; i++) {
            TextView b = compareButtons[i];
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(10));
            if (i == compareMode) {
                bg.setColor(0xFFE0A33E);
                b.setTextColor(0xFF120B0A);
                b.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                bg.setColor(0x00000000);
                bg.setStroke(Math.max(1, (int) dp(1)), 0x99DDBB90);
                b.setTextColor(0xFFF1DFC0);
                b.setTypeface(null, android.graphics.Typeface.NORMAL);
            }
            b.setBackground(bg);
        }
    }

    private void addCheck(LinearLayout parent, String text, boolean checked,
                          CompoundButton.OnCheckedChangeListener l) {
        CheckBox c = new CheckBox(this);
        c.setText(text);
        c.setTextSize(12);
        c.setTextColor(0xFFF1DFC0);
        c.setChecked(checked);
        c.setPadding(0, (int) dp(8), 0, (int) dp(8));
        c.setOnCheckedChangeListener(l);
        parent.addView(c);
    }

    /** the full-screen preview: the same picture with pinch zoom, on black */
    private void showFullscreen() {
        if (framedPreview == null || framedPreview.isRecycled()) {
            toast(getString(R.string.fullscreen_empty));
            return;
        }
        final Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        PreviewView pv = new PreviewView(this);
        pv.setZoomEnabled(true);
        pv.setMode(compareMode);
        pv.setBitmaps(framedPreview, framedPlain);
        root.addView(pv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView close = new TextView(this);
        close.setText("\u2715  " + getString(R.string.close));
        close.setTextColor(0xFFF1DFC0);
        close.setTextSize(12);
        close.setPadding((int) dp(14), (int) dp(10), (int) dp(14), (int) dp(10));
        GradientDrawable cbg = new GradientDrawable();
        cbg.setCornerRadius(dp(18));
        cbg.setColor(0xCC1E1210);
        cbg.setStroke(Math.max(1, (int) dp(1)), 0xFFE0A33E);
        close.setBackground(cbg);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.RIGHT);
        clp.setMargins(0, (int) dp(28), (int) dp(16), 0);
        close.setOnClickListener(v -> dlg.dismiss());
        root.addView(close, clp);
        dlg.setContentView(root);
        dlg.show();
    }

    /** one slider row: a label, a number box, a reset button and the bar */
    private final class SliderRow {
        final int min, max, def, decimals;
        final boolean live;
        final IntConsumer set;
        final Runnable after;
        final LinearLayout row;
        final EditText input;
        final SeekBar bar;
        int value;
        boolean syncing;

        SliderRow(String label, int min, int max, int def, int value, int decimals, boolean live,
                  IntConsumer set, Runnable after) {
            this.min = min;
            this.max = max;
            this.def = def;
            this.decimals = decimals;
            this.live = live;
            this.set = set;
            this.after = after;
            this.value = value;

            row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, (int) dp(7), 0, 0);

            LinearLayout top = new LinearLayout(MainActivity.this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView head = new TextView(MainActivity.this);
            head.setText(label);
            head.setTextSize(11);
            head.setLetterSpacing(0.06f);
            head.setTextColor(0xFFDDBB90);
            head.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            top.addView(head);

            input = new EditText(MainActivity.this);
            input.setText(text(value));
            input.setTextSize(12);
            input.setTextColor(0xFFF1DFC0);
            input.setGravity(Gravity.CENTER);
            input.setSingleLine(true);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE);
            input.setInputType(InputType.TYPE_CLASS_NUMBER
                    | (decimals > 0 ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0)
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
            input.setBackgroundResource(R.drawable.bg_field);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                    (int) dp(64), (int) dp(34));
            ip.leftMargin = (int) dp(6);
            input.setLayoutParams(ip);
            input.setPadding(0, 0, 0, 0);
            top.addView(input);

            TextView reset = new TextView(MainActivity.this);
            reset.setText("\u21BA");
            reset.setTextSize(17);
            reset.setTextColor(0xFFE0A33E);
            reset.setPadding((int) dp(10), (int) dp(4), (int) dp(4), (int) dp(4));
            reset.setContentDescription(getString(R.string.reset_slider) + " " + label);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.leftMargin = (int) dp(2);
            reset.setLayoutParams(rp);
            reset.setOnClickListener(v -> resetRow());
            top.addView(reset);
            row.addView(top);

            bar = new SeekBar(MainActivity.this);
            bar.setMax(max - min);
            bar.setProgress(value - min);
            bar.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    int v = p + SliderRow.this.min;
                    SliderRow.this.value = v;
                    set.accept(v);
                    if (!syncing) input.setText(text(v));
                    if (fromUser && live && !applyingPreset) after.run();
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) {
                    if (applyingPreset) return;
                    if (!live) after.run();
                }
            });
            final GestureDetector taps = new GestureDetector(MainActivity.this,
                    new GestureDetector.SimpleOnGestureListener() {
                        @Override public boolean onDoubleTap(MotionEvent e) {
                            resetRow();
                            return true;
                        }
                    });
            bar.setOnTouchListener((v, e) -> {
                taps.onTouchEvent(e);
                return false;
            });
            input.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    applyInput();
                    input.clearFocus();
                    return true;
                }
                return false;
            });
            input.setOnFocusChangeListener((v, has) -> {
                if (!has) applyInput();
            });
            row.addView(bar);
        }

        String text(int v) {
            return decimals > 0 ? String.format(Locale.US, "%.1f", v / 10.0)
                    : String.valueOf(v);
        }

        void setTo(int v) {
            v = clamp(v, min, max);
            syncing = true;
            bar.setProgress(v - min);
            syncing = false;
            value = v;
            set.accept(v);
            input.setText(text(v));
        }

        void resetRow() {
            boolean changed = value != def;
            setTo(def);
            if (changed && !applyingPreset) after.run();
        }

        void applyInput() {
            String t = input.getText().toString().trim().replace(',', '.');
            if (t.isEmpty() || t.equals("-") || t.equals(".") || t.equals("-.")) {
                input.setText(text(value));
                return;
            }
            try {
                double d = Double.parseDouble(t);
                int v = clamp((int) Math.round(d * (decimals > 0 ? 10 : 1)), min, max);
                if (v != value) {
                    setTo(v);
                    if (!applyingPreset) after.run();
                } else {
                    input.setText(text(value));
                }
            } catch (NumberFormatException e) {
                input.setText(text(value));
            }
        }
    }

    private SliderRow addSlider(LinearLayout parent, String label, int min, int max, int def,
                                int value, IntConsumer set) {
        return addSlider(parent, label, min, max, def, value, 0, false, set, this::knobsChanged);
    }

    private SliderRow addSlider(LinearLayout parent, String label, int min, int max, int def,
                                int value, IntConsumer set, Runnable after) {
        return addSlider(parent, label, min, max, def, value, 0, false, set, after);
    }

    private SliderRow addSlider(LinearLayout parent, String label, int min, int max, int def,
                                int value, int decimals, boolean live, IntConsumer set, Runnable after) {
        SliderRow r = new SliderRow(label, min, max, def, value, decimals, live, set, after);
        parent.addView(r.row);
        allSliders.add(r);
        return r;
    }

    private void resetToneSliders() {
        for (SliderRow r : toneSliders) r.setTo(r.def);
        knobsChanged();
    }

    /** the knobs moved: kept, and the frame developed again at the new values */
    private void knobsChanged() {
        saveKnobs();
        refreshPreview();
    }

    /** the glow's style: a spinner, as the darkroom's own pages have */
    private Spinner addChoice(LinearLayout parent, String label, String[] choices, int value,
                              IntConsumer set) {
        return addChoice(parent, label, choices, value, set, this::knobsChanged);
    }

    private Spinner addChoice(LinearLayout parent, String label, String[] choices, final int value,
                              IntConsumer set, Runnable after) {
        final int[] current = {value};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) dp(7), 0, 0);
        TextView head = new TextView(this);
        head.setTextSize(11);
        head.setLetterSpacing(0.06f);
        head.setTextColor(0xFFDDBB90);
        head.setText(label);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(a);
        sp.setSelection(value);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View v, int pos, long id) {
                set.accept(pos);
                if (applyingPreset) return;
                if (pos != current[0]) after.run();
                current[0] = pos;
            }

            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        row.addView(head);
        row.addView(sp);
        parent.addView(row);
        return sp;
    }

    /* -------------------------------------------------------------- presets */

    /** one darkroom kept by name: the film, every knob, the size and the stamp */
    private static final class Preset {
        String name = "", film = "";
        int shadows, style, amount = 50, range = 50, spread = 50, warmth;
        int direction, softness = 50;
        int grain = 100, sharpen;
        int exposure, contrast, highlights, blacks, whites, vibrance, bw;
        int size = 1;
        boolean stamp;

        String line() {
            return name + '\t' + film + '\t' + shadows + '\t' + style + '\t' + amount + '\t'
                    + range + '\t' + spread + '\t' + warmth + '\t' + size + '\t' + (stamp ? 1 : 0)
                    + '\t' + grain + '\t' + sharpen + '\t' + exposure + '\t' + contrast + '\t'
                    + highlights + '\t' + blacks + '\t' + whites + '\t' + vibrance + '\t' + bw
                    + '\t' + direction + '\t' + softness;
        }

        static Preset parse(String line) {
            String[] p = line.split("\t", -1);
            if (p.length < 10) return null;
            Preset s = new Preset();
            try {
                s.name = p[0];
                s.film = p[1];
                s.shadows = Integer.parseInt(p[2]);
                s.style = Integer.parseInt(p[3]);
                s.amount = Integer.parseInt(p[4]);
                s.range = Integer.parseInt(p[5]);
                s.spread = Integer.parseInt(p[6]);
                s.warmth = Integer.parseInt(p[7]);
                s.size = Integer.parseInt(p[8]);
                s.stamp = "1".equals(p[9]);
                /* 1.2.10's two knobs: a name kept before them is the stock's own grain */
                if (p.length >= 12) {
                    s.grain = Integer.parseInt(p[10]);
                    s.sharpen = Integer.parseInt(p[11]);
                }
                /* 1.2.12's tone knobs: a name kept before them is the frame as it is */
                if (p.length >= 19) {
                    s.exposure = Integer.parseInt(p[12]);
                    s.contrast = Integer.parseInt(p[13]);
                    s.highlights = Integer.parseInt(p[14]);
                    s.blacks = Integer.parseInt(p[15]);
                    s.whites = Integer.parseInt(p[16]);
                    s.vibrance = Integer.parseInt(p[17]);
                    s.bw = Integer.parseInt(p[18]);
                }
                /* 1.2.17's motion and streak shape: a name kept before them is Lightroom's default */
                if (p.length >= 21) {
                    s.direction = Integer.parseInt(p[19]);
                    s.softness = Integer.parseInt(p[20]);
                }
            } catch (NumberFormatException e) {
                return null;
            }
            return s.name.isEmpty() ? null : s;
        }
    }

    /**
     * The darkrooms kept by name sit above the sliders: a tap puts the film,
     * every knob, the size and the stamp back where they were, and a long
     * press forgets the name.
     */
    private void buildPresets() {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, 0, 0, (int) dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(getString(R.string.presets_title));
        title.setTextSize(11);
        title.setLetterSpacing(0.16f);
        title.setTextColor(0xFFDDBB90);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(title);

        Button save = new Button(this);
        save.setText(getString(R.string.preset_save));
        save.setTextSize(11);
        save.setOnClickListener(v -> askPresetName());
        head.addView(save);
        block.addView(head);

        presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(presetRow);
        block.addView(scroll);

        tonesBox.addView(block);
        fillPresetRow();
    }

    private void fillPresetRow() {
        if (presetRow == null) return;
        presetRow.removeAllViews();
        if (presets.isEmpty()) {
            TextView hint = new TextView(this);
            hint.setText(getString(R.string.preset_none));
            hint.setTextSize(11);
            hint.setTextColor(0xFF9A7F6B);
            hint.setPadding(0, (int) dp(2), 0, (int) dp(2));
            presetRow.addView(hint);
            return;
        }
        for (Preset p : presets) {
            TextView chip = new TextView(this);
            chip.setText(p.name);
            chip.setTextSize(11);
            chip.setTextColor(0xFFF1DFC0);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(0x00000000);
            bg.setStroke(Math.max(1, (int) dp(1)), 0x66DDBB90);
            chip.setBackground(bg);
            chip.setPadding((int) dp(11), (int) dp(5), (int) dp(11), (int) dp(5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) dp(6);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> applyPreset(p));
            chip.setOnLongClickListener(v -> {
                confirmDelete(p);
                return true;
            });
            presetRow.addView(chip);
        }
    }

    private void askPresetName() {
        if (filmIndex < 0) {
            toast(getString(R.string.choose_first));
            return;
        }
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(getString(R.string.preset_hint));
        input.setText(films[filmIndex].name);
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this)
                .setTitle(R.string.preset_save)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = getString(R.string.preset_unnamed);
                    if (name.length() > 28) name = name.substring(0, 28);
                    storePreset(name);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void storePreset(String name) {
        Preset p = new Preset();
        p.name = name;
        p.film = films[filmIndex].key;
        p.shadows = shadows;
        p.style = bloomStyle;
        p.amount = bloomAmount;
        p.range = bloomRange;
        p.spread = bloomSpread;
        p.warmth = bloomWarmth;
        p.direction = bloomDirection;
        p.softness = bloomSoftness;
        p.grain = grain;
        p.sharpen = sharpen;
        p.exposure = exposure;
        p.contrast = contrast;
        p.highlights = highlights;
        p.blacks = blacks;
        p.whites = whites;
        p.vibrance = vibrance;
        p.bw = bw;
        p.size = sizeSpinner.getSelectedItemPosition();
        p.stamp = stampSwitch.isChecked();
        for (int i = presets.size() - 1; i >= 0; i--) {
            if (presets.get(i).name.equalsIgnoreCase(name)) presets.remove(i);
        }
        presets.add(p);
        savePresets();
        fillPresetRow();
        toast(getString(R.string.preset_saved, name));
    }

    private void confirmDelete(Preset p) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.preset_delete, p.name))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    presets.remove(p);
                    savePresets();
                    fillPresetRow();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** everything the name kept, back on the shelf and on the sliders */
    private void applyPreset(Preset p) {
        applyingPreset = true;
        try {
            int idx = indexOfKey(p.film);
            if (idx >= 0) {
                filmIndex = idx;
                String recentTab = getString(R.string.recent_tab);
                if (!films[idx].group.isEmpty() && !recentTab.equalsIgnoreCase(currentGroup)
                        && !FAVOURITES.equals(currentGroup)) {
                    currentGroup = films[idx].group;
                }
                prefs.edit().putString("film", films[idx].key).apply();
                noteRecent(films[idx].key);
                buildShelf();
            }
            shadowsRow.setTo(clamp(p.shadows, 0, 100));
            exposureRow.setTo(clamp(p.exposure, -100, 100));
            contrastRow.setTo(clamp(p.contrast, -100, 100));
            highlightsRow.setTo(clamp(p.highlights, -100, 100));
            blacksRow.setTo(clamp(p.blacks, -100, 100));
            whitesRow.setTo(clamp(p.whites, -100, 100));
            vibranceRow.setTo(clamp(p.vibrance, -100, 100));
            bwRow.setTo(clamp(p.bw, 0, 100));
            amountRow.setTo(clamp(p.amount, 0, 100));
            rangeRow.setTo(clamp(p.range, 0, 100));
            spreadRow.setTo(clamp(p.spread, 0, 100));
            warmthRow.setTo(clamp(p.warmth, -100, 100));
            directionRow.setTo(clamp(p.direction, -180, 180));
            softnessRow.setTo(clamp(p.softness, 0, 100));
            grainRow.setTo(clamp(p.grain, 0, 200));
            sharpenRow.setTo(clamp(p.sharpen, 0, 100));
            styleSpinner.setSelection(clamp(p.style, 0, 5));
            sizeSpinner.setSelection(clamp(p.size, 0, 2));
            stampSwitch.setChecked(p.stamp);
        } finally {
            applyingPreset = false;
        }
        saveKnobs();
        prefs.edit().putInt("size", sizeSpinner.getSelectedItemPosition())
                .putBoolean("stamp", stampSwitch.isChecked()).apply();
        refreshPreview();
        toast(getString(R.string.preset_applied, p.name));
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private void loadPresets() {
        presets.clear();
        String saved = prefs.getString("presets", "");
        if (saved != null) {
            for (String line : saved.split("\n")) {
                if (line.isEmpty()) continue;
                Preset p = Preset.parse(line);
                if (p != null) presets.add(p);
            }
        }
    }

    private void savePresets() {
        StringBuilder sb = new StringBuilder();
        for (Preset p : presets) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(p.line());
        }
        prefs.edit().putString("presets", sb.toString()).apply();
    }

    /* -------------------------------------------------------------- picking */

    private void pickRaws() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, PICK_RAWS);
    }

    /**
     * The phone's gallery (Photos, Gallery). The file picker the RAW button
     * opens never lists them, because a gallery app is not a file provider:
     * this is the system photo picker (Android 13+), or the image chooser on
     * older phones.
     */
    private void pickGallery() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                Intent i = new Intent(MediaStore.ACTION_PICK_IMAGES);
                i.setType("image/*");
                i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, MediaStore.getPickImagesMaxLimit());
                startActivityForResult(i, PICK_GALLERY);
                return;
            }
        } catch (Exception ignored) {
            // fall through to the chooser
        }
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(Intent.createChooser(i, getString(R.string.pick_gallery)), PICK_GALLERY);
        } catch (Exception e) {
            toast(getString(R.string.no_gallery));
        }
    }

    /** The folder holding ROLL_NNN.TXT; the roll screen finds the frames in it. */
    private void pickRollFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        try {
            startActivityForResult(i, PICK_ROLL_FOLDER);
        } catch (Exception e) {
            toast(getString(R.string.no_gallery));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == PICK_RAWS || requestCode == PICK_GALLERY) {
            picked.clear();
            exportSel.clear();
            thumbCache.clear();
            previewIndex = 0;
            rollFolder = null;                 // frames picked one by one are no roll
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    Uri u = data.getClipData().getItemAt(i).getUri();
                    grant(u);
                    picked.add(u);
                    exportSel.add(u);
                }
            } else if (data.getData() != null) {
                grant(data.getData());
                picked.add(data.getData());
                exportSel.add(data.getData());
            }
            updateFiles();
            refreshPreview();
        } else if (requestCode == PICK_ROLL_FOLDER && data.getData() != null) {
            Uri tree = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // some providers hand out one-off grants only
            }
            Intent roll = new Intent(this, RollActivity.class);
            roll.putExtra(RollActivity.EXTRA_TREE, tree.toString());
            startActivityForResult(roll, ROLL_FRAMES);
        } else if (requestCode == ROLL_FRAMES) {
            applyRoll(data);
        }
    }

    /** The frames the roll screen handed back, with the roll's own film. */
    private void applyRoll(Intent data) {
        ArrayList<String> uris = data.getStringArrayListExtra(RollActivity.EXTRA_FRAMES);
        if (uris == null || uris.isEmpty()) return;
        String key = data.getStringExtra(RollActivity.EXTRA_FILM);
        String roll = data.getStringExtra(RollActivity.EXTRA_ROLL);
        rollFolder = folderFor(roll);          // its prints go in the roll's own folder
        picked.clear();
        exportSel.clear();
        previewIndex = 0;
        for (String s : uris) {
            Uri u = Uri.parse(s);
            grant(u);
            picked.add(u);
            exportSel.add(u);
        }
        int idx = indexOfKey(key);
        if (idx >= 0) {
            filmIndex = idx;
            if (!films[idx].group.isEmpty()) currentGroup = films[idx].group;
            prefs.edit().putString("film", films[idx].key).apply();
        }
        buildShelf();
        updateFiles();
        refreshPreview();
        log(getString(R.string.roll_added, roll == null ? "" : roll, picked.size()));
    }

    /** keeps the read permission across the session */
    private void grant(Uri u) {
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // some providers hand out one-off grants only
        }
    }

    private void updateFiles() {
        filesView.setText(getResources().getQuantityString(R.plurals.frames, picked.size(), picked.size()));
        exportSel.retainAll(picked);
        int toe = 0;
        for (Uri u : picked) if (exportSel.contains(u)) toe++;
        if (exportCountView != null) {
            exportCountView.setText(picked.isEmpty() ? ""
                    : getString(R.string.export_count, toe, picked.size()));
        }
        developButton.setEnabled(!busy && toe > 0 && filmIndex >= 0);
        saveFrames();
    }

    /* ------------------------------------------------------------ developing */

    private void developAll() {
        if (picked.isEmpty()) {
            toast(getString(R.string.choose_first));
            return;
        }
        if (filmIndex < 0) {
            toast(getString(R.string.choose_first));
            return;
        }
        final List<Uri> raws = new ArrayList<>();
        for (Uri u : picked) if (exportSel.contains(u)) raws.add(u);
        if (raws.isEmpty()) {
            toast(getString(R.string.export_none));
            return;
        }
        final int film = filmIndex;
        final int size = sizeSpinner.getSelectedItemPosition() + 1;      // FOS_SIZE_M, _L, _XL
        final boolean stamp = stampSwitch.isChecked();
        final int turn = straighten, shape = cropShape, zoom = cropZoom;
        final int q = quality;
        final boolean png = lossless;
        final String filmName = films[film].name;
        final String filmKey = films[film].key;
        final String folder = rollFolder;

        previewSeq.incrementAndGet();     // a preview in flight must not fight for the frame
        cancelled = false;
        dupAll = null;
        keepAwake(getString(R.string.keep_awake_start, raws.size()), true);
        setBusy(true);
        stopButton.setVisibility(View.VISIBLE);
        stopButton.setEnabled(true);
        progressBar.setProgress(0);
        log(getString(R.string.developing, raws.size(), films[film].label()));

        new Thread(() -> {
            MfilmNative.previewClose();       // the kept frame gives its memory to the batch
            previewFileKey = null;
            File work = new File(getCacheDir(), "raw");
            if (!work.isDirectory() && !work.mkdirs()) {
                ui(() -> {
                    log(getString(R.string.engine_failed, "no cache dir"));
                    setBusy(false);
                });
                return;
            }
            cleanDirExcept(work, "");
            int ok = 0, failed = 0, skipped = 0;
            final List<String[]> rows = new ArrayList<>();      // what the manifest records
            final long t0 = System.currentTimeMillis();
            for (int i = 0; i < raws.size(); i++) {
                if (cancelled) break;
                final int n = i + 1;
                Uri uri = raws.get(i);
                String name = displayName(uri);
                String base = name.replaceAll("\\.[^.]*$", "");
                String when = when(lastModified(uri));
                try {
                    File jpeg = new File(work, base + (png ? ".png" : ".jpg"));
                    ui(() -> statusView.setText(getString(R.string.working, n, raws.size(), name)));
                    keepAwake(getString(R.string.keep_awake_frame, n, raws.size(), name), false);
                    long s0 = System.currentTimeMillis();
                    int r = developOne(uri, work, jpeg, film, size, stamp, q, png, when,
                            p -> runOnUiThread(() -> progressBar.setProgress(p / 10)));
                    if (cancelled) {
                        jpeg.delete();
                        break;
                    }
                    if (r != 0) {
                        failed++;
                        final String err = MfilmNative.lastError();
                        ui(() -> log("\u2717 " + name + ": " + err));
                        jpeg.delete();
                        continue;
                    }
                    /* the print the preview showed: turned and cut the same way */
                    if (Geometry.isSet(turn, shape, zoom)) Geometry.rewrite(jpeg, turn, shape, zoom, png);
                    /* the print sharpened last, on the window it came out at */
                    if (sharpen > 0) Finish.rewrite(jpeg, sharpen, png);
                    /* a print already exported: ask what to do with it */
                    String ext = png ? ".png" : ".jpg";
                    String fileName = "MFILM_" + stampFile(when) + "_" + filmKey + "_" + base + ext;
                    String relative = Environment.DIRECTORY_PICTURES + "/M-Film"
                            + (folder == null ? "" : "/" + folder);
                    Uri collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                    Uri existing = findFile(getContentResolver(), collection, relative, fileName);
                    Uri replaceUri = null;
                    String saveName = fileName;
                    if (existing != null) {
                        DupAnswer ans = dupAll != null ? new DupAnswer(dupAll, true)
                                : askDuplicate(fileName, relative);
                        if (ans.all) dupAll = ans.choice;
                        if (ans.choice == Dup.CANCEL) {
                            cancelled = true;
                            jpeg.delete();
                            ui(() -> log(getString(R.string.stopped_by_user)));
                            break;
                        } else if (ans.choice == Dup.SKIP) {
                            skipped++;
                            jpeg.delete();
                            final String sn = name;
                            ui(() -> log("\u2013 " + sn + ": " + getString(R.string.dup_skipped)));
                            continue;
                        } else if (ans.choice == Dup.REPLACE) {
                            replaceUri = existing;
                        } else if (ans.choice == Dup.KEEP) {
                            for (int k = 1; ; k++) {
                                String alt = "MFILM_" + stampFile(when) + "_" + filmKey + "_"
                                        + base + "(" + k + ")" + ext;
                                if (findFile(getContentResolver(), collection, relative, alt) == null) {
                                    saveName = alt;
                                    break;
                                }
                            }
                        }
                    }
                    long ms = System.currentTimeMillis() - s0;
                    String out = save(jpeg, saveName, folder, png ? "image/png" : "image/jpeg", replaceUri);
                    jpeg.delete();
                    ok++;
                    rows.add(new String[]{name, out, filmKey, String.valueOf(shadows),
                            String.valueOf(bloomStyle), String.valueOf(bloomAmount),
                            String.valueOf(bloomRange), String.valueOf(bloomSpread),
                            String.valueOf(bloomWarmth), String.valueOf(grain), String.valueOf(sharpen),
                            size == 1 ? "medium" : size == 2 ? "large" : "full",
                            stamp ? "yes" : "no", when,
                            String.format(Locale.US, "%.1f", ms / 1000.0)});
                    final String line = getString(R.string.frame_done, name, ms / 1000.0, out);
                    ui(() -> log("\u2713 " + line));
                } catch (OutOfMemoryError e) {
                    /* a full-sensor print's bitmaps are 72 MB each: a phone short of heap fails here */
                    failed++;
                    new File(work, base + (png ? ".png" : ".jpg")).delete();
                    ui(() -> log("\u2717 " + getString(R.string.print_too_big, name)));
                } catch (Exception e) {
                    failed++;
                    final String err = e.getMessage() == null ? e.toString() : e.getMessage();
                    ui(() -> log("\u2717 " + name + ": " + err));
                }
            }
            cleanDirExcept(work, "");
            if (folder != null && !rows.isEmpty()) {
                try {
                    appendManifest(folder, rows);
                    final String where = "Pictures/M-Film/" + folder + "/" + MANIFEST;
                    ui(() -> log(getString(R.string.manifest_written, where)));
                } catch (Exception e) {
                    final String err = e.getMessage() == null ? e.toString() : e.getMessage();
                    ui(() -> log(getString(R.string.manifest_failed, err)));
                }
            }
            keepAwake(null, false);
            final int okf = ok, bad = failed, skp = skipped;
            final boolean wasStopped = cancelled;
            final long total = System.currentTimeMillis() - t0;
            ui(() -> {
                progressBar.setProgress(100);
                final String summary = getString(R.string.done_counts, okf, skp, bad);
                statusView.setText(summary);
                log((wasStopped ? getString(R.string.stopped_line) + " " : "") + summary + " "
                        + getString(R.string.took, total / 1000.0));
                setBusy(false);
                if (okf > 0) {
                    galleryButton.setVisibility(View.VISIBLE);
                    shareButton.setVisibility(View.VISIBLE);
                }
                refreshPreview();
            });
        }).start();
    }

    private void ui(Runnable r) { runOnUiThread(r); }

    /**
     * A roll takes minutes, and the person developing it will look at the
     * gallery meanwhile: a foreground service with a wake lock keeps the batch
     * running and the screen's timeout out of it. The same service carries the
     * notification's line as the frames go by.
     */
    private void keepAwake(String text, boolean start) {
        Intent i = new Intent(this, KeepAwakeService.class);
        if (text == null) {
            i.setAction(KeepAwakeService.ACTION_STOP);
        } else {
            i.setAction(KeepAwakeService.ACTION_START).putExtra(KeepAwakeService.EXTRA_TEXT, text);
        }
        try {
            if (start && Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
        } catch (Exception ignored) {
            // the batch still runs; only the notification is missing
        }
        if (start && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    /* ---------------------------------------------------------------- saving */

    /**
     * Copies the developed JPEG into Pictures/M-Film -- or into the roll's own
     * folder under it -- and returns where it went.
     */
    private String save(File jpeg, String name, String folder, String mime, Uri replaceUri) throws IOException {
        String relative = Environment.DIRECTORY_PICTURES + "/M-Film"
                + (folder == null ? "" : "/" + folder);
        ContentResolver cr = getContentResolver();
        Uri uri = replaceUri;
        if (uri != null) {
            /* REPLACE: the exported print's own entry takes the new bytes */
            try (InputStream in = new FileInputStream(jpeg);
                 OutputStream out = cr.openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("can't write " + name);
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        } else {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Images.Media.MIME_TYPE, mime);
            v.put(MediaStore.Images.Media.RELATIVE_PATH, relative);
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
            uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("MediaStore refused " + name);
            try (InputStream in = new FileInputStream(jpeg);
                 OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new IOException("can't write " + name);
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } catch (IOException e) {
                cr.delete(uri, null, null);
                throw e;
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        }
        lastPrint = uri;                  // what SHARE THE PRINT hands on
        lastPrintName = name;
        return relative + "/" + name;
    }

    /** "ROLL_003" for roll 003: one folder per roll in Pictures/M-Film. */
    private static String folderFor(String roll) {
        if (roll == null) return null;
        String digits = roll.replaceAll("[^0-9A-Za-z]", "");
        return digits.isEmpty() ? null : "ROLL_" + digits;
    }

    /**
     * A roll keeps a manifest.csv beside its prints, one row a frame: which
     * film, every knob, the size, the stamp and how long it took. Each batch
     * appends to it, so a roll developed over two evenings is one file.
     */
    private void appendManifest(String folder, List<String[]> rows) throws IOException {
        ContentResolver cr = getContentResolver();
        Uri collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        String relative = Environment.DIRECTORY_PICTURES + "/M-Film/" + folder;
        Uri existing = findFile(cr, collection, relative, MANIFEST);

        StringBuilder sb = new StringBuilder();
        if (existing == null) {
            sb.append(MANIFEST_HEADER).append('\n');
        } else {
            String old = readText(cr, existing);
            sb.append(old);
            if (!old.isEmpty() && !old.endsWith("\n")) sb.append('\n');
        }
        for (String[] row : rows) sb.append(csv(row)).append('\n');

        if (existing == null) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, MANIFEST);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "text/csv");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, relative);
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            existing = cr.insert(collection, v);
            if (existing == null) throw new IOException("MediaStore refused " + MANIFEST);
        }
        try (OutputStream out = cr.openOutputStream(existing, "wt")) {
            if (out == null) throw new IOException("can't write " + MANIFEST);
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        }
        ContentValues done = new ContentValues();
        done.put(MediaStore.MediaColumns.IS_PENDING, 0);
        cr.update(existing, done, null, null);
    }

    private Uri findFile(ContentResolver cr, Uri collection, String relative, String name) {
        String[] where = {relative + "/", relative, name};
        try (Cursor c = cr.query(collection, new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.RELATIVE_PATH + " IN (?, ?) AND "
                        + MediaStore.MediaColumns.DISPLAY_NAME + " = ?", where, null)) {
            if (c != null && c.moveToFirst()) return ContentUris.withAppendedId(collection, c.getLong(0));
        } catch (Exception ignored) {
            // a provider that won't answer: the manifest is written afresh
        }
        return null;
    }

    private String readText(ContentResolver cr, Uri uri) throws IOException {
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) return "";
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    /** one CSV line, quoting whatever would break a column */
    private static String csv(String[] row) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < row.length; i++) {
            if (i > 0) sb.append(',');
            String cell = row[i] == null ? "" : row[i];
            if (cell.indexOf(',') >= 0 || cell.indexOf('"') >= 0 || cell.indexOf('\n') >= 0) {
                sb.append('"').append(cell.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(cell);
            }
        }
        return sb.toString();
    }

    /** The print DEVELOP last wrote, to whichever app the phone offers. */
    private void sharePrint() {
        if (lastPrint == null) {
            toast(getString(R.string.share_nothing));
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("image/jpeg");
        send.putExtra(Intent.EXTRA_STREAM, lastPrint);
        if (!lastPrintName.isEmpty()) send.putExtra(Intent.EXTRA_SUBJECT, lastPrintName);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_print)));
        } catch (Exception e) {
            toast(getString(R.string.no_gallery));
        }
    }

    private void openGallery() {
        Intent i = new Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        try {
            startActivity(i);
        } catch (Exception e) {
            toast(getString(R.string.no_gallery));
        }
    }

    /* ------------------------------------------------------------- plumbing */

    private void copy(Uri uri, File dst) throws IOException {
        InputStream in = "file".equals(uri.getScheme())
                ? new FileInputStream(uri.getPath())
                : getContentResolver().openInputStream(uri);
        try (InputStream src = in; OutputStream out = new FileOutputStream(dst)) {
            if (src == null) throw new IOException("can't open " + uri);
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = src.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private String displayName(Uri uri) {
        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            return path == null ? "frame" : new File(path).getName();
        }
        String name = null;
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {
        }
        if (name == null) name = uri.getLastPathSegment();
        if (name == null) name = "frame";
        return name;
    }

    private long lastModified(Uri uri) {
        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            if (path != null) return new File(path).lastModified();
        }
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
                if (i >= 0 && !c.isNull(i)) return c.getLong(i);
            }
        } catch (Exception ignored) {
        }
        return System.currentTimeMillis();
    }

    private String when(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    private String stampFile(String when) {
        return when.replace("-", "").replace(" ", "_").replace(":", "");
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void setBusy(boolean on) {
        busy = on;
        pickButton.setEnabled(!on);
        rollButton.setEnabled(!on);
        int toe = 0;
        for (Uri u : picked) if (exportSel.contains(u)) toe++;
        developButton.setEnabled(!on && toe > 0 && filmIndex >= 0);
        sizeSpinner.setEnabled(!on);
        stampSwitch.setEnabled(!on);
        losslessSwitch.setEnabled(!on);
        if (qualityRow != null) qualityRow.bar.setEnabled(!on);
        if (pickGalleryButton != null) pickGalleryButton.setEnabled(!on);
        if (stopButton != null) stopButton.setVisibility(View.GONE);
        progressBar.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) progressBar.setProgress(0);
    }

    private void log(String line) {
        logView.append(line + "\n");
        View parent = (View) logView.getParent();
        if (parent instanceof ScrollView) {
            ScrollView sv = (ScrollView) parent;
            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    private void showLicences() {
        StringBuilder sb = new StringBuilder();
        for (String asset : new String[]{"mfilm/LICENSE.txt", "mfilm/THIRD_PARTY.txt"}) {
            try (InputStream in = getAssets().open(asset)) {
                byte[] b = new byte[(int) in.available()];
                int n = in.read(b);
                if (n > 0) sb.append(new String(b, 0, n));
            } catch (IOException ignored) {
            }
            sb.append("\n\n");
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.licences)
                .setMessage(sb.toString())
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /* ----------------------------------------------------------- the strip */

    /** the strip under the preview: every picked frame, the one shown ringed, a tick to export */
    private void updateStrip() {
        if (frameStrip == null) return;
        final int seq = ++stripSeq;
        frameStrip.removeAllViews();
        if (picked.isEmpty()) return;
        final int at = Math.floorMod(previewIndex, picked.size());
        for (int i = 0; i < picked.size(); i++) {
            final int idx = i;
            final Uri u = picked.get(i);
            final String key = u.toString();
            FrameLayout box = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    (int) dp(70), (int) dp(52));
            lp.rightMargin = (int) dp(6);
            box.setLayoutParams(lp);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            bg.setColor(0xFF2A1A16);
            bg.setStroke(Math.max(1, (int) dp(2)), idx == at ? 0xFFE0A33E : 0x33DDBB90);
            iv.setBackground(bg);
            Bitmap cached = thumbCache.get(key);
            if (cached != null && !cached.isRecycled()) iv.setImageBitmap(cached);
            iv.setOnClickListener(v -> {
                if (idx >= picked.size()) return;
                previewIndex = idx;
                refreshPreview();
            });
            box.addView(iv);
            if (cached == null) loadThumb(seq, idx, u, key, iv);

            CheckBox tick = new CheckBox(this);
            tick.setChecked(exportSel.contains(u));
            tick.setScaleX(0.8f);
            tick.setScaleY(0.8f);
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.RIGHT);
            tick.setLayoutParams(clp);
            tick.setPadding(0, 0, 0, 0);
            tick.setContentDescription(getString(R.string.export_count, 1, 1));
            tick.setOnCheckedChangeListener((b, on) -> {
                if (idx >= picked.size()) return;
                Uri cur = picked.get(idx);
                if (on) exportSel.add(cur);
                else exportSel.remove(cur);
                updateFiles();
            });
            box.addView(tick);
            frameStrip.addView(box);
        }
    }

    /** a small copy of one picked frame, made off the UI thread and kept in memory */
    private void loadThumb(int seq, int idx, Uri u, String key, ImageView iv) {
        thumbsExec.execute(() -> {
            Bitmap b = null;
            File tmp = null;
            try {
                File dir = new File(getCacheDir(), "thumbs");
                if (!dir.isDirectory() && !dir.mkdirs()) return;
                tmp = new File(dir, "t" + idx + ".tmp");
                copy(u, tmp);
                if (seq != stripSeq) return;
                b = PictureLoader.thumb(tmp, displayName(u), (int) dp(46));
            } catch (Exception ignored) {
                b = null;
            } finally {
                if (tmp != null) tmp.delete();
            }
            final Bitmap got = b;
            if (got == null) return;
            ui(() -> {
                thumbCache.put(key, got);
                if (seq == stripSeq) iv.setImageBitmap(got);
            });
        });
    }

    /* ----------------------------------------------------------- the cache */

    private static void cleanDirExcept(File dir, String keep) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (keep != null && !keep.isEmpty() && f.getName().equals(keep)) continue;
            deleteTree(f);
        }
    }

    private static void deleteTree(File f) {
        if (f.isDirectory()) {
            File[] fs = f.listFiles();
            if (fs != null) for (File c : fs) deleteTree(c);
        }
        f.delete();
    }

    /**
     * Every working file is a copy: the RAW copied for a preview, the print
     * JPEG between the engine and MediaStore. A launch starts with an empty
     * cache, and a frame's copy is dropped when the next frame takes its place.
     */
    private void sweepCache() {
        cleanDirExcept(getCacheDir(), "");
        thumbCache.clear();
    }

    /* ------------------------------------------------------- the duplicate */

    /**
     * A print with this name is already exported: ask, on the UI thread, and
     * hold the batch until the answer comes. A "do this to all" tick is the
     * batch's answer from then on.
     */
    private DupAnswer askDuplicate(String name, String where) {
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<DupAnswer> out = new AtomicReference<>();
        ui(() -> {
            final CheckBox all = new CheckBox(this);
            all.setText(getString(R.string.dup_all));
            all.setTextColor(0xFFF1DFC0);
            all.setPadding((int) dp(8), (int) dp(8), (int) dp(8), (int) dp(4));

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding((int) dp(20), (int) dp(4), (int) dp(20), (int) dp(8));
            box.addView(all);

            final AlertDialog[] holder = new AlertDialog[1];
            String[] labels = { getString(R.string.dup_replace), getString(R.string.dup_keep),
                    getString(R.string.dup_skip), getString(R.string.dup_cancel_all) };
            Dup[] choices = { Dup.REPLACE, Dup.KEEP, Dup.SKIP, Dup.CANCEL };
            for (int i = 0; i < labels.length; i++) {
                final Dup choice = choices[i];
                Button b = new Button(this);
                b.setText(labels[i]);
                b.setAllCaps(false);
                b.setTextSize(15);
                if (i == 3) styleGhost(b); else stylePrimary(b);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = (int) dp(6);
                b.setLayoutParams(lp);
                b.setOnClickListener(v -> {
                    out.set(new DupAnswer(choice, all.isChecked()));
                    if (holder[0] != null) holder[0].dismiss();
                    latch.countDown();
                });
                box.addView(b);
            }
            AlertDialog dlg = new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.dup_title))
                    .setMessage(getString(R.string.dup_message, name, where))
                    .setView(box)
                    .setCancelable(false)
                    .create();
            dlg.setCanceledOnTouchOutside(false);
            holder[0] = dlg;
            dlg.show();
        });
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        DupAnswer a = out.get();
        return a != null ? a : new DupAnswer(Dup.CANCEL, false);
    }

    private void stylePrimary(Button b) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(0xFFE0A33E);
        b.setBackground(bg);
        b.setTextColor(0xFF120B0A);
        b.setPadding((int) dp(12), (int) dp(10), (int) dp(12), (int) dp(10));
    }

    private void styleGhost(Button b) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(0x00000000);
        bg.setStroke(Math.max(1, (int) dp(1)), 0x99DDBB90);
        b.setBackground(bg);
        b.setTextColor(0xFFF1DFC0);
        b.setPadding((int) dp(12), (int) dp(10), (int) dp(12), (int) dp(10));
    }

    /* ------------------------------------------------------ in-app update */

    private void onUpdateClick() {
        if (updateChecking) return;
        if (latestApkUrl != null) {
            downloadUpdate();
            return;
        }
        checkForUpdate();
    }

    /** GitHub's latest release: the Settings button says when there is one */
    private void checkForUpdate() {
        if (updateChecking) return;
        updateChecking = true;
        final String current = appVersion();
        updateButton.setEnabled(false);
        updateButton.setText(R.string.checking_update);
        new Thread(() -> {
            String ver = null;
            String apk = null;
            boolean failed = false;
            HttpURLConnection c = null;
            try {
                URL u = new URL("https://api.github.com/repos/IamShika/mfilm-darkroom-android/releases/latest");
                c = (HttpURLConnection) u.openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "M-Film-Darkroom");
                if (c.getResponseCode() != 200) {
                    failed = true;
                } else {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) sb.append(line);
                    }
                    JSONObject j = new JSONObject(sb.toString());
                    String tag = j.optString("tag_name", "");
                    if (tag.startsWith("android-v")) {
                        String found = tag.substring("android-v".length());
                        if (compareVersion(found, current) > 0) {
                            JSONArray assets = j.optJSONArray("assets");
                            if (assets != null) {
                                for (int i = 0; i < assets.length(); i++) {
                                    JSONObject a = assets.getJSONObject(i);
                                    if ("M-Film-Darkroom.apk".equals(a.optString("name"))) {
                                        apk = a.optString("browser_download_url");
                                        ver = found;
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
                failed = true;
            } finally {
                if (c != null) c.disconnect();
            }
            final String fv = ver;
            final String fa = apk;
            final boolean ff = failed;
            ui(() -> {
                updateChecking = false;
                updateButton.setEnabled(true);
                if (fv != null && fa != null) {
                    latestVersion = fv;
                    latestApkUrl = fa;
                    updateButton.setText(getString(R.string.update_available, fv));
                } else if (ff) {
                    updateButton.setText(R.string.update_check_failed);
                } else {
                    updateButton.setText(getString(R.string.up_to_date,
                            current.isEmpty() ? "?" : current));
                }
            });
        }).start();
    }

    private String appVersion() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Exception e) {
            return "";
        }
    }

    private static int compareVersion(String a, String b) {
        String[] pa = a.split("[.]"), pb = b.split("[.]");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int y = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    /** the update APK from the release: the system downloader fetches it, then the installer takes it */
    private void downloadUpdate() {
        if (latestApkUrl == null) return;
        try {
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(latestApkUrl));
            req.setTitle("M-Film Darkroom " + latestVersion);
            req.setDescription(getString(R.string.update_downloading));
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS,
                    "M-Film-Darkroom-" + latestVersion + ".apk");
            final long id = dm.enqueue(req);
            updateButton.setEnabled(false);
            updateButton.setText(getString(R.string.update_downloading));
            new Thread(() -> {
                Uri apk = null;
                boolean failed = false;
                while (true) {
                    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                        if (c != null && c.moveToFirst()) {
                            int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            if (st == DownloadManager.STATUS_SUCCESSFUL) {
                                apk = dm.getUriForDownloadedFile(id);
                                break;
                            }
                            if (st == DownloadManager.STATUS_FAILED) { failed = true; break; }
                        }
                    }
                    try { Thread.sleep(700); } catch (InterruptedException e) { break; }
                }
                final Uri got = apk;
                final boolean bad = failed;
                ui(() -> {
                    updateButton.setEnabled(true);
                    if (got == null) {
                        updateButton.setText(bad ? getString(R.string.update_failed)
                                : getString(R.string.update_available, latestVersion));
                        return;
                    }
                    installApk(got);
                });
            }).start();
        } catch (Exception e) {
            toast(getString(R.string.update_failed));
        }
    }

    private void installApk(Uri apk) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(apk, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            updateButton.setText(R.string.update_installing);
        } catch (Exception e) {
            toast(getString(R.string.update_install_failed));
        }
    }
}
