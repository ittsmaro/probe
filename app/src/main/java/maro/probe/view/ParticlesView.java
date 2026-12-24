package maro.probe.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Random;

import maro.probe.design.Motion;
import maro.probe.design.Tokens;
import maro.probe.design.Units;

/**
 * The small burst that marks a result arriving: a handful of dots that rise, spread and fade.
 *
 * <p>Fixed arrays sized once, no allocation while drawing, and the whole thing is skipped when the
 * effects switch has particles off.
 */
public final class ParticlesView extends View {

    private static final int COUNT = 22;
    private static final long DURATION = 900L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] startX = new float[COUNT];
    private final float[] startY = new float[COUNT];
    private final float[] driftX = new float[COUNT];
    private final float[] driftY = new float[COUNT];
    private final float[] radius = new float[COUNT];
    private final Random random = new Random();

    private Tokens tokens;
    private float progress = 1f;
    private ValueAnimator animator;

    public ParticlesView(Context context) {
        super(context);
        setWillNotDraw(false);
        for (int i = 0; i < COUNT; i++) {
            radius[i] = Units.dp(context, 1.5f + random.nextFloat() * 2.5f);
        }
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        invalidate();
    }

    /** Fires the burst from the given point, in this view's coordinates. */
    public void burst(float originX, float originY) {
        for (int i = 0; i < COUNT; i++) {
            startX[i] = originX + (random.nextFloat() - 0.5f) * Units.dp(getContext(), 90f);
            startY[i] = originY;
            driftX[i] = (random.nextFloat() - 0.5f) * Units.dp(getContext(), 120f);
            driftY[i] = -Units.dp(getContext(), 40f + random.nextFloat() * 120f);
        }
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(DURATION);
        animator.setInterpolator(Motion.EASE_OUT_QUINT);
        animator.addUpdateListener(value -> {
            progress = (float) value.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null || progress >= 1f) {
            return;
        }
        paint.setColor(tokens.accent);
        int alpha = (int) (255 * (1f - progress));
        paint.setAlpha(alpha);
        for (int i = 0; i < COUNT; i++) {
            float x = startX[i] + driftX[i] * progress;
            float y = startY[i] + driftY[i] * progress;
            canvas.drawCircle(x, y, radius[i], paint);
        }
    }
}
