package tw.meow.zhuyin;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 使用者選過的詞。只存在手機本機。 */
final class UserDict {
    static final class Entry {
        String text;
        int[] codes;
        int count;
        float base;
        long used;

        /** 單字的加分在整句轉換時打折，避免選過一次「事」就到處變成「事」。 */
        float score(boolean sentence) {
            float boost = Math.min(3f, 0.9f + 0.5f * (count - 1));
            return base + (sentence && codes.length == 1 ? boost * 0.25f : boost);
        }
    }

    private static final int CAP = 3000;
    private final File file;
    final List<Entry> entries = new ArrayList<Entry>();
    private long clock;
    private boolean dirty;

    UserDict(File f) {
        file = f;
        if (f == null || !f.exists()) return;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            try {
                for (String s; (s = r.readLine()) != null; ) {
                    try {
                        String[] p = s.split("\t");
                        Entry e = new Entry();
                        e.text = p[0];
                        String[] c = p[1].split(",");
                        e.codes = new int[c.length];
                        for (int i = 0; i < c.length; i++) e.codes[i] = Integer.parseInt(c[i]);
                        e.count = Integer.parseInt(p[2]);
                        e.base = Float.parseFloat(p[3]);
                        e.used = Long.parseLong(p[4]);
                        clock = Math.max(clock, e.used);
                        entries.add(e);
                    } catch (RuntimeException bad) { /* 略過壞掉的一行 */ }
                }
            } finally { r.close(); }
        } catch (IOException ignored) { }
    }

    void learn(String text, int[] codes, float base) {
        dirty = true;
        for (Entry e : entries) {
            if (e.text.equals(text) && Arrays.equals(e.codes, codes)) {
                e.count++;
                e.used = ++clock;
                return;
            }
        }
        if (entries.size() >= CAP) {
            Entry old = entries.get(0);
            for (Entry e : entries) if (e.used < old.used) old = e;
            entries.remove(old);
        }
        Entry e = new Entry();
        e.text = text;
        e.codes = codes;
        e.count = 1;
        e.base = base;
        e.used = ++clock;
        entries.add(e);
    }

    void clear() {
        entries.clear();
        dirty = true;
        save();
    }

    void save() {
        if (!dirty || file == null) return;
        File tmp = new File(file.getPath() + ".tmp");
        try {
            Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
            try {
                for (Entry e : entries) {
                    StringBuilder b = new StringBuilder(e.text).append('\t');
                    for (int i = 0; i < e.codes.length; i++) b.append(i > 0 ? "," : "").append(e.codes[i]);
                    b.append('\t').append(e.count).append('\t').append(e.base).append('\t').append(e.used).append('\n');
                    w.write(b.toString());
                }
            } finally { w.close(); }
            if (tmp.renameTo(file)) dirty = false;
        } catch (IOException ignored) { }
    }
}
