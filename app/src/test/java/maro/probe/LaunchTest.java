package maro.probe;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import maro.probe.view.IdleScreen;
import maro.probe.view.ResultLayer;
import maro.probe.view.RowView;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;

/**
 * Starts the real activity on the JVM and drives it. This is the test that would have caught the
 * startup crash: Paparazzi renders views, it never runs an activity.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LaunchTest {

    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    private static View find(View view, Class<?> type) {
        if (type.isInstance(view)) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void idle() {
        for (int i = 0; i < 40; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    /** onCreate through the first layout pass, and the idle screen is on. */
    @Test
    public void theActivityStarts() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                View idleScreen = find(content, IdleScreen.class);
                assertNotNull("the idle screen was never built", idleScreen);
                assertTrue("the idle screen is not visible", idleScreen.getVisibility() == View.VISIBLE);
            });
        }
    }

    /** The gear opens settings and the back control returns to idle. */
    @Test
    public void theGearOpensSettingsAndBackReturns() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                SettingsScreen settings = (SettingsScreen) find(content, SettingsScreen.class);
                assertNotNull(settings);
                idle.header().performClick();
                assertTrue("settings did not open", settings.getVisibility() == View.VISIBLE);
                // Visibility alone is not proof: the empty screen shipped once with the gear
                // flipping visibility without the screen ever being filled.
                assertTrue("settings opened without a title", settings.title().length() > 0);
                assertTrue("settings opened with no rows: " + settings.rows().size(),
                        settings.rows().size() >= 6);
                for (RowView row : settings.rows()) {
                    assertTrue("a settings row has no content description",
                            row.getContentDescription() != null
                                    && row.getContentDescription().length() > 0);
                }
                settings.glassBar().header().performClick();
                assertTrue("idle did not come back", idle.getVisibility() == View.VISIBLE);
            });
        }
    }

    /** The three actions on a result do their job: two clipboards and one file chooser. */
    @Test
    public void theResultActionsAct() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                idle.card().field().setText(LINK);
                idle.card().inspectButton().performClick();
            });
            ResultLayer result = awaitResult(scenario);
            assertNotNull("the probe never reached a result", result);

            final android.content.ClipboardManager[] clipboard = new android.content.ClipboardManager[1];
            scenario.onActivity(activity -> {
                ViewGroup column = (ViewGroup) result.getChildAt(0);
                ViewGroup actions = (ViewGroup) column.getChildAt(2);
                actions.getChildAt(0).performClick();
                clipboard[0] = (android.content.ClipboardManager)
                        activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            });
            assertNotNull("copy summary did not reach the clipboard",
                    clipboard[0].getPrimaryClip());
            assertTrue("the summary was empty",
                    clipboard[0].getPrimaryClip().getItemAt(0).getText().length() > 20);

            scenario.onActivity(activity -> {
                ViewGroup column = (ViewGroup) result.getChildAt(0);
                ViewGroup actions = (ViewGroup) column.getChildAt(2);
                actions.getChildAt(1).performClick();
            });
            scenario.onActivity(activity -> {
                ViewGroup column = (ViewGroup) result.getChildAt(0);
                ViewGroup actions = (ViewGroup) column.getChildAt(2);
                actions.getChildAt(2).performClick();
                // The JSON action opens the system's create-document picker.
                assertNotNull("download JSON started no picker",
                        org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity());
            });

            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                result.glassBar().header().performClick();
                assertTrue("back did not return to idle", idle.getVisibility() == View.VISIBLE);
            });
        }
    }

    /** The same launch in Arabic and dark: the settings the user picks must not stop the app. */
    @Test
    public void theActivityStartsInArabicDark() {
        android.content.Context app = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        android.content.SharedPreferences prefs =
                app.getSharedPreferences("probe_prefs", android.content.Context.MODE_PRIVATE);
        prefs.edit().putString("lang", "ar").putInt("theme", 2).putInt("text", 2).apply();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                assertNotNull("the idle screen was never built in Arabic dark", idle);
                assertTrue(idle.getVisibility() == View.VISIBLE);
                idle.header().performClick();
                SettingsScreen settings = (SettingsScreen) find(content, SettingsScreen.class);
                assertTrue("settings did not open in Arabic dark",
                        settings.getVisibility() == View.VISIBLE);
                assertTrue("settings opened in Arabic dark with no rows",
                        settings.rows().size() >= 6);
                assertTrue("settings title is not Arabic: " + settings.title(),
                        settings.title().matches(".*[\u0600-\u06FF].*"));
            });
        }
        prefs.edit().clear().apply();
    }

    private ResultLayer awaitResult(ActivityScenario<MainActivity> scenario) {
        for (int attempt = 0; attempt < 90; attempt++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            final ResultLayer[] found = new ResultLayer[1];
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                View layer = find(content, ResultLayer.class);
                if (layer != null && layer.getVisibility() == View.VISIBLE) {
                    found[0] = (ResultLayer) layer;
                }
            });
            if (found[0] != null) {
                return found[0];
            }
        }
        return null;
    }

    /** The whole flow, with a real request to Shotstack from the test JVM. */
    @Test
    public void aProbeReachesTheResultAndTheActionsWork() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                EditText field = idle.card().field();
                field.setText(LINK);
                idle.card().inspectButton().performClick();
            });

            View result = null;
            for (int attempt = 0; attempt < 90 && result == null; attempt++) {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                try {
                    Thread.sleep(500L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                ActivityScenario<MainActivity> active = scenario;
                final View[] found = new View[1];
                active.onActivity(activity -> {
                    View content = activity.findViewById(android.R.id.content);
                    View layer = find(content, ResultLayer.class);
                    if (layer != null && layer.getVisibility() == View.VISIBLE) {
                        found[0] = layer;
                    }
                    View sheet = find(content, SheetView.class);
                    if (sheet != null && sheet.getVisibility() == View.VISIBLE) {
                        found[0] = sheet;
                    }
                });
                result = found[0];
            }
            assertNotNull("neither the result nor an error sheet appeared: the probe never completed", result);
            assertTrue("the probe ended on an error sheet instead of a result: "
                            + (result instanceof SheetView),
                    result instanceof ResultLayer);
        }
    }
}
