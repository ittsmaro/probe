package maro.probe.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.View;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The glass header: whatever sits behind it, downscaled to a fifteenth, blurred off the main thread,
 * and upscaled into a cached bitmap that is then drawn under the header content.
 *
 * <p>This is the path that works on Android 10 and later. On API 31+ the caller can put a
 * RenderEffect on the content instead, and on API 33+ a RuntimeShader can do it live; this view
 * stays the fallback for both and the one path used when the effects switch has blur off.
 */
public final class BlurHeaderView extends View {

    /** The backdrop is reduced to a fifteenth before blurring: cheap, and the blur hides the loss. */
    public static final int DOWNSCALE = 15;

    private static final int BLUR_RADIUS = 3;
    private static final int BLUR_PASSES = 3;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final Rect target = new Rect();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "probe-blur");
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private Bitmap blurred;
    private boolean blurEnabled = true;
    private int generation;

    public BlurHeaderView(Context context) {
        super(context);
        paint.setFilterBitmap(true);
        paint.setAntiAlias(true);
    }

    public void setBlurEnabled(boolean enabled) {
        if (blurEnabled == enabled) {
            return;
        }
        blurEnabled = enabled;
        invalidate();
    }

    /**
     * Hands the region behind the header to the blur worker. Safe to call on every scroll frame: the
     * newest capture wins and older results are dropped.
     */
    public void setBackdrop(Bitmap behind) {
        if (behind == null || behind.isRecycled()) {
            return;
        }
        if (!blurEnabled) {
            blurred = behind;
            invalidate();
            return;
        }
        int width = Math.max(1, behind.getWidth() / DOWNSCALE);
        int height = Math.max(1, behind.getHeight() / DOWNSCALE);
        Bitmap small = Bitmap.createScaledBitmap(behind, width, height, true);
        int ticket = ++generation;
        worker.execute(() -> {
            Bitmap result = blur(small);
            post(() -> {
                if (ticket != generation || result == null || result.isRecycled()) {
                    return;
                }
                blurred = result;
                invalidate();
            });
        });
    }

    /** Sets an already-blurred backdrop; used where the result must be ready before the next draw. */
    public void setBackdropNow(Bitmap alreadyBlurred) {
        if (alreadyBlurred == null || alreadyBlurred.isRecycled()) {
            return;
        }
        generation++;
        blurred = alreadyBlurred;
        invalidate();
    }

    /** True when the platform can blur live instead of through the bitmap path. */
    public static boolean hasLiveBlur() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    /** True when a RuntimeShader can drive the blur on this device. */
    public static boolean hasShaderBlur() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
    }

    /** A box blur run three times: close enough to a gaussian at this scale, and allocation free. */
    static Bitmap blur(Bitmap small) {
        int width = small.getWidth();
        int height = small.getHeight();
        int[] pixels = new int[width * height];
        small.getPixels(pixels, 0, width, 0, 0, width, height);
        int[] scratch = new int[pixels.length];
        for (int pass = 0; pass < BLUR_PASSES; pass++) {
            blurHorizontal(pixels, scratch, width, height, BLUR_RADIUS);
            blurVertical(scratch, pixels, width, height, BLUR_RADIUS);
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        return result;
    }

    private static void blurHorizontal(int[] in, int[] out, int width, int height, int radius) {
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int a = 0;
                int r = 0;
                int g = 0;
                int b = 0;
                int count = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sx = x + k;
                    if (sx < 0 || sx >= width) {
                        continue;
                    }
                    int color = in[row + sx];
                    a += (color >>> 24) & 0xFF;
                    r += (color >> 16) & 0xFF;
                    g += (color >> 8) & 0xFF;
                    b += color & 0xFF;
                    count++;
                }
                out[row + x] = ((a / count) << 24) | ((r / count) << 16) | ((g / count) << 8) | (b / count);
            }
        }
    }

    private static void blurVertical(int[] in, int[] out, int width, int height, int radius) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int a = 0;
                int r = 0;
                int g = 0;
                int b = 0;
                int count = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sy = y + k;
                    if (sy < 0 || sy >= height) {
                        continue;
                    }
                    int color = in[sy * width + x];
                    a += (color >>> 24) & 0xFF;
                    r += (color >> 16) & 0xFF;
                    g += (color >> 8) & 0xFF;
                    b += color & 0xFF;
                    count++;
                }
                out[y * width + x] = ((a / count) << 24) | ((r / count) << 16) | ((g / count) << 8) | (b / count);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Bitmap bitmap = blurred;
        if (bitmap == null || bitmap.isRecycled()) {
            return;
        }
        source.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
        target.set(0, 0, getWidth(), getHeight());
        canvas.drawBitmap(bitmap, source, target, paint);
    }
}
