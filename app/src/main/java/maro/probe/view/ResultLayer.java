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

    /** The three actions in order: copy summary, copy link, download JSON. */
    public List<ProbeButton> actionButtons() {
        return new ArrayList<>(buttons);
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

    public void bind(Report.Page page, Strings strings, boolean autoplay) {
        bar.header().setTitle(strings.get("app.subtitle"));
        bar.header().setBackAffordance(true);
        caption.setContent(page.fileName, page.link);
        report.bind(page, strings);
        report.setAutoplay(autoplay);
        buildActions(strings);
        post(bar::capture);
    }

    /** The small burst that marks the result arriving; skipped when particles are off. */
    public void celebrate() {
        particles.burst(getWidth() / 2f, GlassBar.height(getContext()) / 2f);
    }

    private void buildActions(Strings strings) {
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
            button.setStyle(index == 0 ? ProbeButton.PRIMARY : ProbeButton.GHOST);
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
        for (int index = 0; index < buttons.size(); index++) {
            ProbeButton button = rtl ? buttons.get(buttons.size() - 1 - index) : buttons.get(index);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            params.leftMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            params.rightMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            actionsRow.addView(button, params);
        }
    }
}
