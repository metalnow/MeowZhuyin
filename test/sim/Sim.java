package tw.meow.zhuyin;
import android.content.Context; import android.graphics.Paint; import android.os.SystemClock; import android.view.MotionEvent;
import java.awt.*; import java.awt.image.BufferedImage; import java.io.*; import java.util.List; import javax.imageio.ImageIO;
/** 用實際的 KeyboardView／ImeCore 跑觸控劇本並錄影。 */
public class Sim implements ImeCore.Output {
    static final int W = 780, TOP = 130; final StringBuilder doc = new StringBuilder(); KeyboardView v; ImeCore core; OutputStream video; int H; long nextFrame; BufferedImage img; int cursor, enters, frames; String dir; int fail;
    public void commit(String s) { doc.append(s); } public void delete() { if (doc.length() > 0) doc.setLength(doc.offsetByCodePoints(doc.length(), -1)); } public void enter() { enters++; }
    public void replace(int n, String s) { doc.setLength(doc.length() - n); doc.append(s); } public String before() { return doc.toString(); }
    public void moveCursor(int d) { cursor += d; } public void hide() {} public void openSettings() {} public void pickIme() { picked = true; } boolean picked; public void themeChanged(int t, int c) {} public boolean wantCaps() { return doc.length() == 0; }
    Sim(String lex, String dir) throws Exception { this.dir = dir; v = new KeyboardView(new Context()); core = new ImeCore(new Lexicon(new FileInputStream(lex)), new UserDict(null), v, this); v.layout(W); v.open(true, false); v.setEnterLabel("傳送"); core.reset(); H = (v.getHeight() + TOP + 1) & ~1; img = new BufferedImage(W, H, BufferedImage.TYPE_3BYTE_BGR); }
    void render() { Graphics2D g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        boolean dk = v.isDark(); g.setColor(new Color(dk ? 0x2B2D32 : 0xEEF0F2)); g.fillRect(0, 0, W, TOP); g.setColor(new Color(dk ? 0x3A3D44 : 0xFFFFFF)); g.fillRoundRect(24, 24, W - 48, TOP - 48, 40, 40);
        android.graphics.Canvas c = new android.graphics.Canvas(g, W, H); Paint p = new Paint(1); p.setTextSize(34); p.setColor(dk ? 0xFFF1F2F4 : 0xFF17191C); c.drawText(doc.toString(), 52, 77, p);
        float x = 54 + (doc.length() == 0 ? 0 : p.measureText(doc.toString())); if (SystemClock.t / 500 % 2 == 0) { p.setColor(0xFF2F9E6B); c.drawLine(x, 46, x, 84, p); }
        Graphics2D k = (Graphics2D) g.create(0, TOP, W, H - TOP); v.draw(new android.graphics.Canvas(k, W, H - TOP)); g.dispose(); }
    void run(long ms) throws Exception { long end = SystemClock.t + ms; while (SystemClock.t < end) { SystemClock.t++; v.pump(); if (SystemClock.t >= nextFrame) { nextFrame = SystemClock.t + 33; render(); frames++; if (video != null) video.write(((java.awt.image.DataBufferByte) img.getRaster().getDataBuffer()).getData()); } } }
    void ev(int a, float x, float y) { v.onTouchEvent(new MotionEvent(a, 0, new int[]{0}, new float[]{x}, new float[]{y})); }
    Key key(String s) throws Exception { java.lang.reflect.Field f = KeyboardView.class.getDeclaredField("keys"); f.setAccessible(true); for (Key k : (List<Key>) f.get(v)) { if (k.label.equals(s) || s.equals("#" + k.type)) return k; } throw new RuntimeException("no key " + s + " on page " + v.page()); }
    void tap(String s, int hold, int gap) throws Exception { Key k = key(s); float x = k.r.centerX(), y = k.r.centerY(); ev(0, x, y); run(hold); ev(1, x, y); run(gap); }
    void tapXY(float x, float y) throws Exception { ev(0, x, y); run(70); ev(1, x, y); run(60); }
    void type(String s, int gap) throws Exception { for (String c : s.split("")) tap(c.equals(" ") ? "#4" : c, 65, gap); }
    void cand(String s) throws Exception { java.lang.reflect.Field f = KeyboardView.class.getDeclaredField("cands"), g = KeyboardView.class.getDeclaredField("candX"); f.setAccessible(true); g.setAccessible(true); int i = ((List<String>) f.get(v)).indexOf(s); if (i < 0) throw new RuntimeException("no cand " + s + " in " + f.get(v)); float[] x = (float[]) g.get(v); tapXY((x[i] + x[i + 1]) / 2, 76); }
    void shot(String n) throws Exception { render(); ImageIO.write(img, "png", new File(dir, n + ".png")); }
    void is(String want) { boolean ok = doc.toString().equals(want); if (!ok) fail++; System.out.println((ok ? "ok   " : "FAIL ") + doc + (ok ? "" : "   want " + want)); }
    void ok(String n, boolean b) { if (!b) fail++; System.out.println((b ? "ok   " : "FAIL ") + n); }
    void clear() { doc.setLength(0); core.reset(); }
    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true"); Sim s = new Sim(a[0], a[1]); s.v.setLive(true);
        Process ff = new ProcessBuilder("ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", W + "x" + s.H, "-r", "30", "-i", "-", "-pix_fmt", "yuv420p", "-crf", "20", "-movflags", "+faststart", a[1] + "/preview.mp4").inheritIO().redirectInput(ProcessBuilder.Redirect.PIPE).start(); s.video = new BufferedOutputStream(ff.getOutputStream(), 1 << 20);
        s.run(1300); s.shot("01_idle"); s.ok("awake on open", !s.v.cat.asleep);
        s.type("ㄋㄧˇㄏㄠˇ", 170); s.run(300); s.shot("02_nihao"); s.tap("#3", 70, 700); s.is("你好"); s.shot("03_assoc");
        s.type("ㄐㄧㄣㄊㄧㄢㄊㄧㄢㄑㄧㄏㄣㄏㄠ", 75); Key k = s.key("ㄆ"); s.ev(0, k.r.centerX(), k.r.centerY()); s.run(60); s.shot("04_fast"); s.ev(1, k.r.centerX(), k.r.centerY()); s.run(120); s.tap("#1", 70, 250); s.cand("今天天氣很好"); s.run(700); s.is("你好今天天氣很好");
        k = s.key("#1"); s.ev(0, k.r.centerX(), k.r.centerY()); s.run(700); s.shot("05_delete"); s.run(320); s.ev(1, k.r.centerX(), k.r.centerY()); s.run(900); s.ok("hold delete → " + s.doc, s.doc.length() < 4);
        s.ev(0, W - 84 - 48, 90); s.run(60); s.ev(1, W - 84 - 48, 90); s.run(250); s.shot("06_pet"); s.run(900);
        s.video.close(); s.video = null; ff.waitFor();
        // 其他功能
        s.clear(); s.type("ㄕˋ", 60); s.tapXY(W - 40, 76); s.run(400); s.shot("07_expand"); s.tapXY(150, 170); s.run(300); s.ok("grid pick → " + s.doc, s.doc.length() == 1);
        s.clear(); s.tapXY(1.5f * 92, 76); s.run(300); s.shot("08_emoji"); s.tapXY(60, 170); s.run(100); s.is("😀"); s.tap("#1", 50, 60); s.is(""); s.tap("#8", 50, 60);
        s.tapXY(2.5f * 92, 76); s.run(300); s.shot("09_kaomoji"); s.tap("#8", 50, 60);
        s.clear(); s.type("ㄅㄨˋㄏㄠˇ", 50); s.tap("，", 50, 50); s.is("不好，");
        s.clear(); s.tap("#5", 50, 100); s.ok("english", s.v.page() == Key.ENGLISH); s.v.setShift(true); s.type("hi", 50); s.is("Hi"); s.shot("10_english"); s.tap("#2", 50, 60); s.tap("#2", 50, 60); s.type("ab", 50); s.is("HiAB"); s.tap("#2", 50, 60);
        s.tap("#6", 50, 60); s.shot("11_sym"); s.type("1", 50); s.tap("#7", 50, 60); s.shot("12_sym2"); s.tap("#8", 50, 60); s.tap("#5", 50, 60); s.is("HiAB1"); s.ok("back to zhuyin", s.v.page() == Key.ZHUYIN);
        k = s.key("#4"); s.ev(0, k.r.centerX(), k.r.centerY()); s.run(30); s.ev(2, k.r.centerX() - 40, k.r.centerY()); s.ev(2, k.r.centerX() - 100, k.r.centerY()); s.ev(1, k.r.centerX() - 100, k.r.centerY()); s.run(50); s.ok("space swipe moves cursor " + s.cursor, s.cursor < 0); s.is("HiAB1");
        k = s.key("#5"); s.ev(0, k.r.centerX(), k.r.centerY()); s.run(600); s.ev(1, k.r.centerX(), k.r.centerY()); s.ok("long-press opens picker", s.picked && s.v.page() == Key.ZHUYIN);
        // 英文選字
        s.clear(); s.core.english = new English(new FileInputStream(new File(a[0]).getParent() + "/english.bin")); s.tap("#5", 50, 100); s.v.setShift(true); s.type("than", 50); s.shot("18_en"); s.cand("Thanks"); s.is("Thanks "); s.shot("19_en_next"); s.tap(",", 50, 50); s.is("Thanks,");
        s.tap("#4", 50, 50); s.type("teh", 50); s.cand("the"); s.is("Thanks, the "); s.tap("#1", 50, 50); s.tap("#1", 50, 50); s.is("Thanks, th"); s.cand("that"); s.is("Thanks, that "); s.type("zz", 50); s.tap("#4", 50, 50); s.is("Thanks, that zz ");
        s.type("goo", 50); s.core.onDismissCandidates(); s.core.cursorMoved(); s.type("d", 50); s.tap("#5", 50, 100); s.type("ㄋㄧˇㄏㄠˇ", 50); s.cand("你好"); s.is("Thanks, that zz good你好"); s.core.english = null;
        // 兩指交疊快打
        s.clear(); Key p = s.key("ㄇ"), q = s.key("ㄚ"); float[] x = {p.r.centerX(), q.r.centerX()}, y = {p.r.centerY(), q.r.centerY()}; s.ev(0, x[0], y[0]); s.run(20); s.v.onTouchEvent(new MotionEvent(5, 1, new int[]{0, 1}, x, y)); s.run(20); s.v.onTouchEvent(new MotionEvent(6, 0, new int[]{0, 1}, x, y)); s.run(20); s.v.onTouchEvent(new MotionEvent(1, 0, new int[]{1}, new float[]{x[1]}, new float[]{y[1]})); s.run(20); s.ok("rollover " + s.core.comp.display(), s.core.comp.display().equals("ㄇㄚ"));
        s.clear(); for (int i = 0; i < 23; i++) s.tap("ㄕ", 20, 20); s.ok("overflow commits " + s.doc, s.doc.length() == 20 && s.core.comp.display().length() == 5); 
        s.clear(); s.v.configure(2, 0, true, true, true, false, 1); s.type("ㄇㄠ ㄇㄧ", 60); s.shot("13_dark"); s.clear(); s.v.configure(1, 1, true, true, true, false, 1); s.type("ㄐㄩˊㄇㄠ", 60); s.shot("14_orange"); s.clear(); s.v.configure(1, 2, true, true, true, false, 1); s.type("ㄋㄞˇ", 60); s.shot("15_cow");
        s.clear(); s.v.configure(0, 0, false, true, true, false, 1); s.type("ㄋㄞˇ", 60); s.shot("16_nocat"); s.v.configure(0, 0, true, true, true, false, 1);
        s.clear(); s.run(33000); int f0 = s.frames; s.shot("17_sleep"); long q0 = s.v.q.size(); s.ok("asleep, no timers left", s.v.cat.asleep && q0 == 0);
        System.out.println(s.fail == 0 ? "ALL PASS" : s.fail + " FAILED"); System.exit(s.fail);
    }
}
