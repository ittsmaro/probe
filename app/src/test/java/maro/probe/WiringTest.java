package maro.probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import maro.probe.view.IdleScreen;
import maro.probe.view.ProbeButton;
import maro.probe.view.ResultLayer;
import maro.probe.view.SettingsScreen;

/**
 * Every control on the idle and result screens, clicked for real. Each test checks that the screen
 * changed, not that a listener exists: the gear shipped with no listener at all, and a test of
 * presence would have passed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)
public final class WiringTest {

    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    @Test
    public void theGearOpensAFilledSettingsScreen() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                SettingsScreen settings = (SettingsScreen) find(content, SettingsScreen.class);
                idle.header().performClick();
                assertEquals("settings did not open", View.VISIBLE, settings.getVisibility());
                assertEquals("idle stayed behind settings", View.GONE, idle.getVisibility());
                assertTrue("settings opened without a title", settings.title().length() > 0);
                assertTrue("settings opened empty: " + settings.rows().size(), settings.rows().size() >= 6);
            });
        }
    }

    @Test
    public void theSettingsBackControlReturnsToIdle() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                SettingsScreen settings = (SettingsScreen) find(content, SettingsScreen.class);
                idle.header().performClick();
                settings.glassBar().header().performClick();
                assertEquals("settings stayed on screen", View.GONE, settings.getVisibility());
                assertEquals("idle did not come back", View.VISIBLE, idle.getVisibility());
            });
        }
    }

    @Test
    public void theInspectButtonShowsThatItStarted() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                idle.card().field().setText(LINK);
                String before = idle.card().inspectButton().label();
                idle.card().inspectButton().performClick();
                assertTrue("the button stayed enabled, so the tap gave no sign it worked",
                        !idle.card().inspectButton().isEnabled());
                assertNotEquals("the button kept its label, so the screen looked frozen",
                        before, idle.card().inspectButton().label());
            });
        }
    }

    @Test
    public void thePasteButtonFillsTheField() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            Context context = ApplicationProvider.getApplicationContext();
            ClipboardManager clipboard =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("link", LINK));
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                idle.card().field().setText("");
                idle.card().pasteButton().performClick();
                assertEquals("paste did not put the link in the field",
                        LINK, idle.card().field().getText().toString());
            });
        }
    }

    @Test
    public void theResultActionsCopyAndSave() {
        org.junit.Assume.assumeTrue("this check needs a build with the key baked in",
                BuildConfig.SHOTSTACK_KEY != null && !BuildConfig.SHOTSTACK_KEY.trim().isEmpty());
        Context context = ApplicationProvider.getApplicationContext();
        ClipboardManager clipboard =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("empty", ""));

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View content = activity.findViewById(android.R.id.content);
                IdleScreen idle = (IdleScreen) find(content, IdleScreen.class);
                idle.card().field().setText(LINK);
                idle.card().inspectButton().performClick();
            });
            ResultLayer result = awaitResult(scenario);
            assertNotNull("no result arrived", result);
            assertEquals("the three actions are not all there", 3, result.actionButtons().size());

            ProbeButton copySummary = result.actionButtons().get(0);
            ProbeButton copyLink = result.actionButtons().get(1);
            ProbeButton download = result.actionButtons().get(2);

            scenario.onActivity(activity -> copySummary.performClick());
            CharSequence summary = clipboard.getPrimaryClip().getItemAt(0).coerceToText(context);
            assertTrue("copy summary put nothing on the clipboard", summary.length() > 0);
            assertTrue("the summary does not name the link", summary.toString().contains(LINK));

            scenario.onActivity(activity -> copyLink.performClick());
            CharSequence link = clipboard.getPrimaryClip().getItemAt(0).coerceToText(context);
            assertEquals("copy link did not copy the link", LINK, link.toString());

            scenario.onActivity(activity -> download.performClick());
            Intent next = Shadows.shadowOf((android.app.Activity) currentActivity(scenario)).getNextStartedActivity();
            assertNotNull("download asked for nothing", next);
            assertEquals("download did not ask where to save",
                    Intent.ACTION_CREATE_DOCUMENT, next.getAction());
        }
    }

    private static android.app.Activity currentActivity(ActivityScenario<MainActivity> scenario) {
        final android.app.Activity[] holder = new android.app.Activity[1];
        scenario.onActivity(activity -> holder[0] = activity);
        return holder[0];
    }

    private static ResultLayer awaitResult(ActivityScenario<MainActivity> scenario) {
        for (int attempt = 0; attempt < 120; attempt++) {
            ShadowLooper.shadowMainLooper().idle();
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
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return null;
    }

    private static View find(View view, Class<?> type) {
        if (type.isInstance(view)) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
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
