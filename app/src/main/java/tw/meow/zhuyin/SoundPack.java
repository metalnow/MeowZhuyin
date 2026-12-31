package tw.meow.zhuyin;

import java.util.Random;

/** 決定每次按鍵要播哪個音檔。不碰 Android API，可在電腦上測試。 */
final class SoundPack {
    static final int STANDARD = 0, MEOW = 1, PAW = 2, MIX = 3;
    /** 音檔編號；順序與 KeySound.FILES 相同。 */
    static final int PAW1 = 0, PAWS = 4, PAW_SPACE = 4, PAW_BACK = 5, MEOW1 = 6, MEOWS = 3, TRILL = 9, MEOW_ENTER = 10, COUNT = 11;
    static final int NONE = -1;

    private final Random rnd;
    private int last = NONE, untilMeow;

    SoundPack(Random r) { rnd = r; untilMeow = gap(); }

    /** 這顆鍵的主聲。type 為 Key 的類型。 */
    int main(int kind, int type) {
        if (type == Key.BACK) return PAW_BACK;
        if (type == Key.ENTER && kind != PAW) return MEOW_ENTER;
        if (kind == MEOW) return type == Key.SPACE ? TRILL : vary(MEOW1, MEOWS);
        return type == Key.SPACE || type == Key.ENTER ? PAW_SPACE : vary(PAW1, PAWS);
    }

    /** 混合模式每打 15～25 個字，額外插一聲驚喜喵；其餘傳回 NONE。 */
    int surprise(int kind, int type) {
        if (kind != MIX || type != Key.CHAR || --untilMeow > 0) return NONE;
        untilMeow = gap();
        return MEOW1 + rnd.nextInt(MEOWS + 1); // 含 TRILL
    }

    private int gap() { return 15 + rnd.nextInt(11); }

    /** 隨機挑一個，但不和上一次重複。 */
    private int vary(int first, int n) {
        int i = first + rnd.nextInt(n);
        if (i == last) i = first + (i - first + 1) % n;
        return last = i;
    }
}
