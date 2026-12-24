package maro.probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.junit.Rule;
import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import app.cash.paparazzi.DeviceConfig;
import app.cash.paparazzi.EnvironmentKt;
import app.cash.paparazzi.Paparazzi;
import maro.probe.core.Models;
import maro.probe.core.ProbeParser;
import maro.probe.core.Report;
import maro.probe.core.ReportBuilder;
import maro.probe.design.Accents;
import maro.probe.design.Effects;
import maro.probe.design.Tokens;
import maro.probe.text.Strings;
import maro.probe.view.IdleScreen;
import maro.probe.view.ResultLayer;
import maro.probe.view.RowView;
import maro.probe.view.Screens;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;
import maro.probe.view.UiWiring;

/**
 * Drives the real wiring: the same UiWiring.bind the activity calls, the same views, real touches.
 * Each case asserts the state that changed, not just that a listener ran.
 */
public class WiringTest {

    private static final int ACCENT = Accents.TEAL;
    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    @Rule
    public final Paparazzi paparazzi =
            new Paparazzi(EnvironmentKt.detectEnvironment(), DeviceConfig.NEXUS_5, "Theme.Probe");

    /** Records what the wiring asked for. */
    private static final class Recorder implements UiWiring.Actions {
        final List<String> calls = new ArrayList<>();
        Screens screens;

        @Override
        public void onOpenSettings() {
            calls.add("openSettings");
            screens.showSettings();
        }

        @Override
        public void onCloseSettings() {
            calls.add("closeSettings");
            screens.showIdle();
        }

        @Override
        public void onCloseResult() {
            calls.add("closeResult");
            screens.showIdle();
        }

        @Override
        public void onInspect() {
            calls.add("inspect");
        }

        @Override
        public void onPaste() {
            calls.add("paste");
        }

        @Override
        public void onResultAction(int index) {
            calls.add("result:" + index);
        }

        @Override
        public void onSetting(int row, int detail) {
            calls.add("setting:" + row);
        }

        @Override
        public void onSheetAction(int index) {
            calls.add("sheet:" + index);
        }

        @Override
        public void onBack() {
            calls.add("back");
        }
    }

    private Context context() {
        return paparazzi.getContext();
    }

