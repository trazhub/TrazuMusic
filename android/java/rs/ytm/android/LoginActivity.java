package rs.ytm.android;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.LinearLayout;

/** A WebView screen for signing in (a normal activity: views don't draw over the native one). */
public class LoginActivity extends Activity implements View.OnClickListener {
    private WebView web;
    private boolean done;

    /**
     * The WebView's own user agent, made to read as the Chrome it is: Google refuses sign-in from
     * an embedded WebView ("wv", "Version/4.0"). Built from the real one so the Chrome version
     * matches what the engine sends elsewhere, on every device.
     */
    private String browserAgent() {
        String ua = WebSettings.getDefaultUserAgent(this);
        ua = ua.replace("; wv)", ")").replace(" Version/4.0", "");
        return ua;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Login.url == null) { // the process was recreated: there's nothing to sign in to
            finish();
            return;
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        // Stay clear of the status bar, notch and gesture bar on every phone.
        root.setFitsSystemWindows(true);
        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setOnClickListener(this);
        root.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportMultipleWindows(false);
        s.setUserAgentString(browserAgent());
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new Client(this));
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        if (b != null) {
            web.restoreState(b);
        } else {
            web.loadUrl(Login.url);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
    }

    void succeed(String cookie) {
        if (done) return;
        done = true;
        Login.finish("cookie " + cookie);
        finish();
    }

    void fail(String message) {
        if (done) return;
        done = true;
        Login.finish("failed " + message);
        finish();
    }

    @Override
    public void onClick(View v) {
        finish();
    }

    /** Back steps through the sign-in pages first; only from the first one does it leave. */
    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (!done && isFinishing()) Login.finish("");
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
