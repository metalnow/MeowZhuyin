package tw.meow.zhuyin;

/** 注音符號與音節編碼。code = ((聲母*4+介音)*14+韻母)*6+聲調，0 表示該欄尚未輸入。 */
final class Zhuyin {
    static final String INI = "ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙ";
    static final String MED = "ㄧㄨㄩ";
    static final String FIN = "ㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦ";
    static final String TON = "ˉˊˇˋ˙";
    static final int MAX = 22 * 4 * 14 * 6;

    private Zhuyin() {}

    static int code(int i, int m, int f, int t) { return ((i * 4 + m) * 14 + f) * 6 + t; }
    static int ini(int c) { return c / 336; }
    static int med(int c) { return c / 84 % 4; }
    static int fin(int c) { return c / 6 % 14; }
    static int tone(int c) { return c % 6; }

    /** 1 聲母、2 介音、3 韻母、4 聲調、0 不是注音。 */
    static int slot(char ch) {
        if (INI.indexOf(ch) >= 0) return 1;
        if (MED.indexOf(ch) >= 0) return 2;
        if (FIN.indexOf(ch) >= 0) return 3;
        if (TON.indexOf(ch) >= 0) return 4;
        return 0;
    }

    static int lastSlot(int c) {
        return tone(c) > 0 ? 4 : fin(c) > 0 ? 3 : med(c) > 0 ? 2 : ini(c) > 0 ? 1 : 0;
    }

    static int with(int c, char ch) {
        switch (slot(ch)) {
            case 1: return code(INI.indexOf(ch) + 1, med(c), fin(c), tone(c));
            case 2: return code(ini(c), MED.indexOf(ch) + 1, fin(c), tone(c));
            case 3: return code(ini(c), med(c), FIN.indexOf(ch) + 1, tone(c));
            case 4: return c - tone(c) + TON.indexOf(ch) + 1;
            default: return c;
        }
    }

    static int dropLast(int c) {
        switch (lastSlot(c)) {
            case 4: return c - tone(c);
            case 3: return code(ini(c), med(c), 0, 0);
            case 2: return code(ini(c), 0, 0, 0);
            default: return 0;
        }
    }

    static String text(int c) {
        StringBuilder b = new StringBuilder(4);
        if (ini(c) > 0) b.append(INI.charAt(ini(c) - 1));
        if (med(c) > 0) b.append(MED.charAt(med(c) - 1));
        if (fin(c) > 0) b.append(FIN.charAt(fin(c) - 1));
        if (tone(c) > 0) b.append(TON.charAt(tone(c) - 1));
        return b.toString();
    }

    /** 輸入的音節（可能沒打完）能對到的完整音節範圍上限；下限就是 code 本身。 */
    static int upper(int c) {
        switch (lastSlot(c)) {
            case 4: return c;
            case 3: return c + 5;
            case 2: return code(ini(c), med(c), 13, 5);
            default: return code(ini(c), 3, 13, 5);
        }
    }
}
