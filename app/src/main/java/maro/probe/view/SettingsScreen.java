package maro.probe.view;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import maro.probe.core.Prefs;
import maro.probe.design.Effects;
import maro.probe.design.Tokens;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/** Settings: the language, the key in use, the effect switches and the version, one row each. */
public final class SettingsScreen extends FrameLayout {

    public interface Listener {
        void onLanguage();

        void onKey();

        void onEffect(int effect);

        void onPreset();

        void onBack();
    }

    private final GlassBar bar;
    private final ScrollView scroll;
    private final LinearLayout column;
    private final List<RowView> rows = new ArrayList<>();
    private final List<Integer> effects = new ArrayList<>();

    private Tokens tokens;
    private Strings strings;
    private boolean rtl;
    private Listener listener;

    public SettingsScreen(Context context) {
        super(context);
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int padding = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        column.setPadding(padding, GlassBar.height(context), padding, padding);
        scroll.addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        bar = new GlassBar(context);
        bar.header().setOnClickListener(view -> {
            if (listener != null) {
                listener.onBack();
            }
        });
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, GlassBar.height(context),
                android.view.Gravity.TOP));
        bar.watch(scroll);
        scroll.getViewTreeObserver().addOnScrollChangedListener(bar::capture);

        effects.add(Effects.BLUR);
        effects.add(Effects.TRANSITIONS);
        effects.add(Effects.PARTICLES);
        effects.add(Effects.AUTOPLAY);
    }

    public GlassBar glassBar() {
        return bar;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** The listener as last set, so the wiring can wrap it instead of replacing it. */
    /** The rows as last bound; an empty list means the screen was shown without being filled. */
    public java.util.List<RowView> rows() {
        return new ArrayList<>(rows);
    }

    public String title() {
        return bar.header().titleText();
    }

    public Listener listener() {
        return listener;
    }

    /** Empty defaults, so a wrapper overrides only the callbacks it reroutes. */
    public abstract static class Adapter implements Listener {
        @Override
        public void onLanguage() {
        }

        @Override
        public void onKey() {
        }

        @Override
        public void onEffect(int effect) {
        }

        @Override
        public void onPreset() {
        }

        @Override
        public void onBack() {
        }
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        setBackgroundColor(tokens.window);
        bar.setTokens(tokens);
        for (RowView row : rows) {
            row.setTokens(tokens);
        }
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        bar.setRtl(rtl);
        for (RowView row : rows) {
            row.setRtl(rtl);
        }
    }

    /** Builds the rows once the strings and the stored state are known. */
    public void bind(Strings strings, Prefs prefs, String version, boolean ownKey) {
        bind(strings, prefs.effectsMask(), prefs.isArabic(), version, ownKey);
    }

    /** The same rows from plain values, so the screen can be rendered without a preferences store. */
    public void bind(Strings strings, int effectsMask, boolean arabic, String version, boolean ownKey) {
        this.strings = strings;
        bar.header().setTitle(strings.get("settings.title"));
        bar.header().setBackAffordance(true);
        bar.header().setSubtitle(version);

        column.removeAllViews();
        rows.clear();

        addRow(strings.get("settings.language"), arabic ? "العربية" : "English", () -> {
            if (listener != null) {
                listener.onLanguage();
            }
        });
        addRow(strings.get("settings.key"),
                ownKey ? strings.get("settings.key.user") : strings.get("settings.key.builtin"),
                () -> {
                    if (listener != null) {
                        listener.onKey();
                    }
                });

        Effects current = new Effects(effectsMask);
        addRow(strings.get("settings.preset"), presetName(current.matchingPreset()), () -> {
            if (listener != null) {
                listener.onPreset();
            }
        });
        for (int effect : effects) {
            addRow(effectName(effect), current.has(effect) ? strings.get("settings.on") : strings.get("settings.off"),
                    () -> {
                        if (listener != null) {
                            listener.onEffect(effect);
                        }
                    });
        }
        // The last line of the screen says what the app will and will not read; it is a note, not a row.
        TextView note = new TextView(getContext());
        note.setText(strings.get("settings.limits.title") + "\n" + strings.get("settings.limits.body"));
        note.setTextSize(Tokens.TYPE_SECONDARY);
        note.setTypeface(maro.probe.design.Typefaces.regular(getContext()));
        if (tokens != null) {
            note.setTextColor(tokens.textMuted);
        }
        note.setGravity(rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT);
        note.setLineSpacing(Units.dp(getContext(), 3f), 1f);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = Units.dpi(getContext(), Tokens.GRID_DP * 3);
        column.addView(note, noteParams);
    }

    private void addRow(String label, String value, Runnable action) {
        RowView row = new RowView(getContext());
        if (tokens != null) {
            row.setTokens(tokens);
        }
        row.setRtl(rtl);
        row.setContent(label, value);
        row.setClickable(action != null);
        if (action != null) {
            row.setOnClickListener(view -> action.run());
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        column.addView(row, params);
        rows.add(row);
    }

    private String effectName(int effect) {
        switch (effect) {
            case Effects.BLUR:
                return strings.get("settings.effects.blur");
            case Effects.TRANSITIONS:
                return strings.get("settings.effects.transitions");
            case Effects.PARTICLES:
                return strings.get("settings.effects.particles");
            default:
                return strings.get("settings.effects.autoplay");
        }
    }

    private String presetName(Effects.Preset preset) {
        switch (preset) {
            case FULL:
                return strings.get("settings.preset.full");
            case BALANCED:
                return strings.get("settings.preset.balanced");
            default:
                return strings.get("settings.preset.battery");
        }
    }
}
