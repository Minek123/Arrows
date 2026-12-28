Arrow Exit - arrow puzzle for Android 10 and newer. No ads; the only permission is vibration.

Install
  1. Connect the phone to the PC with USB, choose "File transfer" on the phone.
  2. Copy C:\bin\Arrows\arrow_exit.apk to the phone's Download folder.
  3. On the phone open arrow_exit.apk from Download with the "APK Installer"
     app (this worked on the LG V60; installing by way of Total Commander showed
     an error). Allow installing from this source if asked.

Play
  Tap a line: it slides out the way its arrow points (blue). If another line is
  in the way it slides up to it, blinks red and goes back. That costs a life and the line turns pink; hitting a pink line again is free. After
  3 mistakes the level starts again.
  While a wrong line bounces back, taps on other lines are ignored.
  Drag to move, pinch to zoom. If the lines are very small, a tap zooms in.
  "Whole Board", "Restart", "Set Level" and "Hint" are at the top. Hint blinks
  a line that can leave now. A pink line leaves by itself when its way clears.
  The level and the lines already removed are saved.

Play time limit (version 2.7, only on Motorola phones)
  After 15 minutes of active play the message "Go to the basement, woman!"
  appears and the game is blocked for 15 minutes. A minute is active when the
  screen was touched at least twice in it. Closing the app or restarting the
  phone does not help. 15 minutes without active play also give a new 15
  minutes.
  Clearing the app's data or installing it again resets the limit.
  Do NOT publish this version on the web page: it would limit every Motorola.
  Test on the PC: test\LimitCheck.java

Files
  src\app\java\com\minek\arrowexit\PlayLimit.java the play time limit
  src\app\java\com\minek\arrowexit\MainActivity.java  app start, popup
  src\app\java\com\minek\arrowexit\Board.java     level generator
  src\app\java\com\minek\arrowexit\GameView.java  drawing and touch
  src\app\java\com\minek\arrowexit\PixelFont.java letters from the Amidar game
  src\build_app.ps1                               builds the apk
  src\app_signing.keystore                        keep it: needed for updates
  test\Check.java                                 PC test of the levels

Build from source
  With a JDK and Android SDK tools under C:\bin\android_build, run from the repository root:
      & powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\src\build_app.ps1
  The build prompts for the keystore password. For unattended builds, set
  ARROW_EXIT_KEYSTORE_PASSWORD in the build environment. The signing keystore
  is kept locally. A fresh checkout creates a new key for a separate build.
