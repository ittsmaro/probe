package maro.probe.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;
import maro.probe.text.Strings;

/** The screen before a probe: the glass bar, the link card and the one line that says what to paste. */
public final class IdleScreen extends FrameLayout {

    private final GlassBar bar;
    private final LinearLayout content;
    private final InputCardView card;
    private final Body body;
    private final LoadingView loading;

    public IdleScreen(Context context) {
        super(context);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        int side = Units.dpi(context, Tokens.GRID_DP * 2.5f);
        content.setPadding(side, GlassBar.height(context) + Units.dpi(context, Tokens.GRID_DP * 2f),
                side, side);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new InputCardView(context);
        content.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        body = new Body(context);
        content.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        loading = new LoadingView(context);
        loading.setVisibility(GONE);
        content.addView(loading, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bar = new GlassBar(context);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, GlassBar.height(context),
                android.view.Gravity.TOP));
        bar.watch(content);
        post(bar::capture);
    }

    public GlassBar glassBar() {
        return bar;
    }

    /** Swaps the idle line for the moving indicator while a probe is in flight. */
    public void setLoading(boolean running) {
        loading.setVisibility(running ? VISIBLE : GONE);
        body.setVisibility(running ? GONE : VISIBLE);
        if (running) {
            loading.start();
        } else {
            loading.stop();
        }
    }

    public void setTokens(Tokens tokens) {
        setBackgroundColor(tokens.window);
        bar.setTokens(tokens);
        card.setTokens(tokens);
        body.setTokens(tokens);
        loading.setTokens(tokens);
        post(bar::capture);
    }

    public void setRtl(boolean rtl) {
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        bar.setRtl(rtl);
        card.setRtl(rtl);
        body.setRtl(rtl);
    }

    public void setStrings(Strings strings) {
        bar.header().setSubtitle(strings.get("app.subtitle"));
        card.setStrings(
                strings.get("input.label"),
                strings.get("input.placeholder"),
                strings.get("action.inspect"),
                strings.get("action.paste"));
        body.setText(strings.get("idle.title"), strings.get("idle.body"));
        loading.setCaption(strings.get("loading.body"));
        post(bar::capture);
    }

    public HeaderView header() {
        return bar.header();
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
            Paint.Align align = rtl ? Paint.Align.RIGHT : Paint.Align.LEFT;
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
