package maro.probe.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;

import maro.probe.design.Tokens;
import maro.probe.design.Units;

/**
 * The bar at the top of a screen, with the content behind it blurred underneath.
 *
 * <p>What sits behind the bar is captured into a bitmap, handed to {@link BlurHeaderView}, which
 * downscales it to a fifteenth, blurs it off the main thread and draws it back upscaled. That path
 * runs on every API level the app supports, Android 10 included; {@link BlurHeaderView#hasLiveBlur()}
 * and {@link BlurHeaderView#hasShaderBlur()} mark where the platform could take over, and the app
 * does not use those paths yet. With the blur switch off the bar simply paints its own surface.
 */
public final class GlassBar extends FrameLayout {

    private final BlurHeaderView blur;
    private final HeaderView bar;
    private View behind;
    private Bitmap capture;
    private Canvas captureCanvas;
    private boolean blurEnabled = true;
    private boolean transparent;

    public GlassBar(Context context) {
        super(context);
        blur = new BlurHeaderView(context);
        addView(blur, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        bar = new HeaderView(context);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setWillNotDraw(false);
    }

    public HeaderView header() {
        return bar;
    }

    public void setTokens(Tokens tokens) {
        bar.setTokens(tokens);
        setBackgroundColor(tokens.window);
    }

    public void setRtl(boolean rtl) {
        bar.setRtl(rtl);
    }

    /** True once the bar has decided to blur what is behind it instead of painting a flat fill. */
    public void setBlurEnabled(boolean enabled) {
        this.blurEnabled = enabled;
        blur.setBlurEnabled(enabled);
        bar.setOverBlur(enabled);
        invalidate();
    }

    public boolean isBlurEnabled() {
        return blurEnabled;
    }

    /** The scrolling content this bar sits over; captures of it become the backdrop. */
    public void watch(View scrollingContent) {
        this.behind = scrollingContent;
    }

    /** Re-captures the strip behind the bar. Cheap to call on scroll: it only copies the bar's height. */
    public void capture() {
        if (!blurEnabled || behind == null || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        if (capture == null || capture.getWidth() != getWidth() || capture.getHeight() != getHeight()) {
            capture = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            captureCanvas = new Canvas(capture);
        }
        capture.eraseColor(0);
        captureCanvas.save();
        captureCanvas.clipRect(0, 0, getWidth(), getHeight());
        // The content draws in its own space, so the top of the viewport lands at the top of the
        // bitmap and the bar gets exactly the pixels it covers.
        captureCanvas.translate(-behind.getLeft(), -behind.getTop());
        behind.draw(captureCanvas);
        captureCanvas.restore();
        blur.setBackdrop(capture);
    }

    /**
     * Captures and blurs on this thread. The live path hands the work to the blur thread and paints
     * the veil until it lands; this is for a still image, where the next frame may never come.
     */
    public void captureNow() {
        if (behind == null || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        if (capture == null || capture.getWidth() != getWidth() || capture.getHeight() != getHeight()) {
            capture = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            captureCanvas = new Canvas(capture);
        }
        capture.eraseColor(0);
        captureCanvas.save();
        captureCanvas.clipRect(0, 0, getWidth(), getHeight());
        captureCanvas.translate(-behind.getLeft(), -behind.getTop());
        behind.draw(captureCanvas);
        captureCanvas.restore();
        if (!blurEnabled) {
            return;
        }
        int width = Math.max(1, getWidth() / BlurHeaderView.DOWNSCALE);
        int height = Math.max(1, getHeight() / BlurHeaderView.DOWNSCALE);
        blur.setBackdropNow(BlurHeaderView.blur(Bitmap.createScaledBitmap(capture, width, height, true)));
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        capture = null;
        captureCanvas = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
    }

    /** The height every screen reserves for the bar. */
    public static int height(Context context) {
        return Units.dpi(context, HeaderView.heightDp());
    }
}
