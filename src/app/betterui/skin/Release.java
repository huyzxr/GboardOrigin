package app.betterui.skin;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A version of this app on GitHub. A push alone does not count: only a release has a file to install. */
record Release(String version) {
    static final String AUTHOR = "https://github.com/huyzxr";
    static final String SOURCE = AUTHOR + "/GboardOrigin";
    private static final Pattern TAG = Pattern.compile("/releases/tag/v(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})$");

    /**
     * Answers on a background thread, with null when GitHub cannot be reached. It only looks where the page of the
     * newest release leads to: GitHub's API has a limit that all phones behind one address share.
     */
    static void findNewest(Consumer<Release> answer) {
        new Thread(() -> answer.accept(ask()), "Release").start();
    }

    private static Release ask() {
        try {
            HttpURLConnection connection =
                    (HttpURLConnection) new URL(newestPage(System.currentTimeMillis())).openConnection();
            try {
                connection.setRequestMethod("HEAD");
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(6000);
                return at(connection.getHeaderField("Location"));
            } finally {
                connection.disconnect();
            }
        } catch (IOException e) {
            return null;
        }
    }

    /** GitHub can repeat an old answer for the same address, so each question gets one of its own. */
    static String newestPage(long now) {
        return SOURCE + "/releases/latest?t=" + now;
    }

    /** Null when the address is not that of a release, or when the tag is not a plain version number. */
    static Release at(String address) {
        Matcher tag = TAG.matcher(address == null ? "" : address);
        return tag.find() ? new Release(tag.group(1)) : null;
    }

    /** The name that every release gives its file. */
    String file() {
        return SOURCE + "/releases/download/v" + version + "/GboardOrigin-v" + version + ".apk";
    }

    boolean isNewerThan(String installed) {
        return number(version) > number(installed);
    }

    /** Part by part, so that 1.10.0 comes after 1.9.0. */
    private static int number(String version) {
        int number = 0;
        for (String part : version.split("\\.")) {
            number = number * 1000 + Integer.parseInt(part);
        }
        return number;
    }
}
