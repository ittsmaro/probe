package maro.probe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Draws the launcher layers from the real resources, so the vector itself is checked, not a copy. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class IconRenderTest {

    @Test
    public void theLauncherLayersDraw() throws Exception {
        android.content.Context context = ApplicationProvider.getApplicationContext();
        int size = 432;
        Bitmap composed = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(composed);
        canvas.drawColor(Color.parseColor("#10233A"));
        Drawable foreground = context.getDrawable(R.drawable.ic_launcher_foreground);
        foreground.setBounds(0, 0, size, size);
        foreground.draw(canvas);
        write(composed, "build/icon-adaptive.png");

        Bitmap mono = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas monoCanvas = new Canvas(mono);
        Drawable monochrome = context.getDrawable(R.drawable.ic_launcher_monochrome);
        monochrome.setBounds(0, 0, size, size);
        monochrome.draw(monoCanvas);
        write(mono, "build/icon-monochrome.png");

        Drawable legacy = context.getDrawable(R.mipmap.ic_launcher);
        Bitmap legacyBitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        Canvas legacyCanvas = new Canvas(legacyBitmap);
        legacy.setBounds(0, 0, 192, 192);
        legacy.draw(legacyCanvas);
        write(legacyBitmap, "build/icon-legacy.png");
    }

    private static void write(Bitmap bitmap, String path) throws Exception {
        try (FileOutputStream out = new FileOutputStream(new File(path))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
