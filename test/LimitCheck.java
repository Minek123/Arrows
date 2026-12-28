import com.minek.arrowexit.PlayLimit;

/** PC test of the play time limit. Prints one line per case. */
public class LimitCheck {
    static final long MIN = 60 * 1000L;

    static long wall = 1000000000L;     // date and time
    static long up = 100 * MIN;         // time since phone start
    static long boot = 1;
    static PlayLimit limit = new PlayLimit("");
    static int failed = 0;

    static PlayLimit.Moment now() {
        return new PlayLimit.Moment(wall, up, boot);
    }

    static void pass(long ms) {
        wall += ms;
        up += ms;
    }

    /** The game on the screen for some minutes, with a number of clicks in each. */
    static void screen(long minutes, int clicks) {
        limit.resume(now());
        for (long s = 0; s < minutes * 60; s++) {
            if (s % 60 < clicks) limit.click();
            pass(1000);
            limit.tick(now());
        }
    }

    static void play(long minutes) {
        screen(minutes, 5);
    }

    /** The app is closed and started again: only the saved text is left. */
    static void restartApp() {
        limit = new PlayLimit(limit.save());
    }

    static void restartPhone(long offMs) {
        wall += offMs;
        up = MIN;
        boot++;
        restartApp();
    }

    static void expect(String what, boolean blocked) {
        limit.resume(now());
        boolean ok = limit.isBlocked() == blocked;
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
    }

    static void fresh() {
        limit = new PlayLimit("");
    }

    public static void main(String[] args) {
        play(14);
        expect("14 minutes: may play", false);
        play(1);
        expect("15 minutes: blocked", true);
        restartApp();
        expect("app restart: still blocked", true);
        restartPhone(2 * MIN);
        expect("phone restart: still blocked", true);
        pass(12 * MIN);
        expect("14 minutes of rest: still blocked", true);
        pass(2 * MIN);
        expect("16 minutes of rest: may play", false);
        play(14);
        expect("new session gives 14 minutes again", false);

        fresh();
        play(10);
        restartApp();
        play(5);
        expect("10 + app restart + 5 minutes: blocked", true);

        fresh();
        play(10);
        restartPhone(MIN);
        play(5);
        expect("10 + phone restart + 5 minutes: blocked", true);

        fresh();
        play(10);
        pass(16 * MIN);
        play(10);
        expect("10, long break, 10: may play", false);

        fresh();
        play(15);
        wall += 60 * MIN;
        expect("date set 1 hour ahead: still blocked", true);
        wall -= 120 * MIN;
        pass(16 * MIN);
        expect("date set back, 16 minutes of rest: may play", false);

        fresh();
        play(15);
        restartPhone(20 * MIN);
        expect("phone off for 20 minutes: may play", false);

        fresh();
        screen(60, 0);
        expect("1 hour with no clicks: may play", false);
        screen(60, 1);
        expect("1 hour with 1 click a minute: may play", false);
        screen(14, 2);
        expect("14 minutes with 2 clicks a minute: may play", false);
        screen(1, 2);
        expect("15 minutes with 2 clicks a minute: blocked", true);

        fresh();
        play(10);
        screen(5, 0);
        play(4);
        expect("10 active + 5 idle + 4 active: may play", false);
        play(1);
        expect("... one more active minute: blocked", true);

        fresh();
        play(10);
        screen(16, 0);
        play(10);
        expect("10, 16 minutes idle on screen, 10: may play", false);

        fresh();
        for (int i = 0; i < 30; i++) {
            limit.resume(now());
            limit.click();
            limit.click();
            pass(30 * 1000);
            limit.tick(now());
            restartApp();
        }
        expect("app restarted every 30 seconds, 15 minutes: blocked", true);

        System.out.println(failed == 0 ? "All passed." : failed + " FAILED");
    }
}
