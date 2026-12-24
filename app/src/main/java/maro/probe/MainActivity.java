package maro.probe;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import maro.probe.core.Models;
import maro.probe.core.Prefs;
import maro.probe.core.ProbeApi;
import maro.probe.core.Report;
import maro.probe.core.ReportBuilder;
import maro.probe.core.SecretStore;
import maro.probe.core.UrlRules;
import maro.probe.design.Effects;
import maro.probe.design.Tokens;
import maro.probe.design.Units;
import maro.probe.text.Strings;
import maro.probe.view.CaptionView;
import maro.probe.view.IdleScreen;
import maro.probe.view.ProbeButton;
import maro.probe.view.ResultScreen;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;

/** The one activity: it owns the four states and hands every pixel to the custom views. */
public final class MainActivity extends Activity {

    private static final int REQ_SAVE = 41;
    private static final int ACCENT = 0xFF2AABEE;

    private final ProbeApi api = new ProbeApi();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Prefs prefs;
    private Strings strings;
    private Tokens tokens;

    private FrameLayout root;
    private IdleScreen idle;
    private SettingsScreen settings;
    private maro.probe.view.ResultLayer resultLayer;
    private maro.probe.view.Screens screens;
    private boolean transitionsOn = true;
    private boolean particlesOn = true;
    private boolean swipeTracking;
    private float swipeStartX;
    private float swipeStartY;
    private boolean swipeHaptic;
    private CaptionView caption;
    private ResultScreen resultScreen;
    private LinearLayout actionsRow;
    private SheetView sheet;

