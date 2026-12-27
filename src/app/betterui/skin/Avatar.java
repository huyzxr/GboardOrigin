package app.betterui.skin;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;

/** The author's picture as it is on GitHub now. The last one is kept for the time without a connection. */
final class Avatar {
    private static final String ADDRESS = Release.AUTHOR + ".png?size=160";

    private final File file;

    Avatar(File folder) {
        file = new File(folder, "author");
    }

    /** Null before the first download. */
    Bitmap last() {
        return BitmapFactory.decodeFile(file.getPath());
    }

    /** Answers on a background thread, and not at all without a connection. */
    void load(Consumer<Bitmap> answer) {
        new Thread(() -> {
            try {
                Bitmap picture = download();
                if (picture != null) {
                    answer.accept(picture);
                }
            } catch (IOException e) {
                // The last picture stays.
            }
        }, "Avatar").start();
    }

    private Bitmap download() throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(ADDRESS).openConnection();
        File part = File.createTempFile("author", null, file.getParentFile());
        try {
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(6000);
            try (InputStream in = connection.getInputStream()) {
                Files.copy(in, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            Bitmap picture = BitmapFactory.decodeFile(part.getPath());
            if (picture != null) {
                Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return picture;
        } finally {
            connection.disconnect();
            part.delete();
        }
    }
}
