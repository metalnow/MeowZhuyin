package tw.meow.zhuyin;

import java.util.ArrayList;
import java.util.List;

/** 按鍵事件 → 文字。把 Composer、畫面、輸出三者接起來。 */
final class ImeCore implements KeyboardView.Listener {
    interface Output {
        void commit(String s);
        void delete();
        /** 刪掉游標前 n 個字元，再送出 s。 */
        void replace(int n, String s);
        /** 游標前的一小段文字；有選取範圍，或游標後面緊接字母時為空字串。 */
        String before();
        void enter();
        void moveCursor(int dir);
        void hide();
        void openSettings();
        void pickIme();
        void themeChanged(int theme, int coat);
        boolean wantCaps();
    }

    private final Lexicon lex;
    final Composer comp;
    private final KeyboardView view;
    private final Output out;
    private List<String> next = new ArrayList<String>();
    boolean suggest = true;
    /** 英文選字的詞庫；null 表示這個欄位不提供。 */
    English english;
    private boolean latin;  // next 裡是英文建議
    private boolean spaced; // 選字後剛自動補了空格
    private String seen = "";

    ImeCore(Lexicon lex, UserDict user, KeyboardView v, Output o) {
        this.lex = lex;
        view = v;
        out = o;
        comp = new Composer(lex, user);
        comp.glyphs = v;
        v.setListener(this);
    }

    void reset() {
        comp.clear();
        next = new ArrayList<String>();
        seen = "";
        spaced = false;
        show();
    }

    private boolean inEnglish() { return english != null && view.page() == Key.ENGLISH && comp.empty(); }

    private void suggestEnglish(String before, boolean follow) {
        seen = before;
        latin = true;
        next = english.suggest(before, follow && suggest);
        show();
    }

    /** 游標移動或文字被 App 改動後，重新看游標前是什麼字。 */
    void cursorMoved() {
        if (!inEnglish()) return;
        String b = out.before();
        if (b.equals(seen)) return;
        spaced = false;
        suggestEnglish(b, false);
    }

    private void pickEnglish(String w) {
        out.replace(English.tail(out.before()).length(), w + " ");
        spaced = true;
        view.cat.happy(view.now());
        suggestEnglish(out.before(), true);
        view.setShift(out.wantCaps());
    }

    private void show() {
        List<String> s = new ArrayList<String>();
        if (!comp.empty()) for (Composer.Cand c : comp.cands) s.add(c.text);
        else s.addAll(next);
        view.setCandidates(comp.display(), s, comp.empty() && !next.isEmpty());
    }

    private void send(String s, boolean predict) {
        if (s.isEmpty()) return;
        out.commit(s);
        latin = false;
        next = predict && suggest ? lex.following(s.length() > 4 ? s.substring(s.length() - 2) : s, 16) : new ArrayList<String>();
        view.cat.happy(view.now());
        show();
    }

    private void flush() { if (!comp.empty()) send(comp.commitBest(), false); }

    @Override public void onText(String s) {
        if (view.page() == Key.ZHUYIN && s.length() == 1 && Zhuyin.slot(s.charAt(0)) > 0) {
            char ch = s.charAt(0);
            if (comp.type(ch)) next.clear();
            else if (comp.full() && Zhuyin.slot(ch) < 4) { flush(); next.clear(); comp.type(ch); }
            else view.cat.shake(view.now());
            show();
            return;
        }
        flush();
        next.clear();
        if (spaced && s.length() == 1 && ",.!?;:".contains(s) && out.before().endsWith(" ")) out.replace(1, s);
        else out.commit(s);
        spaced = false;
        if (inEnglish()) suggestEnglish(out.before(), true); else show();
        view.setShift(out.wantCaps());
    }

    @Override public void onBackspace() {
        if (!comp.empty()) {
            comp.backspace();
            if (comp.empty()) { String f = comp.takeFixed(); if (!f.isEmpty()) out.commit(f); }
        } else {
            next.clear();
            spaced = false;
            out.delete();
            view.setShift(out.wantCaps());
            // 刪除是以按鍵事件送出，App 可能還沒處理；先自己推算，之後 cursorMoved 會校正
            if (inEnglish()) { suggestEnglish(seen.isEmpty() ? "" : seen.substring(0, seen.offsetByCodePoints(seen.length(), -1)), false); return; }
        }
        show();
    }

    @Override public void onSpace() {
        if (comp.empty()) {
            next.clear();
            spaced = false;
            out.commit(" ");
            view.setShift(out.wantCaps());
            if (inEnglish()) { suggestEnglish(out.before(), true); return; }
        } else if (!comp.firstTone()) {
            send(comp.commitBest(), true);
        }
        show();
    }

    @Override public void onEnter() {
        if (!comp.empty()) send(comp.commitBest(), true);
        else { next.clear(); seen = ""; spaced = false; out.enter(); view.setShift(out.wantCaps()); show(); }
    }

    @Override public void onCandidate(int i) {
        if (comp.empty()) {
            if (i < next.size() && latin) pickEnglish(next.get(i));
            else if (i < next.size()) send(next.get(i), true);
            return;
        }
        if (i >= comp.cands.size()) return;
        String s = comp.pick(i);
        if (s != null) send(s, true); else show();
    }

    @Override public void onDismissCandidates() { next.clear(); show(); }
    @Override public void onLanguage(boolean zhuyin) { flush(); seen = ""; spaced = false; next.clear(); show(); view.setShift(!zhuyin && out.wantCaps()); }
    @Override public void onCursor(int dir) { if (comp.empty()) { if (!next.isEmpty()) { next.clear(); show(); } out.moveCursor(dir); } }
    @Override public void onHide() { flush(); out.hide(); }
    @Override public void onSettings() { flush(); out.openSettings(); }
    @Override public void onPickIme() { flush(); out.pickIme(); }
    @Override public void onTheme(int theme, int coat) { out.themeChanged(theme, coat); }
}
