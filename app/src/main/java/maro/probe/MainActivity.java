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
    private LinearLayout resultLayer;
    private maro.probe.view.HeaderView resultHeader;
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
        idle.card().inspectButton().setOnClickListener(view -> probe());
        idle.card().pasteButton().setOnClickListener(view -> paste());
        root.addView(idle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        resultLayer = new LinearLayout(this);
        resultLayer.setOrientation(LinearLayout.VERTICAL);
        resultLayer.setBackgroundColor(tokens.window);
        resultLayer.setVisibility(View.GONE);
        root.addView(resultLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        resultHeader = new maro.probe.view.HeaderView(this);
        resultHeader.setTokens(tokens);
        resultHeader.setRtl(prefs.isArabic());
        resultHeader.setTitle(strings.get("app.subtitle"));
        resultHeader.setSubtitle("");
        resultHeader.setBackAffordance(true);
        resultHeader.setOnClickListener(view -> showIdle());
        resultLayer.addView(resultHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int side = Units.dpi(this, Tokens.GRID_DP * 2.5f);
        caption = new CaptionView(this);
        caption.setTokens(tokens);
        caption.setRtl(prefs.isArabic());
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        captionParams.leftMargin = side;
        captionParams.rightMargin = side;
        captionParams.topMargin = Units.dpi(this, Tokens.GRID_DP * 2);
        resultLayer.addView(caption, captionParams);

        resultScreen = new ResultScreen(this);
        resultScreen.setTokens(tokens);
        resultScreen.setRtl(prefs.isArabic());
        resultLayer.addView(resultScreen, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setPadding(side, Units.dpi(this, Tokens.GRID_DP), side, Units.dpi(this, Tokens.GRID_DP * 2));
        resultLayer.addView(actionsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
                showSettings();
            }

            @Override
            public void onBack() {
                inSettings = false;
                settings.setVisibility(View.GONE);
                idle.setVisibility(page == null ? View.VISIBLE : View.GONE);
                resultLayer.setVisibility(page == null ? View.GONE : View.VISIBLE);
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

        setContentView(root);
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
        caption.setContent(built.fileName, built.link);
        resultScreen.bind(built, strings);
        buildActions(built);
    }

    private void buildActions(Report.Page built) {
        actionsRow.removeAllViews();
        actionsRow.setLayoutDirection(prefs.isArabic()
                ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        String[] labels = {
                strings.get("action.copySummary"),
                strings.get("action.copyLink"),
                strings.get("action.downloadJson"),
        };
        for (int index = 0; index < labels.length; index++) {
            ProbeButton button = new ProbeButton(this);
            button.setTokens(tokens);
            button.setRtl(prefs.isArabic());
            button.setStyle(index == 0 ? ProbeButton.PRIMARY : ProbeButton.GHOST);
            button.setLabel(labels[index]);
            final int which = index;
            button.setOnClickListener(view -> {
                if (which == 0) {
                    copy(summary(built));
                } else if (which == 1) {
                    copy(built.link);
                } else {
                    saveJson(built.rawJson);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.setMarginStart(Units.dpi(this, Tokens.GRID_DP / 2));
            params.setMarginEnd(Units.dpi(this, Tokens.GRID_DP / 2));
            actionsRow.addView(button, params);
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
        sheet.setActions(close, again);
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
        worker = new Thread(() -> {
            final ProbeApi.Outcome outcome = api.probe(candidate, key);
            handler.post(() -> {
                idle.card().inspectButton().setEnabled(true);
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
