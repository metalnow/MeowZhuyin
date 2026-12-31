package tw.meow.zhuyin;

import java.util.Random;

/** 用程式合成的按鍵音，輸出 16-bit 單聲道 WAV。不碰 Android API，可在電腦上測試。 */
final class Tones {
    static final int RATE = 44100;
    private Tones() {}

    /** 短促的喵：音高先升後降，共振峰由「ㄇㄧ」滑到「ㄠ」。 */
    static byte[] meow() {
        int n = RATE * 22 / 100;
        double[] a = new double[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double u = (double) i / n;
            double f0 = 560 + 260 * Math.sin(Math.PI * Math.pow(u, 0.7)) - 90 * u;
            double formant = 900 + 900 * Math.sin(Math.PI * Math.min(1, u * 1.15));
            phase += 2 * Math.PI * f0 / RATE;
            double s = 0;
            for (int h = 1; h <= 8; h++) {
                double q = (h * f0 - formant) / 700;
                s += Math.sin(h * phase) * (0.25 / h + Math.exp(-q * q));
            }
            a[i] = s * Math.min(1, u / 0.12) * Math.pow(1 - u, 1.3);
        }
        return wav(a, 0.6);
    }

    /** 肉球輕踏：很快落下的低音，加一點點悶悶的摩擦聲。 */
    static byte[] paw() {
        int n = RATE * 8 / 100;
        double[] a = new double[n];
        double phase = 0, noise = 0;
        Random rnd = new Random(1);
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            phase += 2 * Math.PI * (230 + 260 * Math.exp(-t / 0.012)) / RATE;
            noise += 0.12 * (rnd.nextDouble() * 2 - 1 - noise);
            a[i] = (Math.sin(phase) * Math.exp(-t / 0.018) + noise * 1.5 * Math.exp(-t / 0.008))
                    * Math.min(1, t / 0.002) * (1 - (double) i / n);
        }
        return wav(a, 0.85);
    }

    private static byte[] wav(double[] a, double peak) {
        double max = 1e-9;
        for (double v : a) max = Math.max(max, Math.abs(v));
        int len = a.length * 2;
        byte[] b = new byte[44 + len];
        tag(b, 0, "RIFF"); le(b, 4, 36 + len, 4); tag(b, 8, "WAVEfmt ");
        le(b, 16, 16, 4); le(b, 20, 1, 2); le(b, 22, 1, 2);
        le(b, 24, RATE, 4); le(b, 28, RATE * 2, 4); le(b, 32, 2, 2); le(b, 34, 16, 2);
        tag(b, 36, "data"); le(b, 40, len, 4);
        for (int i = 0; i < a.length; i++) le(b, 44 + i * 2, (int) Math.round(a[i] / max * peak * 32767), 2);
        return b;
    }

    private static void tag(byte[] b, int at, String s) { for (int i = 0; i < s.length(); i++) b[at + i] = (byte) s.charAt(i); }
    private static void le(byte[] b, int at, int v, int bytes) { for (int i = 0; i < bytes; i++) b[at + i] = (byte) (v >> (8 * i)); }
}
