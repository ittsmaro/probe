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

    public ProbeButton(Context context) {
        super(context);
        radius = Units.dp(context, Tokens.RADIUS_DP);
        minHeight = Units.dp(context, Tokens.TOUCH_DP);
        textPaint.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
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
        textWidth = textPaint.measureText(this.label);
        invalidate();
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        super.setEnabled(enabled);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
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
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                pressed = false;
                invalidate();
                performClick();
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
}
