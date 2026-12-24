package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/** The screen before a probe: the header, the link card and the one line that says what to paste. */
public final class IdleScreen extends LinearLayout {

    private final HeaderView header;
    private final InputCardView card;
    private final Body body;

    public IdleScreen(Context context) {
        super(context);
        setOrientation(VERTICAL);
        header = new HeaderView(context);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        int side = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        card = new InputCardView(context);
        LayoutParams cardParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cardParams.leftMargin = side;
        cardParams.rightMargin = side;
        cardParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 2f);
        addView(card, cardParams);

        body = new Body(context);
        LayoutParams bodyParams = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
        bodyParams.leftMargin = side;
        bodyParams.rightMargin = side;
        addView(body, bodyParams);
    }

    public void setTokens(Tokens tokens) {
        setBackgroundColor(tokens.window);
        header.setTokens(tokens);
        card.setTokens(tokens);
        body.setTokens(tokens);
    }

    public void setRtl(boolean rtl) {
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        header.setRtl(rtl);
        card.setRtl(rtl);
        body.setRtl(rtl);
    }

    public void setStrings(Strings strings) {
        header.setSubtitle(strings.get("app.subtitle"));
        card.setStrings(
                strings.get("input.label"),
                strings.get("input.placeholder"),
                strings.get("action.inspect"),
                strings.get("action.paste"));
        body.setText(strings.get("idle.title"), strings.get("idle.body"));
    }

    public HeaderView header() {
        return header;
    }

    public InputCardView card() {
        return card;
    }

    /** The idle line: a heading and one paragraph, wrapped by hand and painted in one pass. */
    private static final class Body extends View {

        private final Paint heading = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paragraph = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.text.TextPaint measure = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<String> lines = new java.util.ArrayList<>();

        private Tokens tokens;
        private boolean rtl;
        private String title = "";
        private String text = "";

        Body(Context context) {
            super(context);
            heading.setTextSize(Units.dp(context, Tokens.TYPE_LARGE));
            heading.setTypeface(Typefaces.medium(context));
            paragraph.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
            paragraph.setTypeface(Typefaces.regular(context));
            measure.setTextSize(Units.dp(context, Tokens.TYPE_BODY));
        }

        void setTokens(Tokens tokens) {
            this.tokens = tokens;
            invalidate();
        }

        void setRtl(boolean rtl) {
            this.rtl = rtl;
            wrap();
            invalidate();
        }

        void setText(String title, String text) {
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
            wrap();
            invalidate();
        }

        private void wrap() {
            lines.clear();
            if (text.isEmpty() || getWidth() <= 0) {
                return;
            }
            float max = getWidth();
            StringBuilder current = new StringBuilder();
            for (String word : text.split(" ")) {
                String next = current.length() == 0 ? word : current + " " + word;
                if (measure.measureText(next) > max && current.length() > 0) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(next);
                }
            }
            if (current.length() > 0) {
                lines.add(current.toString());
            }
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            wrap();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (tokens == null) {
                return;
            }
            heading.setColor(tokens.text);
            paragraph.setColor(tokens.textSecondary);
            android.graphics.Paint.Align align = rtl
                    ? android.graphics.Paint.Align.RIGHT
                    : android.graphics.Paint.Align.LEFT;
            heading.setTextAlign(align);
            paragraph.setTextAlign(align);
            float x = rtl ? getWidth() : 0;
            float y = Units.dp(getContext(), Tokens.GRID_DP * 4f);
            canvas.drawText(title, x, y, heading);
            y += Units.dp(getContext(), Tokens.TYPE_LARGE);
            for (String line : lines) {
                canvas.drawText(line, x, y, paragraph);
                y += Units.dp(getContext(), Tokens.TYPE_BODY * 1.45f);
            }
        }
    }
}
