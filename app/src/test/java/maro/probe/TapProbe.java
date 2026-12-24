package maro.probe;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.junit.Rule;
import org.junit.Test;

import app.cash.paparazzi.DeviceConfig;
import app.cash.paparazzi.EnvironmentKt;
import app.cash.paparazzi.Paparazzi;
import maro.probe.design.Tokens;
import maro.probe.text.Strings;
import maro.probe.view.IdleScreen;
import maro.probe.view.ProbeButton;

/** Finds out which dispatch path actually delivers a click on the JVM. */
public class TapProbe {

    @Rule
    public final Paparazzi paparazzi =
            new Paparazzi(EnvironmentKt.detectEnvironment(), DeviceConfig.NEXUS_5, "Theme.Probe");

    private Context context() {
        return paparazzi.getContext();
    }

    private static void send(View view, float x, float y) {
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        view.dispatchTouchEvent(down);
        view.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    @Test
    public void report() {
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(Tokens.dark(0xFF2AABEE));
        screen.setStrings(Strings.of(false));
        FrameLayout frame = new FrameLayout(context());
        frame.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        frame.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, 1080, 1920);

        final int[] count = {0};
        ProbeButton button = screen.card().inspectButton();
        button.setOnClickListener(view -> count[0]++);

        System.out.println("PROBE button size=" + button.getWidth() + "x" + button.getHeight()
                + " loc=" + loc(button) + " clickable=" + button.isClickable()
                + " enabled=" + button.isEnabled() + " attached=" + button.isAttachedToWindow());

        button.performClick();
        System.out.println("PROBE after performClick: " + count[0]);

        int[] l = loc(button);
        send(button, button.getWidth() / 2f, button.getHeight() / 2f);
        System.out.println("PROBE after direct dispatch: " + count[0]);

        send(frame, l[0] + button.getWidth() / 2f, l[1] + button.getHeight() / 2f);
        System.out.println("PROBE after root dispatch: " + count[0]);

        paparazzi.snapshot(frame, "probe-tap", 0L);
        System.out.println("PROBE after snapshot: " + count[0]);
    }

    private static int[] loc(View view) {
        int[] l = new int[2];
        view.getLocationInWindow(l);
        return l;
    }
}
