package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import maro.probe.design.Tokens;
import maro.probe.design.Units;

/**
 * One list row, painted in one pass: a label, a value, and a hairline.
 *
 * <p>There is no child view hierarchy and nothing is inflated per row. Both strings are measured
 * once when the content changes and the layouts are reused on every frame; onDraw allocates
 * nothing.
 */
public final class RowView extends View {

    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint valuePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF scratch = new RectF();

    private String label = "";
    private String value = "";
    private Layout labelLayout;
    private Layout valueLayout;
    private float labelWidth;
    private float valueWidth;

    private final Paint pressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Tokens tokens;
    private boolean rtl;
    private boolean pressed;
    private int rowHeight;
    private int padding;
    private int gap;

    public RowView(Context context) {
        super(context);
        setWillNotDraw(false);
        labelPaint.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
        valuePaint.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
        dividerPaint.setStrokeWidth(Math.max(1f, Units.dp(context, 1f)));
        rowHeight = Units.dpi(context, Tokens.ROW_HEIGHT_DP);
        padding = Units.dpi(context, Tokens.GRID_DP * 2);
        gap = Units.dpi(context, Tokens.GRID_DP);
    }

    /** Set from the chosen language, not from the framework's layout direction, so it cannot drift. */
    public void setRtl(boolean rtl) {
        if (this.rtl == rtl) {
            return;
        }
        this.rtl = rtl;
        invalidate();
    }

    public void setTypeface(android.graphics.Typeface typeface) {
        labelPaint.setTypeface(typeface);
        valuePaint.setTypeface(typeface);
        rebuild();
        invalidate();
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        labelPaint.setColor(tokens.textSecondary);
        valuePaint.setColor(tokens.text);
        dividerPaint.setColor(tokens.divider);
        requestLayout();
        invalidate();
    }

    public void setContent(String label, String value) {
        String nextLabel = label == null ? "" : label;
        String nextValue = value == null ? "" : value;
        if (nextLabel.equals(this.label) && nextValue.equals(this.value)) {
            return;
        }
        this.label = nextLabel;
        this.value = nextValue;
        setContentDescription(nextValue.isEmpty() ? nextLabel : nextLabel + ", " + nextValue);
        rebuild();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        rebuild();
    }

    /** Measures both strings once for the current width; never called from onDraw. */
    private void rebuild() {
        int width = getWidth();
        if (width <= 0) {
            return;
        }
        int available = Math.max(1, width - padding * 2);
        int labelMax = (int) (available * 0.42f);
        int valueMax = available - labelMax - gap;
        labelLayout = layout(label, labelPaint, labelMax, 1);
        // The value keeps the order it was written in: a neutral sign such as × or : does not
        // protect a dimension pair, so inside an RTL paragraph "1920 × 1080" came out as
        // "1080 × 1920". An isolated run is one unit to the paragraph, left to right inside.
        valueLayout = layout(valueRun(value), valuePaint, Math.max(1, valueMax), 2);
        labelWidth = labelLayout == null ? 0f : labelLayout.getWidth();
        valueWidth = valueLayout == null ? 0f : valueLayout.getWidth();
    }

    /** A value in Latin letters or digits keeps its own order; an Arabic value needs no isolate. */
    private CharSequence valueRun(String text) {
        if (!rtl || text.isEmpty() || hasArabic(text)) {
            return text;
        }
        return "\u2066" + text + "\u2069";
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

    private Layout layout(CharSequence text, TextPaint paint, int maxWidth, int maxLines) {
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        // The paragraph direction comes from the reading direction, not from the script of the
        // text: with ALIGN_OPPOSITE an Arabic line in an RTL paragraph aligned to the LEFT, so
        // Arabic labels and Latin values met different edges inside the same row.
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, maxWidth)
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
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, rowHeight);
    }

    /**
     * The row handles its own touch so the press is immediate and the click runs on the same frame.
     * A plain clickable View posts its click, which means a row can look pressed and do nothing.
     */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isClickable() || !isEnabled()) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean inside = event.getX() >= 0 && event.getY() >= 0
                        && event.getX() <= getWidth() && event.getY() <= getHeight();
                pressed = false;
                invalidate();
                if (inside) {
                    performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null || labelLayout == null) {
            return;
        }
        if (pressed) {
            pressPaint.setColor(tokens.tint(0.10f));
            scratch.set(0, 0, getWidth(), getHeight());
            canvas.drawRoundRect(scratch, Units.dp(getContext(), Tokens.RADIUS_SMALL_DP),
                    Units.dp(getContext(), Tokens.RADIUS_SMALL_DP), pressPaint);
        }
        float baseline = (getHeight() - labelLayout.getHeight()) / 2f + labelLayout.getLineBaseline(0);

        float labelX = rtl ? getWidth() - padding - labelWidth : padding;
        float valueX = rtl ? padding : getWidth() - padding - valueWidth;
        float valueBaseline = valueLayout == null
                ? baseline
                : (getHeight() - valueLayout.getHeight()) / 2f + valueLayout.getLineBaseline(0);

        canvas.save();
        canvas.translate(labelX, baseline - labelLayout.getLineBaseline(0));
        labelLayout.draw(canvas);
        canvas.restore();

        if (valueLayout != null) {
            canvas.save();
            canvas.translate(valueX, valueBaseline - valueLayout.getLineBaseline(0));
            valueLayout.draw(canvas);
            canvas.restore();
        }

        scratch.set(padding, getHeight() - dividerPaint.getStrokeWidth(), getWidth() - padding, getHeight());
        canvas.drawRect(scratch, dividerPaint);
    }
}
