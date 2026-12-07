package rs.ytm.android;

import android.app.NativeActivity;

/**
 * The native app can't start a second time inside the process it already ran in, and Android keeps
 * a process around after its screen is swiped away or closed. So leaving for good ends the process,
 * and the next launch starts clean.
 */
public class MainActivity extends NativeActivity {
    /** Back leaves the app running in the background (the music goes on) instead of closing it. */
    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        // Before super: it waits for the native thread to stop, which it never does here.
        if (isFinishing()) {
            android.os.Process.killProcess(android.os.Process.myPid());
        }
        super.onDestroy();
    }
}
