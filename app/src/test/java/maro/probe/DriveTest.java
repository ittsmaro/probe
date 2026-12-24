package maro.probe;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

import maro.probe.view.IdleScreen;

/** Drives the 1.2.0 activity the way a person does, and reports what the screen shows. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class DriveTest {

    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    @Test
    public void theInspectButtonReachesTheResult() {
        org.junit.Assume.assumeTrue("this check needs a build with the key baked in",
                BuildConfig.SHOTSTACK_KEY != null && !BuildConfig.SHOTSTACK_KEY.trim().isEmpty());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                assertNotNull("no idle screen", idle);
                idle.card().field().setText(LINK);
                idle.card().inspectButton().performClick();
            });
            View layer = awaitVisible(scenario, "maro.probe.view.ResultLayer", 60);
            if (layer == null) {
                System.out.println("RESULT: nothing appeared. Screen text: " + texts(scenario));
            } else {
                System.out.println("RESULT: a layer appeared. Screen text: " + texts(scenario));
            }
            assertNotNull("no result layer appeared within a minute", layer);
        }
    }

    @Test
    public void theInspectButtonShowsThatItStarted() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                idle.card().field().setText(LINK);
                idle.card().inspectButton().performClick();
                assertTrue("the button stayed enabled, so the tap gave no sign it worked",
                        !idle.card().inspectButton().isEnabled());
                assertTrue("the button kept its label, so the screen looked frozen",
                        idle.card().inspectButton().label().toLowerCase().contains("check")
                                || idle.card().inspectButton().label().contains("الفحص"));
            });
        }
    }

    private static View awaitVisible(ActivityScenario<MainActivity> scenario, String className, int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            ShadowLooper.shadowMainLooper().idle();
            final View[] hit = new View[1];
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                View v = findByName(content, className);
                if (v != null && v.getVisibility() == View.VISIBLE) {
                    hit[0] = v;
                }
            });
            if (hit[0] != null) {
                return hit[0];
            }
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return null;
    }

    private static String texts(ActivityScenario<MainActivity> scenario) {
        final List<String> out = new ArrayList<>();
        scenario.onActivity(activity -> collect(activity.findViewById(android.R.id.content), out));
        return out.toString();
    }

    private static void collect(View v, List<String> out) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.length() > 0) {
                out.add(t.toString());
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static View find(View v, Class<?> type) {
        if (type.isInstance(v)) {
            return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = find(g.getChildAt(i), type);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    private static View findByName(View v, String className) {
        if (v.getClass().getName().equals(className)) {
            return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View hit = findByName(g.getChildAt(i), className);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }
}
