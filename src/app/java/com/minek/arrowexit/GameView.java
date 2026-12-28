package com.minek.arrowexit;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Base64;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.OverScroller;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * Draws the board and handles touch. Nothing is allocated per frame, and there
 * are no bitmaps, so memory use depends only on the size of the board.
 */
public final class GameView extends View {
    private static final int GRID = 0xFFD2CCBC;
    private static final int PAPER = 0xFFF7F5EF, INK = 0xFF23252B, BAR = 0xFF232327;
    private static final int PINK = 0xFFFF4FA3;       // an arrow already paid for with a life
    private static final int BLUE = 0xFF1565FF, BLUE_LIGHT = 0xFF8AB8FF;
    private static final int RED = 0xFFE5242A;

    /** An arrow that is moving. */
    private static final class Slide {
        int arrow;
        boolean blocked;
        float distance;          // cells to travel
        long start;
    }

    private static final int LIVES = 3;          // every level starts with these
    private static final int BUZZ_MS = 25;       // length of the vibration
    private static final float MAX_CELL = 19.9f;   // dp; closer zoom makes it too easy

    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A0, YELLOW = 0xFFFFD020;
    private static final int LIGHT_BLUE = 0xFF80C0FF, LOST = 0xFF55555E;
    private static final int[] STRIPES = {0xFFD04848, 0xFFFFD020, 0xFF6A5AE0};
    private static final int GREEN = 0xFF00A04A, GREEN_LIGHT = 0xFF7CE08F;    // hint
    private static final String[] BUTTONS = {"Whole Board", "Restart", "Set Level", "Hint"};

    private final PixelFont font = new PixelFont();
    private final float density;
    private final SharedPreferences prefs;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint fill = new Paint();
    private final Paint tip = new Paint(Paint.ANTI_ALIAS_FLAG);   // solid arrowheads
    private final Path tips = new Path();
    private final ArrayList<Slide> slides = new ArrayList<>();
    private final GestureDetector gestures;
    private final ScaleGestureDetector pinch;
    private final OverScroller scroller;

    private Board board;
    private boolean[] moving;            // arrows that have a Slide
    private boolean[] marked;            // arrows that already cost a life
    private float[] buf = new float[0];  // line segments, x1 y1 x2 y2
    private int used;
    private int mistakes;                // lives lost on this board (of LIVES)
    private int loading;                 // number of the newest load
    private int hint = -1;               // arrow the Hint button points at
    private long hintUntil;

    private float scale = 40, ox, oy;    // pixels per cell; screen position of cell 0,0
    private float minScale = 4, maxScale = 200;
    private boolean fitted;

