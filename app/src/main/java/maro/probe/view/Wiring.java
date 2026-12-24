package maro.probe.view;

/**
 * The one place every control on the idle and result screens is connected. Navigation goes through
 * {@link Actions}, never straight to a setVisibility call, because opening a screen also means
 * filling it: the gear was once left unwired here, and the settings screen it was meant to open
 * could not be reached at all.
 */
public final class Wiring {

    /** What the activity does when a control is used. */
    public interface Actions {
        void onOpenSettings();

        void onCloseSettings();

        void onCloseResult();

        void onInspect();

        void onPaste();

        void onCopySummary();

        void onCopyLink();

        void onDownloadJson();
    }

    private Wiring() {
    }

    public static void bind(IdleScreen idle, ResultLayer result, SettingsScreen settings,
                            final Actions actions) {
        idle.header().setOnClickListener(view -> actions.onOpenSettings());
        idle.card().inspectButton().setOnClickListener(view -> actions.onInspect());
        idle.card().pasteButton().setOnClickListener(view -> actions.onPaste());

        result.setListener(new ResultLayer.Actions() {
            @Override
            public void onCopySummary() {
                actions.onCopySummary();
            }

            @Override
            public void onCopyLink() {
                actions.onCopyLink();
            }

            @Override
            public void onDownloadJson() {
                actions.onDownloadJson();
            }

            @Override
            public void onBack() {
                actions.onCloseResult();
            }
        });

        SettingsScreen.Listener existing = settings.listener();
        settings.setListener(new SettingsScreen.Adapter() {
            @Override
            public void onLanguage() {
                if (existing != null) {
                    existing.onLanguage();
                }
            }

            @Override
            public void onKey() {
                if (existing != null) {
                    existing.onKey();
                }
            }

            @Override
            public void onEffect(int effect) {
                if (existing != null) {
                    existing.onEffect(effect);
                }
            }

            @Override
            public void onPreset() {
                if (existing != null) {
                    existing.onPreset();
                }
            }

            @Override
            public void onBack() {
                actions.onCloseSettings();
            }
        });
    }
}
