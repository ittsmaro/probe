package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

import maro.probe.core.Report;
import maro.probe.design.Motion;
import maro.probe.design.Tokens;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/**
 * A numbered section: the title block, the curated rows, and the rest of the fields behind one
 * disclosure that opens with an animated height.
 *
 * <p>The header is painted by this view; each row below it is a {@link RowView}, so a section of
 * forty rows is forty flat views with no nesting and nothing inflated.
 */
public final class SectionView extends ViewGroup {

    private final List<RowView> rows = new ArrayList<>();
    private final List<Report.Row> curated = new ArrayList<>();
    private final List<Report.Row> extra = new ArrayList<>();

    private final TextPaint numberPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint notePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint morePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private Layout titleLayout;
    private Layout noteLayout;
    private Layout moreLayout;
    private String numberText = "";

    private Tokens tokens;
    private Strings strings;
    private boolean rtl;
    private boolean expanded;
    private float expansion;

    private int padding;
    private int gap;
    private int headerHeight;
    private int moreHeight;
    private int disclosureHeight;
    private String moreClosed = "";
    private String moreOpen = "";
    private final Runnable animationTick = new Runnable() {
        @Override
        public void run() {
            requestLayout();
            invalidate();
        }
    };

    public SectionView(Context context) {
        super(context);
        setWillNotDraw(false);
        numberPaint.setTextSize(Units.dp(context, Tokens.TYPE_CAPTION));
        titlePaint.setTextSize(Units.dp(context, Tokens.TYPE_LARGE));
        notePaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        morePaint.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        padding = Units.dpi(context, Tokens.GRID_DP * 2);
        gap = Units.dpi(context, Tokens.GRID_DP);
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        numberPaint.setColor(tokens.textMuted);
        titlePaint.setColor(tokens.text);
        notePaint.setColor(tokens.textMuted);
        morePaint.setColor(tokens.accent);
        for (RowView row : rows) {
            row.setTokens(tokens);
        }
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        for (RowView row : rows) {
            row.setRtl(rtl);
        }
        rebuildHeader();
        invalidate();
    }

    public void bind(Report.Section section, Strings strings) {
        this.strings = strings;
        this.sectionTitle = section.title == null ? "" : section.title;
        this.sectionNote = section.note == null ? "" : section.note;
        numberText = String.format(java.util.Locale.US, "%02d", section.number);
        curated.clear();
        curated.addAll(section.curated);
        extra.clear();
        extra.addAll(section.extra);
        moreClosed = strings.format("row.all", extra.size());
        moreOpen = strings.get("row.less");

        removeAllViews();
        rows.clear();
        for (int index = 0; index < curated.size() + extra.size(); index++) {
            RowView row = new RowView(getContext());
            if (tokens != null) {
                row.setTokens(tokens);
            }
            row.setRtl(rtl);
            addView(row);
            rows.add(row);
        }
        applyRows();
        rebuildHeader();
        requestLayout();
    }

    /** The extra rows stay laid out; the section's own height decides how many of them are visible. */
    private int extraHeight() {
        int height = 0;
        for (int index = curated.size(); index < rows.size(); index++) {
            height += rows.get(index).getMeasuredHeight();
        }
        return height;
    }

    private void applyRows() {
        for (int index = 0; index < rows.size(); index++) {
            Report.Row row = index < curated.size() ? curated.get(index) : extra.get(index - curated.size());
            rows.get(index).setContent(row.label, row.value);
        }
    }

    private void rebuildHeader() {
        int width = getWidth() - padding * 2;
        if (width <= 0) {
            return;
        }
        titleLayout = layout(sectionTitle, titlePaint, width, 1);
        noteLayout = layout(sectionNote, notePaint, width, 2);
        moreLayout = layout(expanded ? moreOpen : moreClosed, morePaint, width, 1);
        headerHeight = heightOf(titleLayout) + gap / 2 + heightOf(noteLayout);
        disclosureHeight = heightOf(moreLayout) + gap;
    }

    private String sectionTitle = "";
    private String sectionNote = "";

    private static int heightOf(Layout layout) {
        return layout == null ? 0 : layout.getHeight();
    }

    private Layout layout(String text, TextPaint paint, int maxWidth, int maxLines) {
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        CharSequence ellipsized = TextUtils.ellipsize(text, paint, (float) maxWidth * maxLines, TextUtils.TruncateAt.END);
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

    /** Opens or closes the remaining fields with one animator on one float. */
    public void toggleExpanded() {
        expanded = !expanded;
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(expansion, expanded ? 1f : 0f);
        animator.setDuration(Motion.DURATION_LIST_ITEM);
        animator.setInterpolator(Motion.LIST_ITEM);
        animator.addUpdateListener(value -> {
            expansion = (float) value.getAnimatedValue();
            applyRows();
            requestLayout();
        });
        animator.start();
        rebuildHeader();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int inner = Math.max(1, width - padding * 2);
        int childWidth = MeasureSpec.makeMeasureSpec(inner, MeasureSpec.EXACTLY);

        for (RowView row : rows) {
            row.measure(childWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        }
        int curatedHeight = 0;
        for (int index = 0; index < curated.size() && index < rows.size(); index++) {
            curatedHeight += rows.get(index).getMeasuredHeight();
        }
        int height = padding + headerHeight + gap + curatedHeight
                + Math.round(extraHeight() * expansion) + disclosureHeight + padding;
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int y = padding + headerHeight + gap;
        int childLeft = padding;
        int childRight = right - left - padding;
        for (RowView row : rows) {
            row.layout(childLeft, y, childRight, y + row.getMeasuredHeight());
            y += row.getMeasuredHeight();
        }
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width != oldWidth) {
            rebuildHeader();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null) {
            return;
        }
        float y = padding;
        float textLeft = rtl ? getWidth() - padding : padding;
        canvas.drawText(numberText, rtl ? textLeft - numberPaint.measureText(numberText) : textLeft,
                y + numberPaint.getTextSize(), numberPaint);
        y += numberPaint.getTextSize() + gap / 2f;
        if (titleLayout != null) {
            draw(canvas, titleLayout, padding, y);
            y += titleLayout.getHeight() + gap / 2f;
        }
        if (noteLayout != null) {
            draw(canvas, noteLayout, padding, y);
        }
        if (moreLayout != null) {
            float moreY = getHeight() - padding - moreLayout.getHeight();
            draw(canvas, moreLayout, padding, moreY);
        }
    }

    private void draw(Canvas canvas, Layout layout, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float y = event.getY();
            if (y > getHeight() - padding - disclosureHeight && y < getHeight()) {
                toggleExpanded();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    public void setSectionText(String title, String note) {
        sectionTitle = title;
        sectionNote = note;
        rebuildHeader();
    }
}
