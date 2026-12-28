package com.minek.arrowexit;

import java.util.Arrays;
import java.util.Random;

/**
 * One level. Plain Java (no Android), so it can be tested on a PC.
 *
 * A cell index is y * w + x. An arrow is a chain of neighbouring cells, stored
 * tail first, head last. The head points from the cell before it to the head.
 *
 * Why every board can be solved: arrows are first created in the order in which they
 * can be removed. A new head is only put where everything in front of it is
 * already filled by earlier arrows (or is outside the shape). Removing arrows
 * only frees cells, so no legal move can ever make the board unsolvable.
 */
public final class Board {
    /** Directions: up, right, down, left. */
    public static final int[] DX = {0, 1, 0, -1};
    public static final int[] DY = {-1, 0, 1, 0};

    public static final int GENERATOR = 6;     // change when boards change
    private static final int HEAD_START = 60;  // sets the size of the boards
    private static final double HUG = 8;       // see generate(), at the hardest

    /** Level 1 is the easiest; from this level on the lines are fully hard. */
    private static final int RAMP = 250;

    /** The early boards have this much less area (and so fewer lines). */
    private static final double EASIER = 0.33;

    // Line styles. Each level gets two of them, in different parts of the board.
    private static final int MIXED = 0;        // a bit of everything
    private static final int STRAIGHT = 1;     // long lines, few bends
    private static final int ZIGZAG = 2;       // many bends
    private static final int FLAT = 3;         // lines mostly go left and right
    private static final int TALL = 4;         // lines mostly go up and down
    private static final int COILS = 5;        // bends to the same side: hooks, spirals
    private static final int STAIRS = 6;       // bends left and right in turn
    private static final int STYLES = 7;

    public final int level, w, h;
    public final String shape;
    public int count;                 // number of arrows
    public int[][] cells;             // cells of each arrow, tail .. head
    public byte[] dir;                // direction of each head
    public final int[] owner;         // arrow in this cell, or -1
    public boolean[] gone;
    public int left;                  // arrows still on the board

    private static final String[] SHAPES = {
        "rectangle", "oval", "diamond", "cross", "frame", "triangle",
        "hexagon", "heart", "holes", "blob", "hourglass", "star"
    };

    public Board(int level) {
        this.level = level;
        // Mixed well, so that levels next to each other get unrelated numbers.
        Random r = new Random(mix(level * 0x9E3779B97F4A7C15L + 12345));
        int step = level + HEAD_START;           // how hard this level is
        int bw = (int) (1.44 * (6 + 2.3 * Math.sqrt(step - 1)));
        // The early boards are smaller: 65% at level 1, full size from RAMP.
        double grow = Math.min(1.0, (level - 1) / (double) RAMP);
        double area33 = 1 - EASIER * (1 - grow);  // the side is its square root
        bw = (int) (bw * (0.65 + 0.35 * grow) * Math.sqrt(area33));
        bw = Math.min(bw, 173);
        int bh = (int) (bw * (1.25 + 0.3 * r.nextDouble()));
        w = bw;
        h = bh;
        int s = takeTurns(level, SHAPES.length, 1);
        boolean[] free = mask(s, r);
        int area = 0;
        for (boolean b : free) if (b) area++;
        if (area < w * h / 4) {       // a shape that came out too thin
            s = 0;
            Arrays.fill(free, true);
        }
        shape = SHAPES[s];
        owner = new int[w * h];
        Arrays.fill(owner, -1);
        generate(free, r);
        gone = new boolean[count];
        left = count;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * A number 0 .. n-1 for this level. Every n levels use all of them once, in
     * a new order, and two levels next to each other never get the same one.
     */
    private static int takeTurns(int level, int n, int salt) {
        int block = (level - 1) / n;
        int[] order = order(block, n, salt);
        if (block > 0 && order[0] == order(block - 1, n, salt)[n - 1]) {
            int t = order[0];
            order[0] = order[1];
            order[1] = t;
        }
        return order[(level - 1) % n];
    }

    private static int[] order(int block, int n, int salt) {
        Random r = new Random(mix(block * 31L + salt));
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            int j = r.nextInt(i + 1);
            order[i] = order[j];
            order[j] = i;
        }
        return order;
    }

    /**
     * How much a style likes a step in direction e, when the last step went in
     * direction heading and the last bend was to the side "bend" (1 or 3).
     */
    private static double liking(int style, int e, int heading, int bend) {
        boolean straight = e == heading;
        int side = (e - heading + 4) % 4;      // 1 right, 3 left
        switch (style) {
            case STRAIGHT: return straight ? 0.93 : 0.07;
            case ZIGZAG:   return straight ? 0.2 : 0.8;
            case FLAT:     return DX[e] != 0 ? 0.92 : 0.08;
            case TALL:     return DY[e] != 0 ? 0.92 : 0.08;
            case COILS:    return straight ? 0.45 : side == bend ? 0.9 : 0.05;
            case STAIRS:   return straight ? 0.3 : side != bend ? 0.9 : 0.05;
            default:       return straight ? 0.55 : 0.45;
        }
    }

