package app.betterui.skin;

import android.graphics.Rect;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Keeps BetterUi's rounded glass panel exactly behind the keyboard, also when it floats, moves or changes its size. */
final class Panel {
    /** Marks that Gboard's own layouts carry for its style sheets. */
    private static final String[] AREAS = {".keyboard-base-area", ".keyboard-header-area", ".keyboard-body-area"};
    private static final long GIVE_UP_MS = 2500;

    private final Supplier<Settings> settings;
    private final BooleanSupplier dark;
    private final Runnable missing;
    private final List<View> areas = new ArrayList<>();
    private final Rect bounds = new Rect();
    private final Rect found = new Rect();
    private final int[] place = new int[2];
    private View decor;
    private PanelDrawable drawable;
    private int contentTop = -1;
    private boolean everPainted;

    Panel(Supplier<Settings> settings, BooleanSupplier dark, Runnable missing) {
        this.settings = settings;
        this.dark = dark;
        this.missing = missing;
    }

    void setInsets(InputMethodService.Insets insets) {
        contentTop = insets.contentTopInsets;
    }

    void attach(InputMethodService service) {
        Window window = service.getWindow() == null ? null : service.getWindow().getWindow();
        if (window == null) {
            return;
        }
        if (window.getDecorView() != decor) {
            decor = window.getDecorView();
            drawable = new PanelDrawable(decor);
            areas.clear();
            bounds.setEmpty();
            watch(decor);
            decor.postDelayed(this::giveUpIfMissing, GIVE_UP_MS);
        }
        boolean isDark = dark.getAsBoolean();
        Settings now = settings.get();
        boolean blur = now.blur() && service.getSystemService(WindowManager.class).isCrossWindowBlurEnabled();
        drawable.setLook(isDark, blur, now.transparency());
        if (decor.getBackground() != drawable) {
            window.setBackgroundDrawable(drawable);
        }
        window.setNavigationBarColor(0);
        window.setNavigationBarContrastEnforced(false);
        WindowInsetsController bars = window.getInsetsController();
        if (bars != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(isDark ? 0 : light, light);
        }
        findAreas();
    }

    private void watch(View root) {
        ViewTreeObserver observer = root.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(this::findAreas);
        observer.addOnPreDrawListener(() -> {
            follow();
            return true;
        });
    }

    private void findAreas() {
        areas.clear();
        collect(decor);
    }

    private void collect(View view) {
        if (view.getTag() instanceof String tag) {
            for (String area : AREAS) {
                if (tag.contains(area)) {
                    areas.add(view);
                    return;
                }
            }
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i));
            }
        }
    }

    private void follow() {
        found.setEmpty();
        for (int i = 0; i < areas.size(); i++) {
            View area = areas.get(i);
            if (area.isShown() && area.getWidth() > 0 && area.getHeight() > 0) {
                area.getLocationInWindow(place);
                found.union(place[0], place[1], place[0] + area.getWidth(), place[1] + area.getHeight());
            }
        }
        int width = decor.getWidth();
        int height = decor.getHeight();
        boolean known = !found.isEmpty();
        // A floating keyboard leaves the whole screen to the app, so it reports no height of its own.
        boolean docked = contentTop >= 0 && contentTop < height - bottomBar() - 1;
        if (docked) {
            found.set(0, known ? found.top : contentTop, width, height);
        }
        everPainted |= !found.isEmpty();
        if (!found.equals(bounds) || drawable.isDocked() != docked) {
            bounds.set(found);
            drawable.setPanel(bounds, docked);
        }
    }

    private int bottomBar() {
        WindowInsets insets = decor.getRootWindowInsets();
        return insets == null ? 0 : insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
    }

    private void giveUpIfMissing() {
        if (!everPainted && decor.isShown()) {
            missing.run();
        }
    }
}
