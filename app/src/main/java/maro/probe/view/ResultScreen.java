package maro.probe.view;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

import maro.probe.core.Report;
import maro.probe.design.Tokens;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/**
 * The result screen: the file name block, the six tiles, the timeline and every section, built in
 * code with no layout file and no inflation.
 */
public final class ResultScreen extends ScrollView {

    private final LinearLayout column;
    private final SummaryTilesView tiles;
    private final TimelineView timeline;
    private final List<SectionView> sections = new ArrayList<>();

    private Tokens tokens;
    private Strings strings;
    private boolean rtl;

    public ResultScreen(Context context) {
        super(context);
        setFillViewport(false);
        setVerticalScrollBarEnabled(false);
        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int padding = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        column.setPadding(padding, padding, padding, padding);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        tiles = new SummaryTilesView(context);
        column.addView(tiles, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        timeline = new TimelineView(context);
        column.addView(timeline, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        setBackgroundColor(tokens.window);
        tiles.setTokens(tokens);
        timeline.setTokens(tokens);
        for (SectionView section : sections) {
            section.setTokens(tokens);
        }
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        tiles.setRtl(rtl);
        timeline.setRtl(rtl);
        for (SectionView section : sections) {
            section.setRtl(rtl);
        }
    }

    /** Turns the timeline sweep on or off; the activity passes the autoplay switch here. */
    public void animateTilesIn(boolean enabled) {
        tiles.animateIn(enabled);
    }

    public void setAutoplay(boolean enabled) {
        timeline.animateIn(enabled);
    }

    public void bind(Report.Page page, Strings strings) {
        this.strings = strings;
        tiles.setTiles(page.tiles);
        timeline.setTracks(page.tracks, page.totalSec, page.tiles.size() > 1
                ? parse(page.tiles.get(1).value)
                : null);

        for (SectionView section : sections) {
            column.removeView(section);
        }
        sections.clear();
        for (Report.Section data : page.sections) {
            SectionView view = new SectionView(getContext());
            if (tokens != null) {
                view.setTokens(tokens);
            }
            view.setRtl(rtl);
            view.bind(data, strings);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.topMargin = Units.dpi(getContext(), Tokens.GRID_DP * 2);
            column.addView(view, params);
            sections.add(view);
        }
    }

    private static Double parse(String value) {
        try {
            return Double.valueOf(value);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