    /** Lines of this style are this many times longer than usual. */
    private static double stretch(int style) {
        switch (style) {
            case STRAIGHT: return 1.15;
            case COILS:    return 1.05;
            case ZIGZAG:   return 0.7;
            default:       return 0.8;
        }
    }

    private boolean[] mask(int s, Random r) {
        boolean[] m = new boolean[w * h];
        double[][] c = new double[9][3];
        for (double[] p : c) {
            p[0] = r.nextDouble() * 1.6 - 0.8;
            p[1] = r.nextDouble() * 1.6 - 0.8;
            p[2] = 0.14 + 0.2 * r.nextDouble();
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double u = (x + 0.5) / w * 2 - 1;
                double v = (y + 0.5) / h * 2 - 1;
                double au = Math.abs(u), av = Math.abs(v);
                boolean in = true;
                switch (s) {
                    case 1: in = u * u + v * v <= 1.05; break;
                    case 2: in = au + av <= 1.15; break;
                    case 3: in = au <= 0.45 || av <= 0.4; break;
                    case 4: in = au > 0.38 || av > 0.4; break;
                    case 5: in = au <= (v + 1) / 2 + 0.12; break;
                    case 6: in = au + av * 0.5 <= 1.05; break;
                    case 7: {
                        double hx = u * 1.2, hy = -v * 1.15 + 0.2;
                        double q = hx * hx + hy * hy - 1;
                        in = q * q * q - hx * hx * hy * hy * hy <= 0;
                        break;
                    }
                    case 8:
                        for (int i = 0; i < 6; i++) {
                            double dx = u - c[i][0], dy = v - c[i][1];
                            if (dx * dx + dy * dy < c[i][2] * c[i][2] * 0.5) in = false;
                        }
                        break;
                    case 9: {
                        double sum = Math.exp(-(u * u + v * v) / 0.18);
                        for (double[] p : c) {
                            double dx = u - p[0], dy = v - p[1];
                            sum += Math.exp(-(dx * dx + dy * dy) / (p[2] * p[2]));
                        }
                        in = sum > 0.55;
                        break;
                    }
                    case 10: in = au <= 0.25 + 0.8 * av; break;
                    case 11: {
                        double a = Math.atan2(v, u);
                        in = Math.hypot(u, v) <= 0.85 + 0.3 * Math.cos(5 * (a + Math.PI / 2));
                        break;
                    }
                    default: break;
                }
                m[y * w + x] = in;
            }
        }
        return m;
    }

    private void generate(boolean[] free, Random r) {
        int n = w * h;
        int step = level + HEAD_START;
        // 0 at level 1, 1 from level RAMP on.
        double hard = Math.min(1.0, (level - 1) / (double) RAMP);
        // Easy boards have short, fairly straight lines.
        int longest = 18 + Math.min(step / 8, 62);
        int maxLen = 10 + (int) ((longest - 10) * hard);
        // The main style of this level, and a second one in one part of the board.
        int main = takeTurns(level, STYLES, 2);
        int other = (main + 1 + r.nextInt(STYLES - 1)) % STYLES;
        double angle = r.nextDouble() * 2 * Math.PI;
        double ax = Math.cos(angle), ay = Math.sin(angle);
        double edge = r.nextDouble() * 0.6 - 0.1;  // where the second part begins
        double hug = 1 + (HUG - 1) * hard;

        int[][] arrows = new int[n / 2 + 1][];
        byte[] dirs = new byte[n / 2 + 1];
        int[] tailAt = new int[n];                 // arrow whose tail is here, or -1
        Arrays.fill(tailAt, -1);

        // For each direction and line: how far from that edge everything is filled.
        int[][] front = new int[4][];
        for (int d = 0; d < 4; d++) front[d] = new int[DX[d] == 0 ? w : h];
        // The newest arrow in the filled part of each line, or -1 if none.
        int[][] newest = new int[4][];
        for (int d = 0; d < 4; d++) {
            newest[d] = new int[front[d].length];
            Arrays.fill(newest[d], -1);
        }
        int[] candCell = new int[2 * (w + h)];
        byte[] headDir = new byte[n];               // direction of the head here, or -1
        Arrays.fill(headDir, (byte) -1);
        int[] candDir = new int[2 * (w + h)];
        int[] path = new int[maxLen * 2];
        int[] next = new int[4];
        double[] weight = new double[4];
        int made = 0;

        while (true) {
            int cands = 0;
            int stray = -1;                        // a free cell with no room for a head
            for (int d = 0; d < 4; d++) {
                for (int line = 0; line < front[d].length; line++) {
                    int len = DX[d] == 0 ? h : w;
                    int i = front[d][line];
                    int cell = -1;
                    while (i < len) {
                        cell = frontCell(d, line, i);
                        if (free[cell]) break;
                        newest[d][line] = Math.max(newest[d][line], owner[cell]);
                        i++;
                    }
                    front[d][line] = i;
                    if (i == len) continue;
                    if (i + 1 < len && free[frontCell(d, line, i + 1)]) {
                        candCell[cands] = cell;
                        candDir[cands] = d;
                        cands++;
                    } else {
                        stray = cell;
                    }
                }
            }
            if (cands == 0) {
                if (stray < 0) break;              // everything is filled
                // Nothing in front of any arrow ever contains a free cell, so
                // a neighbouring tail can safely grow into this one.
                int x = stray % w, y = stray / w;
                for (int d = 0; d < 4; d++) {
                    int nx = x + DX[d], ny = y + DY[d];
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                    int a = tailAt[ny * w + nx];
                    if (a < 0) continue;
                    int[] old = arrows[a];
                    int[] grown = new int[old.length + 1];
                    grown[0] = stray;
                    System.arraycopy(old, 0, grown, 1, old.length);
                    arrows[a] = grown;
                    tailAt[old[0]] = -1;
                    tailAt[stray] = a;
                    owner[stray] = a;
                    break;
                }
                free[stray] = false;               // used, or left as a small hole
                continue;
            }

            // First, do not line arrows up: a head should not be near another
            // one pointing the same way in its row or column, or the player
            // just taps along. Second, what makes a level hard: the way out of
            // the new arrow should be blocked by the arrow made just before it
            // (or a very recent one), giving long chains. Easy levels do that
            // only now and then, so many arrows are free to go.
            boolean chain = r.nextDouble() < hard;
            int pick = -1, top = Integer.MIN_VALUE, ties = 0;
            for (int i = 0; i < cands; i++) {
                int lined = linedUp(headDir, candCell[i], candDir[i]);
                int k = newest[candDir[i]][lineOf(candCell[i], candDir[i])];
                int score = -PENALTY * lined * lined;
                if (chain) {
                    score = k < 0 ? -1000000 : score - Math.max(0, made - k - RECENT);
                }
                if (score > top) {
                    top = score;
                    ties = 0;
                }
                if (score == top && r.nextInt(++ties) == 0) pick = i;
            }
            int d = candDir[pick];
            int head = candCell[pick];
            int neck = head - DX[d] - DY[d] * w;
            double u = (head % w + 0.5) / w * 2 - 1;
            double v = (head / w + 0.5) / h * 2 - 1;
            int style = u * ax + v * ay > edge ? other : main;
            int want = (int) (maxLen * stretch(style) * (0.35 + 0.65 * r.nextDouble()));
            want = Math.max(2, Math.min(want, path.length));
            int bend = r.nextBoolean() ? 1 : 3;
            path[0] = head;
            path[1] = neck;
            free[head] = false;
            free[neck] = false;
            int len = 2;
            int cur = neck;
            int heading = (d + 2) % 4;             // we walk from the head to the tail
            while (len < want) {
                double total = 0;
                int k = 0;
                for (int e = 0; e < 4; e++) {
                    int c = neighbour(cur, e);
                    if (c < 0 || !free[c]) continue;
                    int open = 0;
                    for (int f = 0; f < 4; f++) {
                        int q = neighbour(c, f);
                        if (q >= 0 && free[q]) open++;
                    }
                    double wt = liking(style, e, heading, bend) * (4 - open) * (4 - open);
                    // Cover cells that can be seen from an edge with a body, so
                    // that no head is left there with a free way out.
                    for (int f = 0; f < 4; f++) {
                        int l = lineOf(c, f);
                        if (newest[f][l] < 0 && frontCell(f, l, front[f][l]) == c) wt *= hug;
                    }
                    next[k] = e;
                    weight[k] = wt;
                    total += wt;
                    k++;
                }
                if (k == 0) break;
                double t = r.nextDouble() * total;
                int j = 0;
                while (j < k - 1 && t >= weight[j]) t -= weight[j++];
                if (next[j] != heading) bend = (next[j] - heading + 4) % 4;
                heading = next[j];
                cur = neighbour(cur, heading);
                free[cur] = false;
                path[len++] = cur;
            }
            int[] a = new int[len];
            for (int i = 0; i < len; i++) {
                a[i] = path[len - 1 - i];
                owner[a[i]] = made;
            }
            arrows[made] = a;
            dirs[made] = (byte) d;
            headDir[head] = (byte) d;
            tailAt[a[0]] = made;
            made++;
        }
        count = made;
        cells = Arrays.copyOf(arrows, made);
        dir = Arrays.copyOf(dirs, made);
        turnAround(headDir);
    }

    /**
     * Breaks up rows of heads that point the same way. An arrow that is lined
     * up may be turned around (head at the other end) or cut shorter by up to
     * three cells. A change is kept only if it lines up less, the new head is
     * still blocked, and the board can still be solved.
     */
    private void turnAround(byte[] headDir) {
        for (int pass = 0; pass < 4; pass++) {
            for (int a = 0; a < count; a++) {
                int[] old = cells[a];
                int head = old[old.length - 1];
                int now = linedUp(headDir, head, dir[a]);
                if (now == 0) continue;
                byte oldDir = dir[a];
                headDir[head] = -1;
                boolean changed = false;
                for (int v = 1; v < 8 && !changed; v++) {
                    boolean turned = (v & 1) != 0;
                    int len = old.length - v / 2;
                    if (len < 2) continue;
                    int[] next = new int[len];
                    for (int i = 0; i < len; i++) next[i] = old[turned ? old.length - 1 - i : i];
                    int step = next[len - 1] - next[len - 2];
                    byte d = (byte) (step == -w ? 0 : step == w ? 2 : step == 1 ? 1 : 3);
                    if (linedUp(headDir, next[len - 1], d) >= now) continue;
                    for (int c : old) owner[c] = -1;
                    for (int c : next) owner[c] = a;
                    cells[a] = next;
                    dir[a] = d;
                    if (goodWayOut(a)) {
                        headDir[next[len - 1]] = d;
                        changed = true;
                    } else {
                        for (int c : old) owner[c] = a;
                        cells[a] = old;
                        dir[a] = oldDir;
                    }
                }
                if (!changed) headDir[head] = oldDir;
            }
        }
    }

    /**
     * True if the way out of arrow a is blocked, and only by arrows made before
     * it. Then the order in which the arrows were made still solves the board.
     */
    private boolean goodWayOut(int a) {
        int c = cells[a][cells[a].length - 1];
        boolean blocked = false;
        while ((c = neighbour(c, dir[a])) >= 0) {
            if (owner[c] >= a) return false;
            if (owner[c] >= 0) blocked = true;
        }
        return blocked;
    }

    /** The i-th cell of a line, counted from the edge that direction d points to. */
    private int frontCell(int d, int line, int i) {
        switch (d) {
            case 0: return i * w + line;
            case 1: return line * w + (w - 1 - i);
            case 2: return (h - 1 - i) * w + line;
            default: return line * w + i;
        }
    }

    private static final int APART = 4;         // cells
    private static final int PENALTY = 10;      // lining up, counted as arrow age
    private static final int RECENT = 1;        // this new is new enough for a chain

    /** Heads near this one, in its row or column, that point the same way. */
    private int linedUp(byte[] headDir, int cell, int d) {
        int found = 0;
        for (int e = 0; e < 4; e++) {
            int c = cell;
            for (int i = 0; i < APART && (c = neighbour(c, e)) >= 0; i++) {
                if (headDir[c] == d) found++;
            }
        }
        return found;
    }

    private int lineOf(int cell, int d) {
        return DX[d] == 0 ? cell % w : cell / w;
    }

    public int neighbour(int cell, int d) {
        int x = cell % w + DX[d], y = cell / w + DY[d];
        return x < 0 || y < 0 || x >= w || y >= h ? -1 : y * w + x;
    }

    /** Free cells between the head and the first arrow in the way, or -1 if the way out is clear. */
    public int blockedAfter(int a) {
        int c = cells[a][cells[a].length - 1];
        int steps = 0;
        while ((c = neighbour(c, dir[a])) >= 0) {
            if (owner[c] >= 0) return steps;
            steps++;
        }
        return -1;
    }

    /** Cells from the head to the edge of the grid. */
    public int toEdge(int a) {
        int c = cells[a][cells[a].length - 1];
        switch (dir[a]) {
            case 0: return c / w;
            case 1: return w - 1 - c % w;
            case 2: return h - 1 - c / w;
            default: return c % w;
        }
    }

    public void remove(int a) {
        if (gone[a]) return;
        gone[a] = true;
        left--;
        for (int c : cells[a]) owner[c] = -1;
    }
}
