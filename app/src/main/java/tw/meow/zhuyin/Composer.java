package tw.meow.zhuyin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 注音緩衝區＋整句轉換。純 Java，不依賴 Android，可直接在電腦上測試。 */
final class Composer {
    static final int MAX_SYL = 20;
    private static final float RAW = -20f;

    static final class Cand {
        final String text;
        final int[] codes;
        final float score;
        final float base;
        final boolean raw;
        Cand(String t, int[] c, float s, float b, boolean r) { text = t; codes = c; score = s; base = b; raw = r; }
    }

    /** 讓介面層濾掉手機字型沒有的罕用字。 */
    interface Glyphs { boolean has(String s); }
    Glyphs glyphs;

    private final Lexicon lex;
    private final UserDict user;
    private final int[] syl = new int[MAX_SYL];
    private int n;
    /** 已選好但還在等後面選完的字。 */
    private String fixed = "";
    private int[] fixedCodes = new int[0];
    private boolean fixedRaw;
    boolean learning = true;
    List<Cand> cands = new ArrayList<Cand>();

    Composer(Lexicon l, UserDict u) { lex = l; user = u; }

    boolean empty() { return n == 0; }
    boolean full() { return n >= MAX_SYL; }

    void clear() {
        n = 0;
        fixed = "";
        fixedCodes = new int[0];
        fixedRaw = false;
        cands = new ArrayList<Cand>();
    }

    String display() {
        StringBuilder b = new StringBuilder(fixed);
        for (int i = 0; i < n; i++) {
            if (b.length() > 0) b.append(' ');
            b.append(Zhuyin.text(syl[i]));
        }
        return b.toString();
    }

    /** @return false 表示這個鍵在目前位置沒有意義（例如空白時按聲調）。 */
    boolean type(char ch) {
        int slot = Zhuyin.slot(ch);
        if (slot == 0) return false;
        int cur = n > 0 ? syl[n - 1] : 0;
        if (slot == 4) {
            if (n == 0) return false;
            int next = Zhuyin.with(cur, ch);
            if (!lex.isSyllable(next)) return false;
            syl[n - 1] = next;
        } else {
            int next = Zhuyin.with(cur, ch);
            if (n > 0 && Zhuyin.lastSlot(cur) < slot && lex.isPrefix(next)) {
                syl[n - 1] = next;
            } else {
                if (n >= MAX_SYL) return false;
                syl[n++] = Zhuyin.with(0, ch);
            }
        }
        update();
        return true;
    }

    /** 空白鍵＝一聲；若最後一個音節不能是一聲則回傳 false，由呼叫端改成確認送出。 */
    boolean firstTone() {
        if (n == 0 || Zhuyin.tone(syl[n - 1]) > 0) return false;
        return type('ˉ');
    }

    void backspace() {
        if (n == 0) return;
        syl[n - 1] = Zhuyin.dropLast(syl[n - 1]);
        if (syl[n - 1] == 0) n--;
        update();
    }

    /** 選第 i 個候選字。全部選完時回傳要送出的文字，否則回傳 null。 */
    String pick(int i) {
        Cand c = cands.get(i);
        if (learning && !c.raw && c.codes.length <= 8) user.learn(c.text, c.codes, c.base);
        fixed += c.text;
        fixedRaw |= c.raw;
        int[] all = Arrays.copyOf(fixedCodes, fixedCodes.length + c.codes.length);
        System.arraycopy(c.codes, 0, all, fixedCodes.length, c.codes.length);
        boolean joined = fixedCodes.length > 0;
        fixedCodes = all;
        int k = c.codes.length;
        System.arraycopy(syl, k, syl, 0, n - k);
        n -= k;
        if (n > 0) {
            update();
            return null;
        }
        // 分次選出來的詞當成新詞記住
        if (learning && joined && !fixedRaw && all.length <= 6) user.learn(fixed, all, -5f);
        String out = fixed;
        clear();
        return out;
    }

    /** 以目前最佳結果送出（不學習，因為使用者沒有明確挑選）。 */
    String commitBest() {
        String out = fixed + (cands.isEmpty() ? "" : cands.get(0).text);
        clear();
        return out;
    }

