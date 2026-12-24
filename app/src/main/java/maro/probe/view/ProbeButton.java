package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import maro.probe.design.Tokens;
import maro.probe.design.Units;

/** A flat button painted in one pass: a rounded rect and one line of text, no drawable, no ripple. */
public final class ProbeButton extends View {

    public static final int PRIMARY = 0;
    public static final int GHOST = 1;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float radius;
    private final float minHeight;

    private Tokens tokens;
    private int style = PRIMARY;
    private String label = "";
    private boolean enabled = true;
    private boolean pressed;
    private boolean rtl;
    private float textWidth;
    private float fittedSize;

    public ProbeButton(Context context) {
        super(context);
        radius = Units.dp(context, Tokens.RADIUS_DP);
        minHeight = Units.dp(context, Tokens.TOUCH_DP);
        textPaint.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
        fittedSize = textPaint.getTextSize();
        textPaint.setTypeface(maro.probe.design.Typefaces.bold(context));
        setClickable(true);
        setFocusable(true);
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        invalidate();
    }

    public void setStyle(int style) {
        this.style = style;
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        invalidate();
    }

    public void setLabel(String label) {
        this.label = label == null ? "" : label;
        setContentDescription(this.label);
        textWidth = textPaint.measureText(this.label);
        requestLayout();
        invalidate();
    }

    /** Shrinks the label to fit the button rather than letting a word touch the edge. */
    private void fit(int width) {
        float available = width - getPaddingLeft() - getPaddingRight()
                - Units.dp(getContext(), Tokens.GRID_DP * 2);
        float base = Units.dp(getContext(), Tokens.TYPE_BODY);
        float floor = base * 0.72f;
        float size = base;
        while (size > floor && textPaint.measureText(label) > available) {
            size -= 0.5f;
            textPaint.setTextSize(size);
        }
        textWidth = textPaint.measureText(label);
        fittedSize = size;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        fit(width);
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        super.setEnabled(enabled);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        fit(MeasureSpec.getSize(widthMeasureSpec) > 0 ? MeasureSpec.getSize(widthMeasureSpec) : 0);
        int width = (int) Math.ceil(textWidth) + getPaddingLeft() + getPaddingRight()
                + (int) Units.dp(getContext(), Tokens.GRID_DP * 5);
        int height = Math.max((int) minHeight, getPaddingTop() + getPaddingBottom()
                + (int) Units.dp(getContext(), Tokens.TYPE_BODY * 2.2f));
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null) {
            return;
        }
        box.set(0, 0, getWidth(), getHeight());
        float alpha = pressed ? 0.82f : 1f;
        if (style == PRIMARY) {
            fill.setColor(tokens.primary);
            canvas.drawRoundRect(box, radius, radius, fill);
            textPaint.setColor(enabled ? tokens.accentText : tokens.textMuted);
        } else {
            fill.setColor(tokens.surfaceRaised);
            canvas.drawRoundRect(box, radius, radius, fill);
            textPaint.setColor(enabled ? tokens.text : tokens.textMuted);
        }
        textPaint.setAlpha((int) (255 * alpha));
        // The label never crosses the button's edge: if the measured size still does not fit, the
        // draw-time width decides, so a layout pass that arrived late cannot clip a word.
        float maxWidth = getWidth() - Units.dp(getContext(), Tokens.GRID_DP * 2);
        float size = fittedSize;
        float drawnWidth = textPaint.measureText(label);
        if (drawnWidth > maxWidth && drawnWidth > 0) {
            size = fittedSize * (maxWidth / drawnWidth);
        }
        textPaint.setTextSize(size);
        textWidth = textPaint.measureText(label);
        float x = (getWidth() - textWidth) / 2f;
        float y = getHeight() / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
        canvas.drawText(label, x, y, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!enabled) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                animate().scaleX(0.97f).scaleY(0.97f).setDuration(90L).start();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                pressed = false;
                animate().scaleX(1f).scaleY(1f)
                        .setDuration(120L)
                        .setInterpolator(maro.probe.design.Motion.EASE_OUT_QUINT)
                        .start();
                invalidate();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = false;
                animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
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
}
