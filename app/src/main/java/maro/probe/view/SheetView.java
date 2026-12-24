package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;

/**
 * A sheet over the screen: a scrim, a rounded panel, a title, a scrolling body and one row of
 * actions. Dragging it down past a sixth of its height dismisses it, with the haptic fired before
 * the commit rather than after.
 */
public final class SheetView extends FrameLayout {

    public interface Listener {
        void onDismiss();
    }

    private final Paint scrimPaint = new Paint();
    private final Path clip = new Path();
    private final LinearLayout panel;
    private final TextView title;
    private final TextView body;
    private final ScrollView scroll;
    private final LinearLayout actions;
    private final float radius;

    private Tokens tokens;
    private boolean rtl;
    private Listener listener;
    private float dragStart;
    private float scrimAlpha = 1f;
    private boolean hapticFired;

    public SheetView(Context context) {
        super(context);
        setWillNotDraw(false);
        radius = Units.dp(context, Tokens.RADIUS_DP * 1.5f);

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        int padding = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        panel.setPadding(padding, padding, padding, padding);

        title = new TextView(context);
        title.setTextSize(Tokens.TYPE_LARGE);
        title.setTypeface(Typefaces.medium(context));
        panel.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        body = new TextView(context);
        body.setTextSize(Tokens.TYPE_BODY);
        body.setTypeface(Typefaces.regular(context));
        body.setLineSpacing(Units.dp(context, 4f), 1f);
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 1.5f);
        panel.addView(scroll, scrollParams);

        actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 2f);
        panel.addView(actions, actionParams);

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        panelParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 9f);
        panelParams.gravity = Gravity.BOTTOM;
        addView(panel, panelParams);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        scrimPaint.setColor(tokens.scrim);
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(tokens.surfaceRaised);
        sheet.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        panel.setBackground(sheet);
        title.setTextColor(tokens.text);
        body.setTextColor(tokens.textSecondary);
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        title.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        body.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        actions.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
    }

    public void setContent(String heading, CharSequence text) {
        title.setText(heading);
        body.setText(text);
    }

    /** Replaces the action row with the given buttons, primary last so it sits at the end edge. */
    /**
     * The actions, primary first. The primary sits at the start edge of the reading direction:
     * left in English, right in Arabic.
     */
    public void setActions(ProbeButton primary, ProbeButton... secondary) {
        actions.removeAllViews();
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        java.util.List<ProbeButton> ordered = new java.util.ArrayList<>();
        ordered.add(primary);
        for (ProbeButton button : secondary) {
            ordered.add(button);
        }
        if (rtl) {
            java.util.Collections.reverse(ordered);
        }
        for (ProbeButton button : ordered) {
            if (tokens != null) {
                button.setTokens(tokens);
            }
            button.setRtl(rtl);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            params.leftMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            params.rightMargin = Units.dpi(getContext(), Tokens.GRID_DP / 2);
            actions.addView(button, params);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        int margin = Units.dpi(getContext(), Tokens.GRID_DP * 9f);
        int max = Math.max(1, height - margin);
        panel.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
        if (panel.getMeasuredHeight() > max) {
            panel.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    /** Rises from the bottom edge while the scrim fades in: the sheet arrives, it does not appear. */
    public void animateIn(boolean enabled) {
        if (!enabled) {
            scrimAlpha = 1f;
            panel.setTranslationY(0f);
            invalidate();
            return;
        }
        scrimAlpha = 0f;
        panel.setTranslationY(Units.dp(getContext(), 96f));
        android.animation.ValueAnimator fade = android.animation.ValueAnimator.ofFloat(0f, 1f);
        fade.setDuration(220L);
        fade.setInterpolator(maro.probe.design.Motion.DEFAULT);
        fade.addUpdateListener(value -> {
            scrimAlpha = (float) value.getAnimatedValue();
            invalidate();
        });
        fade.start();
        panel.animate()
                .translationY(0f)
                .setDuration(280L)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.05f))
                .start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        scrimPaint.setAlpha((int) (255 * scrimAlpha * (tokens == null ? 1f : 0.6f)));
        canvas.drawRect(0, 0, getWidth(), getHeight(), scrimPaint);
        super.onDraw(canvas);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragStart = event.getRawY();
                hapticFired = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float delta = event.getRawY() - dragStart;
                if (delta > 0) {
                    panel.setTranslationY(delta);
                    // The haptic fires as the drag crosses the point where letting go would
                    // dismiss: the user feels the commit before it happens, not after.
                    float limit = panel.getHeight() * Units.DISMISS_HEIGHT_FRACTION;
                    if (!hapticFired && delta >= limit * 0.8f) {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        hapticFired = true;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float moved = panel.getTranslationY();
                float limit = panel.getHeight() * Units.DISMISS_HEIGHT_FRACTION;
                if (moved > limit && listener != null) {
                    listener.onDismiss();
                } else {
                    panel.animate().translationY(0f).setDuration(200L).start();
                }
                return true;
            default:
                return true;
        }
    }
}
