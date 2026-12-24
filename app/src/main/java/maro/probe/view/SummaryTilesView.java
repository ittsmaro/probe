package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import maro.probe.core.Report;
import maro.probe.design.Tokens;
import maro.probe.design.Units;

/**
 * The six summary tiles, two per row, painted in one pass.
 *
 * <p>Every string is measured once when the tiles are set and the layouts are reused; the card
 * rectangles, the paints and the unit span are created once as well, so a redraw allocates nothing.
 * The number keeps its unit on the same baseline by drawing the unit as a second layout offset from
 * the number's advance, not by nesting views.
 */
public final class SummaryTilesView extends View {

    private final List<Report.Tile> tiles = new ArrayList<>(6);
    private final List<Layout> labels = new ArrayList<>(6);
    private final List<Layout> values = new ArrayList<>(6);
    private final List<Layout> details = new ArrayList<>(6);

    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint valuePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint unitPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint detailPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF card = new RectF();

    private float enter = 1f;

    private Tokens tokens;
    private boolean rtl;
    private int gap;
    private int padding;
    private int radius;
    private int labelHeight;
    private int valueHeight;
    private int detailHeight;
    private float valueBaseSize;
    private float valueFloorSize;

    public SummaryTilesView(Context context) {
        super(context);
        labelPaint.setTextSize(Units.dp(context, Tokens.TYPE_CAPTION));
        labelPaint.setLetterSpacing(0.08f);
        valueBaseSize = Units.dp(context, Tokens.TYPE_LARGE * 1.5f);
        valueFloorSize = Units.dp(context, Tokens.TYPE_SECONDARY);
        valuePaint.setTextSize(valueBaseSize);
        unitPaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        detailPaint.setTextSize(Units.dp(context, Tokens.TYPE_CAPTION));
        gap = Units.dpi(context, Tokens.GRID_DP);
        padding = Units.dpi(context, Tokens.GRID_DP * 2);
        radius = Units.dpi(context, Tokens.RADIUS_DP);
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        cardPaint.setColor(tokens.surfaceRaised);
        labelPaint.setColor(tokens.textMuted);
        valuePaint.setColor(tokens.text);
        unitPaint.setColor(tokens.textMuted);
        detailPaint.setColor(tokens.textMuted);
        requestLayout();
        invalidate();
    }

    public void setRtl(boolean rtl) {
        if (this.rtl == rtl) {
            return;
        }
        this.rtl = rtl;
        invalidate();
    }

    public void setTiles(List<Report.Tile> next) {
        tiles.clear();
        if (next != null) {
            tiles.addAll(next);
        }
        rebuild(getWidth());
        requestLayout();
        invalidate();
    }

    private int rows() {
        return (tiles.size() + 1) / 2;
    }

    private int tileWidth(int width) {
        return (width - gap) / 2;
    }

    private int tileHeight() {
        return padding * 2 + labelHeight + gap / 2 + valueHeight + gap / 2 + detailHeight;
    }

    /** Measures every string once for the current width. Never called from onDraw. */
    private void rebuild(int width) {
        if (width <= 0) {
            return;
        }
        int textWidth = Math.max(1, tileWidth(width) - padding * 2);
        labels.clear();
        values.clear();
        details.clear();
        for (Report.Tile tile : tiles) {
            labels.add(layout(tile.label, labelPaint, textWidth, 1, rtl));
            values.add(valueLayout(tile, textWidth, rtl));
            details.add(tile.detail == null
                    ? null
                    : detailLayout(detailRun(tile.detail, rtl), textWidth, rtl));
        }
        labelHeight = heightOf(labels);
        valueHeight = heightOf(values);
        detailHeight = heightOf(details);
    }

    private static int heightOf(List<Layout> layouts) {
        int height = 0;
        for (Layout layout : layouts) {
            if (layout != null) {
                height = Math.max(height, layout.getHeight());
            }
        }
        return height;
    }

    /**
     * The number and its unit, shrunk until the run fits the tile. A stats value is never ellipsized:
     * below the floor size it wraps onto a second line instead of losing digits.
     */
    /**
     * The detail line shrinks a little before it is ellipsized: a tile should not hide a fact to keep
     * its type size, and a truncated word reads as a bug.
     */
    private Layout detailLayout(CharSequence text, int maxWidth, boolean rtl) {
        float base = Units.dp(getContext(), Tokens.TYPE_CAPTION);
        float floor = base * 0.82f;
        for (float size = base; size >= floor; size -= 0.5f) {
            detailPaint.setTextSize(size);
            if (detailPaint.measureText(text, 0, text.length()) <= maxWidth) {
                return layout(text, detailPaint, maxWidth, 1, rtl);
            }
        }
        detailPaint.setTextSize(floor);
        return layout(text, detailPaint, maxWidth, 1, rtl);
    }

