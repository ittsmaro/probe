package maro.probe.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

import maro.probe.design.Motion;
import maro.probe.design.Tokens;
import maro.probe.design.Units;

/** Three dots that pulse in sequence while a probe is in flight. Nothing static, nothing spinning. */
public final class LoadingView extends View {

    private static final int DOTS = 3;
    private static final long PERIOD = 900L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] phase = new float[DOTS];

    private Tokens tokens;
    private String caption = "";
    private final Paint captionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float time;

    public LoadingView(Context context) {
        super(context);
        captionPaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        captionPaint.setTypeface(maro.probe.design.Typefaces.regular(context));
        for (int i = 0; i < DOTS; i++) {
            phase[i] = i / (float) DOTS;
        }
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        captionPaint.setColor(tokens.textSecondary);
        invalidate();
    }

    public void setCaption(String caption) {
        this.caption = caption == null ? "" : caption;
        invalidate();
    }

    public void start() {
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(PERIOD);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> {
            time = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    public void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null) {
            return;
        }
        float dotRadius = Units.dp(getContext(), 3.5f);
        float spacing = Units.dp(getContext(), 14f);
        float totalWidth = (DOTS - 1) * spacing;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float startX = rtl ? getWidth() - totalWidth : 0;
        float direction = rtl ? -1f : 1f;
        float y = Units.dp(getContext(), Tokens.TYPE_BODY);
        paint.setColor(tokens.accent);
        for (int i = 0; i < DOTS; i++) {
            float local = (time + phase[i]) % 1f;
            // A dot is brightest in the middle of its own turn.
            float wave = (float) Math.sin(local * Math.PI);
            paint.setAlpha((int) (70 + 185 * wave));
            canvas.drawCircle(startX + direction * i * spacing, y, dotRadius * (0.8f + 0.4f * wave), paint);
        }
        if (!caption.isEmpty()) {
            captionPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            float x = rtl ? getWidth() : 0;
            canvas.drawText(caption, x, y + Units.dp(getContext(), Tokens.TYPE_SECONDARY * 2.2f), captionPaint);
        }
    }
}
