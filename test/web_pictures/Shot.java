import com.minek.arrowexit.Board;
import android.graphics.Canvas;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the game screen on the PC, laid out like GameView, at half phone size. */
public class Shot {
    static final int W = 1080, H = 2200;
    static final float D = 2.625f, BAR = 92 * D, U = Math.min(D, W / 400f);
    static final Color INK = new Color(0x23252B), PINK = new Color(0xFF4FA3), BLUE = new Color(0x1565FF);
    static final String[] BUTTONS = {"Whole Board", "Restart", "Set Level", "Hint"};

    static Graphics2D g;
    static Object font;
    static float scale, ox, oy;

    /** PixelFont is package private, so it is called by reflection. */
    static Object call(String name, Object... a) throws Exception {
        for (java.lang.reflect.Method m : font.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                m.setAccessible(true);
                return m.invoke(font, a);
            }
        }
        throw new Exception(name);
    }

    static float width(String s, float u) {
        return (s.length() * 10 - 1) * u;
    }

    static void rect(int colour, float x1, float y1, float x2, float y2) {
        g.setColor(new Color(colour));
        g.fill(new Rectangle2D.Float(x1, y1, x2 - x1, y2 - y1));
    }

    static void stripes(float y) {
        int[] c = {0xD04848, 0xFFD020, 0x6A5AE0};
        for (int i = 0; i < 3; i++) rect(c[i], 0, y + i * 1.5f * D, W, y + (i + 1) * 1.5f * D);
    }

    /** One arrow, moved d cells forward along its own track. */
    static void arrow(Board b, int a, float d, Color colour) {
        int[] c = b.cells[a];
        int n = c.length, way = b.dir[a], w = b.w;
        float dx = Board.DX[way], dy = Board.DY[way];
        Path2D.Float path = new Path2D.Float();
        float s = d, to = n - 1 + d, px = 0, py = 0;
        boolean first = true;
        while (true) {
            float x, y;
            if (s >= n - 1) {
                x = c[n - 1] % w + 0.5f + dx * (s - (n - 1));
                y = c[n - 1] / w + 0.5f + dy * (s - (n - 1));
            } else {
                int i = (int) s;
                float f = s - i;
                x = c[i] % w + 0.5f + f * (c[i + 1] % w - c[i] % w);
                y = c[i] / w + 0.5f + f * (c[i + 1] / w - c[i] / w);
            }
            px = ox + x * scale;
            py = oy + y * scale;
            if (first) path.moveTo(px, py); else path.lineTo(px, py);
            first = false;
            if (s >= to) break;
            s = s >= n - 1 ? to : Math.min(to, (float) Math.floor(s) + 1);
        }
        g.setColor(colour);
        g.setStroke(new BasicStroke(Math.max(1f, scale * 0.19f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
        float len = 0.55f * scale, half = 0.34f * scale, back = 0.18f * scale;
        float bx = px - dx * back, by = py - dy * back;
        Path2D.Float tip = new Path2D.Float();
        tip.moveTo(bx + dx * len, by + dy * len);
        tip.lineTo(bx - dy * half, by + dx * half);
        tip.lineTo(bx + dy * half, by - dx * half);
        tip.closePath();
        g.fill(tip);
    }

    static void shot(Board b, boolean whole, int blue, int pink, int lost, File out) throws Exception {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Canvas canvas = new Canvas(g);
        rect(0xF7F5EF, 0, 0, W, H);

        float vw = W, vh = H - BAR;
        scale = Math.min(Math.min(vw / (b.w + 1), vh / (b.h + 1)), 19.9f * D);
        if (!whole) scale = Math.max(scale, 10.4f * D);
        ox = (vw - b.w * scale) / 2;
        oy = BAR + (vh - b.h * scale) / 2;

        // Dotted grid.
        float step = scale / 4;
        while (step < 2.3f * D) step *= 2;
        float r = 1.3f * D / 2;
        float x0 = ((ox + scale / 2) % scale + scale) % scale;
        float y0 = ((oy + scale / 2) % scale + scale) % scale;
        g.setColor(new Color(0xD2CCBC));
        for (float x = x0; x < W; x += scale) {
            for (float y = y0 - scale; y < H; y += step) {
                g.fill(new Rectangle2D.Float(x - r, y - r, 2 * r, 2 * r));
            }
        }
        for (float y = y0; y < H; y += scale) {
            for (float x = x0 - scale; x < W; x += step) {
                g.fill(new Rectangle2D.Float(x - r, y - r, 2 * r, 2 * r));
            }
        }
        for (int a = 0; a < b.count; a++) {
            if (!b.gone[a] && a != blue) arrow(b, a, 0, a == pink ? PINK : INK);
        }
        if (blue >= 0) arrow(b, blue, 3, BLUE);

        // The top bar.
        rect(0x232327, 0, 0, W, BAR);
        stripes(50 * D);
        stripes(BAR - 4.5f * D);
        float text = 1.1f * U, top = 9 * D;
        float x = 10 * U;
        x += (Float) call("number", canvas, b.left, x, top, 2.1f * U, 0xFFFFFFFF);
        call("text", canvas, "Left", x + 5 * U, top + 2.1f * U * 16 - 16 * text, text, 0xFFA0A0A0);
        call("centred", canvas, "Lives", W / 2f, top - 3 * D, text, 0xFFA0A0A0);
        for (int i = 0; i < 3; i++) {
            call("life", canvas, W / 2f + (i - 1.5f) * 20 * U + 2 * U, top + 18 * D, 2 * U,
                    i < 3 - lost ? 0xFFFFD020 : 0xFF55555E);
        }
        String level = "Level " + b.level;
        call("text", canvas, level, W - 10 * U - width(level, text), top - 3 * D, text, 0xFFFFFFFF);
        call("text", canvas, b.shape, W - 10 * U - width(b.shape, text), top + 16 * D, text, 0xFFFFD020);

        float bu = 1.1f * Math.min(D, W / 400f), all = 0;
        for (String s : BUTTONS) all += width(s, bu);
        float space = (W - all) / BUTTONS.length, left = 0;
        for (int i = 0; i < BUTTONS.length; i++) {
            float wide = width(BUTTONS[i], bu) + space;
            call("centred", canvas, BUTTONS[i], left + wide / 2, 62 * D, bu, 0xFF80C0FF);
            if (i > 0) rect(0x55555E, left - D, 59 * D, left + D, BAR - 7 * D);
            left += wide;
        }

        BufferedImage half = new BufferedImage(W / 2, H / 2, BufferedImage.TYPE_INT_RGB);
        half.createGraphics().drawImage(img.getScaledInstance(W / 2, H / 2, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        ImageIO.write(half, "png", out);
        System.out.println(out.getName() + ": level " + b.level + " " + b.shape + " " + b.w + "x" + b.h
                + ", " + b.count + " lines, " + b.left + " left");
    }

    public static void main(String[] args) throws Exception {
        java.lang.reflect.Constructor<?> make =
                Class.forName("com.minek.arrowexit.PixelFont").getDeclaredConstructor();
        make.setAccessible(true);
        font = make.newInstance();
        File dir = new File(args[0]);

        shot(new Board(1), false, -1, -1, 0, new File(dir, "game_start.png"));

        // Level 10, partly played.
        Board b = new Board(10);
        java.util.Random rnd = new java.util.Random(3);
        int target = b.count * 2 / 3;
        while (b.left > target) {
            int a = rnd.nextInt(b.count);
            if (!b.gone[a] && b.blockedAfter(a) < 0) b.remove(a);
        }
        int blue = -1, pink = -1;
        for (int a = 0; a < b.count; a++) {
            if (b.gone[a] || b.cells[a].length < 6) continue;
            if (b.blockedAfter(a) < 0) blue = a;
            else if (pink < 0 || b.cells[a].length > b.cells[pink].length) pink = a;
        }
        int sliding = blue;
        if (sliding >= 0) b.remove(sliding);
        // The removed one is still drawn, on its way out.
        shot(b, false, sliding, pink, 1, new File(dir, "game_playing.png"));

        shot(new Board(800), true, -1, -1, 0, new File(dir, "game_level_800.png"));
    }
}