package tw.meow.zhuyin;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** 整個鍵盤畫在同一個 View 上，貓的手才能跨過候選列伸到任何一顆鍵。 */
public final class KeyboardView extends View implements Composer.Glyphs {
    interface Listener {
        void onText(String s);
        void onBackspace();
        void onSpace();
        void onEnter();
        void onCandidate(int i);
        void onDismissCandidates();
        void onLanguage(boolean zhuyin);
        void onCursor(int dir);
        void onHide();
        void onSettings();
        void onPickIme();
        void onTheme(int theme, int coat);
    }

    /** type 為 Key 的類型；點候選字、工具列等非按鍵則為 TAP。 */
    interface Clicks { int TAP = -1; void play(int type); }

    private static final int NONE = 0, EMOJI = 1, KAOMOJI = 2, CANDS = 3;
    private static final int T_NONE = 0, T_KEY = 1, T_STRIP = 2, T_PANEL = 3, T_CURSOR = 4;
    static final int AUTO = 0, LIGHT = 1, DARK = 2;

    private static final String[] EMOJIS = ("😀 😂 🤣 😊 😍 🥰 😘 😎 🤔 😅 😭 😢 😡 😱 🥺 😴 🙄 😏 😤 🤯 🥳 🤗 😬 🤤 😷 🤒 "
            + "👍 👎 👌 ✌️ 🙏 👏 💪 👋 🤝 🙌 👀 ❤️ 💔 💕 🔥 ✨ 🎉 💯 ✅ ❌ ❓ ❗ "
            + "🐱 😺 😹 😻 🙀 😿 😾 🐾 🐶 🐰 🐻 🐼 🐷 🐸 🐵 🐥 🐟 "
            + "🍚 🍜 🍱 🍣 🍕 🍔 🍟 🧋 ☕ 🍺 🍰 🍎 🍉 ☀️ 🌧️ 🌈 🌙 ⭐ ❄️ 🌸 "
            + "🏠 🚗 🚇 ✈️ 📱 💻 📷 🎮 🎵 📚 💰 🎁 ⏰ 📅 📌 🏃 🚴 ⚽ 🏀").split(" ");
    private static final String[] KAOMOJIS = ("(=^･ω･^=)|ฅ^•ﻌ•^ฅ|(=ↀωↀ=)|(=ΦωΦ=)|(^・ω・^ )|(´・ω・`)|(*´∀`)~♥|(≧▽≦)|(｡･ω･｡)|(๑•̀ㅂ•́)و✧"
            + "|(╯°□°)╯︵ ┻━┻|┬─┬ ノ( ゜-゜ノ)|(；´Д`)|(T_T)|(ಥ_ಥ)|(¬_¬)|(・_・;)|(°ロ°)|ヽ(✿ﾟ▽ﾟ)ノ|(づ｡◕‿‿◕｡)づ|( ˘ω˘ )|_(:з」∠)_"
            + "|m(_ _)m|(ง •̀_•́)ง|╮(╯_╰)╭|ʕ•ᴥ•ʔ|ಠ_ಠ|¯\\_(ツ)_/¯").split("\\|");

    final Cat cat = new Cat();
    private Listener listener;
    private Clicks clicks;
    private Theme theme;
    private int themeMode, coat;
    private final float d;
    private boolean showCat = true, haptic = true, sound;
    private float keyScale = 1;

    private List<Key> keys = new ArrayList<Key>();
    private boolean zhuyin = true, sym, more, shift, caps;
    private int panel = NONE;
    private String enterLabel = "換行";

    private String raw = "";
    private List<String> cands = new ArrayList<String>();
    private boolean predict;
    private float[] candX = new float[1];
    private float stripScroll, panelScroll, panelMax, fling;
    private final List<RectF> cells = new ArrayList<RectF>();
    private List<String> cellText = new ArrayList<String>();
    private int hotCell = -1, hotCand = -1, hotTool = -1;

