package rs.ytm.android;

import android.app.Activity;
import android.content.Intent;
import android.webkit.CookieManager;

/** Sign-in entry point for Rust: start() opens LoginActivity, poll() reports how it ended. */
public class Login {
    // null: pending, "": cancelled, "cookie ...", "failed ..."
    private static volatile String result = null;
    static String url, home, cookieName;
    static boolean wholeHeader;

    static void finish(String r) {
        result = r;
    }

    public static String poll() {
        String r = result;
        if (r != null) result = null;
        return r;
    }

    public static void start(Activity act, String u, String h, String name, boolean whole) {
        result = null;
        url = u;
        home = h;
        cookieName = name;
        wholeHeader = whole;
        act.startActivity(new Intent(act, LoginActivity.class));
    }

    /** Clears every cookie, for signing out. */
    public static void forget(Activity act) {
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
        android.webkit.WebStorage.getInstance().deleteAllData();
    }
}
