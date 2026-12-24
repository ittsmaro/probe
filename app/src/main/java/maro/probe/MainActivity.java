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
        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        tokens = night ? Tokens.dark(ACCENT) : Tokens.light(ACCENT);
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
        root.addView(idle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        resultLayer = new maro.probe.view.ResultLayer(this);
        resultLayer.setTokens(tokens);
        resultLayer.setRtl(prefs.isArabic());
        resultLayer.setVisibility(View.GONE);
        root.addView(resultLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        settings = new SettingsScreen(this);
        settings.setTokens(tokens);
        settings.setRtl(prefs.isArabic());
        settings.setVisibility(View.GONE);
        settings.setListener(new SettingsScreen.Listener() {
            @Override
            public void onLanguage() {
                prefs.setArabic(!prefs.isArabic());
                recreate();
            }

            @Override
            public void onKey() {
                showKeySheet();
            }

            @Override
            public void onEffect(int effect) {
                Effects current = new Effects(prefs.effectsMask());
                prefs.setEffectsMask(current.toggle(effect));
                applyEffects();
                showSettings();
            }

            @Override
            public void onPreset() {
                Effects current = new Effects(prefs.effectsMask());
                Effects.Preset next = current.matchingPreset() == Effects.Preset.FULL
                        ? Effects.Preset.BALANCED
                        : (current.matchingPreset() == Effects.Preset.BALANCED
                                ? Effects.Preset.BATTERY
                                : Effects.Preset.FULL);
                prefs.setEffectsMask(Effects.of(next).mask());
                applyEffects();
                showSettings();
            }

            @Override
            public void onBack() {
                closeSettings();
            }
        });
        root.addView(settings, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        sheet = new SheetView(this);
        sheet.setTokens(tokens);
        sheet.setRtl(prefs.isArabic());
        sheet.setVisibility(View.GONE);
        sheet.setListener(() -> sheet.setVisibility(View.GONE));
        root.addView(sheet, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // One path for every control: the gear, the two card actions, the three result actions and
        // both back controls all go through the activity, so binding and showing cannot drift apart.
        maro.probe.view.Wiring.bind(idle, resultLayer, settings, new maro.probe.view.Wiring.Actions() {
            @Override
            public void onOpenSettings() {
                showSettings();
            }

            @Override
            public void onCloseSettings() {
                closeSettings();
            }

            @Override
            public void onCloseResult() {
                showIdle();
            }

            @Override
            public void onInspect() {
                probe();
            }

            @Override
            public void onPaste() {
                paste();
            }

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
                if (!swipeHaptic && travelled >= Units.cm(this, 0.32f)) {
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

    /** Leaves settings for whichever screen was there before: idle, or the result. */
    private void closeSettings() {
        inSettings = false;
        settings.setVisibility(View.GONE);
        idle.setVisibility(page == null ? View.VISIBLE : View.GONE);
        resultLayer.setVisibility(page == null ? View.GONE : View.VISIBLE);
    }

    private void showIdle() {
        inSettings = false;
        idle.setVisibility(View.VISIBLE);
        resultLayer.setVisibility(View.GONE);
        settings.setVisibility(View.GONE);
        sheet.setVisibility(View.GONE);
        idle.card().inspectButton().setEnabled(true);
    }

    private void showSettings() {
        inSettings = true;
        settings.bind(strings, prefs, strings.format("settings.version", versionName()),
                SecretStore.has(this));
        settings.setVisibility(View.VISIBLE);
        idle.setVisibility(View.GONE);
        resultLayer.setVisibility(View.GONE);
    }

    private void showResult(Report.Page built) {
        page = built;
        inSettings = false;
        idle.setVisibility(View.GONE);
        settings.setVisibility(View.GONE);
        resultLayer.setVisibility(View.VISIBLE);
        resultLayer.bind(built, strings,
                new maro.probe.design.Effects(prefs.effectsMask()).autoplay());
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
    }

    private void probe() {
        String typed = idle.card().field().getText().toString().trim();
        if (typed.isEmpty()) {
            // A tap that does nothing reads as a dead button: put the caret in the field instead.
            idle.card().field().requestFocus();
            showKeyboard();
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
        // The keyboard covers the button on a phone, so the first tap after typing only closed it
        // and looked like nothing happened. Close it here, and show that the work started.
        hideKeyboard();
        idle.card().inspectButton().setEnabled(false);
        idle.card().inspectButton().setLabel(strings.get("action.checking"));
        worker = new Thread(() -> {
            final ProbeApi.Outcome outcome = api.probe(candidate, key);
            handler.post(() -> {
                idle.card().inspectButton().setEnabled(true);
                idle.card().inspectButton().setLabel(strings.get("action.inspect"));
                if (outcome.isSuccess()) {
                    showResult(new ReportBuilder(strings).build(candidate, outcome.result));
                } else {
                    showError(outcome.error);
                }
            });
        });
        worker.start();
    }

    private void showKeyboard() {
        android.view.inputmethod.InputMethodManager keyboard =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) {
            keyboard.showSoftInput(idle.card().field(), android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager keyboard =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null && idle.card().field().getWindowToken() != null) {
            keyboard.hideSoftInputFromWindow(idle.card().field().getWindowToken(), 0);
        }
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
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.2.0";
        }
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
