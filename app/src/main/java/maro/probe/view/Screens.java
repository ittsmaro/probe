package maro.probe.view;

import android.view.View;
import android.view.ViewGroup;

/**
 * Which screen is showing. One place decides it, so a control that opens settings and the code that
 * shows settings cannot disagree.
 */
public final class Screens {

    private final View idle;
    private final View result;
    private final View settings;
    private final View sheet;

    public Screens(View idle, View result, View settings, View sheet) {
        this.idle = idle;
        this.result = result;
        this.settings = settings;
        this.sheet = sheet;
    }

    public void showIdle() {
        idle.setVisibility(View.VISIBLE);
        result.setVisibility(View.GONE);
        settings.setVisibility(View.GONE);
        sheet.setVisibility(View.GONE);
    }

    public void showResult() {
        idle.setVisibility(View.GONE);
        result.setVisibility(View.VISIBLE);
        settings.setVisibility(View.GONE);
    }

    public void showSettings() {
        idle.setVisibility(View.GONE);
        result.setVisibility(View.GONE);
        settings.setVisibility(View.VISIBLE);
    }

    public void showSheet() {
        sheet.setVisibility(View.VISIBLE);
    }

    public void hideSheet() {
        sheet.setVisibility(View.GONE);
    }

    public boolean settingsVisible() {
        return settings.getVisibility() == View.VISIBLE;
    }

    public boolean idleVisible() {
        return idle.getVisibility() == View.VISIBLE;
    }

    public boolean resultVisible() {
        return result.getVisibility() == View.VISIBLE;
    }

    public boolean sheetVisible() {
        return sheet.getVisibility() == View.VISIBLE;
    }

    /** Lays the four screens into one root, all but the idle one hidden. */
    public static Screens build(ViewGroup root, IdleScreen idle, ResultLayer result,
                                SettingsScreen settings, SheetView sheet) {
        root.addView(idle, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(result, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(settings, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(sheet, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Screens screens = new Screens(idle, result, settings, sheet);
        screens.showIdle();
        return screens;
    }
}
