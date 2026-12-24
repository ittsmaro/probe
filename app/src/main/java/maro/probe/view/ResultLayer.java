package maro.probe.view;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

import maro.probe.core.Report;
import maro.probe.design.Tokens;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/** The whole result screen: the bar, the file name, the report and the three actions. */
public final class ResultLayer extends FrameLayout {

    public interface Actions {
        void onCopySummary();

        void onCopyLink();

        void onDownloadJson();

        void onBack();
    }

    private final GlassBar bar;
    private final LinearLayout column;
    private final CaptionView caption;
    private final ResultScreen report;
    private final LinearLayout actionsRow;
    private final ParticlesView particles;
    private final List<ProbeButton> buttons = new ArrayList<>();

    private Tokens tokens;
    private boolean rtl;
    private Actions listener;

    public ResultLayer(Context context) {
        super(context);
        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, GlassBar.height(context), 0, 0);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        int side = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        caption = new CaptionView(context);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        captionParams.leftMargin = side;
        captionParams.rightMargin = side;
        captionParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 2);
        column.addView(caption, captionParams);

        report = new ResultScreen(context);
        column.addView(report, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        actionsRow = new LinearLayout(context);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setPadding(side, Units.dpi(context, Tokens.GRID_DP), side,
                Units.dpi(context, Tokens.GRID_DP * 2));
        column.addView(actionsRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        bar = new GlassBar(context);
        bar.header().setOnClickListener(view -> {
            if (listener != null) {
                listener.onBack();
            }
        });
        bar.watch(column);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, GlassBar.height(context), Gravity.TOP));

        particles = new ParticlesView(context);
        addView(particles, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setListener(Actions listener) {
        this.listener = listener;
    }

    public GlassBar glassBar() {
        return bar;
    }

    public ResultScreen report() {
        return report;
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        setBackgroundColor(tokens.window);
        bar.setTokens(tokens);
        caption.setTokens(tokens);
        report.setTokens(tokens);
        particles.setTokens(tokens);
        for (ProbeButton button : buttons) {
            button.setTokens(tokens);
        }
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        bar.setRtl(rtl);
        caption.setRtl(rtl);
        report.setRtl(rtl);
        actionsRow.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        for (ProbeButton button : buttons) {
            button.setRtl(rtl);
        }
    }

    public void bind(Report.Page page, Strings strings, boolean autoplay, int primaryAction) {
        bar.header().setTitle(strings.get("app.subtitle"));
        bar.header().setBackAffordance(true);
        caption.setContent(page.fileName, page.link);
        report.bind(page, strings);
        report.setAutoplay(autoplay);
        buildActions(strings, primaryAction);
        post(bar::capture);
    }

    /** The content arrives in three steps: the file name, the report, then the actions. */
    public void animateContent(boolean enabled) {
        if (!enabled) {
            column.setAlpha(1f);
            column.setTranslationY(0f);
            return;
        }
        column.setAlpha(0f);
        column.setTranslationY(Units.dp(getContext(), 24f));
        column.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(maro.probe.design.Motion.EASE_OUT_QUINT)
                .start();
        report.animateTilesIn(true);
    }

    /** The small burst that marks the result arriving; skipped when particles are off. */
    public void celebrate() {
        particles.burst(getWidth() / 2f, GlassBar.height(getContext()) / 2f);
    }

    private void buildActions(Strings strings, int primaryAction) {
        actionsRow.removeAllViews();
        buttons.clear();
        // The row is laid out left to right and ordered by hand: the primary action sits at the
        // start edge of the reading direction. Relying on the row's layout direction put it at the
        // same edge in both languages, which is what the first render showed.
        actionsRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        String[] labels = {
                strings.get("action.copySummary"),
                strings.get("action.copyLink"),
                strings.get("action.downloadJson"),
        };
        for (int index = 0; index < labels.length; index++) {
            final int which = index;
            ProbeButton button = new ProbeButton(getContext());
            if (tokens != null) {
                button.setTokens(tokens);
            }
            button.setRtl(rtl);
            button.setStyle(index == primaryAction ? ProbeButton.PRIMARY : ProbeButton.GHOST);
            button.setLabel(labels[index]);
            button.setOnClickListener(view -> {
                if (listener == null) {
                    return;
                }
                if (which == 0) {
                    listener.onCopySummary();
                } else if (which == 1) {
                    listener.onCopyLink();
                } else {
                    listener.onDownloadJson();
                }
            });
            buttons.add(button);
        }
        // The chosen primary action goes first in reading order, so it sits at the start edge.
        java.util.List<ProbeButton> ordered = new java.util.ArrayList<>(buttons);
        if (primaryAction > 0 && primaryAction < ordered.size()) {
            ProbeButton primary = ordered.remove(primaryAction);
            ordered.add(0, primary);
        }
        for (int index = 0; index < ordered.size(); index++) {
            ProbeButton button = rtl ? ordered.get(ordered.size() - 1 - index) : ordered.get(index);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            params.leftMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            params.rightMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            actionsRow.addView(button, params);
        }
    }
}
