package maro.probe;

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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import app.cash.paparazzi.DeviceConfig;
import app.cash.paparazzi.EnvironmentKt;
import app.cash.paparazzi.Paparazzi;
import maro.probe.core.Models;
import maro.probe.core.ProbeParser;
import maro.probe.core.Report;
import maro.probe.core.ReportBuilder;
import maro.probe.design.Effects;
import maro.probe.design.Tokens;
import maro.probe.text.Strings;
import maro.probe.view.IdleScreen;
import maro.probe.view.ResultLayer;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;

/**
 * Taps the real views the way a finger would and checks the callbacks fire. A render test that only
 * draws is what let a build ship with buttons that did nothing.
 */
public class InteractionTest {

    private static final int ACCENT = maro.probe.design.Accents.TEAL;
    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    @Rule
    public final Paparazzi paparazzi =
            new Paparazzi(EnvironmentKt.detectEnvironment(), DeviceConfig.NEXUS_5, "Theme.Probe");

    private Context context() {
        return paparazzi.getContext();
    }

    /** Lays the screen out at phone size inside a frame, the way the activity does. */
    private FrameLayout host(View screen) {
        FrameLayout frame = new FrameLayout(context());
        frame.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int width = 1080;
        int height = 1920;
        frame.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, width, height);
        return frame;
    }

    /** Walks up to the root by hand: a detached hierarchy has no window to ask. */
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

    /** Sends a down and an up at the middle of the view, in the root's coordinates. */
    private void tap(View root, View target) {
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

    private Report.Page page(boolean arabic) {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("probe_sample.json")) {
            String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            Models.ProbeResult result = ProbeParser.parse(json);
            return new ReportBuilder(Strings.of(arabic)).build(LINK, result);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    public void theInspectButtonFires() {
        AtomicBoolean tapped = new AtomicBoolean(false);
        Tokens tokens = Tokens.dark(ACCENT);
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(false);
        screen.setStrings(Strings.of(false));
        screen.card().inspectButton().setOnClickListener(view -> tapped.set(true));
        FrameLayout frame = host(screen);
        tap(frame, screen.card().inspectButton());
        assertTrue("inspect button did not fire", tapped.get());
    }

    @Test
    public void thePasteButtonFires() {
        AtomicBoolean tapped = new AtomicBoolean(false);
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(Tokens.dark(ACCENT));
        screen.setStrings(Strings.of(false));
        screen.card().pasteButton().setOnClickListener(view -> tapped.set(true));
        FrameLayout frame = host(screen);
        tap(frame, screen.card().pasteButton());
        assertTrue("paste button did not fire", tapped.get());
    }

    @Test
    public void aSettingsRowFires() {
        AtomicReference<String> which = new AtomicReference<>();
        SettingsScreen screen = new SettingsScreen(context());
        screen.setTokens(Tokens.dark(ACCENT));
        screen.setListener(new SettingsScreen.Adapter() {
            @Override
            public void onLanguage() {
                which.set("language");
            }

            @Override
            public void onTheme() {
                which.set("theme");
            }
        });
        SettingsScreen.State state = new SettingsScreen.State();
        state.effectsMask = Effects.ALL;
        state.version = "Version 1.2.0";
        screen.bind(Strings.of(false), state);
        FrameLayout frame = host(screen);
        // The first row is the language row, under the bar.
        ViewGroup column = (ViewGroup) ((ViewGroup) ((ViewGroup) screen).getChildAt(0)).getChildAt(0);
        View row = column.getChildAt(0);
        int[] off = offsetIn(frame, row);
        System.out.println("PROBE row=" + row.getClass().getSimpleName() + " size=" + row.getWidth()
                + "x" + row.getHeight() + " off=" + off[0] + "," + off[1]
                + " clickable=" + row.isClickable() + " vis=" + row.getVisibility());
        tap(frame, row);
        assertTrue("settings row did not fire, got " + which.get(), "language".equals(which.get()));
    }

    @Test
    public void theResultActionsFire() {
        AtomicReference<String> which = new AtomicReference<>();
        ResultLayer layer = new ResultLayer(context());
        layer.setTokens(Tokens.dark(ACCENT));
        layer.setListener(new ResultLayer.Actions() {
            @Override
            public void onCopySummary() {
                which.set("summary");
            }

            @Override
            public void onCopyLink() {
                which.set("link");
            }

            @Override
            public void onDownloadJson() {
                which.set("json");
            }

            @Override
            public void onBack() {
                which.set("back");
            }
        });
        layer.bind(page(false), Strings.of(false), false, 0);
        FrameLayout frame = host(layer);
        ViewGroup column = (ViewGroup) layer.getChildAt(0);
        ViewGroup actions = (ViewGroup) column.getChildAt(2);
        tap(frame, actions.getChildAt(0));
        assertTrue("copy summary did not fire, got " + which.get(), "summary".equals(which.get()));
    }

    @Test
    public void theSheetActionsFire() {
        AtomicBoolean primary = new AtomicBoolean(false);
        Strings strings = Strings.of(false);
        SheetView sheet = new SheetView(context());
        sheet.setTokens(Tokens.dark(ACCENT));
        sheet.setContent(strings.get("err.page.title"), "body");
        maro.probe.view.ProbeButton again = new maro.probe.view.ProbeButton(context());
        again.setLabel(strings.get("action.retry"));
        again.setOnClickListener(view -> primary.set(true));
        maro.probe.view.ProbeButton close = new maro.probe.view.ProbeButton(context());
        close.setLabel(strings.get("action.close"));
        sheet.setActions(again, close);
        FrameLayout frame = host(sheet);
        tap(frame, again);
        assertTrue("sheet primary did not fire", primary.get());
    }
}