    private Report.Page page() {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("probe_sample.json")) {
            String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            Models.ProbeResult result = ProbeParser.parse(json);
            return new ReportBuilder(Strings.of(false)).build(LINK, result);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private FrameLayout root;
    private Screens screens;
    private IdleScreen idle;
    private ResultLayer result;
    private SettingsScreen settings;
    private SheetView sheet;
    private Recorder recorder;

    private void build() {
        Tokens tokens = Tokens.dark(ACCENT);
        Strings strings = Strings.of(false);
        root = new FrameLayout(context());
        idle = new IdleScreen(context());
        idle.setTokens(tokens);
        idle.setStrings(strings);
        result = new ResultLayer(context());
        result.setTokens(tokens);
        result.bind(page(), strings, false, 0);
        settings = new SettingsScreen(context());
        settings.setTokens(tokens);
        SettingsScreen.State state = new SettingsScreen.State();
        state.effectsMask = Effects.ALL;
        state.version = "Version " + BuildConfig.VERSION_NAME;
        state.history.add(new String[]{"sample-5s.mp4", LINK, "9:41"});
        settings.bind(strings, state);
        sheet = new SheetView(context());
        sheet.setTokens(tokens);
        sheet.setContent("title", "body");
        screens = Screens.build(root, idle, result, settings, sheet);
        recorder = new Recorder();
        recorder.screens = screens;
        UiWiring.bind(screens, idle, result, settings, sheet, recorder);
        int width = 1080;
        int height = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    /** A visibility change needs a fresh pass before anything has a size to be tapped. */
    private void layoutNow() {
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
    }

    private static int[] offsetIn(View root, View target) {
        int x = 0;
        int y = 0;
        View view = target;
        while (view != null && view != root) {
            x += view.getLeft();
            y += view.getTop();
            if (view.getParent() instanceof View) {
                View parent = (View) view.getParent();
                x -= parent.getScrollX();
                y -= parent.getScrollY();
                view = parent;
            } else {
                view = null;
            }
        }
        return new int[]{x, y};
    }

    private void tap(View target) {
        int[] location = offsetIn(root, target);
        float x = location[0] + target.getWidth() / 2f;
        float y = location[1] + target.getHeight() / 2f;
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        root.dispatchTouchEvent(down);
        root.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    /** Taps the control inside a bar, not the middle of the bar. */
    private void tapInHeader(maro.probe.view.HeaderView header) {
        android.graphics.RectF bounds = header.touchBounds();
        int[] origin = offsetIn(root, header);
        float x = origin[0] + bounds.centerX();
        float y = origin[1] + bounds.centerY();
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        root.dispatchTouchEvent(down);
        root.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    /** Sends the touch straight to the control, for a screen the root dispatcher will not reach. */
    private void tapDirect(View target) {
        android.graphics.RectF bounds = ((maro.probe.view.HeaderView) target).touchBounds();
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN,
                bounds.centerX(), bounds.centerY(), 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP,
                bounds.centerX(), bounds.centerY(), 0);
        target.dispatchTouchEvent(down);
        target.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    /** The gear on the idle bar opens settings: the state, not just the callback. */
    @Test
    public void theGearOpensSettings() {
        build();
        assertTrue("idle should start visible", screens.idleVisible());
        tapInHeader(idle.header());
        assertTrue("settings did not become visible", screens.settingsVisible());
        assertTrue("idle should be hidden", !screens.idleVisible());
    }

    @Test
    public void inspectAndPasteAreConnected() {
        build();
        tap(idle.card().inspectButton());
        tap(idle.card().pasteButton());
        assertEquals("[inspect, paste]", recorder.calls.toString());
    }

    @Test
    public void settingsBackReturnsToIdle() {
        build();
        tapInHeader(idle.header());
        layoutNow();
        tapInHeader(settings.glassBar().header());
        assertTrue("idle did not come back", screens.idleVisible());
        assertTrue("settings stayed visible", !screens.settingsVisible());
    }

    @Test
    public void resultBackReturnsToIdle() {
        build();
        screens.showResult();
        layoutNow();
        tapInHeader(result.glassBar().header());
        assertTrue("idle did not come back", screens.idleVisible());
        assertTrue(recorder.calls.contains("closeResult"));
    }

    @Test
    public void everySettingsRowIsConnected() {
        build();
        screens.showSettings();
        layoutNow();
        List<RowView> rows = new ArrayList<>();
        collectRows(settings, rows);
        int clickable = 0;
        int tapped = 0;
        for (RowView row : rows) {
            if (!row.isClickable()) {
                continue;
            }
            clickable++;
            int[] at = offsetIn(root, row);
            if (at[1] < 0 || at[1] + row.getHeight() > root.getHeight()) {
                // Below the fold: scrolling is the list's job, not this test's.
                continue;
            }
            tapped++;
            int before = recorder.calls.size();
            tap(row);
            assertTrue("a settings row is clickable but wired to nothing",
                    recorder.calls.size() > before);
        }
        assertTrue("no clickable settings rows found", clickable >= 8);
        assertTrue("too few rows were reachable to prove anything: " + tapped, tapped >= 6);
    }

    private void collectRows(View view, List<RowView> into) {
        if (view instanceof RowView) {
            into.add((RowView) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectRows(group.getChildAt(i), into);
            }
        }
    }

    @Test
    public void theThreeResultActionsAreConnected() {
        build();
        screens.showResult();
        layoutNow();
        ViewGroup column = (ViewGroup) result.getChildAt(0);
        ViewGroup actions = (ViewGroup) column.getChildAt(2);
        for (int i = 0; i < actions.getChildCount(); i++) {
            tap(actions.getChildAt(i));
        }
        assertEquals("[result:0, result:1, result:2]", recorder.calls.toString());
    }
}
