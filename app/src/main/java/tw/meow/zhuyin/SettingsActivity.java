package tw.meow.zhuyin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class SettingsActivity extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    private SharedPreferences p;
    private LinearLayout list;
    private Button enable, choose, soundKind, soundVolume;
    private KeySound sound;
    private float d;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Prefs.get(this);
        d = getResources().getDisplayMetrics().density;
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int m = (int) (20 * d);
        list.setPadding(m, m, m, m * 2);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        setContentView(sv);

        head("開始使用");
        enable = button("", new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
        });
        choose = button("", new View.OnClickListener() {
            @Override public void onClick(View v) { imm().showInputMethodPicker(); }
        });
        EditText t = new EditText(this);
        t.setHint("在這裡試打");
        t.setMinLines(2);
        list.addView(t);

        head("貓");
        toggle(Prefs.CAT, "顯示貓咪", true);
        toggle(Prefs.PRINTS, "按鍵留下腳印", true);
        choice(Prefs.COAT, "花色", Theme.COAT_NAMES, new int[]{0, 1, 2}, 0);

        head("鍵盤");
        choice(Prefs.THEME, "外觀", new String[]{"跟隨系統", "淺色", "深色"}, new int[]{0, 1, 2}, 0);
        choice(Prefs.HEIGHT, "按鍵高度", new String[]{"矮", "標準", "高"}, new int[]{88, 100, 114}, 100);
        toggle(Prefs.HAPTIC, "按鍵震動", true);
        toggle(Prefs.SOUND, "按鍵音效", false);
        soundKind = choice(Prefs.SOUND_KIND, "音效種類", KeySound.NAMES, KeySound.KINDS, SoundPack.STANDARD);
        soundVolume = choice(Prefs.VOLUME, "音效音量", KeySound.VOLUME_NAMES, KeySound.VOLUMES, KeySound.DEFAULT_VOLUME);
        sound = new KeySound(this);
        applySound();
        p.registerOnSharedPreferenceChangeListener(this);

        head("選字");
        toggle(Prefs.SUGGEST, "送出後顯示聯想詞", true);
        toggle(Prefs.ENGLISH, "英文選字", true);
        toggle(Prefs.LEARN, "記住我選過的詞", true);
        button("清除已記住的詞", new View.OnClickListener() {
            @Override public void onClick(View v) { confirmClear(); }
        });
        note("所有輸入都在手機上處理。這個 App 沒有網路權限，密碼欄位不會學習。\n\n詞庫：McBopomofo 小麥注音（MIT License）\n英文詞庫：SymSpell（MIT License）");
    }

    @Override protected void onDestroy() {
        p.unregisterOnSharedPreferenceChangeListener(this);
        sound.release();
        super.onDestroy();
    }

    /** 改了音效設定就立刻播一聲試聽。 */
    @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (!Prefs.SOUND.equals(key) && !Prefs.SOUND_KIND.equals(key) && !Prefs.VOLUME.equals(key)) return;
        applySound();
        if (p.getBoolean(Prefs.SOUND, false)) sound.preview();
    }

    private void applySound() {
        boolean on = p.getBoolean(Prefs.SOUND, false);
        soundKind.setEnabled(on);
        soundVolume.setEnabled(on);
        sound.configure(p);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) status(); }

    private InputMethodManager imm() { return (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE); }

    private void status() {
        boolean on = false;
        for (InputMethodInfo i : imm().getEnabledInputMethodList()) on |= i.getPackageName().equals(getPackageName());
        String cur = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName cn = cur == null ? null : ComponentName.unflattenFromString(cur);
        boolean used = cn != null && cn.getPackageName().equals(getPackageName());
        enable.setText(on ? "1. 已啟用喵注音 ✓" : "1. 在系統設定啟用喵注音");
        choose.setText(used ? "2. 正在使用喵注音 ✓" : "2. 切換到喵注音");
        choose.setEnabled(on);
    }

    private void confirmClear() {
        new AlertDialog.Builder(this).setMessage("清除所有記住的詞？清除後無法復原。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface di, int w) {
                        p.edit().putLong(Prefs.CLEARED, System.currentTimeMillis()).apply();
                        Toast.makeText(SettingsActivity.this, "下次打開鍵盤時清除", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void head(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(20);
        t.setPadding(0, (int) (24 * d), 0, (int) (8 * d));
        list.addView(t);
    }

    private void note(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setPadding(0, (int) (20 * d), 0, 0);
        list.addView(t);
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        list.addView(b);
        return b;
    }

    private void toggle(final String key, String label, boolean def) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextSize(16);
        s.setMinHeight((int) (48 * d));
        s.setChecked(p.getBoolean(key, def));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) { p.edit().putBoolean(key, on).apply(); }
        });
        list.addView(s);
    }

    private Button choice(final String key, final String label, final String[] names, final int[] vals, final int def) {
        final Button b = button("", null);
        final Runnable show = new Runnable() {
            @Override public void run() { b.setText(label + "：" + names[index(vals, p.getInt(key, def))]); }
        };
        show.run();
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this).setTitle(label)
                        .setSingleChoiceItems(names, index(vals, p.getInt(key, def)), new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface di, int w) {
                                p.edit().putInt(key, vals[w]).apply();
                                show.run();
                                di.dismiss();
                            }
                        }).show();
            }
        });
        return b;
    }

    private static int index(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return 0;
    }
}
