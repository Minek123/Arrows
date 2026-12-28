import com.minek.arrowexit.Board;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** PC test: builds many levels, checks them, solves them, draws a few. */
public class Check {
    static void check(boolean ok, int level, String what) {
        if (!ok) throw new AssertionError("level " + level + ": " + what);
    }

    static void test(int level, boolean print) {
        long t0 = System.nanoTime();
        Board b = new Board(level);
        long ms = (System.nanoTime() - t0) / 1000000;
        int[] seen = new int[b.w * b.h];
        int filled = 0, longest = 0;
        for (int a = 0; a < b.count; a++) {
            int[] c = b.cells[a];
            check(c.length >= 2, level, "short arrow");
            longest = Math.max(longest, c.length);
            for (int i = 0; i < c.length; i++) {
                check(seen[c[i]]++ == 0, level, "cell used twice");
                check(b.owner[c[i]] == a, level, "owner");
                filled++;
                if (i > 0) {
                    int dx = Math.abs(c[i] % b.w - c[i - 1] % b.w), dy = Math.abs(c[i] / b.w - c[i - 1] / b.w);
                    check(dx + dy == 1, level, "gap in arrow");
                }
            }
            check(b.neighbour(c[c.length - 2], b.dir[a]) == c[c.length - 1], level, "head direction");
        }
        for (int i = 0; i < seen.length; i++) check(seen[i] == 1 || b.owner[i] == -1, level, "stale owner");
        // Solve it the way a player would: take any free arrow until none is left.
        int free = 0;
        for (int a = 0; a < b.count; a++) if (b.blockedAfter(a) < 0) free++;
        int rounds = 0;
        while (b.left > 0) {
            int before = b.left;
            for (int a = b.count - 1; a >= 0; a--) if (!b.gone[a] && b.blockedAfter(a) < 0) b.remove(a);
            check(b.left < before, level, "cannot be solved");
            rounds++;
        }
        if (print) {
            // Play it again one random free arrow at a time and count the choices.
            Board p = new Board(level);
            java.util.Random rnd = new java.util.Random(1);
            int[] ok = new int[p.count];
            long sum = 0;
            int steps = 0, few = 0, one = 0, cellsSum = 0;
            while (p.left > 0) {
                int n = 0;
                for (int a = 0; a < p.count; a++) if (!p.gone[a] && p.blockedAfter(a) < 0) ok[n++] = a;
                sum += n;
                steps++;
                if (n <= 3) few++;
                if (n == 1) one++;
                p.remove(ok[rnd.nextInt(n)]);
            }
            // Lined up: heads pointing the same way, same row or column, up to 6 cells apart.
            int[] headDir = new int[b.w * b.h];
            java.util.Arrays.fill(headDir, -1);
            for (int a = 0; a < b.count; a++) headDir[b.cells[a][b.cells[a].length - 1]] = b.dir[a];
            int lined = 0, runs = 0;
            for (int a = 0; a < b.count; a++) {
                int c = b.cells[a][b.cells[a].length - 1];
                int hit = 0;
                for (int e = 0; e < 4; e++) {
                    int q = c;
                    for (int i = 0; i < 6 && (q = b.neighbour(q, e)) >= 0; i++) if (headDir[q] == b.dir[a]) hit++;
                }
                if (hit > 0) lined++;
                if (hit > 1) runs++;
            }
            System.out.println("             lined up heads: " + lined * 100 / b.count + "%, in runs of 3+: " + runs * 100 / b.count + "%");
            System.out.printf("             choices: average %.1f, only one %d%%, three or fewer %d%% of moves; average length %.1f%n",
                    (double) sum / steps, one * 100 / steps, few * 100 / steps, (double) filled / b.count);
            System.out.printf("level %5d  %3dx%-3d %-10s arrows %5d  cells %5d  longest %2d  free at start %3d  rounds %3d  %d ms%n",
                    level, b.w, b.h, b.shape, b.count, filled, longest, free, rounds, ms);
        }
    }

    static void draw(int level, File dir) throws Exception {
        Board b = new Board(level);
        int s = Math.max(6, 900 / b.h);
        BufferedImage img = new BufferedImage((b.w + 2) * s, (b.h + 2) * s, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.19f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int a = 0; a < b.count; a++) {
            int[] c = b.cells[a];
            int[] x = new int[c.length], y = new int[c.length];
            for (int i = 0; i < c.length; i++) {
                x[i] = (c[i] % b.w + 1) * s + s / 2;
                y[i] = (c[i] / b.w + 1) * s + s / 2;
            }
            g.drawPolyline(x, y, c.length);
            double dx = Board.DX[b.dir[a]], dy = Board.DY[b.dir[a]];
            double tx = x[c.length - 1] + dx * s * 0.45, ty = y[c.length - 1] + dy * s * 0.45;
            g.fillPolygon(new int[] {(int) tx, (int) (tx - s * (dx * 0.5 + dy * 0.32)), (int) (tx - s * (dx * 0.5 - dy * 0.32))},
                    new int[] {(int) ty, (int) (ty - s * (dy * 0.5 - dx * 0.32)), (int) (ty - s * (dy * 0.5 + dx * 0.32))}, 3);
        }
        ImageIO.write(img, "png", new File(dir, "level_" + level + ".png"));
    }

    public static void main(String[] args) throws Exception {
        for (int l = 1; l <= 2000; l++) test(l, l == 1 || l == 10 || l == 50 || l == 100 || l == 250 || l == 800);
        for (int l : new int[] {5000, 20000, 1000000}) test(l, true);
        System.out.println("levels 1..2000 and 3 huge ones: all valid and solvable");
        File dir = new File(args[0]);
        for (int l : new int[] {1, 2}) draw(l, dir);
    }
}
