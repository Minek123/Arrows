package com.minek.arrowexit;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * The letters of the Amidar game for Windows (C:\bin\amidar): C64-style
 * capitals and the tall score digits, with the same smoothing. A unit is one
 * pixel of the original picture.
 */
final class PixelFont {
    /** C64 screen codes 0-63, 8 rows each, as hex. */
    private static final String[] LETTERS = {
        "3C666E6E60623C00",   // @
        "183C667E66666600",   // A
        "7C66667C66667C00",   // B
        "3C66606060663C00",   // C
        "786C6666666C7800",   // D
        "7E60607860607E00",   // E
        "7E60607860606000",   // F
        "3C66606E66663C00",   // G
        "6666667E66666600",   // H
        "3C18181818183C00",   // I
        "1E0C0C0C0C6C3800",   // J
        "666C7870786C6600",   // K
        "6060606060607E00",   // L
        "63777F6B63636300",   // M
        "66767E7E6E666600",   // N
        "3C66666666663C00",   // O
        "7C66667C60606000",   // P
        "3C666666663C0E00",   // Q
        "7C66667C786C6600",   // R
        "3C66603C06663C00",   // S
        "7E18181818181800",   // T
        "6666666666663C00",   // U
        "66666666663C1800",   // V
        "6363636B7F776300",   // W
        "66663C183C666600",   // X
        "6666663C18181800",   // Y
        "7E060C1830607E00",   // Z
        "3C30303030303C00",   // [
        "0C12307C3062FC00",   // \
        "3C0C0C0C0C0C3C00",   // ]
        "00183C7E18181818",   // ^
        "0010307F7F301000",   // _
        "0000000000000000",   // space
        "1818181800001800",   // !
        "6666660000000000",   // "
        "6666FF66FF666600",   // #
        "183E603C067C1800",   // $
        "62660C1830664600",   // %
        "3C663C3867663F00",   // &
        "060C180000000000",   // '
        "0C18303030180C00",   // (
        "30180C0C0C183000",   // )
        "00663CFF3C660000",   // *
        "0018187E18180000",   // +
        "0000000000181830",   // ,
        "0000007E00000000",   // -
        "0000000000181800",   // .
        "0003060C18306000",   // /
        "3C666E7666663C00",   // 0
        "1818381818187E00",   // 1
        "3C66060C30607E00",   // 2
        "3C66061C06663C00",   // 3
        "060E1E667F060600",   // 4
        "7E607C0606663C00",   // 5
        "3C66607C66663C00",   // 6
        "7E660C1818181800",   // 7
        "3C66663C66663C00",   // 8
        "3C66663E06663C00",   // 9
        "0000180000180000",   // :
        "0000180000181830",   // ;
        "0E18306030180E00",   // <
        "00007E007E000000",   // =
        "70180C060C187000",   // >
        "3C66060C18001800",   // ?
    };
    /** Digits 0-9, 16 rows each. */
    private static final String[] DIGITS = {
        "7CFEEEC6C6C6C6C6C6C6C6C6EEFE7C00",   // 0
        "18387878181818181818181818FEFE00",   // 1
        "7CFEC6C6C6060C183060C0C0C0FEFE00",   // 2
        "78FCCEC606060C78780C06C6CEFC7800",   // 3
        "040C1C1C3C6CCCCCFEFE0C0C0C0C0C00",   // 4
        "FEFEC0C0C0C0F8FC0C0606C6CCFC7000",   // 5
        "7CFEC6C6C0C0DCFEE6C6C6C6C6FE7C00",   // 6
        "FEFEC6C606060C0C1818303030303000",   // 7
        "7CFEC6C6C6C67C7CC6C6C6C6C6FE7C00",   // 8
        "7CFEC6C6C6C6C6FE7E0606C6C6FE7C00",   // 9
    };
    private static final String LIFE = "3C2418FF183C66C3";

