package tw.meow.zhuyin;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 趴在候選列上的貓。
 * 按鍵 → 伸手去拍那顆鍵並留下腳印；打很快 → 冒汗；刪除 → 瞇眼不爽；
 * 送出 → 開心；久沒打字 → 睡著；摸牠 → 冒愛心。
 */
final class Cat {
    private static final int REST = 0, REACH = 1, HOLD = 2, BACK = 3;
    private static final int PRINTS = 24, PUFFS = 16;
    private static final int SWEAT = 0, HEART = 1, COMBO = 2;

    private static final class Arm {
        int state = REST;
        long t0;
        float x0, y0, tx, ty, x, y;
        boolean down, stamp;
    }

    private static final class Print { long t0 = -1; float x, y, dx, rot; }
    private static final class Puff { long t0 = -1; int kind; float x, y, dx; String text; }

    private final Arm[] arms = {new Arm(), new Arm()};
    private final Print[] prints = new Print[PRINTS];
    private final Puff[] puffs = new Puff[PUFFS];
    private int nextPrint, nextPuff, lastArm;

    private float d = 1, cx, ground;
    private float lean;                    // 0 = 端坐、1 = 趴著伸手
    private boolean composing;
    private long now, lastFrame, lastKey = -100000, lastActive, grumpyUntil, happyUntil, shakeUntil, blinkAt, lastSweat;
    private int combo;
    private float speed;                   // 每秒按鍵數（平滑值）
    private float lookX, lookY;
    boolean showPrints = true;
    boolean asleep;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Cat() {
        for (int i = 0; i < PRINTS; i++) prints[i] = new Print();
        for (int i = 0; i < PUFFS; i++) puffs[i] = new Puff();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    void place(float density, float centerX, float groundY) {
        d = density;
        cx = centerX;
        ground = groundY;
        for (int i = 0; i < 2; i++) if (arms[i].state == REST) { arms[i].x = restX(i); arms[i].y = restY(); }
    }

    boolean hit(float x, float y) { return Math.abs(x - cx) < 23 * d && y < ground && y > ground - 50 * d; }

    void setComposing(boolean c) { composing = c; }

    // ---- 事件 ----

    void press(float x, float y, boolean delete, long t) {
        wake(t);
        if (t - lastKey < 1500) combo++; else { combo = 1; speed = 0; }
        float dt = Math.max(40, t - lastKey);
        if (dt < 1500) speed += (1000f / dt - speed) * 0.25f;
        lastKey = t;
        if (delete) grumpyUntil = t + 900;
        else { grumpyUntil = 0; happyUntil = 0; }
        if (combo == 30 || combo == 50 || combo % 100 == 0) puff(COMBO, cx - 36 * d, ground - 40 * d, 0, "×" + combo, t);

        int k = lastArm ^ 1;
        // 連續按同一邊（例如狂按刪除）就用同一隻手，否則左右手輪流
        if (arms[lastArm].state != REST && Math.hypot(arms[lastArm].tx - x, arms[lastArm].ty - y) < 8 * d) k = lastArm;
        else if (arms[k].down) k ^= 1;
        lastArm = k;
        Arm a = arms[k];
        a.x0 = a.x; a.y0 = a.y;
        a.tx = x; a.ty = y;
        a.t0 = t;
        a.state = REACH;
        a.down = true;
        a.stamp = !delete;
        lookX = x; lookY = y;
    }

    void release() { for (Arm a : arms) a.down = false; }

    void happy(long t) { wake(t); happyUntil = t + 900; grumpyUntil = 0; }
    void shake(long t) { wake(t); shakeUntil = t + 350; }

    void pet(long t) {
        happy(t);
        for (int i = -1; i <= 1; i++) puff(HEART, cx + i * 13 * d, ground - (34 + (i == 0 ? 6 : 0)) * d, i * 6 * d, null, t + (i + 1) * 90);
    }

    void wake(long t) { asleep = false; lastActive = t; if (blinkAt < t) blinkAt = t + 2600; }

    void calm() {
        for (Arm a : arms) { a.state = REST; a.down = false; }
        for (Print p : prints) p.t0 = -1;
        for (Puff p : puffs) p.t0 = -1;
        combo = 0; speed = 0; grumpyUntil = happyUntil = shakeUntil = 0;
    }

    private void puff(int kind, float x, float y, float dx, String s, long t) {
        Puff p = puffs[nextPuff++ % PUFFS];
        p.kind = kind; p.x = x; p.y = y; p.dx = dx; p.text = s; p.t0 = t;
    }

    // ---- 模擬 ----

    private float restX(int i) { return cx + (i == 0 ? -7.5f : 7.5f) * d; }
    private float restY() { return ground + (1 + 7 * lean) * d; }

    /** 更新到時間 t。回傳距離下次需要重畫的毫秒數，0 表示下一格就要。 */
    long step(long t) {
        now = t;
        float dt = Math.min(50, t - lastFrame);
        lastFrame = t;
        boolean busy = false;
        for (int i = 0; i < 2; i++) {
            Arm a = arms[i];
            long e = t - a.t0;
            if (a.state == REACH) {
                float p = Math.min(1, e / 60f), q = 1 - (1 - p) * (1 - p);
                a.x = a.x0 + (a.tx - a.x0) * q;
                a.y = a.y0 + (a.ty - a.y0) * q;
                if (p >= 1) {
                    a.state = HOLD;
                    a.t0 = t;
                    if (a.stamp && showPrints) stamp(a.tx, a.ty, t);
                }
            } else if (a.state == HOLD) {
                if (!a.down && e > 70) { a.state = BACK; a.t0 = t; a.x0 = a.x; a.y0 = a.y; }
            } else if (a.state == BACK) {
                float p = Math.min(1, e / 190f), q = p * p * (3 - 2 * p);
                a.x = a.x0 + (restX(i) - a.x0) * q;
                a.y = a.y0 + (restY() - a.y0) * q;
                if (p >= 1) a.state = REST;
            } else {
                a.x = restX(i);
                a.y = restY();
            }
            busy |= a.state == REACH || a.state == BACK || (a.state == HOLD && !a.down);
        }
        boolean active = composing || t - lastKey < 700;
        float want = active ? 1 : 0;
        lean += (want - lean) * Math.min(1, dt / 90f);
        if (Math.abs(want - lean) < 0.01f) lean = want; else busy = true;

        if (speed > 4.2f && t - lastKey < 400 && t - lastSweat > 160) {
            lastSweat = t;
            float side = (nextPuff & 1) == 0 ? -1 : 1;
            puff(SWEAT, cx + side * 17 * d, ground - 30 * d, side * 12 * d, null, t);
        }
        for (Print p : prints) if (p.t0 >= 0) { if (t - p.t0 > 2000) p.t0 = -1; else busy = true; }
        for (Puff p : puffs) if (p.t0 >= 0) { if (t - p.t0 > 900) p.t0 = -1; else busy = true; }
        if (t < shakeUntil) busy = true;
        if (busy) return 0;

        if (t - lastActive > 30000) { asleep = true; return Long.MAX_VALUE; }
        if (t >= blinkAt && t < blinkAt + 150) return 0;
        if (t >= blinkAt + 150) blinkAt = t + 2200 + (t * 7919 % 2600);
        long next = blinkAt - t;
        if (grumpyUntil > t) next = Math.min(next, grumpyUntil - t);
        if (happyUntil > t) next = Math.min(next, happyUntil - t);
        if (active && !composing) next = Math.min(next, Math.max(1, 701 - (t - lastKey)));
        return next;
    }

    private void stamp(float x, float y, long t) {
        Print p = prints[nextPrint++ % PRINTS];
        int h = (nextPrint * 7919 + (int) x * 31) & 0xFF;
        p.x = x; p.y = y; p.t0 = t;
        p.rot = (h / 255f - 0.5f) * 60;
        p.dx = (h / 255f - 0.5f) * 16 * d;
    }

    // ---- 繪製 ----

    void drawPrints(Canvas c, Theme th) {
        for (Print p : prints) {
            if (p.t0 < 0 || now - p.t0 < 90) continue;
            float a = (now - p.t0) / 2000f;
            float hop = (float) Math.sin(Math.min(1, a * 5) * Math.PI / 2) * 13 * d;
            float al = a < 0.55f ? 0.85f : 0.85f * (1 - (a - 0.55f) / 0.45f);
            paw(c, p.x + p.dx * Math.min(1, a * 3), p.y - hop + a * a * 12 * d, 5.2f * d, p.rot, alpha(th.print, al));
        }
    }

    private void paw(Canvas c, float x, float y, float s, float rot, int color) {
        fill.setColor(color);
        c.save();
        c.translate(x, y);
        c.rotate(rot);
        path.reset();
        path.moveTo(0, -s * 0.35f);
        path.cubicTo(s * 0.5f, -s * 0.35f, s * 1.15f, s * 0.55f, s * 0.7f, s * 0.95f);
        path.cubicTo(s * 0.4f, s * 1.2f, s * 0.25f, s * 0.85f, 0, s * 0.85f);
        path.cubicTo(-s * 0.25f, s * 0.85f, -s * 0.4f, s * 1.2f, -s * 0.7f, s * 0.95f);
        path.cubicTo(-s * 1.15f, s * 0.55f, -s * 0.5f, -s * 0.35f, 0, -s * 0.35f);
        c.drawPath(path, fill);
        toe(c, -s * 1.12f, -s * 0.2f, s, -28);
        toe(c, -s * 0.43f, -s * 0.92f, s, -8);
        toe(c, s * 0.43f, -s * 0.92f, s, 8);
        toe(c, s * 1.12f, -s * 0.2f, s, 28);
        c.restore();
    }

    private void toe(Canvas c, float x, float y, float s, float rot) {
        c.save();
        c.translate(x, y);
        c.rotate(rot);
        r.set(-s * 0.29f, -s * 0.43f, s * 0.29f, s * 0.43f);
        c.drawOval(r, fill);
        c.restore();
    }

    void draw(Canvas c, Theme th) {
        float hx = cx, hy = ground - (15.5f - 1.5f * lean) * d;
        if (now < shakeUntil) hx += (float) Math.sin((shakeUntil - now) / 350.0 * Math.PI * 6) * 2.6f * d;

        // 手在頭後面伸出；正在伸長的那隻畫在上面
        int top = arms[0].state != REST && arms[1].state == REST ? 0 : 1;
        arm(c, th, top ^ 1, hx, hy);
        arm(c, th, top, hx, hy);
        head(c, th, hx, hy);
        for (Puff p : puffs) if (p.t0 >= 0 && now >= p.t0) drawPuff(c, th, p);
        if (asleep) {
            fill.setColor(th.sub);
            fill.setTextAlign(Paint.Align.LEFT);
            fill.setTextSize(11 * d);
            c.drawText("z", cx - 27 * d, hy - 9 * d, fill);
            fill.setTextSize(8 * d);
            c.drawText("z", cx - 33 * d, hy - 16 * d, fill);
        }
    }

    private void arm(Canvas c, Theme th, int i, float hx, float hy) {
        Arm a = arms[i];
        float sx = hx + (i == 0 ? -7.5f : 7.5f) * d, sy = hy + 7 * d;
        float dx = a.x - sx, dy = a.y - sy, len = (float) Math.hypot(dx, dy);
        float bend = Math.min(10 * d, len * 0.08f) * (dx < 0 ? -1 : 1);
        path.reset();
        path.moveTo(sx, sy);
        path.quadTo(sx + dx * 0.5f + (len > 0 ? dy / len * bend : 0), sy + dy * 0.5f - (len > 0 ? dx / len * bend : 0), a.x, a.y);
        float w = 8.2f * d;
        line.setStrokeWidth(w + 2 * d);
        line.setColor(th.furLine);
        c.drawPath(path, line);
        line.setStrokeWidth(w);
        line.setColor(th.fur);
        c.drawPath(path, line);
        // 白手套
        float squash = a.state == HOLD ? 1.16f : 1;
        float rx = 5.6f * d * squash, ry = 4.9f * d / squash;
        r.set(a.x - rx - d, a.y - ry - d, a.x + rx + d, a.y + ry + d);
        fill.setColor(th.furLine);
        c.drawOval(r, fill);
        r.set(a.x - rx, a.y - ry, a.x + rx, a.y + ry);
        fill.setColor(th.sock);
        c.drawOval(r, fill);
        line.setStrokeWidth(0.9f * d);
        line.setColor(alpha(th.furLine, 0.7f));
        c.drawLine(a.x - 1.8f * d, a.y + ry * 0.35f, a.x - 1.8f * d, a.y + ry * 0.9f, line);
        c.drawLine(a.x + 1.8f * d, a.y + ry * 0.35f, a.x + 1.8f * d, a.y + ry * 0.9f, line);
    }

    private void ear(Canvas c, Theme th, float x, float y, float s, int color, float k) {
        path.reset();
        path.moveTo(x + s * 14.5f * d * k, y - 3 * d);
        path.quadTo(x + s * 16.5f * d * k, y - 14 * d * k, x + s * 14 * d * k, y - 19.5f * d * k);
        path.quadTo(x + s * 7 * d, y - 16 * d * k, x + s * 3.5f * d, y - 9 * d);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
        if (k == 1) {
            line.setStrokeWidth(1.4f * d);
            line.setColor(th.furLine);
            c.drawPath(path, line);
        }
    }

    private void head(Canvas c, Theme th, float x, float y) {
        ear(c, th, x, y, -1, th.coat == Theme.COW ? th.patch : th.fur, 1);
        ear(c, th, x, y, 1, th.fur, 1);
        ear(c, th, x, y, -1, th.earIn, 0.83f);
        ear(c, th, x, y, 1, th.earIn, 0.83f);
        path.reset();
        path.moveTo(x, y - 11.5f * d);
        path.cubicTo(x + 12 * d, y - 12 * d, x + 18.5f * d, y - 5 * d, x + 18 * d, y + 2.5f * d);
        path.cubicTo(x + 17.5f * d, y + 10 * d, x + 9 * d, y + 12 * d, x, y + 12 * d);
        path.cubicTo(x - 9 * d, y + 12 * d, x - 17.5f * d, y + 10 * d, x - 18 * d, y + 2.5f * d);
        path.cubicTo(x - 18.5f * d, y - 5 * d, x - 12 * d, y - 12 * d, x, y - 11.5f * d);
        path.close();
        fill.setColor(th.fur);
        c.drawPath(path, fill);
        if (th.coat == Theme.COW) {
            c.save();
            c.clipPath(path);
            fill.setColor(th.patch);
            r.set(x - 22 * d, y - 18 * d, x - 1.5f * d, y + 5 * d);
            c.drawOval(r, fill);
            c.restore();
        }
        line.setStrokeWidth(1.4f * d);
        line.setColor(th.furLine);
        c.drawPath(path, line);
        if (th.coat == Theme.ORANGE) {
            line.setColor(th.patch);
            line.setStrokeWidth(2 * d);
            c.drawLine(x, y - 9.5f * d, x, y - 5.5f * d, line);
            c.drawLine(x - 4 * d, y - 9.2f * d, x - 3.4f * d, y - 6.5f * d, line);
            c.drawLine(x + 4 * d, y - 9.2f * d, x + 3.4f * d, y - 6.5f * d, line);
        }
        eye(c, th, x - 7.3f * d, y, -1);
        eye(c, th, x + 7.3f * d, y, 1);
        fill.setColor(th.nose);
        r.set(x - 1.8f * d, y + 4.4f * d, x + 1.8f * d, y + 6.8f * d);
        c.drawOval(r, fill);
        line.setStrokeWidth(d);
        line.setColor(th.whisker);
        for (int s = -1; s <= 1; s += 2) {
            c.drawLine(x + s * 13 * d, y + 5 * d, x + s * 22 * d, y + 3.6f * d, line);
            c.drawLine(x + s * 13 * d, y + 7.2f * d, x + s * 21.5f * d, y + 8 * d, line);
        }
    }

    private void eye(Canvas c, Theme th, float x, float y, int side) {
        boolean darkFace = th.coat == Theme.BLACK || (th.coat == Theme.COW && side < 0);
        int ink = darkFace ? th.iris : th.furLine;
        float rx = 5.2f * d, ry = 5.4f * d;
        if (asleep || (now >= blinkAt && now < blinkAt + 150)) {
            line.setColor(ink); line.setStrokeWidth(1.7f * d);
            r.set(x - 4 * d, y - 2.5f * d, x + 4 * d, y + 2.5f * d);
            c.drawArc(r, 15, 150, false, line);
            return;
        }
        if (now < happyUntil) {
            line.setColor(ink); line.setStrokeWidth(1.8f * d);
            r.set(x - 4 * d, y - 2.5f * d, x + 4 * d, y + 4.5f * d);
            c.drawArc(r, 195, 150, false, line);
            return;
        }
        boolean grumpy = now < grumpyUntil;
        boolean gaze = lean > 0.3f || composing;
        float dx = gaze ? lookX - cx : 0, dy = gaze ? lookY - ground : 0, l = (float) Math.hypot(dx, dy);
        float px = l > 0 ? dx / l * 1.9f * d : 0, py = l > 0 ? dy / l * 1.7f * d : 0;
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.save();
        if (grumpy) c.clipRect(x - 7 * d, y - 0.4f * d, x + 7 * d, y + 7 * d);
        fill.setColor(0xFFFFFFFF);
        c.drawOval(r, fill);
        r.set(x - 4.5f * d, y - 4.7f * d, x + 4.5f * d, y + 4.7f * d);
        fill.setColor(th.iris);
        c.drawOval(r, fill);
        float pr = (speed > 4.2f && now - lastKey < 500 ? 1.7f : 2.8f) * d;
        fill.setColor(th.pupil);
        r.set(x + px - pr, y + py - pr * 1.2f, x + px + pr, y + py + pr * 1.2f);
        c.drawOval(r, fill);
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(x + px + d, y + py - 1.4f * d, 0.95f * d, fill);
        c.restore();
        if (grumpy) {
            line.setColor(ink); line.setStrokeWidth(1.8f * d);
            c.drawLine(x - side * 5 * d, y + 0.8f * d, x + side * 5 * d, y - 1.4f * d, line);
        }
    }

    private void drawPuff(Canvas c, Theme th, Puff p) {
        float a = (now - p.t0) / 900f, al = 1 - a * a;
        float x = p.x + p.dx * a, y;
        if (p.kind == SWEAT) {
            y = p.y + (-14 * a + 26 * a * a) * d;
            float s = 2.6f * d;
            path.reset();
            path.moveTo(x, y - s * 1.7f);
            path.cubicTo(x + s * 0.4f, y - s * 0.7f, x + s, y - s * 0.2f, x + s, y + s * 0.4f);
            path.cubicTo(x + s, y + s * 1.3f, x - s, y + s * 1.3f, x - s, y + s * 0.4f);
            path.cubicTo(x - s, y - s * 0.2f, x - s * 0.4f, y - s * 0.7f, x, y - s * 1.7f);
            fill.setColor(alpha(0xFF56B7EE, al));
            c.drawPath(path, fill);
        } else if (p.kind == HEART) {
            y = p.y - 6 * a * d;
            float s = 4 * d;
            path.reset();
            path.moveTo(x, y + s);
            path.cubicTo(x - s * 1.8f, y - s * 0.2f, x - s * 0.9f, y - s * 1.3f, x, y - s * 0.4f);
            path.cubicTo(x + s * 0.9f, y - s * 1.3f, x + s * 1.8f, y - s * 0.2f, x, y + s);
            fill.setColor(alpha(0xFFE8486F, al));
            c.drawPath(path, fill);
        } else {
            y = p.y + 4 * d - 8 * a * d;
            fill.setTextAlign(Paint.Align.RIGHT);
            fill.setFakeBoldText(true);
            fill.setTextSize((p.text.length() > 3 ? 17 : 14) * d);
            fill.setColor(alpha(th.dark ? 0xFFFFB057 : 0xFFC75A00, al));
            c.drawText(p.text, x + 8 * d, y + 6 * d, fill);
            fill.setFakeBoldText(false);
        }
    }

    static int alpha(int color, float a) {
        int v = Math.max(0, Math.min(255, Math.round(255 * a)));
        return (color & 0xFFFFFF) | (v << 24);
    }
}
