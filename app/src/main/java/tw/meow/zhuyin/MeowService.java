package tw.meow.zhuyin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

public final class MeowService extends InputMethodService implements ImeCore.Output {
    private static final int NO_LEARNING = 0x1000000; // EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING (API 26)

    private Lexicon lex;
    private English english;
    private boolean selecting;
    private UserDict user;
    private KeyboardView view;
    private ImeCore core;
    private KeySound clicks;
    private long clearedAt;

    @Override public void onCreate() {
        super.onCreate();
        try {
            InputStream in = getAssets().open("lexicon.bin");
            try { lex = new Lexicon(in); } finally { in.close(); }
            in = getAssets().open("english.bin");
            try { english = new English(in); } finally { in.close(); }
        } catch (IOException e) {
            throw new IllegalStateException("詞庫讀取失敗", e);
        }
        user = new UserDict(new File(getFilesDir(), "user.tsv"));
        clearedAt = Prefs.get(this).getLong(Prefs.CLEARED, 0);
        clicks = new KeySound(this);
    }

    @Override public void onDestroy() {
        clicks.release();
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        view = new KeyboardView(this);
        view.setClicks(clicks);
        core = new ImeCore(lex, user, view, this);
        applyPrefs();
        return view;
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (view != null) applyPrefs();
    }

    private void applyPrefs() {
        SharedPreferences p = Prefs.get(this);
        view.configure(p.getInt(Prefs.THEME, KeyboardView.AUTO), p.getInt(Prefs.COAT, Theme.BLACK), p.getBoolean(Prefs.CAT, true),
                p.getBoolean(Prefs.PRINTS, true), p.getBoolean(Prefs.HAPTIC, true), p.getBoolean(Prefs.SOUND, false),
                p.getInt(Prefs.HEIGHT, 100) / 100f);
        clicks.configure(p);
        long c = p.getLong(Prefs.CLEARED, 0);
        if (c != clearedAt) { clearedAt = c; user.clear(); }
        paintNavBar();
    }

    private void paintNavBar() {
        Window w = getWindow().getWindow();
        if (w == null) return;
        w.setNavigationBarColor(view.background());
        View dv = w.getDecorView();
        int light = 0x10; // SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR (API 26)
        int f = dv.getSystemUiVisibility();
        dv.setSystemUiVisibility(view.isDark() ? f & ~light : f | light);
    }

    @Override public void onStartInputView(EditorInfo e, boolean restarting) {
        super.onStartInputView(e, restarting);
        applyPrefs();
        int cls = e.inputType & InputType.TYPE_MASK_CLASS, var = e.inputType & InputType.TYPE_MASK_VARIATION;
        boolean text = cls == InputType.TYPE_CLASS_TEXT;
        boolean secret = text && (var == InputType.TYPE_TEXT_VARIATION_PASSWORD || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) || cls == InputType.TYPE_CLASS_NUMBER;
        boolean latin = secret || text && (var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || var == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS || var == InputType.TYPE_TEXT_VARIATION_URI);
        boolean digits = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME;
        SharedPreferences p = Prefs.get(this);
        core.comp.learning = p.getBoolean(Prefs.LEARN, true) && !secret && (e.imeOptions & NO_LEARNING) == 0;
        core.suggest = p.getBoolean(Prefs.SUGGEST, true) && !secret;
        selecting = e.initialSelStart != e.initialSelEnd;
        core.english = text && !latin && (e.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0 && p.getBoolean(Prefs.ENGLISH, true) ? english : null;
        core.reset();
        if (!restarting) view.open(!latin && !digits, digits);
        view.setEnterLabel(enterLabel(e));
        view.setShift(view.page() == Key.ENGLISH && wantCaps());
        view.setLive(true);
    }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        selecting = ns != ne;
        if (core != null && isInputViewShown()) core.cursorMoved();
    }

    @Override public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        if (view != null) { core.reset(); view.setLive(false); }
        user.save();
    }

    private static int action(EditorInfo e) {
        return e == null || (e.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0 ? EditorInfo.IME_ACTION_NONE
                : e.imeOptions & EditorInfo.IME_MASK_ACTION;
    }

    private static String enterLabel(EditorInfo e) {
        switch (action(e)) {
            case EditorInfo.IME_ACTION_SEND: return "傳送";
            case EditorInfo.IME_ACTION_SEARCH: return "搜尋";
            case EditorInfo.IME_ACTION_GO: return "前往";
            case EditorInfo.IME_ACTION_NEXT: return "下一步";
            case EditorInfo.IME_ACTION_DONE: return "完成";
            case EditorInfo.IME_ACTION_PREVIOUS: return "上一步";
            default: return "換行";
        }
    }

    // ---- ImeCore.Output ----

    @Override public void commit(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
    }

    @Override public void replace(int n, String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        if (n > 0) ic.deleteSurroundingText(n, 0);
        ic.commitText(s, 1);
        ic.endBatchEdit();
    }

    @Override public String before() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || selecting) return "";
        CharSequence b = ic.getTextBeforeCursor(48, 0);
        if (b == null || b.length() == 0) return "";
        CharSequence a = ic.getTextAfterCursor(1, 0);
        return a != null && a.length() > 0 && English.letter(a.charAt(0)) ? "" : b.toString();
    }

    /** 用按鍵事件刪除：有選取範圍、emoji 組合字時，各 App 都能正確處理。 */
    @Override public void delete() { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); }

    @Override public void enter() {
        InputConnection ic = getCurrentInputConnection();
        int a = action(getCurrentInputEditorInfo());
        if (ic != null && a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(a);
        else sendKeyChar('\n');
    }

    @Override public void moveCursor(int dir) {
        sendDownUpKeyEvents(dir < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    @Override public void hide() { requestHideSelf(0); }

    @Override public void openSettings() {
        requestHideSelf(0);
        startActivity(new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override public void pickIme() {
        InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (m != null) m.showInputMethodPicker();
    }

    @Override public void themeChanged(int theme, int coat) {
        Prefs.get(this).edit().putInt(Prefs.THEME, theme).putInt(Prefs.COAT, coat).apply();
        paintNavBar();
    }

    @Override public boolean wantCaps() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo e = getCurrentInputEditorInfo();
        return view.page() == Key.ENGLISH && ic != null && e != null && e.inputType != 0 && ic.getCursorCapsMode(e.inputType) != 0;
    }
}
