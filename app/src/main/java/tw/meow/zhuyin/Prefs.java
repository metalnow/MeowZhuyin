package tw.meow.zhuyin;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String THEME = "theme", COAT = "coat", CAT = "cat", PRINTS = "prints", HAPTIC = "haptic",
            SOUND = "sound", SOUND_KIND = "sound_kind", VOLUME = "volume", HEIGHT = "height", SUGGEST = "suggest", LEARN = "learn", ENGLISH = "english", CLEARED = "cleared";
    private Prefs() {}
    static SharedPreferences get(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
}
