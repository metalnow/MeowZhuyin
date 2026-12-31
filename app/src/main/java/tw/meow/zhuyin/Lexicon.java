package tw.meow.zhuyin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 唯讀詞庫：以音節為邊的 trie，全部放在基本型別陣列裡。 */
final class Lexicon {
    interface Visitor { void node(int node, int depth, int[] path, float penalty); }

    private final short[] code;
    private final int[] child, word, text;
    private final short[] score;
    private final char[] chars;
    private final boolean[] exact = new boolean[Zhuyin.MAX];
    private final boolean[] prefix = new boolean[Zhuyin.MAX];

    Lexicon(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream(3 << 20);
        byte[] buf = new byte[1 << 16];
        for (int n; (n = in.read(buf)) > 0; ) bo.write(buf, 0, n);
        ByteBuffer b = ByteBuffer.wrap(bo.toByteArray());
        if (b.getInt() != 0x43415431) throw new IOException("bad lexicon");
        int nodes = b.getInt(), words = b.getInt(), cc = b.getInt();
        code = shorts(b, nodes);
        child = sums(shorts(b, nodes), 1);
        word = sums(shorts(b, nodes), 0);
        text = new int[words + 1];
        for (int i = 0; i < words; i++) text[i + 1] = text[i] + b.get();
        score = shorts(b, words);
        chars = new char[cc];
        b.asCharBuffer().get(chars);
        for (int k = child[0]; k < child[1]; k++) {
            int c = code[k];
            exact[c] = true;
            exact[c - Zhuyin.tone(c)] = true;
            for (int p = c - Zhuyin.tone(c); p > 0; p = Zhuyin.dropLast(p)) prefix[p] = true;
        }
    }

    private static short[] shorts(ByteBuffer b, int n) {
        short[] a = new short[n];
        b.asShortBuffer().get(a);
        b.position(b.position() + n * 2);
        return a;
    }

    private static int[] sums(short[] c, int base) {
        int[] a = new int[c.length + 1];
        a[0] = base;
        for (int i = 0; i < c.length; i++) a[i + 1] = a[i] + c[i];
        return a;
    }

    /** 這個（無調）組合是否為某個國語音節的開頭。 */
    boolean isPrefix(int c) { return prefix[c]; }
    boolean isSyllable(int c) { return exact[c]; }

    int wordStart(int node) { return word[node]; }
    int wordEnd(int node) { return word[node + 1]; }
    String wordText(int w) { return new String(chars, text[w], text[w + 1] - text[w]); }
    float wordScore(int w) { return score[w] / 1000f; }

    /** 使用者打的 q 沒打完時，配到較長音節的扣分；完全不符回傳 NaN。 */
    float match(int q, int c) {
        if (c < q || c > Zhuyin.upper(q)) return Float.NaN;
        if (Zhuyin.lastSlot(q) >= 3 || c - Zhuyin.tone(c) == q) return 0;
        return exact[q] ? 1.5f : 0;
    }

    void walk(int[] q, int from, int n, Visitor v) {
        walk(q, from, n, 0, 0, new int[n - from], 0, v);
    }

    private void walk(int[] q, int from, int n, int node, int depth, int[] path, float pen, Visitor v) {
        if (depth > 0 && word[node] < word[node + 1]) v.node(node, depth, path, pen);
        if (from + depth >= n) return;
        int pat = q[from + depth], hi = Zhuyin.upper(pat);
        int a = child[node], e = child[node + 1], z = e;
        while (a < z) {
            int m = (a + z) >>> 1;
            if (code[m] < pat) a = m + 1; else z = m;
        }
        for (; a < e && code[a] <= hi; a++) {
            path[depth] = code[a];
            walk(q, from, n, a, depth + 1, path, pen + match(pat, code[a]), v);
        }
    }

    /** 聯想：找出以 head 開頭的詞，回傳後半段，依詞頻排序。 */
    List<String> following(String head, int max) {
        int h = head.length();
        final List<Integer> hit = new ArrayList<Integer>();
        if (h == 0) return new ArrayList<String>();
        char h0 = head.charAt(0);
        outer:
        for (int w = 0; w < score.length; w++) {
            int s = text[w];
            if (chars[s] != h0 || text[w + 1] - s <= h) continue;
            for (int i = 1; i < h; i++) if (chars[s + i] != head.charAt(i)) continue outer;
            hit.add(w);
        }
        Collections.sort(hit, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) { return score[b] - score[a]; }
        });
        List<String> out = new ArrayList<String>();
        for (int w : hit) {
            String t = wordText(w).substring(h);
            if (!out.contains(t)) out.add(t);
            if (out.size() >= max) break;
        }
        return out;
    }
}
