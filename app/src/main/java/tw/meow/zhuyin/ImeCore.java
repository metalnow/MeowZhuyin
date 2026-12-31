package tw.meow.zhuyin;

import java.util.ArrayList;
import java.util.List;

/** 按鍵事件 → 文字。把 Composer、畫面、輸出三者接起來。 */
final class ImeCore implements KeyboardView.Listener {
    interface Output {
        void commit(String s);
        void delete();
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
        show();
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
        out.commit(s);
        show();
        view.setShift(out.wantCaps());
    }

    @Override public void onBackspace() {
        if (!comp.empty()) {
            comp.backspace();
            if (comp.empty()) { String f = comp.takeFixed(); if (!f.isEmpty()) out.commit(f); }
        } else {
            next.clear();
            out.delete();
            view.setShift(out.wantCaps());
        }
        show();
    }

    @Override public void onSpace() {
        if (comp.empty()) {
            next.clear();
            out.commit(" ");
            view.setShift(out.wantCaps());
        } else if (!comp.firstTone()) {
            send(comp.commitBest(), true);
        }
        show();
    }

    @Override public void onEnter() {
        if (!comp.empty()) send(comp.commitBest(), true);
        else { next.clear(); out.enter(); view.setShift(out.wantCaps()); show(); }
    }

    @Override public void onCandidate(int i) {
        if (comp.empty()) {
            if (i < next.size()) send(next.get(i), true);
            return;
        }
        if (i >= comp.cands.size()) return;
        String s = comp.pick(i);
        if (s != null) send(s, true); else show();
    }

    @Override public void onDismissCandidates() { next.clear(); show(); }
    @Override public void onLanguage(boolean zhuyin) { flush(); next.clear(); show(); view.setShift(!zhuyin && out.wantCaps()); }
    @Override public void onCursor(int dir) { if (comp.empty()) { if (!next.isEmpty()) { next.clear(); show(); } out.moveCursor(dir); } }
    @Override public void onHide() { flush(); out.hide(); }
    @Override public void onSettings() { flush(); out.openSettings(); }
    @Override public void onPickIme() { flush(); out.pickIme(); }
    @Override public void onTheme(int theme, int coat) { out.themeChanged(theme, coat); }
}
