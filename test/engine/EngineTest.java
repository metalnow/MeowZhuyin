package tw.meow.zhuyin;
import java.io.*;
public class EngineTest {
    static Lexicon lex; static UserDict u = new UserDict(null); static int fail;
    static Composer type(String s) { Composer c = new Composer(lex, u); for (char ch : s.toCharArray()) { if (ch == ' ') c.firstTone(); else if (!c.type(ch)) System.out.println("  reject " + ch); } return c; }
    static void top(String s, String want) {
        long t = System.nanoTime(); Composer c = type(s); double ms = (System.nanoTime() - t) / 1e6;
        StringBuilder b = new StringBuilder(); for (int i = 0; i < Math.min(9, c.cands.size()); i++) b.append(c.cands.get(i).text).append(' ');
        boolean ok = c.cands.get(0).text.equals(want); if (!ok) fail++;
        System.out.printf("%s %-28s [%s] %s (%.1fms)%n", ok ? "ok  " : "FAIL", s, c.display(), b, ms);
    }
    static void check(String n, boolean ok) { if (!ok) fail++; System.out.println((ok ? "ok   " : "FAIL ") + n); }
    public static void main(String[] a) throws Exception {
        long t = System.nanoTime(); lex = new Lexicon(new FileInputStream(a[0])); System.out.println("load ms " + (System.nanoTime() - t) / 1e6);
        top("ㄋㄧˇㄏㄠˇ", "你好"); top("ㄋㄧㄏㄠ", "你好"); top("ㄋㄏ", "你好");
        top("ㄨㄛˇㄇㄣ˙ㄇㄧㄥˊㄊㄧㄢ ㄧˋㄑㄧˇㄑㄩˋㄔ ㄈㄢˋ", "我們明天一起去吃飯");
        top("ㄐㄧㄣ ㄊㄧㄢ ㄊㄧㄢ ㄑㄧˋㄏㄣˇㄏㄠˇ", "今天天氣很好");
        top("ㄐㄧㄣㄊㄧㄢㄊㄧㄢㄑㄧㄏㄣㄏㄠ", "今天天氣很好");
        top("ㄊㄞˊㄨㄢ ", "台灣"); top("ㄕㄧㄝ", "事業"); top("ㄕㄨ ㄖㄨˋㄈㄚˇ", "輸入法");
        top("ㄕˋ", "是"); top("ㄒㄧ ㄢ ", "西安"); top("ㄇㄠ ", "貓"); top("ㄓㄨˋㄧㄣ ㄕㄨ ㄖㄨˋㄈㄚˇ", "注音輸入法");
        top("ㄒㄧㄝˋㄒㄧㄝ˙", "謝謝"); top("ㄅㄨˋㄏㄠˇㄧˋㄙ˙", "不好意思"); top("ㄧㄡˇㄧˋㄉㄧㄢˇ","有一點");
        Composer c = type("ㄏㄏ"); boolean has = false; for (Composer.Cand k : c.cands.subList(0, 4)) has |= k.text.equals("ㄏㄏ"); check("ㄏㄏ raw", has);
        c = type(""); check("tone rejected when empty", !c.type('ˇ'));
        c = type("ㄇㄚˇ"); c.type('ˋ'); check("tone replace", c.display().equals("ㄇㄚˋ"));
        for (int i = 0; i < 3; i++) c.backspace(); check("backspace", c.empty() && c.cands.isEmpty());
        // 分段選字與新詞學習
        String nm = "ㄌㄚ ㄈㄟ "; c = type(nm); System.out.println("before: " + c.cands.get(0).text);
        c.pick(idx(c, "拉")); String r = c.pick(idx(c, "菲")); check("piecewise " + r, r.equals("拉菲")); top(nm, "拉菲");
        c = type("ㄕˋ"); c.pick(idx(c, "市")); c = type("ㄕˋ"); c.pick(idx(c,"市")); top("ㄕˋ", "市"); top("ㄓㄜˋㄕˋㄕㄣˊㄇㄜ˙", "這是什麼");
        File f = File.createTempFile("udict", ""); UserDict d = new UserDict(f); d.learn("拉菲", new int[]{1, 2}, -5); d.save(); check("persist", new UserDict(f).entries.size() == 1);
        t = System.nanoTime(); System.out.println("台灣→" + lex.following("台灣", 8) + " 謝→" + lex.following("謝", 8) + " " + (System.nanoTime() - t) / 1e6 + "ms");
        StringBuilder w = new StringBuilder(); for (int i = 0; i < 20; i++) w.append("ㄕ"); for (int i = 0; i < 5; i++) { t = System.nanoTime(); c = type(w.toString()); System.out.println("worst 20 keys " + (System.nanoTime() - t) / 1e6 + "ms, " + c.cands.size()); }
        sounds(); english(new File(a[0]).getParent());
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAILED"); System.exit(fail);
    }
    static void english(String dir) throws Exception {
        long t = System.nanoTime(); English e = new English(new FileInputStream(dir + "/english.bin")); System.out.println("english load ms " + (System.nanoTime() - t) / 1e6);
        String[][] top = {{"hel", "help"}, {"Tha", "That"}, {"teh", "the"}, {"recieve", "receive"}, {"dont", "don't"}, {"im", "I'm"}, {"i", "I"}, {"mond", "Monday"}, {"taiw", "Taiwan"}, {"THAN", "THANKS"},
            {"你好wor", "work"}, {"\"tomor", "tomorrow"}, {"iph", "iPhone"}, {"don't", null}, {"foo@gma", null}, {"www.goo", null}, {"abc ", null}};
        for (String[] w : top) { t = System.nanoTime(); java.util.List<String> r = e.suggest(w[0], false); double ms = (System.nanoTime() - t) / 1e6; check("en " + w[0] + " → " + r + " " + ms + "ms", w[1] == null ? r.isEmpty() : w[1].equals(w[0]) || r.indexOf(w[1]) >= 0 && r.indexOf(w[1]) < 3); }
        check("en next thank → " + e.suggest("Thank ", true), e.suggest("Thank ", true).contains("you")); check("en no next after period", e.suggest("Thank. ", true).isEmpty()); check("en no next when off", e.suggest("Thank ", false).isEmpty());
        for (String w : new String[]{"s", "good", "xqzv", "helo", "tomorow"}) System.out.println("  " + w + " " + e.suggest(w, true) + e.suggest(w + " ", true));
    }
    static void sounds() {
        SoundPack p = new SoundPack(new java.util.Random(1)); boolean repeat = false, paws = true, meows = true; int last = -1, since = 0, min = 99, max = 0, hits = 0;
        for (int i = 0; i < 5000; i++) {
            int m = p.main(SoundPack.MIX, Key.CHAR), s = p.surprise(SoundPack.MIX, Key.CHAR); since++;
            repeat |= m == last; last = m; paws &= m >= 0 && m < 4;
            if (s != SoundPack.NONE) { meows &= s >= 6 && s <= 9; if (hits++ > 0) { min = Math.min(min, since); max = Math.max(max, since); } since = 0; }
        }
        check("mix paws, no repeat", paws && !repeat); check("surprise meow every " + min + "-" + max, meows && min == 15 && max == 25);
        check("space/back/enter", p.main(SoundPack.MIX, Key.SPACE) == SoundPack.PAW_SPACE && p.main(SoundPack.MIX, Key.BACK) == SoundPack.PAW_BACK && p.main(SoundPack.MIX, Key.ENTER) == SoundPack.MEOW_ENTER);
        boolean quiet = true, cat = true; for (int i = 0; i < 500; i++) { for (int t = -1; t <= Key.ALPHA; t++) quiet &= p.main(SoundPack.PAW, t) < 6 && p.surprise(SoundPack.PAW, t) == SoundPack.NONE; int m = p.main(SoundPack.MEOW, Key.CHAR); cat &= m >= 6 && m <= 8; }
        check("paw only never meows", quiet); check("meow only", cat);
    }
    static int idx(Composer c, String t) { for (int i = 0; i < c.cands.size(); i++) if (c.cands.get(i).text.equals(t)) return i; throw new RuntimeException("no " + t); }
}
