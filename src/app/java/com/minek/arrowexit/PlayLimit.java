package com.minek.arrowexit;

/**
 * The play time limit: 15 minutes of active play, then 15 minutes of rest.
 *
 * Time on the screen is cut into minutes. A minute is "active" when the screen
 * was touched at least twice in it; only active minutes count. 15 minutes
 * without an active minute also start a new session.
 *
 * No Android classes here, so test\LimitCheck.java can run it on the PC.
 */
public final class PlayLimit {
    public static final long PLAY_MS = 15 * 60 * 1000L;
    public static final long REST_MS = 15 * 60 * 1000L;
    public static final long MINUTE_MS = 60 * 1000L;
    public static final int CLICKS = 2;        // this many make a minute active

    /** One moment, read from the clocks of the phone. */
    public static final class Moment {
        final long wall;       // date and time; the user can change it
        final long up;         // time since the phone started; cannot be changed
        final long boot;       // how many times the phone has started

        public Moment(long wall, long up, long boot) {
            this.wall = wall;
            this.up = up;
            this.boot = boot;
        }
    }

    private long used;         // active play time in this session
    private long minute;       // time on the screen in the current minute
    private int clicks;        // touches in the current minute
    private Moment seen;       // the last time the game was on the screen
    private Moment played;     // the end of the last active minute
    private Moment blocked;    // when the limit was reached; null = may play

    /** text is what save() returned before, or "" the first time. */
    public PlayLimit(String text) {
        String[] f = text.split(" ");
        if (f.length != 13 || !f[0].equals("v2")) return;
        used = Long.parseLong(f[1]);
        minute = Long.parseLong(f[2]);
        clicks = Integer.parseInt(f[3]);
        seen = read(f, 4);
        played = read(f, 7);
        blocked = read(f, 10);
    }

    public String save() {
        return "v2 " + used + " " + minute + " " + clicks
                + " " + write(seen) + " " + write(played) + " " + write(blocked);
    }

    /** A moment as three numbers; "0 0 -1" means there is none. */
    private static String write(Moment m) {
        if (m == null) return "0 0 -1";
        return m.wall + " " + m.up + " " + m.boot;
    }

    private static Moment read(String[] f, int i) {
        long boot = Long.parseLong(f[i + 2]);
        if (boot < 0) return null;
        return new Moment(Long.parseLong(f[i]), Long.parseLong(f[i + 1]), boot);
    }

    public boolean isBlocked() {
        return blocked != null;
    }

    /**
     * Time passed between two moments. In the same run of the phone only the
     * "up" clock counts, so changing the date does not help. After a phone
     * restart the date is used; at least the time since the start has passed.
     */
    private static long between(Moment then, Moment now) {
        if (then.boot == now.boot && now.up >= then.up) return now.up - then.up;
        return Math.max(now.wall - then.wall, now.up);
    }

    /** The screen was touched. */
    public void click() {
        if (blocked == null && clicks < CLICKS) clicks++;
    }

    /** The game has come to the screen. */
    public void resume(Moment now) {
        endRest(now);
        seen = now;
    }

    /** Call often while the game is on the screen, and when it leaves it. */
    public void tick(Moment now) {
        endRest(now);
        if (blocked == null && seen != null) {
            minute += Math.max(0, now.up - seen.up);
            if (minute >= MINUTE_MS) {
                if (clicks >= CLICKS) {
                    used += MINUTE_MS;
                    played = now;
                    if (used >= PLAY_MS) blocked = now;
                }
                minute = 0;
                clicks = 0;
            }
        }
        seen = now;
    }

    /** Starts a new session when the rest has been long enough. */
    private void endRest(Moment now) {
        Moment from = blocked != null ? blocked : played;
        if (from != null && between(from, now) >= REST_MS) {
            used = 0;
            minute = 0;
            clicks = 0;
            played = null;
            blocked = null;
        }
    }
}
