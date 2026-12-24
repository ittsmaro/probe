package maro.probe;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.junit.Rule;
import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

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
import maro.probe.view.ProbeButton;
import maro.probe.view.ResultLayer;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;

/**
 * Renders the assembled screens through layoutlib: the real views, the real strings, both themes and
 * both reading directions. These are the images the README ships with.
 *
 * <p>The blur is computed on the blur thread at runtime; here it is forced on the calling thread so
 * a still image shows what the bar looks like once the blurred backdrop has landed.
 */
public class RenderTest {

    private static final int ACCENT = 0xFF2AABEE;
    private static final String LINK = "https://download.samplelib.com/mp4/sample-5s.mp4";

    @Rule
    public final Paparazzi paparazzi =
            new Paparazzi(EnvironmentKt.detectEnvironment(), DeviceConfig.NEXUS_5, "Theme.Probe");

    private Context context() {
        return paparazzi.getContext();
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

    /** Lays the screen out at phone size, forces the glass to render, then hands it to Paparazzi. */
    private void snapshot(View screen, String name) {
        snapshot(screen, name, 0);
    }

    private void snapshot(View screen, String name, int backdrop) {
        FrameLayout frame = new FrameLayout(context());
        frame.setBackgroundColor(backdrop);
        frame.addView(screen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int width = 1080;
        int height = 1920;
        frame.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, width, height);
        if (screen instanceof IdleScreen) {
            ((IdleScreen) screen).glassBar().captureNow();
        } else if (screen instanceof SettingsScreen) {
            ((SettingsScreen) screen).glassBar().captureNow();
        } else if (screen instanceof ResultLayer) {
            ((ResultLayer) screen).glassBar().captureNow();
        }
        paparazzi.snapshot(frame, name, 0L);
    }

    private IdleScreen idle(boolean dark, boolean arabic) {
        Tokens tokens = dark ? Tokens.dark(ACCENT) : Tokens.light(ACCENT);
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(arabic);
        screen.setStrings(Strings.of(arabic));
        return screen;
    }

    private ResultLayer result(boolean dark, boolean arabic) {
        Tokens tokens = dark ? Tokens.dark(ACCENT) : Tokens.light(ACCENT);
        ResultLayer layer = new ResultLayer(context());
        layer.setTokens(tokens);
        layer.setRtl(arabic);
        layer.bind(page(arabic), Strings.of(arabic), false);
        return layer;
    }

    private SettingsScreen settings(boolean dark, boolean arabic) {
        Tokens tokens = dark ? Tokens.dark(ACCENT) : Tokens.light(ACCENT);
        SettingsScreen screen = new SettingsScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(arabic);
        screen.bind(Strings.of(arabic), Effects.ALL, arabic,
                arabic ? "الإصدار 1.2.0" : "Version 1.2.0", false);
        return screen;
    }

    private SheetView sheet(boolean dark, boolean arabic) {
        Tokens tokens = dark ? Tokens.dark(ACCENT) : Tokens.light(ACCENT);
        Strings strings = Strings.of(arabic);
        SheetView sheet = new SheetView(context());
        sheet.setTokens(tokens);
        sheet.setRtl(arabic);
        sheet.setContent(strings.get("err.page.title"),
                strings.format("err.page.body", "www.youtube.com"));
        ProbeButton close = new ProbeButton(context());
        close.setTokens(tokens);
        close.setLabel(strings.get("action.close"));
        close.setStyle(ProbeButton.GHOST);
        ProbeButton again = new ProbeButton(context());
        again.setTokens(tokens);
        again.setLabel(strings.get("action.retry"));
        again.setStyle(ProbeButton.PRIMARY);
        sheet.setActions(close, again);
        return sheet;
    }

    @Test
    public void idleDarkArabic() {
        snapshot(idle(true, true), "01-idle-dark-ar");
    }

    @Test
    public void idleLightEnglish() {
        snapshot(idle(false, false), "02-idle-light-en");
    }

    @Test
    public void resultDarkArabic() {
        snapshot(result(true, true), "03-result-dark-ar");
    }

    @Test
    public void resultLightEnglish() {
        snapshot(result(false, false), "04-result-light-en");
    }

    @Test
    public void resultDarkEnglish() {
        snapshot(result(true, false), "05-result-dark-en");
    }

    @Test
    public void resultLightArabic() {
        snapshot(result(false, true), "06-result-light-ar");
    }

    @Test
    public void settingsDarkArabic() {
        snapshot(settings(true, true), "07-settings-dark-ar");
    }

    @Test
    public void settingsLightEnglish() {
        snapshot(settings(false, false), "08-settings-light-en");
    }

    @Test
    public void sheetDarkArabic() {
        snapshot(sheet(true, true), "09-sheet-dark-ar", 0xFF000000);
    }

    @Test
    public void sheetLightEnglish() {
        snapshot(sheet(false, false), "10-sheet-light-en", 0xFFFFFFFF);
    }
}
