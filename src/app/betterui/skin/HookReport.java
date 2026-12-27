package app.betterui.skin;

import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 * What the part inside Gboard says about itself. It is sent over the keyboard's own line to the text box of the
 * settings screen, so an answer proves that the module really runs in the Gboard that is typing there.
 */
record HookReport(String moduleVersion, String gboardVersion, boolean enabled, boolean themeTaken) {
    private static final String ACTION = "app.betterui.skin.HOOKED";
    private static final String MODULE = "module";
    private static final String GBOARD = "gboard";
    private static final String ENABLED = "enabled";
    private static final String THEME = "theme";

    /** Other apps are told nothing. */
    void sendTo(String settingsApp, EditorInfo field, InputConnection connection) {
        if (connection == null || !settingsApp.equals(field.packageName)) {
            return;
        }
        Bundle data = new Bundle();
        data.putString(MODULE, moduleVersion);
        data.putString(GBOARD, gboardVersion);
        data.putBoolean(ENABLED, enabled);
        data.putBoolean(THEME, themeTaken);
        connection.performPrivateCommand(ACTION, data);
    }

    /** Null when the command is not a report. */
    static HookReport from(String action, Bundle data) {
        return !ACTION.equals(action) || data == null ? null : new HookReport(data.getString(MODULE, ""),
                data.getString(GBOARD, ""), data.getBoolean(ENABLED), data.getBoolean(THEME));
    }
}
