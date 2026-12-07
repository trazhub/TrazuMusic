package rs.ytm.android;

import android.graphics.Bitmap;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Watches the sign-in flow; once the service's page loads with its session cookie, reports it. */
public class Client extends WebViewClient {
    private final LoginActivity activity;

    Client(LoginActivity activity) {
        this.activity = activity;
    }

    /** Looks for the session cookie; true once found (and reported). */
    private boolean check(String u) {
        String home = Login.home;
        if (u == null || home == null || !u.startsWith(home)) return false;
        String c = CookieManager.getInstance().getCookie(home);
        if (c == null) return false;
        String name = Login.cookieName;
        for (String part : c.split(";\\s*")) {
            if (part.startsWith(name + "=")) {
                CookieManager.getInstance().flush();
                activity.succeed(Login.wholeHeader ? c : part.substring(name.length() + 1));
                return true;
            }
        }
        return false;
    }

    @Override
    public void onPageFinished(WebView v, String u) {
        check(u);
    }

    /** Single-page steps (no page load) still count: the flow often ends on one. */
    @Override
    public void doUpdateVisitedHistory(WebView v, String u, boolean reload) {
        check(u);
    }

    @Override
    public void onPageStarted(WebView v, String u, Bitmap icon) {
        check(u);
    }

    /** Only web pages load here; links to other apps (intent:, market:) would show an error page. */
    @Override
    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        String s = r.getUrl().getScheme();
        return s != null && !s.equals("http") && !s.equals("https") && !s.equals("about");
    }

    /** No connection and the like: say so, instead of leaving a blank page to stare at. */
    @Override
    public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
        if (r.isForMainFrame()) {
            activity.fail("Couldn't load the sign-in page (" + e.getDescription() + "). Check your connection and try again.");
        }
    }
}
