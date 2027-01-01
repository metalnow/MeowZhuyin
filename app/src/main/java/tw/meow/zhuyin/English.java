package tw.meow.zhuyin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 英文選字：補完、錯字建議、下一個詞。只看游標前的文字，不改動使用者打的字。 */
final class English {
    private static final int MAX = 12, FIXES = 4;
    private static final float EXACT = 3, FIX = -2, FIRST = -0.7f; // log10 詞頻的加減分

    private final int[] text, follow, follows;
    private final short[] score;
    private final byte[] blob;

    English(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[1 << 16];
        for (int n; (n = in.read(buf)) > 0; ) bo.write(buf, 0, n);
        ByteBuffer b = ByteBuffer.wrap(bo.toByteArray());
        if (b.getInt() != 0x43415445) throw new IOException("bad english");
        int words = b.getInt(), bytes = b.getInt(), pairs = b.getInt();
        text = new int[words + 1];
        for (int i = 0; i < words; i++) text[i + 1] = text[i] + b.get();
        score = new short[words];
        for (int i = 0; i < words; i++) score[i] = b.getShort();
        follow = new int[words + 1];
        for (int i = 0; i < words; i++) follow[i + 1] = follow[i] + b.get();
        blob = new byte[bytes];
        b.get(blob);
        follows = new int[pairs];
        b.asIntBuffer().get(follows);
    }

    static boolean letter(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }
    private static boolean inWord(char c) { return letter(c) || c == '\'' || c == '’'; }

    /** before 結尾正在打的英文字；不在字裡時為空字串。 */
    static String tail(String before) {
        int i = before.length();
        while (i > 0 && inWord(before.charAt(i - 1))) i--;
        while (i < before.length() && !letter(before.charAt(i))) i++; // 開頭的引號不算
        return before.substring(i);
    }

    /** 依游標前的文字給建議。next 為是否在空格後預測下一個詞。 */
    List<String> suggest(String before, boolean next) {
        String w = tail(before);
        if (!w.isEmpty()) {
            int i = before.length() - w.length();
            // 網址、帳號、檔名之類的不打擾
            if (i > 0 && "@#_/\\.-0123456789".indexOf(before.charAt(i - 1)) >= 0) return new ArrayList<String>();
            return complete(w);
        }
        return next && before.endsWith(" ") ? following(tail(before.substring(0, before.length() - 1))) : new ArrayList<String>();
    }

    private List<String> complete(String typed) {
        String k = key(typed);
        Map<Integer, Float> hit = new HashMap<Integer, Float>();
        boolean known = false;
        for (int i = find(k); i < score.length && compare(i, k, true) == 0; i++) {
            boolean exact = compare(i, k, false) == 0;
            known |= exact;
            hit.put(i, score[i] / 1000f + (exact ? EXACT : 0));
        }
        if (!known && k.length() >= 3) fixes(k, hit);
        List<String> out = new ArrayList<String>();
        while (out.size() < MAX && !hit.isEmpty()) {
            int best = -1;
            float bs = 0;
            for (Map.Entry<Integer, Float> e : hit.entrySet())
                if (best < 0 || e.getValue() > bs || e.getValue() == bs && e.getKey() < best) { best = e.getKey(); bs = e.getValue(); }
            hit.remove(best);
            String s = casing(word(best), typed);
            if (!s.equals(typed.replace('’', '\'')) && !out.contains(s)) out.add(s);
        }
        return out;
    }

    /** 差一個字母（漏打、多打、打錯、相鄰對調）的詞，取最常用的幾個。 */
    private void fixes(String k, Map<Integer, Float> hit) {
        Map<Integer, Float> f = new HashMap<Integer, Float>();
        int n = k.length();
        for (int i = 0; i <= n; i++) {
            String a = k.substring(0, i), b = k.substring(i);
            float pen = i == 0 ? FIX + FIRST : FIX;
            if (i < n) fix(a + b.substring(1), pen, f);
            if (i + 1 < n) fix(a + b.charAt(1) + b.charAt(0) + b.substring(2), FIX, f);
            for (char c = 'a'; c <= 'z'; c++) {
                fix(a + c + b, pen, f);
                if (i < n) fix(a + c + b.substring(1), pen, f);
            }
        }
        for (int j = 0; j < FIXES && !f.isEmpty(); j++) {
            int best = -1;
            for (Map.Entry<Integer, Float> e : f.entrySet())
                if (best < 0 || e.getValue() > f.get(best) || e.getValue().equals(f.get(best)) && e.getKey() < best) best = e.getKey();
            float s = f.remove(best);
            if (!hit.containsKey(best)) hit.put(best, s);
        }
    }

    private void fix(String k, float pen, Map<Integer, Float> f) {
        for (int i = find(k); i < score.length && compare(i, k, false) == 0; i++) {
            float s = score[i] / 1000f + pen;
            if (!f.containsKey(i) || f.get(i) < s) f.put(i, s);
        }
    }

    private List<String> following(String prev) {
        List<String> out = new ArrayList<String>();
        if (prev.isEmpty()) return out;
        String k = key(prev), p = prev.replace('’', '\'');
        for (int i = find(k); i < score.length && compare(i, k, false) == 0; i++) {
            if (!word(i).equalsIgnoreCase(p)) continue;
            for (int j = follow[i]; j < follow[i + 1]; j++) out.add(word(follows[j]));
        }
        return out;
    }

    private static String casing(String w, String typed) {
        int up = 0, n = 0;
        for (int i = 0; i < typed.length(); i++) if (letter(typed.charAt(i))) { n++; if (typed.charAt(i) <= 'Z') up++; }
        if (up == n && n > 1) return w.toUpperCase(Locale.ROOT);
        // iPhone 這類本來就有大寫的詞保持原樣
        return typed.charAt(0) <= 'Z' && w.equals(w.toLowerCase(Locale.ROOT)) ? w.substring(0, 1).toUpperCase(Locale.ROOT) + w.substring(1) : w;
    }

    private static String key(String s) { return s.toLowerCase(Locale.ROOT).replace("'", "").replace("’", ""); }

    private String word(int i) {
        char[] c = new char[text[i + 1] - text[i]];
        for (int j = 0; j < c.length; j++) c[j] = (char) blob[text[i] + j];
        return new String(c);
    }

    /** 第一個不小於 k 的詞。 */
    private int find(String k) {
        int a = 0, z = score.length;
        while (a < z) {
            int m = (a + z) >>> 1;
            if (compare(m, k, false) < 0) a = m + 1; else z = m;
        }
        return a;
    }

    /** 以小寫、略過撇號的方式比較；prefix 時，以 k 開頭就算相等。 */
    private int compare(int i, String k, boolean prefix) {
        int p = text[i], e = text[i + 1], j = 0, n = k.length();
        for (; p < e; p++) {
            int c = blob[p];
            if (c == '\'') continue;
            if (j == n) return prefix ? 0 : 1;
            int d = (c | 0x20) - k.charAt(j++);
            if (d != 0) return d;
        }
        return j < n ? -1 : 0;
    }
}
