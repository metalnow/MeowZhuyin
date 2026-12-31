package tw.meow.zhuyin;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** 播放按鍵音效。標準音用系統按鍵聲，其餘由 Tones 合成後交給 SoundPool。 */
final class KeySound implements KeyboardView.Clicks {
    static final int STANDARD = 0, MEOW = 1, PAW = 2;
    static final String[] NAMES = {"標準", "喵叫", "肉球輕踏"};
    static final int[] KINDS = {STANDARD, MEOW, PAW};
    static final String[] VOLUME_NAMES = {"小", "中", "大"};
    static final int[] VOLUMES = {15, 40, 100};
    static final int DEFAULT_VOLUME = 40;

    private final Context ctx;
    private final AudioManager am;
    private SoundPool pool;
    private int kind = STANDARD, sample;
    private float volume;
    private boolean on, ready, pending;

    KeySound(Context c) {
        ctx = c;
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    void configure(SharedPreferences p) {
        on = p.getBoolean(Prefs.SOUND, false);
        volume = p.getInt(Prefs.VOLUME, DEFAULT_VOLUME) / 100f;
        int k = p.getInt(Prefs.SOUND_KIND, STANDARD);
        boolean synth = on && k != STANDARD;
        if (k != kind || !synth) release();
        kind = k;
        if (synth && pool == null) load();
    }

    @Override public void play() {
        if (!on) return;
        if (kind == STANDARD) {
            if (am != null) am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
        } else if (ready) {
            // 每次音高略有不同，連續打字才不會單調
            pool.play(sample, volume, volume, 1, 0, 0.94f + 0.12f * (float) Math.random());
        }
    }

    /** 設定頁試聽：還沒載入完就等載入完再播。 */
    void preview() {
        if (kind != STANDARD && !ready) pending = true;
        else play();
    }

    void release() {
        if (pool != null) pool.release();
        pool = null;
        ready = pending = false;
    }

    private void load() {
        pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override public void onLoadComplete(SoundPool sp, int id, int status) {
                if (sp != pool || status != 0) return;
                ready = true;
                if (pending) { pending = false; play(); }
            }
        });
        File f = null;
        try {
            f = File.createTempFile("key", ".wav", ctx.getCacheDir());
            FileOutputStream o = new FileOutputStream(f);
            try { o.write(kind == MEOW ? Tones.meow() : Tones.paw()); } finally { o.close(); }
            sample = pool.load(f.getPath(), 1);
        } catch (IOException e) {
            release(); // 空間不足時就不出聲，不影響打字
        } finally {
            if (f != null) f.delete(); // load() 已持有檔案描述子
        }
    }
}
