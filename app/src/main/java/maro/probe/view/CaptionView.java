package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.view.View;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;

/** The file name and the link it came from, above the tiles. */
public final class CaptionView extends View {

    private final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint link = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Tokens tokens;
    private boolean rtl;
    private String fileName = "";
    private String linkText = "";

    public CaptionView(Context context) {
        super(context);
        name.setTextSize(Units.dp(context, Tokens.TYPE_LARGE));
        name.setTypeface(Typefaces.medium(context));
        link.setTextSize(Units.dp(context, Tokens.TYPE_SECONDARY));
        link.setTypeface(Typefaces.regular(context));
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        invalidate();
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        invalidate();
    }

    public void setContent(String fileName, String linkText) {
        this.fileName = fileName == null ? "" : fileName;
        this.linkText = linkText == null ? "" : linkText;
        // Drawn text is invisible to a screen reader and to uiautomator; the description carries it.
        setContentDescription((this.fileName + " " + this.linkText).trim());
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Units.dpi(getContext(), Tokens.TYPE_LARGE * 2.6f);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (tokens == null) {
            return;
        }
        name.setColor(tokens.text);
        link.setColor(tokens.textMuted);
        Paint.Align align = rtl ? Paint.Align.RIGHT : Paint.Align.LEFT;
        name.setTextAlign(align);
        link.setTextAlign(align);
        float x = rtl ? getWidth() : 0;
        String shown = TextUtils.ellipsize(fileName, new android.text.TextPaint(name), getWidth(),
                TextUtils.TruncateAt.MIDDLE).toString();
        String shownLink = TextUtils.ellipsize(linkText, new android.text.TextPaint(link), getWidth(),
                TextUtils.TruncateAt.MIDDLE).toString();
        float base = Units.dp(getContext(), Tokens.TYPE_LARGE * 1.2f);
        canvas.drawText(shown, x, base, name);
        canvas.drawText(shownLink, x, base + Units.dp(getContext(), Tokens.TYPE_SECONDARY * 1.6f), link);
    }
}
