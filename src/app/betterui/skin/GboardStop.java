package app.betterui.skin;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Force stops Gboard. Android only lets root do this to another app. */
final class GboardStop {
    private static final Pattern KEYBOARD = Pattern.compile(Pattern.quote(Settings.GBOARD) + "/[\\w.]+");
    /** Long enough to answer a question of the root manager. */
    private static final long WAIT_SECONDS = 30;

    private GboardStop() {
    }

    /** Answers on a background thread whether Gboard was stopped. */
    static void run(String chosenKeyboard, Consumer<Boolean> answer) {
        String command = command(chosenKeyboard);
        new Thread(() -> answer.accept(asRoot(command)), "GboardStop").start();
    }

    /**
     * A moment after its keyboard was stopped, Android changes to another one. When Gboard was the chosen keyboard, it
     * is chosen again after that.
     */
    static String command(String chosenKeyboard) {
        String stop = "am force-stop " + Settings.GBOARD + " || exit 1";
        if (chosenKeyboard == null || !KEYBOARD.matcher(chosenKeyboard).matches()) {
            return stop;
        }
        String choose = "; sleep 1; ime set " + chosenKeyboard;
        return stop + choose + choose + "; exit 0";
    }

    private static boolean asRoot(String command) {
        try {
            Process su = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
            su.getOutputStream().close();
            if (su.waitFor(WAIT_SECONDS, TimeUnit.SECONDS)) {
                return su.exitValue() == 0;
            }
            su.destroy();
        } catch (IOException e) {
            // There is no su, or the root manager hides it from apps without permission.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }
}