    private int touchKind, touchId = -1;
    private Key touchKey;
    private float downX, downY, lastX, lastY, cursorX;
    private long lastMove, lastShift;
    private boolean dragged, repeated;
    private long lastFrame;
    private boolean live = true;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    private final Runnable tick = new Runnable() { @Override public void run() { if (live) invalidate(); } };
    private final Runnable hold = new Runnable() {
        @Override public void run() {
            if (touchKey == null) return;
            if (touchKey.type == Key.BACK) {
                repeated = true;
                listener.onBackspace();
                cat.press(touchKey.r.centerX(), touchKey.r.centerY(), true, now());
                invalidate();
                postDelayed(this, 60);
            } else if (touchKey.type == Key.LANG) {
                Key k = touchKey;
                endTouch();
                k.down = false;
                buzz();
                listener.onPickIme();
            }
        }
    };

    public KeyboardView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(Typeface.DEFAULT);
        retheme();
    }

    void setListener(Listener l) { listener = l; }
    void setClicks(Clicks c) { clicks = c; }
    long now() { return SystemClock.uptimeMillis(); }
    int page() { return panel != NONE && panel != CANDS ? Key.PANEL : sym ? (more ? Key.SYM2 : Key.SYM1) : zhuyin ? Key.ZHUYIN : Key.ENGLISH; }
    int background() { return theme.bg; }
    boolean isDark() { return theme.dark; }

    void configure(int themeMode, int coat, boolean showCat, boolean prints, boolean haptic, boolean sound, float keyScale) {
        this.themeMode = themeMode;
        this.coat = coat;
        this.showCat = showCat;
        this.haptic = haptic;
        this.sound = sound;
        this.keyScale = keyScale;
        cat.showPrints = prints;
        retheme();
        requestLayout();
        relayout();
    }

    private void retheme() {
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        theme = new Theme(themeMode == AUTO ? night : themeMode == DARK, coat);
    }

    void setEnterLabel(String s) { enterLabel = s; invalidate(); }

    void open(boolean zhuyin, boolean symbols) {
        this.zhuyin = zhuyin;
        sym = symbols;
        more = shift = caps = false;
        panel = NONE;
        relayout();
    }

    void setLive(boolean on) {
        live = on;
        if (!on) { removeCallbacks(tick); endTouch(); for (Key k : keys) k.down = false; cat.calm(); }
        else { cat.wake(now()); invalidate(); }
    }

    void setShift(boolean on) { if (!caps && shift != on) { shift = on; invalidate(); } }

    @Override public boolean has(String s) { return s.codePointAt(0) < 0x3400 || s.codePointAt(0) >= 0x4E00 && s.length() == 1 || text.hasGlyph(s); }

    void setCandidates(String raw, List<String> list, boolean predict) {
        this.raw = raw;
        this.predict = predict;
        cands = list;
        stripScroll = 0;
        cat.setComposing(!raw.isEmpty());
        text.setTextSize(20 * d);
        candX = new float[list.size() + 1];
        candX[0] = 4 * d;
        for (int i = 0; i < list.size(); i++) candX[i + 1] = candX[i] + Math.max(36 * d, text.measureText(list.get(i)) + 20 * d);
        if (panel == CANDS) {
            if (list.isEmpty() || predict) { panel = NONE; relayout(); } else fillPanel();
        }
        invalidate();
    }

    // ---- 版面 ----

    private float stripH() { return 60 * d; }
    private float rowH() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        return (land ? 38 : 50) * d * keyScale;
    }
    private float endW() { return 42 * d; }
    private float catX() { return getWidth() - endW() - 24 * d; }
    /** 候選字可用的右邊界：不讓貓壓到字。 */
    private float candRight() { return showCat ? catX() - 24 * d : getWidth() - endW(); }

    @Override protected void onMeasure(int ws, int hs) {
        setMeasuredDimension(MeasureSpec.getSize(ws), Math.round(stripH() + rowH() * 5 + 6 * d));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { relayout(); }

    private void relayout() {
        if (getWidth() == 0) return;
        float m = 3 * d;
        keys = Key.page(page(), zhuyin, m, stripH() + 2 * d, getWidth() - 2 * m, rowH(), 2.4f * d);
        touchKey = null;
        cat.place(d, catX(), stripH());
        if (panel != NONE) fillPanel();
        invalidate();
    }

    private void fillPanel() {
        cells.clear();
        cellText = new ArrayList<String>();
        String[] src = panel == EMOJI ? EMOJIS : panel == KAOMOJI ? KAOMOJIS : cands.toArray(new String[0]);
        text.setTextSize(panel == KAOMOJI ? 16 * d : panel == EMOJI ? 26 * d : 21 * d);
        float w = getWidth(), h = 48 * d, unit = w / (panel == KAOMOJI ? 3 : 8), x = 0, y = stripH();
        for (String s : src) {
            float cw = unit * (float) Math.ceil((text.measureText(s) + 10 * d) / unit);
            cw = Math.min(w, cw);
            if (x + cw > w + 1) { x = 0; y += h; }
            cells.add(new RectF(x, y, x + cw, y + h));
            cellText.add(s);
            x += cw;
        }
        panelScroll = 0;
        fling = 0;
        panelMax = Math.max(0, y + h - panelBottom());
    }

    private float panelBottom() { return panel == CANDS ? getHeight() : stripH() + 4 * rowH(); }

    // ---- 觸控 ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                // 兩隻拇指快打：第二指落下時先把第一指的鍵送出
                if (touchKind == T_KEY && touchKey != null) finishKey();
                endTouch();
                touchId = e.getPointerId(i);
                down(e.getX(i), e.getY(i));
                return true;
            case MotionEvent.ACTION_MOVE:
                int p = e.findPointerIndex(touchId);
                if (p >= 0) move(e.getX(p), e.getY(p));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerId(i) == touchId) up(e.getX(i), e.getY(i));
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (touchKey != null) touchKey.down = false;
                endTouch();
                return true;
            default:
                return true;
        }
    }

    private void down(float x, float y) {
        downX = lastX = x;
        downY = lastY = y;
        lastMove = now();
        dragged = repeated = false;
        fling = 0;
        if (y < stripH()) {
            touchKind = T_STRIP;
            if (showCat && cat.hit(x, y)) { invalidate(); return; }
            if (!cands.isEmpty()) hotCand = candAt(x); else hotTool = toolAt(x);
        } else if (panel != NONE && y < panelBottom()) {
            touchKind = T_PANEL;
            hotCell = cellAt(x, y);
        } else {
            touchKind = T_KEY;
            touchKey = keyAt(x, y);
            if (touchKey != null) {
                touchKey.down = true;
                buzz(touchKey.type);
                cat.press(touchKey.r.centerX(), touchKey.r.centerY(), touchKey.type == Key.BACK, now());
                if (touchKey.type == Key.BACK || touchKey.type == Key.LANG) postDelayed(hold, 420);
                cursorX = x;
            }
        }
        invalidate();
    }

    private void move(float x, float y) {
        if (!dragged && Math.hypot(x - downX, y - downY) > 9 * d) {
            dragged = true;
            hotCand = hotCell = hotTool = -1;
        }
        long t = now();
        if (touchKind == T_STRIP && dragged && !cands.isEmpty()) {
            stripScroll += lastX - x;
            fling = (lastX - x) / Math.max(1, t - lastMove);
            clampStrip();
            invalidate();
        } else if (touchKind == T_PANEL && dragged) {
            panelScroll = Math.max(0, Math.min(panelMax, panelScroll + lastY - y));
            fling = (lastY - y) / Math.max(1, t - lastMove);
            invalidate();
        } else if (touchKind == T_KEY && touchKey != null) {
            if (touchKey.type == Key.SPACE && Math.abs(x - downX) > 16 * d) {
                touchKind = T_CURSOR;
                cursorX = x;
            } else if (touchKey.type == Key.CHAR) {
                Key k = keyAt(x, y);
                // 手指滑到旁邊的鍵就改成那顆
                if (k != null && k != touchKey && k.type == Key.CHAR && !near(touchKey, x, y)) {
                    touchKey.down = false;
                    touchKey.up = t;
                    touchKey = k;
                    k.down = true;
                    cat.press(k.r.centerX(), k.r.centerY(), false, t);
                    invalidate();
                }
            }
        }
        if (touchKind == T_CURSOR) {
            float step = 11 * d;
            while (x - cursorX > step) { cursorX += step; listener.onCursor(1); }
            while (cursorX - x > step) { cursorX -= step; listener.onCursor(-1); }
        }
        lastX = x;
        lastY = y;
        lastMove = t;
    }

    private boolean near(Key k, float x, float y) {
        return x > k.r.left - 7 * d && x < k.r.right + 7 * d && y > k.r.top - 9 * d && y < k.r.bottom + 9 * d;
    }

    private void up(float x, float y) {
        int kind = touchKind, cell = hotCell, cand = hotCand, tool = hotTool;
        if (now() - lastMove > 80) fling = 0;
        if (kind == T_KEY && touchKey != null) {
            finishKey();
            endTouch();
        } else {
            if (touchKey != null) { touchKey.down = false; touchKey.up = now(); }
            endTouch();
            if (dragged) { invalidate(); return; }
            if (kind == T_STRIP) {
                if (showCat && cat.hit(downX, downY)) { cat.pet(now()); buzz(); }
                else if (downX > getWidth() - endW()) tapEnd();
                else if (cand >= 0) { tapCat(downX, downY); listener.onCandidate(cand); }
                else if (tool >= 0) { buzz(); tapTool(tool); }
            } else if (kind == T_PANEL && cell >= 0 && cell < cells.size()) {
                tapCat(downX, downY);
                if (panel == CANDS) listener.onCandidate(cell); else listener.onText(cellText.get(cell));
            }
        }
        invalidate();
    }

    private void tapCat(float x, float y) {
        buzz();
        cat.press(x, y, false, now());
        cat.release();
    }

    private void finishKey() {
        Key k = touchKey;
        k.down = false;
        k.up = now();
        if (repeated) return;
        switch (k.type) {
            case Key.CHAR:
                String s = page() == Key.ENGLISH && (shift || caps) ? k.label.toUpperCase(java.util.Locale.ROOT) : k.label;
                listener.onText(s);
                break;
            case Key.BACK: listener.onBackspace(); break;
            case Key.SPACE: listener.onSpace(); break;
            case Key.ENTER: listener.onEnter(); break;
            case Key.SHIFT:
                if (caps) caps = shift = false;
                else if (shift && now() - lastShift < 350) caps = true;
                else shift = !shift;
                lastShift = now();
                break;
            case Key.LANG:
                zhuyin = !zhuyin;
                sym = more = shift = caps = false;
                relayout();
                listener.onLanguage(zhuyin);
                break;
            case Key.SYM: sym = true; more = false; relayout(); break;
            case Key.MORE: more = !more; relayout(); break;
            case Key.ALPHA: sym = more = false; panel = NONE; relayout(); break;
            default: break;
        }
    }

    private void endTouch() {
        removeCallbacks(hold);
        touchKind = T_NONE;
        touchKey = null;
        touchId = -1;
        hotCell = hotCand = hotTool = -1;
        cat.release();
    }

    private void tapEnd() {
        buzz();
        if (!cands.isEmpty() && predict) { listener.onDismissCandidates(); return; }
        if (!cands.isEmpty()) { panel = panel == CANDS ? NONE : CANDS; relayout(); return; }
        listener.onHide();
    }

    private void tapTool(int i) {
        switch (i) {
            case 0: listener.onSettings(); break;
            case 1: panel = panel == EMOJI ? NONE : EMOJI; relayout(); break;
            case 2: panel = panel == KAOMOJI ? NONE : KAOMOJI; relayout(); break;
            case 3: themeMode = theme.dark ? LIGHT : DARK; retheme(); listener.onTheme(themeMode, coat); break;
            case 4: coat = (coat + 1) % Theme.COATS; retheme(); cat.happy(now()); listener.onTheme(themeMode, coat); break;
            default: break;
        }
    }

    private Key keyAt(float x, float y) {
        Key best = null;
        float bd = 26 * d;
        for (Key k : keys) {
            float dx = Math.max(0, Math.max(k.r.left - x, x - k.r.right)), dy = Math.max(0, Math.max(k.r.top - y, y - k.r.bottom));
            float q = (float) Math.hypot(dx, dy);
            if (q < bd) { bd = q; best = k; }
        }
        return best;
    }

    private int candAt(float x) {
        if (x > candRight()) return -1;
        for (int i = 0; i + 1 < candX.length; i++) if (x + stripScroll >= candX[i] && x + stripScroll < candX[i + 1]) return i;
        return -1;
    }

    private float toolW() { return Math.min(46 * d, candRight() / 5); }
    private int toolAt(float x) { int i = (int) (x / toolW()); return x < candRight() && i < 5 ? i : -1; }

    private int cellAt(float x, float y) {
        for (int i = 0; i < cells.size(); i++) if (cells.get(i).contains(x, y + panelScroll)) return i;
        return -1;
    }

    private void clampStrip() {
        stripScroll = Math.max(0, Math.min(Math.max(0, candX[candX.length - 1] - candRight()), stripScroll));
    }

    private void buzz() { buzz(Clicks.TAP); }

    private void buzz(int type) {
        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        if (sound && clicks != null) clicks.play(type);
    }

    // ---- 繪製 ----

    @Override protected void onDraw(Canvas c) {
        long t = now(), wait = showCat ? cat.step(t) : Long.MAX_VALUE;
        float dt = Math.min(40, t - lastFrame);
        lastFrame = t;
        boolean anim = false;
        if (Math.abs(fling) > 0.02f * d && touchKind == T_NONE) {
            if (panel != NONE) panelScroll = Math.max(0, Math.min(panelMax, panelScroll + fling * dt));
            else { stripScroll += fling * dt; clampStrip(); }
            fling *= (float) Math.pow(0.995, dt);
            anim = true;
        }
        c.drawColor(theme.bg);
        drawStrip(c);
        if (panel != NONE) drawPanel(c);
        if (panel != CANDS) for (Key k : keys) anim |= drawKey(c, k, t);
        if (showCat) {
            cat.drawPrints(c, theme);
            cat.draw(c, theme);
        }
        removeCallbacks(tick);
        if (!live) return;
        if (anim || wait == 0) postInvalidateOnAnimation();
        else if (wait != Long.MAX_VALUE) postDelayed(tick, wait);
    }

    private void center(Canvas c, String s, float x, float y) {
        text.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text);
    }

    private void drawStrip(Canvas c) {
        float mid = 38 * d, w = getWidth(), right = candRight();
        if (!cands.isEmpty()) {
            if (!raw.isEmpty()) {
                text.setTextSize(13 * d);
                text.setColor(theme.sub);
                text.setTextAlign(Paint.Align.LEFT);
                float tw = text.measureText(raw), room = right - 12 * d;
                c.save();
                c.clipRect(0, 0, right, 18 * d);
                c.drawText(raw, tw > room ? right - tw : 10 * d, 14 * d, text);
                c.restore();
            }
            c.save();
            c.clipRect(0, 18 * d, right, stripH());
            for (int i = 0; i < cands.size(); i++) {
                float a = candX[i] - stripScroll, b = candX[i + 1] - stripScroll;
                if (b < 0) continue;
                if (a > right) break;
                boolean first = i == 0 && !predict;
                if (first || i == hotCand) {
                    r.set(a + 2 * d, mid - 16 * d, b - 2 * d, mid + 16 * d);
                    fill.setColor(first ? theme.accent : theme.keyDown);
                    c.drawRoundRect(r, 9 * d, 9 * d, fill);
                }
                text.setTextSize(20 * d);
                text.setColor(first ? theme.onAccent : theme.text);
                center(c, cands.get(i), (a + b) / 2, mid);
            }
            c.restore();
        } else {
            float tw = toolW();
            for (int i = 0; i < 5; i++) {
                float x = tw * (i + 0.5f);
                boolean on = i == 1 && panel == EMOJI || i == 2 && panel == KAOMOJI;
                if (on || i == hotTool) {
                    r.set(x - 19 * d, mid - 16 * d, x + 19 * d, mid + 16 * d);
                    fill.setColor(on ? theme.accent : theme.keyDown);
                    c.drawRoundRect(r, 16 * d, 16 * d, fill);
                }
                tool(c, i, x, mid, on ? theme.onAccent : theme.text);
            }
        }
        // 最右側：展開／關閉聯想／收起鍵盤
        float x = w - endW() / 2 + 2 * d, s = 6 * d;
        line.setColor(theme.text);
        line.setStrokeWidth(2 * d);
        if (!cands.isEmpty() && predict) {
            c.drawLine(x - s * .8f, mid - s * .8f, x + s * .8f, mid + s * .8f, line);
            c.drawLine(x - s * .8f, mid + s * .8f, x + s * .8f, mid - s * .8f, line);
        } else {
            float k = panel == CANDS ? -1 : 1, oy = 0;
            if (cands.isEmpty()) {
                r.set(x - 10 * d, mid - 11 * d, x + 10 * d, mid + 2 * d);
                c.drawRoundRect(r, 3 * d, 3 * d, line);
                c.drawLine(x - 4 * d, mid - 2 * d, x + 4 * d, mid - 2 * d, line);
                for (int i = -1; i <= 1; i++) c.drawLine(x + i * 5 * d - .5f * d, mid - 7 * d, x + i * 5 * d + .5f * d, mid - 7 * d, line);
                s = 4 * d;
                oy = 8.5f * d;
            }
            path.reset();
            path.moveTo(x - s, mid + oy - k * s / 2);
            path.lineTo(x, mid + oy + k * s / 2);
            path.lineTo(x + s, mid + oy - k * s / 2);
            c.drawPath(path, line);
        }
    }

    private void tool(Canvas c, int i, float x, float y, int color) {
        line.setColor(color);
        line.setStrokeWidth(1.8f * d);
        fill.setColor(color);
        switch (i) {
            case 0:
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    c.drawLine(x + (float) Math.cos(a) * 7 * d, y + (float) Math.sin(a) * 7 * d,
                            x + (float) Math.cos(a) * 9.4f * d, y + (float) Math.sin(a) * 9.4f * d, line);
                }
                c.drawCircle(x, y, 6.6f * d, line);
                c.drawCircle(x, y, 2.4f * d, line);
                break;
            case 1:
                c.drawCircle(x, y, 9 * d, line);
                c.drawCircle(x - 3.2f * d, y - 2.4f * d, 1.3f * d, fill);
                c.drawCircle(x + 3.2f * d, y - 2.4f * d, 1.3f * d, fill);
                r.set(x - 4.6f * d, y - 3.6f * d, x + 4.6f * d, y + 5 * d);
                c.drawArc(r, 25, 130, false, line);
                break;
            case 2:
                r.set(x - 14 * d, y - 9 * d, x - 4 * d, y + 9 * d);
                c.drawArc(r, 115, 130, false, line);
                r.set(x + 4 * d, y - 9 * d, x + 14 * d, y + 9 * d);
                c.drawArc(r, -65, 130, false, line);
                c.drawCircle(x - 5.4f * d, y - 1.5f * d, 1.3f * d, fill);
                c.drawCircle(x + 5.4f * d, y - 1.5f * d, 1.3f * d, fill);
                r.set(x - 3.6f * d, y - 2 * d, x, y + 3 * d);
                c.drawArc(r, 0, 180, false, line);
                r.set(x, y - 2 * d, x + 3.6f * d, y + 3 * d);
                c.drawArc(r, 0, 180, false, line);
                break;
            case 3:
                c.drawCircle(x, y, 8.6f * d, line);
                r.set(x - 8.6f * d, y - 8.6f * d, x + 8.6f * d, y + 8.6f * d);
                c.drawArc(r, theme.dark ? 90 : -90, 180, true, fill);
                break;
            default:
                r.set(x - 5.4f * d, y - 0.5f * d, x + 5.4f * d, y + 8 * d);
                c.drawOval(r, fill);
                float[] tx = {-7.8f, -3, 3, 7.8f}, ty = {-1.6f, -6, -6, -1.6f};
                for (int k = 0; k < 4; k++) {
                    r.set(x + (tx[k] - 2) * d, y + (ty[k] - 2.7f) * d, x + (tx[k] + 2) * d, y + (ty[k] + 2.7f) * d);
                    c.drawOval(r, fill);
                }
        }
    }

    private void drawPanel(Canvas c) {
        float top = stripH(), bottom = panelBottom();
        c.save();
        c.clipRect(0, top, getWidth(), bottom);
        text.setTextSize(panel == KAOMOJI ? 16 * d : panel == EMOJI ? 26 * d : 21 * d);
        for (int i = 0; i < cells.size() && i < cellText.size(); i++) {
            RectF q = cells.get(i);
            float y = q.top - panelScroll;
            if (y > bottom || y + q.height() < top) continue;
            if (i == hotCell) {
                r.set(q.left + 3 * d, y + 3 * d, q.right - 3 * d, y + q.height() - 3 * d);
                fill.setColor(theme.keyDown);
                c.drawRoundRect(r, 8 * d, 8 * d, fill);
            }
            text.setColor(theme.text);
            center(c, cellText.get(i), q.centerX(), y + q.height() / 2);
        }
        if (panelMax > 0) {
            float h = bottom - top, bar = h * h / (h + panelMax), y = top + (h - bar) * panelScroll / panelMax;
            r.set(getWidth() - 4 * d, y, getWidth() - 1.5f * d, y + bar);
            fill.setColor(theme.fnKey);
            c.drawRoundRect(r, d, d, fill);
        }
        c.restore();
    }

    private static int mix(int a, int b, float t) {
        int o = 0xFF;
        for (int s = 16; s >= 0; s -= 8) o = o << 8 | Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t);
        return o;
    }

    private boolean drawKey(Canvas c, Key k, long t) {
        float glow = k.down ? 1 : Math.max(0, 1 - (t - k.up) / 160f), rad = 6.5f * d;
        boolean enter = k.type == Key.ENTER, lit = k.type == Key.SHIFT && (shift || caps);
        int base = enter ? theme.accent : lit ? theme.key : k.fn() ? theme.fnKey : theme.key;
        r.set(k.r.left, k.r.top + 1.2f * d, k.r.right, k.r.bottom + 1.2f * d);
        fill.setColor(theme.shadow);
        c.drawRoundRect(r, rad, rad, fill);
        fill.setColor(mix(base, enter ? 0xFF000000 : k.fn() ? theme.key : theme.keyDown, enter ? glow * 0.25f : glow));
        c.drawRoundRect(k.r, rad, rad, fill);
        float x = k.r.centerX(), y = k.r.centerY();
        text.setColor(enter ? theme.onAccent : theme.text);
        line.setColor(theme.text);
        line.setStrokeWidth(1.9f * d);
        switch (k.type) {
            case Key.BACK:
                path.reset();
                path.moveTo(x - 9.5f * d, y);
                path.lineTo(x - 4.5f * d, y - 6.5f * d);
                path.lineTo(x + 8.5f * d, y - 6.5f * d);
                path.lineTo(x + 8.5f * d, y + 6.5f * d);
                path.lineTo(x - 4.5f * d, y + 6.5f * d);
                path.close();
                c.drawPath(path, line);
                c.drawLine(x - 0.6f * d, y - 2.6f * d, x + 4.6f * d, y + 2.6f * d, line);
                c.drawLine(x - 0.6f * d, y + 2.6f * d, x + 4.6f * d, y - 2.6f * d, line);
                break;
            case Key.SHIFT:
                path.reset();
                path.moveTo(x, y - 8.5f * d);
                path.lineTo(x + 8 * d, y);
                path.lineTo(x + 4 * d, y);
                path.lineTo(x + 4 * d, y + 6 * d);
                path.lineTo(x - 4 * d, y + 6 * d);
                path.lineTo(x - 4 * d, y);
                path.lineTo(x - 8 * d, y);
                path.close();
                if (shift || caps) { fill.setColor(theme.text); c.drawPath(path, fill); }
                c.drawPath(path, line);
                if (caps) c.drawLine(x - 4 * d, y + 9.5f * d, x + 4 * d, y + 9.5f * d, line);
                break;
            case Key.ENTER:
                text.setTextSize(16 * d);
                center(c, raw.isEmpty() ? enterLabel : "確認", x, y);
                break;
            case Key.LANG:
                text.setTextSize(16 * d);
                center(c, k.label, x - 5 * d, y);
                text.setTextSize(10 * d);
                text.setColor(theme.sub);
                center(c, zhuyin ? "/英" : "/中", x + 10 * d, y + 3 * d);
                break;
            case Key.SPACE:
                text.setTextSize(13 * d);
                text.setColor(theme.sub);
                center(c, k.label, x, y);
                break;
            case Key.CHAR:
                boolean tone = page() == Key.ZHUYIN && Zhuyin.TON.contains(k.label);
                boolean up = page() == Key.ENGLISH && (shift || caps);
                text.setTextSize((tone ? 27 : 21) * d);
                if (tone) { text.setColor(theme.dark ? mix(theme.accent, 0xFFFFFFFF, 0.45f) : theme.accent); text.setFakeBoldText(true); }
                String s = up ? k.label.toUpperCase(java.util.Locale.ROOT) : k.label;
                // 聲調符號在字框裡偏高，往下補一點
                center(c, s, x, y + (tone && !s.equals("˙") ? 6 * d : tone ? 5 * d : 0));
                text.setFakeBoldText(false);
                break;
            default:
                text.setTextSize(15 * d);
                center(c, k.label, x, y);
        }
        return !k.down && glow > 0;
    }
}
