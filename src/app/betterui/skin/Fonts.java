package app.betterui.skin;

import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.widget.TextView;

/** BetterUi writes its keys in Inter. The full font is used here, because BetterUi's cut-down one has no ư, ạ or ế. */
final class Fonts {
    private static final String FILE = "Inter.ttf";

    private final Typeface regular;
    private final Typeface medium;
    private final Typeface bold;

    Fonts(AssetManager assets) {
        regular = weight(assets, 400);
        medium = weight(assets, 500);
        bold = weight(assets, 600);
    }

    private static Typeface weight(AssetManager assets, int weight) {
        return new Typeface.Builder(assets, FILE)
                .setFontVariationSettings("'wght' " + weight)
                .setWeight(weight)
                .build();
    }

    /** Only Gboard's labels carry this mark. Icons drawn as text and the texts of other libraries do not. */
    void apply(TextView view) {
        if (!(view.getTag() instanceof String tag) || !tag.contains(".label")) {
            return;
        }
        Typeface now = view.getTypeface();
        int weight = now == null ? 400 : now.getWeight();
        Typeface wanted = weight >= 600 ? bold : weight >= 500 ? medium : regular;
        if (wanted != null && now != wanted) {
            view.setTypeface(wanted);
        }
    }
}
