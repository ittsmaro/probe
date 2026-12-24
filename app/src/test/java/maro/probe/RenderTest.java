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
import maro.probe.view.ResultScreen;
import maro.probe.view.SectionView;
import maro.probe.view.SettingsScreen;
import maro.probe.view.SheetView;
import maro.probe.view.SummaryTilesView;

/**
 * Renders the real views through layoutlib. These are the images the README ships with, and the only
 * way this machine can show the drawing code without an emulator.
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

    private FrameLayout frame(boolean rtl) {
        FrameLayout frame = new FrameLayout(context());
        frame.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        return frame;
    }

    private FrameLayout host(View view, boolean rtl, Tokens tokens) {
        FrameLayout frame = frame(rtl);
        frame.setBackgroundColor(tokens.window);
        frame.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return frame;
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

    private void snapshot(View view, String name) {
        paparazzi.snapshot(view, name, 0L);
    }

    @Test
    public void idleDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(true);
        screen.setStrings(Strings.of(true));
        snapshot(host(screen, true, tokens), "01-idle-dark-ar");
    }

    @Test
    public void idleLightEnglish() {
        Tokens tokens = Tokens.light(ACCENT);
        IdleScreen screen = new IdleScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(false);
        screen.setStrings(Strings.of(false));
        snapshot(host(screen, false, tokens), "02-idle-light-en");
    }

    @Test
    public void resultDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        ResultScreen screen = new ResultScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(true);
        screen.bind(page(true), Strings.of(true));
        snapshot(host(screen, true, tokens), "03-result-dark-ar");
    }

    @Test
    public void resultLightEnglish() {
        Tokens tokens = Tokens.light(ACCENT);
        ResultScreen screen = new ResultScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(false);
        screen.bind(page(false), Strings.of(false));
        snapshot(host(screen, false, tokens), "04-result-light-en");
    }

    @Test
    public void tilesDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        FrameLayout frame = frame(true);
        frame.setBackgroundColor(tokens.window);
        SummaryTilesView view = new SummaryTilesView(context());
        view.setTokens(tokens);
        view.setRtl(true);
        view.setTiles(page(true).tiles);
        int margin = (int) (context().getResources().getDisplayMetrics().density * 20);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = margin;
        params.leftMargin = margin;
        params.rightMargin = margin;
        frame.addView(view, params);
        snapshot(frame, "05-tiles-dark-ar");
    }

    @Test
    public void sectionDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        SectionView view = new SectionView(context());
        view.setTokens(tokens);
        view.setRtl(true);
        view.bind(page(true).sections.get(0), Strings.of(true));
        snapshot(host(view, true, tokens), "06-section-dark-ar");
    }

    @Test
    public void settingsDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        SettingsScreen screen = new SettingsScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(true);
        screen.bind(Strings.of(true), Effects.ALL, true, "الإصدار 1.2.0", false);
        snapshot(host(screen, true, tokens), "07-settings-dark-ar");
    }

    @Test
    public void settingsLightEnglish() {
        Tokens tokens = Tokens.light(ACCENT);
        SettingsScreen screen = new SettingsScreen(context());
        screen.setTokens(tokens);
        screen.setRtl(false);
        screen.bind(Strings.of(false), Effects.ALL, false, "Version 1.2.0", true);
        snapshot(host(screen, false, tokens), "08-settings-light-en");
    }

    @Test
    public void sheetDarkArabic() {
        Tokens tokens = Tokens.dark(ACCENT);
        Strings strings = Strings.of(true);
        SheetView sheet = new SheetView(context());
        sheet.setTokens(tokens);
        sheet.setRtl(true);
        sheet.setContent(strings.get("err.page.title"),
                strings.format("err.page.body", "www.youtube.com"));
        ProbeButton close = new ProbeButton(context());
        close.setLabel(strings.get("action.close"));
        close.setStyle(ProbeButton.GHOST);
        ProbeButton again = new ProbeButton(context());
        again.setLabel(strings.get("action.retry"));
        again.setStyle(ProbeButton.PRIMARY);
        sheet.setActions(close, again);
        FrameLayout frame = host(sheet, true, tokens);
        snapshot(frame, "09-sheet-dark-ar");
    }
}