    /** 刪到只剩已選字時，把已選字送出。 */
    String takeFixed() {
        String out = fixed;
        clear();
        return out;
    }

    private String rawText(int a, int b) {
        StringBuilder s = new StringBuilder();
        for (int i = a; i < b; i++) s.append(Zhuyin.text(syl[i]));
        return s.toString();
    }

    private void update() {
        final List<Cand> out = new ArrayList<Cand>();
        if (n == 0) { cands = out; return; }
        final float[] best = new float[n + 1];
        final int[] from = new int[n + 1];
        final Cand[] via = new Cand[n + 1];
        Arrays.fill(best, Float.NEGATIVE_INFINITY);
        best[0] = 0;
        final List<Cand> first = new ArrayList<Cand>();
        for (int i = 0; i < n; i++) {
            final int at = i;
            // 退路：對不到任何字就原樣輸出注音
            relax(best, from, via, at, 1, new Cand(rawText(at, at + 1), new int[]{syl[at]}, RAW, RAW, true), RAW);
            lex.walk(syl, i, n, new Lexicon.Visitor() {
                @Override public void node(int node, int depth, int[] path, float pen) {
                    int a = lex.wordStart(node), z = at == 0 ? lex.wordEnd(node) : a + 1;
                    float top = lex.wordScore(a) - pen;
                    boolean better = best[at] + top > best[at + depth];
                    if (!better && at > 0) return;
                    int[] codes = Arrays.copyOf(path, depth);
                    for (int w = a; w < z; w++) {
                        float b = lex.wordScore(w);
                        Cand c = new Cand(lex.wordText(w), codes, b - pen, b, false);
                        if (at == 0) first.add(c);
                        if (w == a) relax(best, from, via, at, depth, c, c.score);
                    }
                }
            });
            for (UserDict.Entry e : user.entries) {
                int len = e.codes.length;
                if (at + len > n) continue;
                float pen = 0;
                for (int k = 0; k < len && pen == pen; k++) pen += lex.match(syl[at + k], e.codes[k]);
                if (pen != pen) continue;
                if (at == 0) first.add(new Cand(e.text, e.codes, e.score(false) - pen, e.base, false));
                relax(best, from, via, at, len,
                        new Cand(e.text, e.codes, e.score(true) - pen, e.base, false), e.score(true) - pen);
            }
        }
        // 整句
        StringBuilder text = new StringBuilder();
        int[] codes = new int[n];
        boolean raw = false;
        int pieces = 0;
        for (int i = n; i > 0; i = from[i]) {
            text.insert(0, via[i].text);
            System.arraycopy(via[i].codes, 0, codes, from[i], via[i].codes.length);
            raw |= via[i].raw;
            pieces++;
        }
        Collections.sort(first, new Comparator<Cand>() {
            @Override public int compare(Cand a, Cand b) {
                int d = b.codes.length - a.codes.length;
                return d != 0 ? d : Float.compare(b.score, a.score);
            }
        });
        Set<String> seen = new HashSet<String>();
        if (pieces > 1 || raw) {
            out.add(new Cand(text.toString(), codes, best[n], -5f, raw));
            seen.add(text.toString());
        }
        int run = 0, runLen = 0;
        for (Cand c : first) {
            if (c.codes.length != runLen) { runLen = c.codes.length; run = 0; }
            if (runLen == 1 && glyphs != null && !glyphs.has(c.text)) continue;
            if (++run > (runLen == 1 ? 240 : 40)) continue;
            if (seen.add(c.text)) out.add(c);
        }
        // ㄏㄏ、ㄎㄎ 這類注音文：全部只打單一符號時，提供原樣輸出
        boolean slang = n <= 6;
        for (int i = 0; i < n; i++) slang &= Zhuyin.dropLast(syl[i]) == 0;
        String r = rawText(0, n);
        if (slang && seen.add(r)) {
            out.add(Math.min(3, out.size()), new Cand(r, Arrays.copyOf(syl, n), RAW, RAW, true));
        }
        cands = out;
    }

    private static void relax(float[] best, int[] from, Cand[] via, int at, int len, Cand c, float s) {
        if (best[at] + s > best[at + len]) {
            best[at + len] = best[at] + s;
            from[at + len] = at;
            via[at + len] = c;
        }
    }
}
