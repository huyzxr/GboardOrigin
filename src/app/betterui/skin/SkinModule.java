package app.betterui.skin;

import android.app.Application;
import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.util.function.Consumer;

import org.lsposed.hiddenapibypass.HiddenApiBypass;

import io.github.libxposed.api.XposedModule;

/**
 * Runs inside Gboard and gives it the look of BetterUi. Gboard itself reads the look from a theme package, so nothing
 * here depends on Gboard's own class names, which change with every version. Its settings are left as they are: with the
 * module off, Gboard shows the theme that was chosen there.
 */
public final class SkinModule extends XposedModule {
    static final String TAG = "GboardOrigin";
    private static final String THEME_KEY = "additional_keyboard_theme";
    /** Several settings are often changed one after the other. */
    private static final long SETTLE_MS = 700;

    private final Handler main = new Handler(Looper.getMainLooper());
    // Held here because preferences only keep a weak reference to it.
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> onSettingsChanged();
    private SharedPreferences remote;
    private Application app;
    private Themes themes;
    private Panel panel;
    private Fonts fonts;
    private volatile Settings settings;
    /** The name Gboard was last told. When the right one differs, Gboard still shows the old look. */
    private volatile String told;
    private boolean restartWanted;
    private boolean shown;
    private boolean serviceHooked;
    private String gboardVersion = "";

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || !Settings.GBOARD.equals(param.getPackageName())) {
            return;
        }
        try {
            // Not needed where LSPosed already lifts the limit; the blur below falls back to a plain panel without it.
            HiddenApiBypass.addHiddenApiExemptions("Landroid/view/", "Lcom/android/internal/graphics/",
                    "Landroid/app/SharedPreferencesImpl;");
        } catch (Throwable e) {
            log(Log.WARN, TAG, "hidden parts of Android stay closed", e);
        }
        try {
            remote = getRemotePreferences(Settings.GROUP);
            settings = Settings.from(remote);
            hook(Instrumentation.class.getMethod("callApplicationOnCreate", Application.class)).intercept(chain -> {
                if (app == null) {
                    start((Application) chain.getArg(0));
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            log(Log.ERROR, TAG, "Gboard keeps its own look", e);
        }
    }

    private void start(Application application) {
        app = application;
        remote.registerOnSharedPreferenceChangeListener(listener);
        try {
            gboardVersion = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName;
            hookWindow();
            if (!settings.enabled()) {
                log(Log.INFO, TAG, "in Gboard, but the look is switched off");
                return;
            }
            Resources own = app.getPackageManager().getResourcesForApplication(getModuleApplicationInfo());
            themes = new Themes(app, own.getAssets());
            panel = new Panel(this::settings, this::isDark, this::onPanelMissing);
            hookTheme();
            if (settings.font()) {
                fonts = new Fonts(own.getAssets());
                hookFonts();
            }
            log(Log.INFO, TAG, "ready in Gboard " + gboardVersion);
        } catch (Exception e) {
            log(Log.ERROR, TAG, "Gboard keeps its own look", e);
        }
    }

    private Settings settings() {
        return settings;
    }

    private boolean isDark() {
        return switch (settings.side()) {
            case Settings.LIGHT -> false;
            case Settings.DARK -> true;
            default -> (app.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
        };
    }

    // ---- hooks ----

    private void hookTheme() throws ReflectiveOperationException {
        Method getString = Class.forName("android.app.SharedPreferencesImpl")
                .getDeclaredMethod("getString", String.class, String.class);
        hook(getString).intercept(chain -> {
            if (THEME_KEY.equals(chain.getArg(0))) {
                String name = themes.name(isDark());
                // Before the first unlock there is no name yet. The keyboard starts anew once there is one.
                told = name == null ? "" : name;
                if (name != null) {
                    return name;
                }
            }
            return chain.proceed();
        });
    }

    /** Gboard overrides most of these without calling the original, so the ones of its own service are hooked. */
    private void hookWindow() throws ReflectiveOperationException {
        hook(InputMethodService.class.getMethod("onCreate")).intercept(chain -> {
            hookService(chain.getThisObject().getClass());
            return chain.proceed();
        });
    }

    private void hookService(Class<?> service) throws ReflectiveOperationException {
        if (serviceHooked) {
            return;
        }
        serviceHooked = true;
        after(service.getMethod("onWindowShown"), chain -> {
            shown = true;
            withPanel(now -> now.attach((InputMethodService) chain.getThisObject()));
        });
        after(service.getMethod("onStartInputView", EditorInfo.class, boolean.class), chain -> {
            InputMethodService keyboard = (InputMethodService) chain.getThisObject();
            withPanel(now -> now.attach(keyboard));
            report().sendTo(getModuleApplicationInfo().packageName, (EditorInfo) chain.getArg(0),
                    keyboard.getCurrentInputConnection());
        });
        after(service.getMethod("onComputeInsets", InputMethodService.Insets.class),
                chain -> withPanel(now -> now.setInsets((InputMethodService.Insets) chain.getArg(0))));
        after(service.getMethod("onWindowHidden"), chain -> {
            shown = false;
            restartSoon();
        });
        after(service.getMethod("onConfigurationChanged", Configuration.class), chain -> restartSoon());
    }

    /** There is no panel while the look is switched off. */
    private void withPanel(Consumer<Panel> action) {
        if (panel != null) {
            action.accept(panel);
        }
    }

    private HookReport report() {
        return new HookReport(Version.NAME, gboardVersion, settings.enabled(), told != null && !told.isEmpty());
    }

    private void after(Method method, Consumer<Chain> action) {
        hook(method).intercept(chain -> {
            Object result = chain.proceed();
            action.accept(chain);
            return result;
        });
    }

    private void hookFonts() throws ReflectiveOperationException {
        hook(TextView.class.getDeclaredMethod("onAttachedToWindow")).intercept(chain -> {
            Object result = chain.proceed();
            fonts.apply((TextView) chain.getThisObject());
            return result;
        });
    }

    // ---- changes while Gboard runs ----

    private void onSettingsChanged() {
        settings = Settings.from(remote);
        main.post(() -> {
            restartWanted = true;
            restartSoon();
        });
    }

    private void onPanelMissing() {
        log(Log.WARN, TAG, "no keyboard area found, using the solid look");
        themes.useSolid();
        restartWanted = true;
    }

    private void restartSoon() {
        main.removeCallbacks(restart);
        main.postDelayed(restart, SETTLE_MS);
    }

    /** Gboard loads its look once. A fresh start takes the new one; Android brings the keyboard back by itself. */
    private final Runnable restart = () -> {
        String name = themes == null ? null : themes.name(isDark());
        boolean stale = told != null && name != null && !told.equals(name);
        if (!shown && (restartWanted || stale)) {
            Process.killProcess(Process.myPid());
        }
    };
}
