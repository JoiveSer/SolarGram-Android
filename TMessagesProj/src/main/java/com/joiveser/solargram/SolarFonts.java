package com.joiveser.solargram;

import android.app.Activity;
import android.graphics.Paint;
import android.graphics.Typeface;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/** The application font, chosen from the families that are part of Android. A change needs a restart. */
public final class SolarFonts {

    static final String[] FAMILIES = {"", "serif", "monospace", "sans-serif-condensed"};
    static final String[] NAMES = {"", "Serif", "Monospace", "Condensed"};

    private static final String KEY = "mainFont";

    private static String family;

    private SolarFonts() {
    }

    /** The font in use since the start; empty for the usual one. */
    private static synchronized String family() {
        if (family == null) {
            family = FAMILIES[selected()];
        }
        return family;
    }

    static int selected() {
        String saved = SolarConfig.getText(KEY);
        for (int a = 0; a < FAMILIES.length; a++) {
            if (FAMILIES[a].equals(saved)) {
                return a;
            }
        }
        return 0;
    }

    static void select(int index) {
        family();
        SolarConfig.setText(KEY, FAMILIES[index]);
    }

    /** For text that is drawn without a view. */
    public static void apply(Paint paint) {
        if (!family().isEmpty()) {
            paint.setTypeface(Typeface.create(family(), Typeface.NORMAL));
        }
    }

    /** The replacement for one of Telegram's own font files, or null to use that file. */
    public static Typeface create(String assetPath) {
        if (family().isEmpty()) {
            return null;
        }
        return switch (assetPath) {
            case AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM, AndroidUtilities.TYPEFACE_ROBOTO_EXTRA_BOLD, AndroidUtilities.TYPEFACE_RCONDENSED_BOLD ->
                    Typeface.create(family(), Typeface.BOLD);
            case AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM_ITALIC -> Typeface.create(family(), Typeface.BOLD_ITALIC);
            case AndroidUtilities.TYPEFACE_RITALIC -> Typeface.create(family(), Typeface.ITALIC);
            default -> null;
        };
    }

    /** For the text views of this activity. */
    public static void applyTo(Activity activity) {
        int style = switch (family()) {
            case "serif" -> R.style.SolarFontSerif;
            case "monospace" -> R.style.SolarFontMonospace;
            case "sans-serif-condensed" -> R.style.SolarFontCondensed;
            default -> 0;
        };
        if (style != 0) {
            activity.getTheme().applyStyle(style, true);
        }
    }
}