    private Thread worker;
    private Report.Page page;
    private String pendingJson;
    private boolean inSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        applyLanguage();
        maro.probe.design.Tokens.setTextScale(prefs.textScale());
        boolean systemNight = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        boolean night = prefs.themeMode() == 2 || (prefs.themeMode() == 0 && systemNight);
        int accent = maro.probe.design.Accents.of(prefs.accentIndex());
        tokens = night ? Tokens.dark(accent) : Tokens.light(accent);
        build();
        showIdle();
    }

    private void applyLanguage() {
        strings = Strings.of(prefs.isArabic());
    }

    private void build() {
        root = new FrameLayout(this);
        root.setBackgroundColor(tokens.window);

        idle = new IdleScreen(this);
        idle.setTokens(tokens);
        idle.setRtl(prefs.isArabic());
        idle.setStrings(strings);
        // Listeners are attached in one place, after all four screens exist.
        root.addView(idle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        resultLayer = new maro.probe.view.ResultLayer(this);
        resultLayer.setTokens(tokens);
        resultLayer.setRtl(prefs.isArabic());
        resultLayer.setVisibility(View.GONE);
        resultLayer.setListener(new maro.probe.view.ResultLayer.Actions() {
            @Override
            public void onCopySummary() {
                if (page != null) {
                    copy(summary(page));
                }
            }

            @Override
            public void onCopyLink() {
                if (page != null) {
                    copy(page.link);
                }
            }

            @Override
            public void onDownloadJson() {
                if (page != null) {
                    saveJson(page.rawJson);
                }
            }

            @Override
            public void onBack() {
                showIdle();
            }
        });
        root.addView(resultLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        settings = new SettingsScreen(this);
        settings.setTokens(tokens);
        settings.setRtl(prefs.isArabic());
        settings.setVisibility(View.GONE);
        sheet = new SheetView(this);
        sheet.setTokens(tokens);
        sheet.setRtl(prefs.isArabic());
        sheet.setVisibility(View.GONE);
        sheet.setListener(() -> sheet.setVisibility(View.GONE));
        root.addView(sheet, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        screens = maro.probe.view.Screens.build(root, idle, resultLayer, settings, sheet);
        maro.probe.view.UiWiring.bind(screens, idle, resultLayer, settings, sheet,
                new maro.probe.view.UiWiring.Actions() {
                    @Override
                    public void onInspect() {
                        probe();
                    }

                    @Override
                    public void onPaste() {
                        paste();
                    }

                    @Override
                    public void onResultAction(int index) {
                        if (page == null) {
                            return;
                        }
                        if (index == 0) {
                            copy(summary(page));
                        } else if (index == 1) {
                            copy(page.link);
                        } else {
                            saveJson(page.rawJson);
                        }
                    }

                    @Override
                    public void onSetting(int row, int detail) {
                        handleSetting(row, detail);
                    }

                    @Override
                    public void onSheetAction(int index) {
                    }

                    @Override
                    public void onBack() {
                        inSettings = false;
                    }
                });
        setContentView(root);
        applyEffects();
    }

    /** Reads the effect bitmask and turns the app's behaviour to match it. */
    private void applyEffects() {
        maro.probe.design.Effects effects = new maro.probe.design.Effects(prefs.effectsMask());
        transitionsOn = effects.transitions();
        particlesOn = effects.particles();
        idle.glassBar().setBlurEnabled(effects.blur());
        settings.glassBar().setBlurEnabled(effects.blur());
        resultLayer.glassBar().setBlurEnabled(effects.blur());
        idle.glassBar().capture();
        settings.glassBar().capture();
        resultLayer.glassBar().capture();
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        // The swipe back starts within 24dp of the start edge and commits at 0.4cm, with the haptic
        // a little before it, so the user feels the screen let go before it does.
        if (!inSettings && page == null) {
            return super.dispatchTouchEvent(event);
        }
        float edge = Units.dp(this, 24f);
        switch (event.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                boolean atStart = prefs.isArabic()
                        ? event.getX() > getWindow().getDecorView().getWidth() - edge
                        : event.getX() < edge;
                swipeTracking = atStart;
                swipeStartX = event.getX();
                swipeStartY = event.getY();
                swipeHaptic = false;
                break;
            case android.view.MotionEvent.ACTION_MOVE:
                if (!swipeTracking) {
                    break;
                }
                float dx = event.getX() - swipeStartX;
                float dy = event.getY() - swipeStartY;
                float travelled = Math.abs(dx);
                if (Math.abs(dy) > travelled) {
                    swipeTracking = false;
                    break;
                }
                if (prefs.haptics() && !swipeHaptic && travelled >= Units.cm(this, 0.32f)) {
                    getWindow().getDecorView().performHapticFeedback(
                            android.view.HapticFeedbackConstants.LONG_PRESS);
                    swipeHaptic = true;
                }
                if (travelled >= Units.cm(this, 0.4f)) {
                    swipeTracking = false;
                    if (inSettings) {
                        showIdle();
                    } else {
                        showIdle();
                    }
                    return true;
                }
                break;
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
                swipeTracking = false;
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(event);
    }

    private void showIdle() {
        inSettings = false;
        screens.showIdle();
        idle.card().inspectButton().setEnabled(true);
    }

    private void showSettings() {
        inSettings = true;
        settings.bind(strings, settingsState());
        screens.showSettings();
        if (transitionsOn) {
            settings.setAlpha(0f);
            settings.setTranslationY(Units.dp(this, maro.probe.design.Motion.PUSH_DISTANCE_DP));
            settings.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(maro.probe.design.Motion.DURATION_SCREEN_PUSH)
                    .setInterpolator(maro.probe.design.Motion.NAVIGATION)
                    .start();
        } else {
            settings.setAlpha(1f);
            settings.setTranslationY(0f);
        }
    }

    /** What each settings row does, in one place the wiring can call. */
    private void handleSetting(int row, int detail) {
        switch (row) {
            case maro.probe.view.UiWiring.ROW_LANGUAGE:
                prefs.setArabic(!prefs.isArabic());
                recreate();
                break;
            case maro.probe.view.UiWiring.ROW_THEME:
                prefs.setThemeMode((prefs.themeMode() + 1) % 3);
                recreate();
                break;
            case maro.probe.view.UiWiring.ROW_ACCENT:
                prefs.setAccentIndex((prefs.accentIndex() + 1)
                        % maro.probe.design.Accents.ALL.length);
                recreate();
                break;
            case maro.probe.view.UiWiring.ROW_TEXT_SIZE:
                prefs.setTextSize((prefs.textSize() + 1) % 3);
                recreate();
                break;
            case maro.probe.view.UiWiring.ROW_HAPTICS:
                prefs.setHaptics(!prefs.haptics());
                showSettings();
                break;
            case maro.probe.view.UiWiring.ROW_COPY:
                prefs.setDefaultCopy((prefs.defaultCopy() + 1) % 3);
                showSettings();
                break;
            case maro.probe.view.UiWiring.ROW_KEY:
                showKeySheet();
                break;
            case maro.probe.view.UiWiring.ROW_PRESET:
                maro.probe.design.Effects current = new maro.probe.design.Effects(prefs.effectsMask());
                maro.probe.design.Effects.Preset next =
                        current.matchingPreset() == maro.probe.design.Effects.Preset.FULL
                                ? maro.probe.design.Effects.Preset.BALANCED
                                : (current.matchingPreset() == maro.probe.design.Effects.Preset.BALANCED
                                        ? maro.probe.design.Effects.Preset.BATTERY
                                        : maro.probe.design.Effects.Preset.FULL);
                prefs.setEffectsMask(maro.probe.design.Effects.of(next).mask());
                applyEffects();
                showSettings();
                break;
            case maro.probe.view.UiWiring.ROW_EFFECT:
                maro.probe.design.Effects effects = new maro.probe.design.Effects(prefs.effectsMask());
                prefs.setEffectsMask(effects.toggle(detail));
                applyEffects();
                showSettings();
                break;
            case maro.probe.view.UiWiring.ROW_HISTORY:
                showIdle();
                break;
            case maro.probe.view.UiWiring.ROW_CLEAR_HISTORY:
                prefs.clearHistory();
                showSettings();
                break;
            default:
                break;
        }
    }

    /** Reads everything the settings screen shows, including the history, into one value. */
    private SettingsScreen.State settingsState() {
        SettingsScreen.State state = new SettingsScreen.State();
        state.arabic = prefs.isArabic();
        state.themeMode = prefs.themeMode();
        state.accentIndex = prefs.accentIndex();
        state.textSize = prefs.textSize();
        state.haptics = prefs.haptics();
        state.defaultCopy = prefs.defaultCopy();
        state.effectsMask = prefs.effectsMask();
        state.ownKey = SecretStore.has(this);
        state.version = strings.format("settings.version", versionName());
        String raw = prefs.historyRaw();
        if (raw != null && !raw.isEmpty()) {
            for (String line : raw.split("\n")) {
                String[] parts = line.split("\t");
                if (parts.length >= 3) {
                    state.history.add(new String[]{parts[1], parts[2], relativeTime(parts[0])});
                }
            }
        }
        return state;
    }

    /** A short stamp for a history row: the time of day, or the date when it is older. */
    private String relativeTime(String millis) {
        try {
            long then = Long.parseLong(millis);
            java.util.Calendar now = java.util.Calendar.getInstance();
            java.util.Calendar at = java.util.Calendar.getInstance();
            at.setTimeInMillis(then);
            boolean today = now.get(java.util.Calendar.YEAR) == at.get(java.util.Calendar.YEAR)
                    && now.get(java.util.Calendar.DAY_OF_YEAR) == at.get(java.util.Calendar.DAY_OF_YEAR);
            return android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(then))
                    .replace(" ", "");
        } catch (RuntimeException e) {
            return "";
        }
    }

    private void showResult(Report.Page built) {
        page = built;
        inSettings = false;
        screens.showResult();
        maro.probe.design.Effects effects = new maro.probe.design.Effects(prefs.effectsMask());
        resultLayer.bind(built, strings, effects.autoplay(), prefs.defaultCopy());
        resultLayer.animateContent(effects.transitions());
        if (transitionsOn) {
            resultLayer.setAlpha(0f);
            resultLayer.setTranslationY(Units.dp(this, maro.probe.design.Motion.PUSH_DISTANCE_DP));
            resultLayer.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(maro.probe.design.Motion.DURATION_SCREEN_PUSH)
                    .setInterpolator(maro.probe.design.Motion.NAVIGATION)
                    .start();
        } else {
            resultLayer.setAlpha(1f);
            resultLayer.setTranslationY(0f);
        }
        if (particlesOn) {
            resultLayer.celebrate();
        }
        prefs.pushHistory(built.fileName, built.link);
    }

    private String summary(Report.Page built) {
        StringBuilder text = new StringBuilder();
        text.append(built.fileName).append('\n').append(built.link).append('\n');
        for (Report.Tile tile : built.tiles) {
            text.append('\n').append(tile.label).append(": ").append(tile.value);
            if (tile.unit != null && !tile.unit.trim().isEmpty()) {
                text.append(' ').append(tile.unit);
            }
        }
        return text.toString();
    }

    private void showError(Models.ProbeError error) {
        String title;
        String body;
        switch (error.kind) {
            case NoKey:
                title = strings.get("err.nokey.title");
                body = strings.get("err.nokey.body");
                break;
            case BadUrl:
                title = strings.get("err.badurl.title");
                body = strings.get("err.badurl.body");
                break;
            case PageLink:
                title = strings.get("err.page.title");
                body = strings.format("err.page.body", error.detail == null ? "" : error.detail);
                break;
            case Unauthorized:
                title = strings.get("err.401.title");
                body = strings.get("err.401.body");
                break;
            case Forbidden:
                title = strings.get("err.403.title");
                body = strings.get("err.403.body");
                break;
            case NotFound:
                title = strings.get("err.404.title");
                body = strings.get("err.404.body");
                break;
            case RateLimited:
                title = strings.get("err.429.title");
                body = strings.get("err.429.body");
                break;
            case Unreadable:
                title = strings.get("err.unreadable.title");
                body = strings.get("err.unreadable.body");
                break;
            case Server:
                title = strings.get("err.server.title");
                body = strings.get("err.server.body");
                break;
            case Timeout:
                title = strings.get("err.timeout.title");
                body = strings.get("err.timeout.body");
                break;
            case Network:
                title = strings.get("err.network.title");
                body = strings.get("err.network.body");
                break;
            default:
                title = strings.get("err.unexpected.title");
                body = strings.get("err.unexpected.body");
                break;
        }
        ProbeButton close = new ProbeButton(this);
        close.setLabel(strings.get("action.close"));
        close.setStyle(ProbeButton.GHOST);
        ProbeButton again = new ProbeButton(this);
        again.setLabel(strings.get("action.retry"));
        again.setStyle(ProbeButton.PRIMARY);
        sheet.setContent(title, body);
        sheet.setActions(again, close);
        close.setOnClickListener(view -> sheet.setVisibility(View.GONE));
        again.setOnClickListener(view -> {
            sheet.setVisibility(View.GONE);
            probe();
        });
        sheet.setVisibility(View.VISIBLE);
        sheet.animateIn(new maro.probe.design.Effects(prefs.effectsMask()).transitions());
    }

    private void probe() {
        String typed = idle.card().field().getText().toString().trim();
        if (typed.isEmpty()) {
            return;
        }
        final String candidate = typed.contains("://") ? typed : "https://" + typed;
        idle.card().field().setText(candidate);

        UrlRules.Check check = UrlRules.check(candidate);
        if (check.kind == UrlRules.Kind.EMPTY) {
            return;
        }
        if (check.kind == UrlRules.Kind.INVALID) {
            showError(new Models.ProbeError(Models.ErrorKind.BadUrl));
            return;
        }
        if (check.kind == UrlRules.Kind.PAGE) {
            showError(new Models.ProbeError(Models.ErrorKind.PageLink, check.host));
            return;
        }

        final String key = effectiveKey();
        if (key == null || key.trim().isEmpty()) {
            showError(new Models.ProbeError(Models.ErrorKind.NoKey));
            return;
        }

        if (worker != null) {
            worker.interrupt();
        }
        idle.card().inspectButton().setEnabled(false);
        idle.setLoading(true);
        worker = new Thread(() -> {
            final ProbeApi.Outcome outcome = api.probe(candidate, key);
            handler.post(() -> {
                idle.card().inspectButton().setEnabled(true);
                idle.setLoading(false);
                if (outcome.isSuccess()) {
                    showResult(new ReportBuilder(strings).build(candidate, outcome.result));
                } else {
                    showError(outcome.error);
                }
            });
        });
        worker.start();
    }

    private String effectiveKey() {
        String stored = SecretStore.load(this);
        if (stored != null && !stored.trim().isEmpty()) {
            return stored;
        }
        return BuildConfig.SHOTSTACK_KEY;
    }

    private void paste() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip()) {
            ClipData clip = clipboard.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence text = clip.getItemAt(0).coerceToText(this);
                if (text != null) {
                    idle.card().field().setText(text.toString().trim());
                }
            }
        }
    }

    private void copy(String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Probe", text));
        }
        Toast.makeText(this, strings.get("action.copied"), Toast.LENGTH_SHORT).show();
    }

    private void showKeySheet() {
        final EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setHint(strings.get("settings.key"));
        field.setTextSize(Tokens.TYPE_BODY);
        field.setSingleLine(true);
        int padding = Units.dpi(this, Tokens.GRID_DP * 2.5f);
        field.setPadding(padding, padding, padding, padding);
        field.setTextColor(tokens.text);
        field.setHintTextColor(tokens.textMuted);

        final TextView note = new TextView(this);
        note.setText(strings.get("settings.key.body"));
        note.setTextSize(Tokens.TYPE_SECONDARY);
        note.setTextColor(tokens.textSecondary);
        note.setPadding(padding, padding, padding, 0);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(padding, padding, padding, padding);
        box.setBackgroundColor(tokens.surfaceRaised);
        box.addView(note);
        box.addView(field);
        box.setLayoutDirection(prefs.isArabic() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(strings.get("settings.key"))
                .setView(box)
                .setPositiveButton(strings.get("action.save"), (d, which) -> {
                    String typed = field.getText().toString().trim();
                    if (typed.isEmpty()) {
                        SecretStore.clear(this);
                    } else {
                        SecretStore.save(this, typed);
                    }
                    showSettings();
                })
                .setNegativeButton(strings.get("action.close"), (d, which) -> {
                })
                .create();
        dialog.show();
    }

    private void saveJson(String raw) {
        pendingJson = raw;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "probe.json");
        try {
            startActivityForResult(intent, REQ_SAVE);
        } catch (RuntimeException e) {
            Toast.makeText(this, strings.get("err.unexpected.title"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SAVE || resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null || pendingJson == null) {
            return;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out != null) {
                out.write(pendingJson.getBytes(StandardCharsets.UTF_8));
            }
            Toast.makeText(this, strings.get("action.copied"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, strings.get("err.unexpected.title"), Toast.LENGTH_SHORT).show();
        }
    }

    private String versionName() {
        // The build's own value: a literal here is how the settings screen said 1.2.0 on a 1.3.0 APK.
        return BuildConfig.VERSION_NAME;
    }

    @Override
    public void onBackPressed() {
        if (sheet.getVisibility() == View.VISIBLE) {
            sheet.setVisibility(View.GONE);
            return;
        }
        if (inSettings) {
            inSettings = false;
            showIdle();
            return;
        }
        super.onBackPressed();
    }
}
