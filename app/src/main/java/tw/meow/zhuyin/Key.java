package tw.meow.zhuyin;

import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;

/** 一顆按鍵，以及各頁的排列。 */
final class Key {
    static final int CHAR = 0, BACK = 1, SHIFT = 2, ENTER = 3, SPACE = 4, LANG = 5, SYM = 6, MORE = 7, ALPHA = 8;
    static final int ZHUYIN = 0, ENGLISH = 1, SYM1 = 2, SYM2 = 3, PANEL = 4;

    final int type;
    final String label;
    final RectF r = new RectF();
    boolean down;
    long up = -1000;

    Key(int type, String label) { this.type = type; this.label = label; }

    boolean fn() { return type != CHAR && type != SPACE; }

    private static final String[][] ROWS = {
        {"ㄅㄉˇˋㄓˊ˙ㄚㄞㄢㄦ", "ㄆㄊㄍㄐㄔㄗㄧㄛㄟㄣ", "ㄇㄋㄎㄑㄕㄘㄨㄜㄠㄤ", "ㄈㄌㄏㄒㄖㄙㄩㄝㄡㄥ"},
        {"1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm"},
        {"1234567890", "、：；（）「」～…—", "@#$%&*-_+=", "！？/\\'\"()"},
        {"『』【】《》〈〉〔〕", "・※○●◎☆★△▲◇", "←→↑↓℃￥€£×÷", "<>[]{}|^"},
        {"", "", "", ""}
    };

    /** 建出一頁的按鍵並排好位置。x/y/w 為鍵區範圍，rowH 為列高，單位皆為 px。 */
    static List<Key> page(int page, boolean zhuyin, float x, float y, float w, float rowH, float gap) {
        List<Key> out = new ArrayList<Key>();
        String[] rows = ROWS[page];
        float unit = w / (page == ZHUYIN ? 11 : 10);
        for (int i = 0; i < 4 && page != PANEL; i++) {
            String s = rows[i];
            float ky = y + i * rowH;
            if (i < 3) {
                float kx = x + (w - s.length() * unit) / 2;
                for (int k = 0; k < s.length(); k++, kx += unit) put(out, new Key(CHAR, s.substring(k, k + 1)), kx, ky, unit, rowH, gap);
            } else if (page == ZHUYIN) {
                for (int k = 0; k < 10; k++) put(out, new Key(CHAR, s.substring(k, k + 1)), x + k * unit, ky, unit, rowH, gap);
                put(out, new Key(BACK, ""), x + 10 * unit, ky, unit, rowH, gap);
            } else {
                float u = page == ENGLISH ? unit : unit * 7 / s.length(), side = 1.5f * unit;
                put(out, page == ENGLISH ? new Key(SHIFT, "") : new Key(MORE, page == SYM1 ? "更多" : "返回"), x, ky, side, rowH, gap);
                for (int k = 0; k < s.length(); k++) put(out, new Key(CHAR, s.substring(k, k + 1)), x + side + k * u, ky, u, rowH, gap);
                put(out, new Key(BACK, ""), x + w - side, ky, side, rowH, gap);
            }
        }
        float ky = y + 4 * rowH, u = w / 20;
        if (page == PANEL) {
            put(out, new Key(ALPHA, zhuyin ? "注音" : "ABC"), x, ky, 4 * u, rowH, gap);
            put(out, new Key(SPACE, "空格"), x + 4 * u, ky, 12 * u, rowH, gap);
            put(out, new Key(BACK, ""), x + 16 * u, ky, 4 * u, rowH, gap);
            return out;
        }
        boolean sym = page == SYM1 || page == SYM2;
        put(out, sym ? new Key(ALPHA, zhuyin ? "注音" : "ABC") : new Key(SYM, "123"), x, ky, 3 * u, rowH, gap);
        put(out, new Key(LANG, zhuyin ? "中" : "英"), x + 3 * u, ky, 2.4f * u, rowH, gap);
        put(out, new Key(CHAR, zhuyin ? "，" : ","), x + 5.4f * u, ky, 2.1f * u, rowH, gap);
        put(out, new Key(SPACE, page == ZHUYIN ? "空格 ˉ" : "空格"), x + 7.5f * u, ky, 6.6f * u, rowH, gap);
        put(out, new Key(CHAR, zhuyin ? "。" : "."), x + 14.1f * u, ky, 2.1f * u, rowH, gap);
        put(out, new Key(ENTER, ""), x + 16.2f * u, ky, 3.8f * u, rowH, gap);
        return out;
    }

    private static void put(List<Key> out, Key k, float x, float y, float w, float h, float gap) {
        k.r.set(x + gap, y + gap * 1.5f, x + w - gap, y + h - gap * 1.5f);
        out.add(k);
    }
}
