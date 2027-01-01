package app.btcwatch;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** The language chosen in the app; works on Android versions without per-app languages, too. */
final class Language {
    static Context apply(Context base) {
        String code = Store.language(base);
        if (code.isEmpty()) return base;
        Configuration override = new Configuration();
        override.fontScale = 0;   // 0 means unset: keep the font size of the device
        override.setLocale(Locale.forLanguageTag(code));
        return base.createConfigurationContext(override);
    }
}
