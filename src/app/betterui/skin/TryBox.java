package app.betterui.skin;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import java.util.function.Consumer;

/** The text box of the settings screen, which also hears the report from inside Gboard. */
@SuppressLint({"ViewConstructor", "AppCompatCustomView"})
final class TryBox extends EditText {
    private final Consumer<HookReport> listener;

    TryBox(Context context, Consumer<HookReport> listener) {
        super(context);
        this.listener = listener;
    }

    @Override
    public boolean onPrivateIMECommand(String action, Bundle data) {
        HookReport report = HookReport.from(action, data);
        if (report == null) {
            return super.onPrivateIMECommand(action, data);
        }
        listener.accept(report);
        return true;
    }

    /** Brings the keyboard up anew, because the report comes when Gboard starts with a field. */
    void ask() {
        requestFocus();
        InputMethodManager manager = getContext().getSystemService(InputMethodManager.class);
        manager.restartInput(this);
        manager.showSoftInput(this, 0);
    }
}
