package maro.probe.view;

/**
 * Every control in the app, connected in one place. The activity supplies the behaviour; this class
 * supplies the listeners, so a test can bind the same wiring to real views and tap them.
 */
public final class UiWiring {

    /** Which settings row was tapped. */
    public static final int ROW_LANGUAGE = 0;
    public static final int ROW_THEME = 1;
    public static final int ROW_ACCENT = 2;
    public static final int ROW_TEXT_SIZE = 3;
    public static final int ROW_HAPTICS = 4;
    public static final int ROW_COPY = 5;
    public static final int ROW_KEY = 6;
    public static final int ROW_PRESET = 7;
    public static final int ROW_EFFECT = 8;
    public static final int ROW_HISTORY = 9;
    public static final int ROW_CLEAR_HISTORY = 10;

    public interface Actions {
        /**
         * Opens settings. The activity owns this because opening the screen also means filling it:
         * flipping the visibility alone gives an empty screen, which is exactly what shipped once.
         */
        void onOpenSettings();

        void onCloseSettings();

        void onCloseResult();

        void onInspect();

        void onPaste();

        void onResultAction(int index);

        void onSetting(int row, int detail);

        void onSheetAction(int index);

        void onBack();
    }

    private UiWiring() {
    }

    /** Attaches every listener. Called once by the activity, and by the tests with the same code. */
    public static void bind(Screens screens, IdleScreen idle, ResultLayer result,
                            SettingsScreen settings, SheetView sheet, Actions actions) {
        idle.header().setOnClickListener(view -> actions.onOpenSettings());
        idle.card().inspectButton().setOnClickListener(view -> actions.onInspect());
        idle.card().pasteButton().setOnClickListener(view -> actions.onPaste());

        result.setListener(new ResultLayer.Actions() {
            @Override
            public void onCopySummary() {
                actions.onResultAction(0);
            }

            @Override
            public void onCopyLink() {
                actions.onResultAction(1);
            }

            @Override
            public void onDownloadJson() {
                actions.onResultAction(2);
            }

            @Override
            public void onBack() {
                actions.onCloseResult();
            }
        });

        settings.setListener(new SettingsScreen.Adapter() {
            @Override
            public void onLanguage() {
                actions.onSetting(ROW_LANGUAGE, 0);
            }

            @Override
            public void onTheme() {
                actions.onSetting(ROW_THEME, 0);
            }

            @Override
            public void onAccent() {
                actions.onSetting(ROW_ACCENT, 0);
            }

            @Override
            public void onTextSize() {
                actions.onSetting(ROW_TEXT_SIZE, 0);
            }

            @Override
            public void onHaptics() {
                actions.onSetting(ROW_HAPTICS, 0);
            }

            @Override
            public void onDefaultCopy() {
                actions.onSetting(ROW_COPY, 0);
            }

            @Override
            public void onKey() {
                actions.onSetting(ROW_KEY, 0);
            }

            @Override
            public void onPreset() {
                actions.onSetting(ROW_PRESET, 0);
            }

            @Override
            public void onEffect(int effect) {
                actions.onSetting(ROW_EFFECT, effect);
            }

            @Override
            public void onHistory(String link) {
                actions.onSetting(ROW_HISTORY, 0);
            }

            @Override
            public void onClearHistory() {
                actions.onSetting(ROW_CLEAR_HISTORY, 0);
            }

            @Override
            public void onBack() {
                actions.onCloseSettings();
            }
        });

        sheet.setListener(new SheetView.Listener() {
            @Override
            public void onDismiss() {
                screens.hideSheet();
            }
        });
    }
}
