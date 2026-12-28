package com.minek.arrowexit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;

public final class MainActivity extends Activity {
    private static final String MESSAGE = "Go to the basement, woman!";

    private GameView game;

    // The play time limit. It exists only on Motorola phones; else null.
    private PlayLimit limit;
    private SharedPreferences limitPrefs;
    private AlertDialog popup;
    private final Handler clock = new Handler(Looper.getMainLooper());

    private final Runnable everySecond = new Runnable() {
        @Override public void run() {
            limit.tick(now());
            showLimit();
            clock.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        game = new GameView(this);
        setContentView(game);
        if ("motorola".equalsIgnoreCase(Build.MANUFACTURER)) {
            limitPrefs = getSharedPreferences("limit", Context.MODE_PRIVATE);
            limit = new PlayLimit(limitPrefs.getString("state", ""));
        }
    }

    /** Every touch of the screen shows that somebody is playing. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (limit != null && e.getActionMasked() == MotionEvent.ACTION_DOWN) limit.click();
        return super.dispatchTouchEvent(e);
    }

    @Override protected void onResume() {
        super.onResume();
        if (limit == null) return;
        limit.resume(now());
        showLimit();
        clock.postDelayed(everySecond, 1000);
    }

    @Override protected void onPause() {
        if (limit != null) {
            clock.removeCallbacks(everySecond);
            limit.tick(now());
            saveLimit();
        }
        game.save();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (popup != null) popup.dismiss();
        super.onDestroy();
    }

    private PlayLimit.Moment now() {
        int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        return new PlayLimit.Moment(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot);
    }

    private void saveLimit() {
        limitPrefs.edit().putString("state", limit.save()).apply();
    }

    /** Shows or removes the message that blocks the game, and saves the time. */
    private void showLimit() {
        saveLimit();
        if (!limit.isBlocked()) {
            if (popup != null) popup.dismiss();
            popup = null;
            return;
        }
        if (popup != null && popup.isShowing()) return;
        popup = new AlertDialog.Builder(this)
                .setMessage(MESSAGE)
                .setCancelable(false)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int i) {
                        finish();            // leaves the game
                    }
                })
                .show();
    }
}
