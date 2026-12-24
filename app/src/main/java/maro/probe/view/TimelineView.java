package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import maro.probe.core.Report;
import maro.probe.core.Timecode;
import maro.probe.design.Tokens;
import maro.probe.design.Units;

/**
 * The tracks timeline: a timecode axis and one bar per stream, painted in a single pass.
 *
 * <p>The bar rectangles, the tick positions and the label layouts are worked out once when the
 * tracks are set, so a redraw only issues draw calls.
 */
public final class TimelineView extends View {

    private static final int TICKS = 4;

    private final List<Report.TrackBar> bars = new ArrayList<>();
    private final List<float[]> barRects = new ArrayList<>();
    private final List<String> barLabels = new ArrayList<>();
    private final List<String> barEnds = new ArrayList<>();
    private final List<String> tickLabels = new ArrayList<>();
    private final List<Float> tickPositions = new ArrayList<>();

    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint smallPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint videoPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint audioPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF scratch = new RectF();

    private Tokens tokens;
    private boolean rtl;
    private float sweep = 1f;
    private android.animation.ValueAnimator sweepAnimator;
    private double totalSec;
    private Double fps;
    private int axisTop;
    private int rowHeight;
    private int barHeight;
    private int padding;

    public TimelineView(Context context) {
        super(context);
        labelPaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        smallPaint.setTextSize(Units.dp(context, Tokens.TYPE_CAPTION));
        linePaint.setStrokeWidth(Math.max(1f, Units.dp(context, 1f)));
        axisTop = Units.dpi(context, 34);
        rowHeight = Units.dpi(context, 40);
        barHeight = Units.dpi(context, 6);
        padding = 0;
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        labelPaint.setColor(tokens.text);
        smallPaint.setColor(tokens.textMuted);
        linePaint.setColor(tokens.divider);
        videoPaint.setColor(tokens.text);
        audioPaint.setColor(tokens.textMuted);
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        invalidate();
    }

    public void setTracks(List<Report.TrackBar> tracks, double totalSec, Double fps) {
        bars.clear();
        if (tracks != null) {
            bars.addAll(tracks);
        }
        this.totalSec = totalSec;
        this.fps = fps;
        rebuild();
        requestLayout();
        invalidate();
    }

    /** Fills the bars from the start of the file; skipped entirely when autoplay is off. */
    public void animateIn(boolean enabled) {
        if (sweepAnimator != null) {
            sweepAnimator.cancel();
        }
        if (!enabled) {
            sweep = 1f;
            invalidate();
            return;
        }
        sweep = 0f;
        sweepAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        sweepAnimator.setDuration(520L);
        sweepAnimator.setInterpolator(maro.probe.design.Motion.DEFAULT);
        sweepAnimator.addUpdateListener(value -> {
            sweep = (float) value.getAnimatedValue();
            invalidate();
        });
        sweepAnimator.start();
    }

    private void rebuild() {
        barRects.clear();
        barLabels.clear();
        barEnds.clear();
        tickLabels.clear();
        tickPositions.clear();
        if (totalSec <= 0) {
            return;
        }
        int width = getWidth();
        int left = getPaddingLeft();
        int right = width - getPaddingRight();
        int span = Math.max(1, right - left);

        // Ticks sit on whole seconds so every label is true; a fixed number of divisions rounded
        // labels up and produced duplicates that did not match their position.
        double step = niceStep(totalSec / TICKS);
        for (double seconds = 0; seconds <= totalSec + 1e-6; seconds += step) {
            float fraction = (float) (seconds / totalSec);
            tickPositions.add(rtl ? right - span * fraction : left + span * fraction);
            tickLabels.add(label(seconds, step < 1));
        }

        for (Report.TrackBar bar : bars) {
            barLabels.add(bar.label + " \u00b7 " + bar.codec);
            barEnds.add(Timecode.of(bar.endSec, fps) == null ? "" : Timecode.of(bar.endSec, fps));
            double clamped = Math.max(0, Math.min(bar.endSec, totalSec));
            float fraction = (float) (clamped / totalSec);
            float start = rtl ? right : left;
            float end = rtl ? right - span * fraction : left + span * fraction;
            barRects.add(new float[]{Math.min(start, end), Math.max(start, end)});
        }
    }

    private static double niceStep(double raw) {
        double[] steps = {0.5, 1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600};
        for (double step : steps) {
            if (step >= raw) {
                return step;
            }
        }
        return steps[steps.length - 1];
    }

    private static String label(double seconds, boolean tenths) {
        int whole = (int) Math.floor(seconds + 1e-6);
        int minutes = whole / 60;
        int rest = whole % 60;
        if (!tenths) {
            return String.format(Locale.US, "%d:%02d", minutes, rest);
        }
        double value = seconds - minutes * 60;
        return String.format(Locale.US, "%d:%04.1f", minutes, value);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width != oldWidth) {
            rebuild();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width != getWidth()) {
            rebuild();
        }
        int height = axisTop + rowHeight * Math.max(1, bars.size()) + Units.dpi(getContext(), 8);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null || totalSec <= 0) {
            return;
        }
        int left = getPaddingLeft();
        int right = getWidth() - getPaddingRight();

        for (int i = 0; i < tickLabels.size(); i++) {
            float x = tickPositions.get(i);
            canvas.drawLine(x, axisTop - Units.dp(getContext(), 6), x, axisTop + Units.dp(getContext(), 2), linePaint);
            String label = tickLabels.get(i);
            float textWidth = smallPaint.measureText(label);
            float textX;
            if (i == 0) {
                textX = rtl ? x - textWidth : x;
            } else if (i == tickLabels.size() - 1) {
                textX = rtl ? x : x - textWidth;
            } else {
                textX = x - textWidth / 2f;
            }
            canvas.drawText(label, textX, axisTop - Units.dp(getContext(), 10), smallPaint);
        }
        canvas.drawLine(left, axisTop, right, axisTop, linePaint);

        float y = axisTop + Units.dp(getContext(), 14);
        for (int index = 0; index < bars.size(); index++) {
            String label = barLabels.get(index);
            String end = barEnds.get(index);
            float labelY = y + labelPaint.getTextSize();
            float endWidth = smallPaint.measureText(end);
            if (rtl) {
                canvas.drawText(label, right - labelPaint.measureText(label), labelY, labelPaint);
                canvas.drawText(end, left, labelY, smallPaint);
            } else {
                canvas.drawText(label, left, labelY, labelPaint);
                canvas.drawText(end, right - endWidth, labelY, smallPaint);
            }

            float[] rect = barRects.get(index);
            float barTop = labelY + Units.dp(getContext(), 8);
            // The sweep is the autoplay effect: the bars fill in from the start of the file, or are
            // simply there when the switch is off.
            float swept = rect[0] + (rect[1] - rect[0]) * sweep;
            scratch.set(Math.min(rect[0], swept), barTop, Math.max(rect[0], swept), barTop + barHeight);
            float radius = barHeight / 2f;
            canvas.drawRoundRect(scratch, radius, radius, bars.get(index).isVideo ? videoPaint : audioPaint);
            y += rowHeight;
        }
    }
}
