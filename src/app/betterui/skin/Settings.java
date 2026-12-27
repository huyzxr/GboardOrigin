package app.betterui.skin;

import android.content.SharedPreferences;

/** The choices of the settings screen, as LSPosed hands them to the part inside Gboard. */
record Settings(boolean enabled, int side, boolean blur, int transparency, boolean font) {
    static final String GBOARD = "com.google.android.inputmethod.latin";
    static final String GROUP = "skin";
    static final String ENABLED = "enabled";
    static final String SIDE = "side";
    static final String BLUR = "blur";
    static final String TRANSPARENCY = "transparency";
    static final String FONT = "font";
    static final int AUTO = 0;
    static final int LIGHT = 1;
    static final int DARK = 2;
    /** BetterUi's own default. */
    static final int DEFAULT_TRANSPARENCY = 70;

    static Settings from(SharedPreferences prefs) {
        return new Settings(prefs.getBoolean(ENABLED, true), prefs.getInt(SIDE, AUTO), prefs.getBoolean(BLUR, true),
                prefs.getInt(TRANSPARENCY, DEFAULT_TRANSPARENCY), prefs.getBoolean(FONT, true));
    }
}
