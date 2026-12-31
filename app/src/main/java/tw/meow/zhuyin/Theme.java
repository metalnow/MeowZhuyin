package tw.meow.zhuyin;

/** 配色。貓的花色同時決定強調色。 */
final class Theme {
    static final int BLACK = 0, ORANGE = 1, COW = 2, COATS = 3;
    static final String[] COAT_NAMES = {"黑貓", "橘貓", "乳牛貓"};

    final boolean dark;
    final int coat;
    final int bg, key, fnKey, keyDown, shadow, text, sub, accent, onAccent;
    final int fur, furLine, patch, sock, earIn, iris, pupil, nose, whisker, print;

    Theme(boolean dark, int coat) {
        this.dark = dark;
        this.coat = coat;
        bg = dark ? 0xFF1D1F23 : 0xFFD6DADE;
        key = dark ? 0xFF3A3D44 : 0xFFFFFFFF;
        fnKey = dark ? 0xFF2A2D33 : 0xFFA9B1BC;
        keyDown = dark ? 0xFF5A5F69 : 0xFF98A1AE;
        shadow = dark ? 0xFF101114 : 0xFFAEB4BB;
        text = dark ? 0xFFF1F2F4 : 0xFF17191C;
        sub = dark ? 0xFFA9AFB8 : 0xFF5B636E;
        onAccent = 0xFFFFFFFF;
        nose = 0xFFE58A93;
        earIn = coat == BLACK ? 0xFF8C5560 : 0xFFF0A9A6;
        pupil = 0xFF15110E;
        switch (coat) {
            case ORANGE:
                accent = 0xFFC75A12;
                fur = 0xFFF0A04B; patch = 0xFFD47A26; sock = 0xFFFFF4E4; furLine = 0xFF7A4312;
                iris = 0xFF8FBF5A; whisker = 0xFF7A4312;
                break;
            case COW:
                accent = 0xFF2F6FA8;
                fur = 0xFFFCFAF5; patch = 0xFF2B2B30; sock = 0xFFFCFAF5; furLine = 0xFF3A3A40;
                iris = 0xFF7FB7D9; whisker = 0xFF6A6A72;
                break;
            default:
                accent = 0xFFC23A62;
                fur = 0xFF1B1A1F; patch = 0xFF1B1A1F; sock = 0xFFF7F3EA; furLine = dark ? 0xFF747783 : 0xFF1B1A1F;
                iris = 0xFFF2B63C; whisker = dark ? 0xFFB9BCC6 : 0xFF55525C;
        }
        print = dark ? 0xFFD9DCE2 : coat == ORANGE ? 0xFF8A4A14 : 0xFF26252B;
    }
}
