package maro.probe.view;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import maro.probe.design.Effects;
import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/** Settings: the look, the behaviour, the key, the effect switches and what was inspected recently. */
public final class SettingsScreen extends FrameLayout {

    /** Everything the screen shows, read once by the activity so the view stays free of storage. */
    public static final class State {
        public boolean arabic;
        public int themeMode;
        public int accentIndex;
        public int textSize;
        public boolean haptics;
        public int defaultCopy;
        public int effectsMask = Effects.ALL;
        public boolean ownKey;
        public String version = "";
        /** Newest first: {fileName, link, time}. */
        public final List<String[]> history = new ArrayList<>();
    }

    public interface Listener {
        void onLanguage();

        void onTheme();

        void onAccent();

        void onTextSize();

        void onHaptics();

        void onDefaultCopy();

        void onKey();

        void onEffect(int effect);

        void onPreset();

        void onHistory(String link);

        void onClearHistory();

        void onBack();
    }

    /** Empty defaults, so a caller overrides only the rows it cares about. */
    public abstract static class Adapter implements Listener {
        @Override
        public void onLanguage() {
        }

        @Override
        public void onTheme() {
        }

        @Override
        public void onAccent() {
        }

        @Override
        public void onTextSize() {
        }

        @Override
        public void onHaptics() {
        }

        @Override
        public void onDefaultCopy() {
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
        public void onHistory(String link) {
        }

        @Override
        public void onClearHistory() {
        }

        @Override
        public void onBack() {
        }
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
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, GlassBar.height(context), Gravity.TOP));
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

    /** The rows as last bound. Empty means the screen was shown without being filled. */
    public String title() {
        return bar.header().titleText();
    }

    public java.util.List<RowView> rows() {
        return new ArrayList<>(rows);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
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

    /** Builds every row from the state the activity read. */
    public void bind(Strings strings, State state) {
        this.strings = strings;
        bar.header().setTitle(strings.get("settings.title"));
        bar.header().setSubtitle(state.version);
        bar.header().setBackAffordance(true);

        column.removeAllViews();
        rows.clear();

        // The rows always carry their action; whether a listener exists is decided when it is
        // tapped, so binding the screen and binding the wiring can happen in either order.
        addRow(strings.get("settings.language"), state.arabic ? "العربية" : "English",
                () -> require().onLanguage());
        addRow(strings.get("settings.theme"), themeName(state.themeMode),
                () -> require().onTheme());
        addRow(strings.get("settings.accent"), accentName(state.accentIndex),
                () -> require().onAccent());
        addRow(strings.get("settings.textSize"), textSizeName(state.textSize),
                () -> require().onTextSize());
        addRow(strings.get("settings.haptics"), onOff(state.haptics),
                () -> require().onHaptics());
        addRow(strings.get("settings.copyAction"), copyName(state.defaultCopy),
                () -> require().onDefaultCopy());
        addRow(strings.get("settings.key"),
                state.ownKey ? strings.get("settings.key.user") : strings.get("settings.key.builtin"),
                () -> require().onKey());

        Effects current = new Effects(state.effectsMask);
        addRow(strings.get("settings.preset"), presetName(current.matchingPreset()),
                () -> require().onPreset());
        for (int effect : effects) {
            addRow(effectName(effect), onOff(current.has(effect)),
                    () -> require().onEffect(effect));
        }

        addSectionTitle(strings.get("settings.history"));
        if (state.history.isEmpty()) {
            addNote(strings.get("settings.history.empty"));
        } else {
            for (String[] entry : state.history) {
                String label = entry[0] == null || entry[0].isEmpty() ? entry[1] : entry[0];
                String value = entry.length > 2 ? entry[2] : "";
                addRow(label, value, () -> require().onHistory(entry[1]));
            }
            addRow(strings.get("settings.history.clear"), "", () -> require().onClearHistory());
        }

        addNote(strings.get("settings.limits.title") + "\n" + strings.get("settings.limits.body"));
    }

    private Listener require() {
        if (listener == null) {
            throw new IllegalStateException("settings row tapped with no listener attached");
        }
        return listener;
    }

    private String onOff(boolean on) {
        return on ? strings.get("settings.on") : strings.get("settings.off");
    }

    private String themeName(int mode) {
        switch (mode) {
            case 1:
                return strings.get("settings.theme.light");
            case 2:
                return strings.get("settings.theme.dark");
            default:
                return strings.get("settings.theme.system");
        }
    }

    private String accentName(int index) {
        switch (index) {
            case 1:
                return strings.get("settings.accent.pine");
            case 2:
                return strings.get("settings.accent.plum");
            case 3:
                return strings.get("settings.accent.clay");
            default:
                return strings.get("settings.accent.teal");
        }
    }

    private String textSizeName(int size) {
        switch (size) {
            case 0:
                return strings.get("settings.textSize.small");
            case 2:
                return strings.get("settings.textSize.large");
            default:
                return strings.get("settings.textSize.normal");
        }
    }

    private String copyName(int which) {
        switch (which) {
            case 1:
                return strings.get("settings.copyAction.link");
            case 2:
                return strings.get("settings.copyAction.json");
            default:
                return strings.get("settings.copyAction.summary");
        }
    }

    private void addSectionTitle(String text) {
        TextView title = new TextView(getContext());
        title.setText(text);
        title.setTextSize(Tokens.TYPE_SECONDARY);
        title.setTypeface(Typefaces.medium(getContext()));
        if (tokens != null) {
            title.setTextColor(tokens.textMuted);
        }
        title.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = Units.dpi(getContext(), Tokens.GRID_DP * 3);
        params.bottomMargin = Units.dpi(getContext(), Tokens.GRID_DP);
        column.addView(title, params);
    }

    private void addNote(String text) {
        TextView note = new TextView(getContext());
        note.setText(text);
        note.setTextSize(Tokens.TYPE_SECONDARY);
        note.setTypeface(Typefaces.regular(getContext()));
        if (tokens != null) {
            note.setTextColor(tokens.textMuted);
        }
        note.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        note.setLineSpacing(Units.dp(getContext(), 3f), 1f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = Units.dpi(getContext(), Tokens.GRID_DP * 3);
        column.addView(note, params);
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
        column.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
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