    public GameView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        scroller = new OverScroller(context);
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                scroller.forceFinished(true);
                return true;
            }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                tap(e.getX(), e.getY());
                return true;
            }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                ox -= dx;
                oy -= dy;
                clamp();
                invalidate();
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                scroller.fling((int) ox, (int) oy, (int) vx, (int) vy,
                        -1000000, 1000000, -1000000, 1000000);
                invalidate();
                return true;
            }
        });
        gestures.setIsLongpressEnabled(false);
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoom(d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        load(prefs.getInt("level", 1), true);
    }

    // ---------------------------------------------------------------- levels

    private void load(final int level, final boolean restore) {
        final int job = ++loading;
        board = null;
        hint = -1;
        slides.clear();
        scroller.forceFinished(true);
        invalidate();
        new Thread(new Runnable() {
            @Override public void run() {
                final Board b = new Board(level);
                post(new Runnable() {
                    @Override public void run() {
                        if (job == loading) start(b, restore);
                    }
                });
            }
        }).start();
    }

    private void start(Board b, boolean restore) {
        board = b;
        moving = new boolean[b.count];
        marked = new boolean[b.count];
        int segments = 0;
        for (int[] c : b.cells) segments += c.length + 2;
        buf = new float[segments * 4];
        mistakes = 0;
        if (restore && prefs.getInt("gen", 1) == Board.GENERATOR
                && prefs.getInt("savedLevel", 0) == b.level
                && prefs.getInt("savedCount", 0) == b.count) {
            mistakes = prefs.getInt("mistakes", 0);
            byte[] bits = Base64.decode(prefs.getString("removed", ""), Base64.DEFAULT);
            for (int a = 0; a < b.count && a / 8 < bits.length; a++) {
                if ((bits[a / 8] & (1 << (a % 8))) != 0) b.remove(a);
            }
            bits = Base64.decode(prefs.getString("marked", ""), Base64.DEFAULT);
            for (int a = 0; a < b.count && a / 8 < bits.length; a++) {
                marked[a] = (bits[a / 8] & (1 << (a % 8))) != 0;
            }
        }
        fitted = false;
        releaseFreed();
        save();
        invalidate();
    }

    void save() {
        if (board == null) return;
        byte[] bits = new byte[(board.count + 7) / 8];
        byte[] pink = new byte[bits.length];
        for (int a = 0; a < board.count; a++) {
            if (board.gone[a]) bits[a / 8] |= (byte) (1 << (a % 8));
            if (marked[a]) pink[a / 8] |= (byte) (1 << (a % 8));
        }
        prefs.edit()
                .putInt("level", board.left == 0 ? board.level + 1 : board.level)
                .putInt("gen", Board.GENERATOR)
                .putInt("savedLevel", board.level)
                .putInt("savedCount", board.count)
                .putInt("mistakes", mistakes)
                .putString("removed", Base64.encodeToString(bits, Base64.NO_WRAP))
                .putString("marked", Base64.encodeToString(pink, Base64.NO_WRAP))
                .apply();
    }

    // ---------------------------------------------------------------- view

    private float barHeight() {
        return 92 * density;
    }

    /**
     * Shows the whole board. With playable = true, a big board is instead
     * shown from its middle, with lines large enough to tap.
     */
    private void fit(boolean playable) {
        if (board == null || getWidth() == 0) return;
        float vw = getWidth(), vh = getHeight() - barHeight();
        float all = Math.min(vw / (board.w + 1), vh / (board.h + 1));
        minScale = all * 0.8f;
        maxScale = Math.max(MAX_CELL * density, minScale);
        scale = Math.min(all, MAX_CELL * density);
        if (playable) scale = Math.max(scale, 10.4f * density);
        ox = (vw - board.w * scale) / 2;
        oy = barHeight() + (vh - board.h * scale) / 2;
        fitted = true;
    }

    private void zoom(float factor, float fx, float fy) {
        float s = Math.max(minScale, Math.min(maxScale, scale * factor));
        ox = fx - (fx - ox) * s / scale;
        oy = fy - (fy - oy) * s / scale;
        scale = s;
        clamp();
        invalidate();
    }

    /** Keeps at least part of the board near the middle of the screen. */
    private void clamp() {
        if (board == null) return;
        float mx = getWidth() / 2f, my = (getHeight() + barHeight()) / 2f;
        ox = Math.max(mx - board.w * scale, Math.min(mx, ox));
        oy = Math.max(my - board.h * scale, Math.min(my, oy));
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        fitted = false;
    }

    // ---------------------------------------------------------------- touch

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        gestures.onTouchEvent(e);
        return true;
    }

    private void tap(float x, float y) {
        if (y < barHeight()) {
            if (y > 55 * density) button(buttonAt(x));
            return;
        }
        if (board == null) return;
        if (board.left == 0) {
            if (slides.isEmpty()) load(board.level + 1, false);
            return;
        }
        if (mistakes >= LIVES) {             // dead: the same level from the start
            if (slides.isEmpty()) load(board.level, false);
            return;
        }
        // Lines too small to hit for sure: zoom in instead of guessing.
        if (scale < 7 * density) {
            zoom(12.5f * density / scale, x, y);
            return;
        }
        float cx = (x - ox) / scale, cy = (y - oy) / scale;
        int best = -1;
        float bestD = 0.8f * 0.8f;
        for (int gy = (int) Math.floor(cy) - 1; gy <= (int) Math.floor(cy) + 1; gy++) {
            for (int gx = (int) Math.floor(cx) - 1; gx <= (int) Math.floor(cx) + 1; gx++) {
                if (gx < 0 || gy < 0 || gx >= board.w || gy >= board.h) continue;
                int a = board.owner[gy * board.w + gx];
                if (a < 0 || moving[a]) continue;
                float dx = gx + 0.5f - cx, dy = gy + 0.5f - cy;
                if (dx * dx + dy * dy < bestD) {
                    bestD = dx * dx + dy * dy;
                    best = a;
                }
            }
        }
        // Wait for a wrong arrow to come back before taking the next tap.
        if (best >= 0 && !bouncing()) {
            buzz();
            push(best);
        }
    }

    private void buzz() {
        Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) v.vibrate(VibrationEffect.createOneShot(BUZZ_MS, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    private void push(int a) {
        Slide s = new Slide();
        s.arrow = a;
        s.start = SystemClock.uptimeMillis();
        int gap = board.blockedAfter(a);
        s.blocked = gap >= 0;
        if (s.blocked) {
            s.distance = gap + 0.35f;
            if (!marked[a]) {                // the same wrong arrow costs only once
                marked[a] = true;
                mistakes++;
            }
        } else {
            s.distance = board.toEdge(a) + board.cells[a].length + 1;
        }
        moving[a] = true;
        slides.add(s);
        if (a == hint) hint = -1;
        // A free arrow leaves the logic at once, so the next tap needs no waiting.
        if (!s.blocked) {
            board.remove(a);
            releaseFreed();
        }
        save();
        invalidate();
    }

    /** True while a wrong arrow is still on its way there and back. */
    private boolean bouncing() {
        for (Slide s : slides) {
            if (s.blocked) return true;
        }
        return false;
    }

    /** A pink arrow whose way has become clear leaves by itself. */
    private void releaseFreed() {
        if (mistakes >= LIVES) return;
        for (int a = 0; a < board.count; a++) {
            if (marked[a] && !board.gone[a] && !moving[a] && board.blockedAfter(a) < 0) {
                push(a);              // this calls back here for the next one
                return;
            }
        }
    }

    // ---------------------------------------------------------------- hint

    /** Blinks an arrow that can leave now: the one nearest the screen middle. */
    private void showHint() {
        if (board.left == 0 || mistakes >= LIVES) return;
        float cx = (getWidth() / 2f - ox) / scale;
        float cy = ((getHeight() + barHeight()) / 2f - oy) / scale;
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int a = 0; a < board.count; a++) {
            if (board.gone[a] || moving[a] || board.blockedAfter(a) >= 0) continue;
            int head = board.cells[a][board.cells[a].length - 1];
            float dx = head % board.w + 0.5f - cx, dy = head / board.w + 0.5f - cy;
            if (dx * dx + dy * dy < bestD) {
                bestD = dx * dx + dy * dy;
                best = a;
            }
        }
        if (best < 0) return;
        hint = best;
        hintUntil = SystemClock.uptimeMillis() + 3000;
        // If its head is off the screen, move the board to it.
        int head = board.cells[best][board.cells[best].length - 1];
        float x = ox + (head % board.w + 0.5f) * scale;
        float y = oy + (head / board.w + 0.5f) * scale;
        float edge = 30 * density;
        if (x < edge || x > getWidth() - edge || y < barHeight() + edge || y > getHeight() - edge) {
            scroller.forceFinished(true);
            ox += getWidth() / 2f - x;
            oy += (getHeight() + barHeight()) / 2f - y;
            clamp();
        }
        invalidate();
    }

    /** Width of the words on a button, on the screen. */
    private float textUnit() {
        return 1.1f * Math.min(density, getWidth() / 400f);
    }

    /** Left edge of button i; buttonLeft(BUTTONS.length) is the right edge. */
    private float buttonLeft(int i) {
        float u = textUnit(), all = 0, before = 0;
        for (int k = 0; k < BUTTONS.length; k++) {
            float width = PixelFont.width(BUTTONS[k], u);
            all += width;
            if (k < i) before += width;
        }
        float space = (getWidth() - all) / BUTTONS.length;   // shared out evenly
        return before + i * space;
    }

    private int buttonAt(float x) {
        int i = 0;
        while (i < BUTTONS.length - 1 && x >= buttonLeft(i + 1)) i++;
        return i;
    }

    private void button(int which) {
        if (board == null) return;
        if (which == 3) {
            showHint();
        } else if (which == 0) {
            fit(false);
            invalidate();
        } else if (which == 1) {
            new AlertDialog.Builder(getContext())
                    .setMessage("Start level " + board.level + " again?")
                    .setPositiveButton("Restart", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int i) {
                            load(board == null ? 1 : board.level, false);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            chooseLevel();
        }
    }

    /** Level picker: drag the slider; the two buttons step by one. */
    private void chooseLevel() {
        Context c = getContext();
        final int max = Math.max(2000, board.level);
        final TextView number = new TextView(c);
        number.setTextSize(34);
        number.setGravity(Gravity.CENTER);
        final SeekBar bar = new SeekBar(c);
        bar.setMax(max - 1);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                number.setText(String.valueOf(value + 1));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
            }
            @Override public void onStopTrackingTouch(SeekBar s) {
            }
        });
        bar.setProgress(board.level - 1);
        number.setText(String.valueOf(board.level));

        LinearLayout steps = new LinearLayout(c);
        steps.setGravity(Gravity.CENTER);
        for (final int by : new int[] {-1, 1}) {
            Button button = new Button(c);
            button.setText(by < 0 ? "- 1" : "+ 1");
            button.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    bar.setProgress(bar.getProgress() + by);
                }
            });
            steps.addView(button);
        }

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(number);
        box.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (56 * density)));
        box.addView(steps);
        new AlertDialog.Builder(c)
                .setTitle("Set Level")
                .setView(box)
                .setPositiveButton("Go", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        load(bar.getProgress() + 1, false);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- drawing

    private void segment(float x1, float y1, float x2, float y2) {
        if (used + 4 > buf.length) return;
        buf[used++] = ox + x1 * scale;
        buf[used++] = oy + y1 * scale;
        buf[used++] = ox + x2 * scale;
        buf[used++] = oy + y2 * scale;
    }

    /** Adds one arrow to the buffer, moved d cells forward along its own track. */
    private void addArrow(int a, float d) {
        int[] c = board.cells[a];
        int n = c.length, way = board.dir[a], w = board.w;
        float dx = Board.DX[way], dy = Board.DY[way];
        float hx = c[n - 1] % w + 0.5f, hy = c[n - 1] / w + 0.5f;
        float px = 0, py = 0;
        float from = d, to = n - 1 + d;
        // Points of the track: the cells of the arrow, then straight ahead.
        float s = from;
        boolean first = true;
        while (true) {
            float x, y;
            if (s >= n - 1) {
                x = hx + dx * (s - (n - 1));
                y = hy + dy * (s - (n - 1));
            } else {
                int i = (int) s;
                float f = s - i;
                x = c[i] % w + 0.5f + f * (c[i + 1] % w - c[i] % w);
                y = c[i] / w + 0.5f + f * (c[i + 1] / w - c[i] / w);
            }
            if (!first) segment(px, py, x, y);
            first = false;
            px = x;
            py = y;
            if (s >= to) break;
            // Past the head the track is straight, so jump to the end.
            s = s >= n - 1 ? to : Math.min(to, (float) Math.floor(s) + 1);
        }
        // A solid triangle on the head end; drawn by drawArrows().
        float bx = ox + px * scale, by = oy + py * scale;
        float len = 0.55f * scale, half = 0.34f * scale;
        // Set back, so that the point stays inside its own square.
        float back = 0.18f * scale;
        bx -= dx * back;
        by -= dy * back;
        tips.moveTo(bx + dx * len, by + dy * len);
        tips.lineTo(bx - dy * half, by + dx * half);
        tips.lineTo(bx + dy * half, by - dx * half);
        tips.close();
    }

    /** Draws everything addArrow() has collected, in one colour. */
    private void drawArrows(Canvas canvas, int colour) {
        line.setColor(colour);
        tip.setColor(colour);
        canvas.drawLines(buf, 0, used, line);
        canvas.drawPath(tips, tip);
        used = 0;
        tips.rewind();
    }

    private final float[] dots = new float[4096];

    /** Light dotted grid through the cell centres, where the lines run. */
    private void drawGrid(Canvas canvas) {
        float step = scale / 4;
        while (step < 2.3f * density) step *= 2;      // fewer dots when zoomed far out
        line.setColor(GRID);
        line.setStrokeWidth(1.3f * density);
        float top = barHeight(), right = getWidth(), bottom = getHeight();
        // Start positions that move together with the board.
        float x0 = ((ox + scale / 2) % scale + scale) % scale;
        float y0 = ((oy + scale / 2) % scale + scale) % scale;
        int n = 0;
        for (float x = x0; x < right; x += scale) {                      // vertical lines
            for (float y = y0 - scale; y < bottom; y += step) {
                if (y < top) continue;
                dots[n++] = x;
                dots[n++] = y;
                if (n == dots.length) {
                    canvas.drawPoints(dots, 0, n, line);
                    n = 0;
                }
            }
        }
        for (float y = y0; y < bottom; y += scale) {                     // horizontal lines
            if (y < top) continue;
            for (float x = x0 - scale; x < right; x += step) {
                dots[n++] = x;
                dots[n++] = y;
                if (n == dots.length) {
                    canvas.drawPoints(dots, 0, n, line);
                    n = 0;
                }
            }
        }
        canvas.drawPoints(dots, 0, n, line);
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(PAPER);
        boolean again = false;
        if (board != null) {
            if (!fitted) fit(true);
            if (scroller.computeScrollOffset()) {
                ox = scroller.getCurrX();
                oy = scroller.getCurrY();
                clamp();
                again = true;
            }
            drawGrid(canvas);
            line.setStrokeWidth(Math.max(1f, scale * 0.19f));

            // Arrows that stand still and are on the screen.
            int x0 = Math.max(0, (int) Math.floor(-ox / scale) - 1);
            int y0 = Math.max(0, (int) Math.floor((barHeight() - oy) / scale) - 1);
            int x1 = Math.min(board.w - 1, (int) ((getWidth() - ox) / scale) + 1);
            int y1 = Math.min(board.h - 1, (int) ((getHeight() - oy) / scale) + 1);
            used = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int a = 0; a < board.count; a++) {
                    if (board.gone[a] || moving[a] || marked[a] != (pass == 1)) continue;
                    for (int c : board.cells[a]) {
                        int x = c % board.w, y = c / board.w;
                        if (x >= x0 && x <= x1 && y >= y0 && y <= y1) {
                            addArrow(a, 0);
                            break;
                        }
                    }
                }
                drawArrows(canvas, pass == 1 ? PINK : INK);
            }

            // Moving arrows: blue while leaving, red when something is in the way.
            long now = SystemClock.uptimeMillis();
            boolean finished = false;
            for (int i = slides.size() - 1; i >= 0; i--) {
                Slide s = slides.get(i);
                float t = Math.max(0, now - s.start) / 1000f;
                boolean light = ((now - s.start) / 90) % 2 == 1;
                float d;
                boolean done;
                int colour;
                if (s.blocked) {
                    float there = Math.min(0.35f, 0.08f + s.distance / 40f);
                    float wait = 0.45f;
                    if (t < there) d = s.distance * t / there;
                    else if (t < there + wait) d = s.distance;
                    else d = s.distance * Math.max(0, 1 - (t - there - wait) / there);
                    done = t >= 2 * there + wait;
                    colour = RED;              // solid from the first moment
                } else {
                    float speed = Math.max(22f, s.distance / 1.1f);
                    d = speed * t * (0.5f + Math.min(0.5f, t * 2));
                    done = d >= s.distance;
                    colour = light ? BLUE_LIGHT : BLUE;
                }
                if (done) {
                    moving[s.arrow] = false;
                    slides.remove(i);
                    finished = true;
                    again = true;
                } else {
                    float width = line.getStrokeWidth();
                    if (s.blocked) line.setStrokeWidth(width * 1.5f);
                    used = 0;
                    addArrow(s.arrow, d);
                    drawArrows(canvas, colour);
                    line.setStrokeWidth(width);
                    again = true;
                }
            }
            if (finished) releaseFreed();

            // The hint: blinks green for three seconds.
            if (hint >= 0) {
                if (now >= hintUntil || board.gone[hint]) {
                    hint = -1;
                } else {
                    float width = line.getStrokeWidth();
                    line.setStrokeWidth(Math.max(3 * density, width * 1.6f));
                    used = 0;
                    addArrow(hint, 0);
                    drawArrows(canvas, (now / 180) % 2 == 0 ? GREEN : GREEN_LIGHT);
                    line.setStrokeWidth(width);
                }
                again = true;
            }
        }
        drawBar(canvas);
        if (again) postInvalidateOnAnimation();
    }

    /** Three thin colour lines across the screen. */
    private void stripes(Canvas canvas, float y, float u) {
        for (int i = 0; i < STRIPES.length; i++) {
            fill.setColor(STRIPES[i]);
            canvas.drawRect(0, y + i * 1.5f * u, getWidth(), y + (i + 1) * 1.5f * u, fill);
        }
    }

    /** The top of the screen, laid out like the score line of the Amidar game. */
    private void drawBar(Canvas canvas) {
        float w = getWidth();
        float u = Math.min(density, w / 400);          // narrow screens: smaller
        float bar = barHeight();
        fill.setColor(BAR);
        canvas.drawRect(0, 0, w, bar, fill);
        stripes(canvas, 50 * density, density);
        stripes(canvas, bar - 4.5f * density, density);
        float text = 1.1f * u;
        float top = 9 * density;
        if (board == null) {
            font.centred(canvas, "Building The Board...", w / 2, top + 8 * density, 1.4f * u, WHITE);
        } else {
            // Arrows left: the tall digits, like the score.
            float x = 10 * u;
            x += font.number(canvas, board.left, x, top, 2.1f * u, WHITE);
            font.text(canvas, "Left", x + 5 * u, top + 2.1f * u * 16 - 16 * text, text, GREY);
            // Lives: one little man for each, grey when lost.
            font.centred(canvas, "Lives", w / 2, top - 3 * density, text, GREY);
            for (int i = 0; i < LIVES; i++) {
                font.life(canvas, w / 2 + (i - LIVES / 2f) * 20 * u + 2 * u, top + 18 * density,
                        2 * u, i < LIVES - mistakes ? YELLOW : LOST);
            }
            // Level and the name of its shape, on the right.
            String level = "Level " + board.level;
            font.text(canvas, level, w - 10 * u - PixelFont.width(level, text), top - 3 * density, text, WHITE);
            font.text(canvas, board.shape, w - 10 * u - PixelFont.width(board.shape, text), top + 16 * density, text, YELLOW);
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            float left = buttonLeft(i), right = buttonLeft(i + 1);
            font.centred(canvas, BUTTONS[i], (left + right) / 2, 62 * density, textUnit(), LIGHT_BLUE);
            if (i > 0) {
                fill.setColor(LOST);
                canvas.drawRect(left - density, 59 * density, left + density, bar - 7 * density, fill);
            }
        }
        if (board == null || !slides.isEmpty()) return;
        if (mistakes >= LIVES) {
            message(canvas, "You Are Dead!", RED, "Tap To Restart Level " + board.level, u);
        } else if (board.left == 0) {
            message(canvas, "Level Solved!", YELLOW, "Tap For The Next One", u);
        }
    }

    private void message(Canvas canvas, String big, int colour, String small, float u) {
        float w = getWidth(), middle = getHeight() / 2f;
        fill.setColor(0xF0232327);
        canvas.drawRect(0, middle - 60 * u, w, middle + 60 * u, fill);
        stripes(canvas, middle - 60 * u, u);
        stripes(canvas, middle + 55.5f * u, u);
        font.centred(canvas, big, w / 2, middle - 40 * u, 2.6f * u, colour);
        font.centred(canvas, small, w / 2, middle + 20 * u, 1.2f * u, WHITE);
    }
}
