package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;

/** The bar at the top: the wordmark, the subtitle and one settings control, all painted in onDraw. */
public final class HeaderView extends View {

    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF touch = new RectF();
    private final Paint glass = new Paint();
    private final Paint divider = new Paint();

    private Tokens tokens;
    private String title = "Probe";
    private String subtitle = "";
    private boolean rtl;
    private boolean pressed;
    private boolean back;
    private boolean overBlur;

    public HeaderView(Context context) {
        super(context);
        mark.setTextSize(Units.dp(context, Tokens.TYPE_LARGE));
        mark.setTypeface(Typefaces.bold(context));
        subtitlePaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        subtitlePaint.setTypeface(Typefaces.regular(context));
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeWidth(Units.dp(context, 1.75f));
        icon.setStrokeCap(Paint.Cap.ROUND);
        setClickable(true);
        post(this::refreshTouch);
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        invalidate();
    }

    /** Draws a back chevron instead of the settings control, on the trailing side. */
    public void setBackAffordance(boolean back) {
        this.back = back;
        invalidate();
    }

    /** Over a blurred backdrop the bar only veils it; with blur off it paints its own surface. */
    public void setOverBlur(boolean overBlur) {
        this.overBlur = overBlur;
        invalidate();
    }

    public void setTitle(String title) {
        this.title = title == null ? "Probe" : title;
        setContentDescription(this.title + " " + subtitle);
        invalidate();
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle == null ? "" : subtitle;
        setContentDescription(title + " " + this.subtitle);
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        invalidate();
    }

    private void refreshTouch() {
        RectF box = iconBox();
        float inset = Units.dp(getContext(), Tokens.GRID_DP);
        float half = Math.max(Units.dp(getContext(), Tokens.TOUCH_DP / 2f),
                Math.max(box.width(), box.height()) / 2f + inset);
        touch.set(box.centerX() - half, box.centerY() - half,
                box.centerX() + half, box.centerY() + half);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        refreshTouch();
    }

    /** Where the control takes touches: the test taps this, and a screen reader can use it too. */
    /** The title as currently drawn. */
    public String titleText() {
        return title;
    }

    public RectF touchBounds() {
        refreshTouch();
        return new RectF(touch);
    }

    public static int heightDp() {
        return 72;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), Units.dpi(getContext(), heightDp()));
    }

    private float side() {
        return Units.dp(getContext(), Tokens.GRID_DP * 2.5f);
    }

    private float iconSize() {
        return Units.dp(getContext(), Tokens.TOUCH_DP * 0.45f);
    }

    /** The touch target, at least 48dp whatever the glyph size, so the control is easy to hit. */
    private RectF iconBox() {
        float size = Math.max(iconSize(), Units.dp(getContext(), Tokens.TOUCH_DP * 0.62f));
        float padding = Units.dp(getContext(), Tokens.GRID_DP * 2f);
        float cx = rtl ? padding + size / 2f : getWidth() - padding - size / 2f;
        float cy = getHeight() / 2f;
        return new RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null) {
            return;
        }
        float textX = rtl ? getWidth() - side() : side();
        mark.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
        subtitlePaint.setTextAlign(mark.getTextAlign());
        glass.setColor(overBlur ? (tokens.header & 0x00FFFFFF) | 0x59000000 : tokens.header);
        canvas.drawRect(0, 0, getWidth(), getHeight(), glass);
        divider.setColor(tokens.divider);
        canvas.drawRect(0, getHeight() - Units.dp(getContext(), 1f), getWidth(), getHeight(), divider);
        mark.setColor(tokens.text);
        subtitlePaint.setColor(tokens.textSecondary);

        float centre = getHeight() / 2f;
        canvas.drawText(title, textX, centre - Units.dp(getContext(), 2f), mark);
        canvas.drawText(subtitle, textX, centre + Units.dp(getContext(), Tokens.TYPE_SECONDARY + 2f), subtitlePaint);

        RectF box = iconBox();
        float inset = Units.dp(getContext(), Tokens.GRID_DP);
        float half = Math.max(Units.dp(getContext(), Tokens.TOUCH_DP / 2f),
                Math.max(box.width(), box.height()) / 2f + inset);
        float cx = box.centerX();
        float cy = box.centerY();
        touch.set(cx - half, cy - half, cx + half, cy + half);
        if (pressed) {
            Paint press = new Paint(Paint.ANTI_ALIAS_FLAG);
            press.setColor(tokens.surfaceRaised);
            canvas.drawRoundRect(touch, touch.width() / 2f, touch.width() / 2f, press);
        }
        icon.setColor(tokens.textSecondary);
        float line = box.height();
        if (back) {
            // A chevron pointing back the way the user came: right in Arabic, left in English.
            float tipX = rtl ? box.right : box.left;
            float tailX = rtl ? box.left : box.right;
            canvas.drawLine(tailX, box.top, tipX, box.centerY(), icon);
            canvas.drawLine(tipX, box.centerY(), tailX, box.bottom, icon);
            return;
        }
        for (int i = 0; i < 2; i++) {
            float y = box.top + line * (i == 0 ? 0.3f : 0.7f);
            canvas.drawLine(box.left, y, box.right, y, icon);
            float knob = box.left + line * (i == 0 ? 0.62f : 0.34f);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(tokens.window);
            canvas.drawCircle(knob, y, line * 0.16f, dot);
            dot.setColor(tokens.textSecondary);
            dot.setStyle(Paint.Style.STROKE);
            dot.setStrokeWidth(icon.getStrokeWidth());
            canvas.drawCircle(knob, y, line * 0.16f, dot);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                && !touch.contains(event.getX(), event.getY())) {
            // Only the control itself takes the touch; the rest of the bar stays out of the way.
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
