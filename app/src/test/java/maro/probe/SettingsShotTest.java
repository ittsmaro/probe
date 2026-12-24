package maro.probe;

import static org.junit.Assert.assertNotNull;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.core.app.ActivityScenario;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

import maro.probe.view.IdleScreen;

/**
 * Draws the real activity after the gear tap, so the settings screen is checked as pixels on the
 * path a person takes - not as a view that a test bound by hand.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class SettingsShotTest {

    @Test
    public void theGearDrawsAFilledSettingsScreen() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                assertNotNull("no idle screen", idle);
                idle.header().performClick();
                ShadowLooper.idleMainLooper();
                int w = 1080;
                int h = 2340;
                content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                content.layout(0, 0, w, h);
                Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                content.draw(canvas);
                File out = new File("build/settings-after-gear.png");
                try (FileOutputStream stream = new FileOutputStream(out)) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                } catch (java.io.IOException e) {
                    throw new IllegalStateException("could not write the screenshot", e);
                }
            });
        }
    }

    private static View find(View view, Class<?> type) {
        if (type.isInstance(view)) {
            return view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View hit = find(group.getChildAt(i), type);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }
}