    private Layout valueLayout(Report.Tile tile, int maxWidth, boolean rtl) {
        CharSequence run = valueWithUnit(tile, rtl);
        for (float size = valueBaseSize; size >= valueFloorSize; size -= 0.5f) {
            valuePaint.setTextSize(size);
            if (valuePaint.measureText(run, 0, run.length()) <= maxWidth) {
                return layout(run, valuePaint, maxWidth, 1, rtl);
            }
        }
        valuePaint.setTextSize(valueFloorSize);
        return layout(run, valuePaint, maxWidth, 2, rtl);
    }

    /** The number and its unit as one run: the unit shrinks in place, so the pair never separates. */
    private CharSequence valueWithUnit(Report.Tile tile, boolean rtl) {
        if (tile.unit == null || tile.unit.trim().isEmpty()) {
            return rtl ? isolate(tile.value) : tile.value;
        }
        // Number then unit, always: a number with a Latin unit is one left-to-right run in both
        // languages, so it stays one run and stays on the tile's edge. Reversing the pair in Arabic
        // made the run change alignment from tile to tile.
        String raw = tile.value + " " + tile.unit;
        // An isolated run keeps its own left-to-right order inside an RTL paragraph. Without the
        // isolate the value itself flipped to "fps 30" once the paragraph direction was forced to
        // the reading direction, which is the one thing that must never happen to a number and unit.
        String text = rtl ? "\u2066" + raw + "\u2069" : raw;
        android.text.SpannableString span = new android.text.SpannableString(text);
        int end = text.length() - (rtl ? 1 : 0);
        span.setSpan(new android.text.style.RelativeSizeSpan(0.5f),
                end - tile.unit.length(), end,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    private static CharSequence isolate(String value) {
        return "\u2066" + value + "\u2069";
    }

    /** A detail line written entirely in Latin letters and digits keeps the order we wrote it in. */
    private static CharSequence detailRun(String detail, boolean rtl) {
        if (detail == null || !rtl || hasArabic(detail)) {
            return detail;
        }
        return isolate(detail);
    }

    private static boolean hasArabic(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0x0600 && c <= 0x06FF) || (c >= 0x0750 && c <= 0x077F)
                    || (c >= 0xFB50 && c <= 0xFDFF) || (c >= 0xFE70 && c <= 0xFEFF)) {
                return true;
            }
        }
        return false;
    }

    private static Layout layout(CharSequence text, TextPaint paint, int maxWidth, int maxLines, boolean rtl) {
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        CharSequence ellipsized = TextUtils.ellipsize(text, paint, maxWidth * maxLines, TextUtils.TruncateAt.END);
        return StaticLayout.Builder.obtain(ellipsized, 0, ellipsized.length(), paint, maxWidth)
                .setTextDirection(rtl
                        ? android.text.TextDirectionHeuristics.RTL
                        : android.text.TextDirectionHeuristics.LTR)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setIncludePad(false)
                .build();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width != oldWidth) {
            rebuild(width);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        rebuild(width);
        int height = rows() == 0 ? 0 : rows() * tileHeight() + (rows() - 1) * gap;
        setMeasuredDimension(width, height);
    }

    /** Tiles arrive one after another; skipped entirely when animated transitions are off. */
    public void animateIn(boolean enabled) {
        if (!enabled) {
            enter = 1f;
            invalidate();
            return;
        }
        enter = 0f;
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(460L);
        animator.setInterpolator(maro.probe.design.Motion.EASE_OUT_QUINT);
        animator.addUpdateListener(value -> {
            enter = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null || tiles.isEmpty()) {
            return;
        }
        int width = getWidth();
        int tileWidth = tileWidth(width);
        int tileHeight = tileHeight();
        for (int index = 0; index < tiles.size(); index++) {
            int row = index / 2;
            int column = index % 2;
            int visualColumn = rtl ? 1 - column : column;
            float left = visualColumn * (tileWidth + gap);
            float top = row * (tileHeight + gap);
            // Each tile starts a little later than the one before it.
            float start = index * 0.08f;
            float progress = enter <= start ? 0f : Math.min(1f, (enter - start) / (1f - start));
            if (progress <= 0f) {
                continue;
            }
            card.set(left, top, left + tileWidth, top + tileHeight);
            int saved = canvas.saveLayerAlpha(card, (int) (255 * progress));
            canvas.drawRoundRect(card, radius, radius, cardPaint);
            drawTile(canvas, index, left + padding,
                    top + padding + (1f - progress) * Units.dp(getContext(), 12f),
                    tileWidth - padding * 2);
            canvas.restoreToCount(saved);
        }
    }

    private void drawTile(Canvas canvas, int index, float left, float top, int textWidth) {
        float y = top;
        Layout label = labels.get(index);
        if (label != null) {
            draw(canvas, label, left, y, textWidth);
            y += labelHeight + gap / 2f;
        }
        Layout value = values.get(index);
        if (value != null) {
            draw(canvas, value, left, y, textWidth);
            y += valueHeight + gap / 2f;
        }
        Layout detail = details.get(index);
        if (detail != null) {
            draw(canvas, detail, left, y, textWidth);
        }
    }

    private void draw(Canvas canvas, Layout layout, float x, float y, int textWidth) {
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }
}
