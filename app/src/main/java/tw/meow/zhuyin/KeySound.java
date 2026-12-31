package tw.meow.zhuyin;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import java.util.Random;

/** 播放按鍵音效。標準音用系統按鍵聲，其餘用 res/raw 的音檔。 */
final class KeySound implements KeyboardView.Clicks {
    static final String[] NAMES = {"標準", "肉球＋喵叫", "肉球", "喵叫"};
    static final int[] KINDS = {SoundPack.STANDARD, SoundPack.MIX, SoundPack.PAW, SoundPack.MEOW};
    static final String[] VOLUME_NAMES = {"小", "中", "大"};
    static final int[] VOLUMES = {15, 40, 100};
    static final int DEFAULT_VOLUME = 40;

    /** 順序與 SoundPack 的編號相同。 */
    private static final int[] FILES = {R.raw.paw_01, R.raw.paw_02, R.raw.paw_03, R.raw.paw_04, R.raw.paw_space, R.raw.paw_backspace,
            R.raw.meow_short_01, R.raw.meow_short_02, R.raw.meow_short_03, R.raw.meow_trill, R.raw.meow_enter};

    private final Context ctx;
    private final AudioManager am;
    private final SoundPack pack = new SoundPack(new Random());
    private final int[] ids = new int[FILES.length];
    private SoundPool pool;
    private int kind, loaded;
    private float volume;
    private boolean on, pending;

    KeySound(Context c) {
        ctx = c;
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    void configure(SharedPreferences p) {
        on = p.getBoolean(Prefs.SOUND, false);
        volume = p.getInt(Prefs.VOLUME, DEFAULT_VOLUME) / 100f;
        kind = p.getInt(Prefs.SOUND_KIND, SoundPack.STANDARD);
        if (!on || kind == SoundPack.STANDARD) release();
        else if (pool == null) load();
    }

    @Override public void play(int type) {
        if (!on) return;
        if (kind == SoundPack.STANDARD) {
            if (am != null) am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
            return;
        }
        play1(pack.main(kind, type));
        play1(pack.surprise(kind, type));
    }

    /** 設定頁試聽：還沒載入完就等載入完再播。 */
    void preview() {
        if (kind != SoundPack.STANDARD && loaded < FILES.length) { pending = true; return; }
        play(Key.CHAR);
        if (kind == SoundPack.MIX) play1(SoundPack.MEOW1);
    }

    void release() {
        if (pool != null) pool.release();
        pool = null;
        loaded = 0;
        pending = false;
    }

    /** 尚未載入完的音檔，SoundPool 會直接略過。 */
    private void play1(int i) { if (i != SoundPack.NONE && pool != null) pool.play(ids[i], volume, volume, 1, 0, 1); }

    private void load() {
        pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override public void onLoadComplete(SoundPool sp, int id, int status) {
                if (sp != pool || ++loaded < FILES.length || !pending) return;
                pending = false;
                preview();
            }
        });
        for (int i = 0; i < FILES.length; i++) ids[i] = pool.load(ctx, FILES[i], 1);
    }
}
