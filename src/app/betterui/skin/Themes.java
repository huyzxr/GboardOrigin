package app.betterui.skin;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.UserManager;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Puts the theme packages where Gboard looks for them and knows the name of the right one. */
final class Themes {
    private static final String PREFIX = "gboardorigin_";
    /** What versions 1.0 and 2.0 of this module left there. */
    private static final String OLD_PREFIX = "betterui_";
    /** Raised with every change to a package, because Gboard remembers packages by file name. */
    private static final String VERSION = "_1.zip";
    private static final String SOLID_MARK = PREFIX + "solid_1";

    private final Context context;
    private final AssetManager assets;
    private volatile boolean written;
    private volatile boolean solid;

    Themes(Context context, AssetManager assets) {
        this.context = context;
        this.assets = assets;
        write();
    }

    /** The name in Gboard's own notation, or null while the phone is locked after a start. */
    String name(boolean dark) {
        return written || write() ? "files:" + file(dark, solid) : null;
    }

    /** Remembered until the packages change: areas without a colour would leave the keys without a background. */
    void useSolid() {
        try {
            Files.write(new File(context.getFilesDir(), SOLID_MARK).toPath(), new byte[0]);
        } catch (IOException e) {
            // Then it is found out again after the next start.
        }
    }

    private static String file(boolean dark, boolean solid) {
        return PREFIX + (dark ? "dark" : "light") + (solid ? "_solid" : "_glass") + VERSION;
    }

    private synchronized boolean write() {
        if (written) {
            return true;
        }
        if (!context.getSystemService(UserManager.class).isUserUnlocked()) {
            return false;
        }
        File folder = context.getFilesDir();
        try {
            for (boolean dark : new boolean[] {true, false}) {
                for (boolean plain : new boolean[] {true, false}) {
                    copy(folder, file(dark, plain));
                }
            }
        } catch (IOException e) {
            Log.w(SkinModule.TAG, "the look could not be stored", e);
            return false;
        }
        File[] old = folder.listFiles((parent, name) -> name.startsWith(OLD_PREFIX));
        for (File file : old == null ? new File[0] : old) {
            file.delete();
        }
        solid = new File(folder, SOLID_MARK).exists();
        written = true;
        return true;
    }

    private void copy(File folder, String name) throws IOException {
        File target = new File(folder, name);
        if (target.length() > 0) {
            return;
        }
        File part = new File(folder, name + ".part");
        try (InputStream in = assets.open(name.replace(VERSION, ".zip"))) {
            Files.copy(in, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
