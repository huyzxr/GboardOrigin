package app.betterui.skin;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings.Secure;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.List;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/** The settings. They can only be stored while LSPosed is connected, because it carries them over to Gboard. */
public final class MainActivity extends Activity {
    private static volatile XposedService service;
    private static volatile WeakReference<MainActivity> visible = new WeakReference<>(null);

    static {
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService bound) {
                service = bound;
                rebuildVisible();
            }

            @Override
            public void onServiceDied(XposedService dead) {
                service = null;
                rebuildVisible();
            }
        });
    }

    /** Gboard needs a moment for its answer after it has come up. */
    private static final long ANSWER_MS = 2500;
    /** GitHub itself hands out the same picture for five minutes. */
    private static final long AVATAR_MS = 5 * 60_000;

    private LinearLayout page;
    private TextView connection;
    private TextView hook;
    private TextView hookDetails;
    private Button hookButton;
    private Button stopButton;
    private TextView update;
    private Button updateButton;
    private LinearLayout choices;
    private TryBox box;
    private Avatar avatar;
    private ImageView picture;
    private final Runnable refreshPicture = this::showAvatar;
    /** What the module inside Gboard has said since this screen was opened. */
    private HookReport report;
    private boolean keyboardShown;
    private boolean answerOverdue;
    private final Runnable overdue = () -> {
        answerOverdue = keyboardShown && report == null;
        showState();
    };

    private static void rebuildVisible() {
        MainActivity activity = visible.get();
        if (activity != null) {
            activity.runOnUiThread(activity::showService);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            view.setPadding(0, bars.top, 0, bars.bottom);
            onKeyboard(insets.isVisible(WindowInsets.Type.ime()));
            return WindowInsets.CONSUMED;
        });
        build();
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = new WeakReference<>(this);
        showService();
        findUpdate();
        showAvatar();
    }

    @Override
    protected void onPause() {
        picture.removeCallbacks(refreshPicture);
        super.onPause();
    }

    /** Also after the list of keyboards, which only covers this screen. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            showState();
        }
    }

    private void build() {
        text(getString(R.string.app_name), 28, R.color.text);
        text(getString(R.string.version, Version.NAME), 14, R.color.text2);

        LinearLayout state = card();
        state.addView(label(getString(R.string.state), 16, R.color.text));
        connection = line(state);
        hook = line(state);
        hookDetails = line(state);
        hookButton = button(state);
        stopButton = button(state);
        stopButton.setText(R.string.stop);
        stopButton.setOnClickListener(view -> stopGboard());

        box = new TryBox(this, this::onReport);
        box.setHint(R.string.try_here);
        add(box, dp(16));

        LinearLayout news = card();
        news.addView(label(getString(R.string.updates), 16, R.color.text));
        update = line(news);
        updateButton = button(news);

        choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.VERTICAL);
        add(choices, 0);

        LinearLayout about = card();
        about.addView(label(getString(R.string.about), 16, R.color.text));
        about.addView(author(), new LinearLayout.LayoutParams(-1, -2));
        about.addView(link(getString(R.string.source), "github.com/huyzxr/GboardOrigin", Release.SOURCE),
                new LinearLayout.LayoutParams(-1, -2));
        about.addView(label(getString(R.string.credits), 13, R.color.text2));
    }

    // ---- is the module at work? ----

    private void showService() {
        XposedService lsposed = service;
        choices.removeAllViews();
        if (lsposed != null) {
            showSettings(lsposed.getRemotePreferences(Settings.GROUP));
            choices.addView(label(getString(R.string.when), 13, R.color.text2), below(dp(8)));
        }
        showState();
    }

    private void onReport(HookReport heard) {
        report = heard;
        answerOverdue = false;
        showState();
    }

    private void onKeyboard(boolean isShown) {
        if (keyboardShown != isShown) {
            keyboardShown = isShown;
            box.removeCallbacks(overdue);
            if (isShown) {
                box.postDelayed(overdue, ANSWER_MS);
            }
        }
    }

    private void showState() {
        XposedService lsposed = service;
        String framework = lsposed == null ? null : describe(lsposed);
        if (framework == null) {
            say(connection, R.string.not_active, R.color.bad);
        } else if (!isInScope(lsposed)) {
            say(connection, R.string.no_scope, R.color.bad);
        } else {
            connection.setText(getString(R.string.active, framework));
            connection.setTextColor(getColor(R.color.good));
        }
        if (report != null) {
            showReport();
        } else if (!isGboardChosen()) {
            showHook(R.string.other_keyboard, R.color.bad, R.string.other_keyboard_help, R.string.choose_keyboard,
                    () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        } else if (answerOverdue) {
            showHook(R.string.not_hooked, R.color.bad, R.string.not_hooked_help, R.string.check_again,
                    this::askAgain);
        } else {
            showHook(R.string.hook_unknown, R.color.text2, R.string.hook_unknown_help, R.string.check, box::ask);
        }
    }

    private void showReport() {
        if (!report.moduleVersion().equals(Version.NAME)) {
            showHook(R.string.hooked_old, R.color.bad, R.string.hooked_old_help, R.string.check_again,
                    this::askAgain);
            return;
        }
        int details = !report.enabled() ? R.string.hooked_off
                : report.themeTaken() ? R.string.hooked_theme : R.string.hooked_no_theme;
        showHook(R.string.hooked, report.enabled() && !report.themeTaken() ? R.color.bad : R.color.good, details,
                R.string.check_again, this::askAgain);
    }

    private void askAgain() {
        report = null;
        answerOverdue = false;
        showState();
        box.ask();
        box.removeCallbacks(overdue);
        box.postDelayed(overdue, ANSWER_MS);
    }

    private void showHook(int title, int color, int details, int action, Runnable onClick) {
        hook.setText(getString(title, report == null ? "" : report.gboardVersion()));
        hook.setTextColor(getColor(color));
        say(hookDetails, details, R.color.text2);
        hookButton.setText(action);
        hookButton.setOnClickListener(view -> onClick.run());
    }

    private void say(TextView view, int text, int color) {
        view.setText(text);
        view.setTextColor(getColor(color));
    }

    private boolean isGboardChosen() {
        String chosen = chosenKeyboard();
        return chosen == null || chosen.startsWith(Settings.GBOARD + "/");
    }

    private String chosenKeyboard() {
        return Secure.getString(getContentResolver(), Secure.DEFAULT_INPUT_METHOD);
    }

    // ---- force stop ----

    private void stopGboard() {
        stopButton.setEnabled(false);
        stopButton.setText(R.string.stopping);
        GboardStop.run(chosenKeyboard(), stopped -> runOnUiThread(() -> onStopped(stopped)));
    }

    private void onStopped(boolean stopped) {
        stopButton.setEnabled(true);
        stopButton.setText(R.string.stop);
        Toast.makeText(this, stopped ? R.string.stopped : R.string.no_root, Toast.LENGTH_LONG).show();
        if (stopped) {
            // What was heard before came from the Gboard that is gone now.
            report = null;
            answerOverdue = false;
            showState();
        } else {
            openGboard();
        }
    }

    /** The page of the phone's own settings, which has a button for this as well. */
    private void openGboard() {
        open(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + Settings.GBOARD)));
    }

    // ---- new versions ----

    /** Asked each time the screen comes up, and by hand. */
    private void findUpdate() {
        say(update, R.string.update_asking, R.color.text2);
        updateButton.setText(R.string.update_check);
        updateButton.setEnabled(false);
        Release.findNewest(newest -> runOnUiThread(() -> showUpdate(newest)));
    }

    private void showUpdate(Release newest) {
        updateButton.setEnabled(true);
        if (newest != null && newest.isNewerThan(Version.NAME)) {
            update.setText(getString(R.string.update_new, newest.version()));
            update.setTextColor(getColor(R.color.accent));
            updateButton.setText(R.string.update_get);
            updateButton.setOnClickListener(view -> open(newest.file()));
            return;
        }
        say(update, newest == null ? R.string.update_unknown : R.string.update_none, R.color.text2);
        updateButton.setText(R.string.update_check);
        updateButton.setOnClickListener(view -> findUpdate());
    }

    private void open(String address) {
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_SHORT).show();
        }
    }

    // ---- the choices ----

    private void showSettings(SharedPreferences prefs) {
        Settings now = Settings.from(prefs);
        LinearLayout card = card(choices);
        toggle(card, R.string.enabled, now.enabled(), prefs, Settings.ENABLED);
        toggle(card, R.string.blur, now.blur(), prefs, Settings.BLUR);
        toggle(card, R.string.font, now.font(), prefs, Settings.FONT);

        LinearLayout look = card(choices);
        look.addView(label(getString(R.string.side), 16, R.color.text));
        RadioGroup sides = new RadioGroup(this);
        int[] names = {R.string.side_auto, R.string.side_light, R.string.side_dark};
        for (int side = Settings.AUTO; side <= Settings.DARK; side++) {
            RadioButton button = new RadioButton(this);
            button.setId(side + 1);
            button.setText(names[side]);
            button.setMinHeight(dp(48));
            sides.addView(button);
        }
        sides.check(now.side() + 1);
        sides.setOnCheckedChangeListener((group, id) -> prefs.edit().putInt(Settings.SIDE, id - 1).apply());
        look.addView(sides);

        LinearLayout glass = card(choices);
        TextView amount = label(getString(R.string.transparency, now.transparency()), 16, R.color.text);
        glass.addView(amount);
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(now.transparency());
        bar.setPadding(dp(16), dp(16), dp(16), dp(16));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar view, int value, boolean byUser) {
                amount.setText(getString(R.string.transparency, value));
            }

            @Override
            public void onStartTrackingTouch(SeekBar view) {
                // Stored when the finger leaves the bar.
            }

            @Override
            public void onStopTrackingTouch(SeekBar view) {
                prefs.edit().putInt(Settings.TRANSPARENCY, view.getProgress()).apply();
            }
        });
        glass.addView(bar);
    }

    /** Null when LSPosed has gone away in the meantime. */
    private static String describe(XposedService lsposed) {
        try {
            return lsposed.getFrameworkName() + " " + lsposed.getFrameworkVersion();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean isInScope(XposedService lsposed) {
        try {
            return lsposed.getScope().containsAll(List.of(Settings.GBOARD));
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ---- pieces of the page ----

    private void toggle(LinearLayout card, int name, boolean on, SharedPreferences prefs, String key) {
        Switch view = new Switch(this);
        view.setText(name);
        view.setTextSize(16);
        view.setTextColor(getColor(R.color.text));
        view.setMinHeight(dp(52));
        view.setChecked(on);
        view.setOnCheckedChangeListener((button, checked) -> prefs.edit().putBoolean(key, checked).apply());
        card.addView(view, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout card() {
        return card(page);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(getColor(R.color.card));
        shape.setCornerRadius(dp(18));
        card.setBackground(shape);
        card.setPadding(dp(18), dp(12), dp(18), dp(12));
        parent.addView(card, below(dp(16)));
        return card;
    }

    private void text(String value, int size, int color) {
        add(label(value, size, color), dp(8));
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(getColor(color));
        view.setGravity(Gravity.START);
        return view;
    }

    private TextView line(LinearLayout card) {
        TextView line = label("", 14, R.color.text2);
        card.addView(line, below(dp(6)));
        return line;
    }

    private Button button(LinearLayout card) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setTextColor(getColor(R.color.accent));
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        card.addView(button, params);
        return button;
    }

    private LinearLayout link(String name, String value, String address) {
        LinearLayout link = new LinearLayout(this);
        link.setOrientation(LinearLayout.VERTICAL);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setMinimumHeight(dp(56));
        link.addView(label(name, 13, R.color.text2));
        link.addView(label(value, 16, R.color.accent));
        link.setOnClickListener(view -> open(address));
        return link;
    }

    /** The author's name beside the picture. */
    private LinearLayout author() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(4));
        picture = new ImageView(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(getColor(R.color.text2));
        picture.setBackground(circle);
        picture.setClipToOutline(true);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setContentDescription(getString(R.string.author));
        picture.setOnClickListener(view -> open(Release.AUTHOR));
        avatar = new Avatar(getCacheDir());
        picture.setImageBitmap(avatar.last());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(52), dp(52));
        size.setMarginEnd(dp(14));
        row.addView(picture, size);
        row.addView(link(getString(R.string.author), "@huyzxr", Release.AUTHOR),
                new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    /** Asked each time the screen comes up, and again while it stays open. */
    private void showAvatar() {
        avatar.load(now -> runOnUiThread(() -> picture.setImageBitmap(now)));
        picture.removeCallbacks(refreshPicture);
        picture.postDelayed(refreshPicture, AVATAR_MS);
    }

    private void add(View view, int top) {
        page.addView(view, below(top));
    }

    private static LinearLayout.LayoutParams below(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = top;
        return params;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