    private final Bitmap[] letters = new Bitmap[64];
    private final Bitmap[] digits = new Bitmap[10];
    private final Bitmap life;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();

    PixelFont() {
        for (int code = 0; code < 64; code++) {
            byte[] p = new byte[9 * 16];
            for (int y = 0; y < 16; y++) {          // every row twice, strokes one pixel wider
                int bits = row(LETTERS[code], y / 2);
                bits = (bits << 1) | bits;
                for (int x = 0; x < 9; x++) p[y * 9 + x] = (byte) (bits >> (8 - x) & 1);
            }
            letters[code] = smooth(p, 9, 16);
        }
        for (int d = 0; d < 10; d++) digits[d] = smooth(pixels(DIGITS[d], 16), 8, 16);
        life = smooth(pixels(LIFE, 8), 8, 8);
    }

    private static int row(String hex, int y) {
        return Integer.parseInt(hex.substring(y * 2, y * 2 + 2), 16);
    }

    private static byte[] pixels(String hex, int h) {
        byte[] p = new byte[8 * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < 8; x++) p[y * 8 + x] = (byte) (row(hex, y) >> (7 - x) & 1);
        }
        return p;
    }

    /** Doubles a picture twice, rounding the steps (Scale2x). */
    private static Bitmap smooth(byte[] p, int w, int h) {
        for (int pass = 0; pass < 2; pass++) {
            byte[] out = new byte[w * h * 4];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    byte c = p[y * w + x];
                    byte up = y > 0 ? p[(y - 1) * w + x] : 0, down = y < h - 1 ? p[(y + 1) * w + x] : 0;
                    byte left = x > 0 ? p[y * w + x - 1] : 0, right = x < w - 1 ? p[y * w + x + 1] : 0;
                    int o = 4 * y * w + 2 * x;
                    out[o] = left == up && left != down && up != right ? up : c;
                    out[o + 1] = up == right && up != left && right != down ? right : c;
                    out[o + 2 * w] = down == left && down != right && left != up ? left : c;
                    out[o + 2 * w + 1] = right == down && right != up && down != left ? down : c;
                }
            }
            p = out;
            w *= 2;
            h *= 2;
        }
        int[] argb = new int[w * h];
        for (int i = 0; i < argb.length; i++) argb[i] = p[i] != 0 ? 0xFFFFFFFF : 0;
        return Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888).extractAlpha();
    }

    private void put(Canvas canvas, Bitmap glyph, float x, float y, float w, float h) {
        box.set(x, y, x + w, y + h);
        canvas.drawBitmap(glyph, null, box, paint);
    }

    static float width(String s, float u) {
        return (s.length() * 10 - 1) * u;
    }

    /** Text 16 units high, 10 units per character; y is its top. */
    void text(Canvas canvas, String s, float x, float y, float u, int colour) {
        paint.setColor(colour);
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toUpperCase(s.charAt(i));
            int code = c >= 'A' && c <= 'Z' ? c - 'A' + 1 : c >= 32 && c <= 63 ? c : 32;
            if (code != 32) put(canvas, letters[code], x + i * 10 * u, y, 9 * u, 16 * u);
        }
    }

    void centred(Canvas canvas, String s, float middle, float y, float u, int colour) {
        text(canvas, s, middle - width(s, u) / 2, y, u, colour);
    }

    /** The tall digits of the score line, 8 units per digit; returns the width. */
    float number(Canvas canvas, int value, float x, float y, float u, int colour) {
        paint.setColor(colour);
        String s = Integer.toString(value);
        for (int i = 0; i < s.length(); i++) {
            put(canvas, digits[s.charAt(i) - '0'], x + i * 8 * u, y, 8 * u, 16 * u);
        }
        return s.length() * 8 * u;
    }

    /** The little man who stands for a life. */
    void life(Canvas canvas, float x, float y, float u, int colour) {
        paint.setColor(colour);
        put(canvas, life, x, y, 8 * u, 8 * u);
    }
}