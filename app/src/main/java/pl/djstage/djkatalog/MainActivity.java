package pl.djstage.djkatalog;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.view.WindowInsets;
import android.view.View;
import android.webkit.CookieManager;
import androidx.browser.customtabs.CustomTabsIntent;
import android.webkit.JavascriptInterface;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

/**
 * DJ-KATALOG Android 3.1.3 — payment handoff.
 * The DJ interface (chat, calendar, profile, bottom navigation) remains the
 * existing live website: https://djstage.pl/djkatalog/app/mobile_v310.php.
 * Payments are ALWAYS created and verified on the server, never by this APK.
 */
public final class MainActivity extends Activity {
    private static final String HOST = "djstage.pl";
    private static final String HOME = "https://djstage.pl/djkatalog/app/mobile_v310.php";
    private static final String RETURN_PATH = "/djkatalog/promotions.php";
    private static final String UA_MARKER = " DJSTAGEAPP/3.1.3";
    private WebView web;
    private FrameLayout frame;
    private boolean leftForPayment = false;
    private final String paymentToken = UUID.randomUUID().toString();

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(7, 15, 30));
        getWindow().setNavigationBarColor(Color.rgb(7, 15, 30));
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.rgb(7, 15, 30));
        // Leave safe-area handling to Android WebView and the hosted DJSTAGE UI.
        if (Build.VERSION.SDK_INT >= 35) {
            frame.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return insets;
            });
        }
        setContentView(frame);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        s.setUserAgentString(s.getUserAgentString() + UA_MARKER);
        WebView.setWebContentsDebuggingEnabled(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.addJavascriptInterface(new TrustedPaymentBridge(), "DJSTAGEPayments");
        web.setWebViewClient(new PaymentWebViewClient());
        web.setWebChromeClient(new PaymentChromeClient());
        frame.addView(web, new FrameLayout.LayoutParams(-1, -1));
        Uri start = verifiedReturn(getIntent());
        web.loadUrl(start == null ? HOME : start.toString());
    }

    private static boolean isPortal(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) && HOST.equalsIgnoreCase(uri.getHost());
    }

    private static Uri verifiedReturn(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return null;
        Uri u = intent.getData();
        if (!isPortal(u) || !RETURN_PATH.equals(u.getPath())) return null;
        return u;
    }

    private void openExternalHttps(Uri url) {
        if (!isPaymentUrlSafe(url)) {
            Toast.makeText(this, "Nieprawidłowy adres operatora płatności.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            // AndroidX Chrome Custom Tabs: the browser handles bank apps, BLIK and 3-D Secure.
            // No server session cookies or API secrets are passed from the WebView.
            CustomTabsIntent tab = new CustomTabsIntent.Builder()
                    .setShowTitle(true).build();
            leftForPayment = true;
            tab.launchUrl(this, url);
        } catch (ActivityNotFoundException | SecurityException ex) {
            // The AndroidX library normally falls back to default browser; be explicit.
            try {
                Intent browser = new Intent(Intent.ACTION_VIEW, url);
                browser.addCategory(Intent.CATEGORY_BROWSABLE);
                leftForPayment = true;
                startActivity(browser);
            } catch (ActivityNotFoundException | SecurityException ignored) {
                leftForPayment = false;
                Toast.makeText(this, "Nie można otworzyć operatora. Sprawdź przeglądarkę Android.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private static boolean isPaymentUrlSafe(Uri uri) {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme()) ||
                uri.getHost() == null || uri.getHost().isEmpty() ||
                uri.getUserInfo() != null || isPortal(uri)) return false;
        int port = uri.getPort();
        return port == -1 || port == 443;
    }

    /**
     * Called after a real in-page payment button click. Uses a per-process
     * secret passed only to the TOP portal frame, and then independently reads
     * the actual operator URL from the portal's payment link.
     * No payment URLs / credentials are logged or stored in the app.
     */
    // Capture the REAL payment button before the hosted JS intercepts or cancels it.
    // The same server-generated HTTPS href is used, regardless of the selected PSP.
    private static final String PAYMENT_CLICK_JS = """
            (function(){
              if(window.__djNativePayCaptured) return;
              window.__djNativePayCaptured=true;
              document.addEventListener('click', function(e){
                var item=e.target && e.target.closest && e.target.closest('#dk-payment-link,#dk-paynow-link');
                if(!item || !item.href) return;
                var t=window.djstageNativePaymentToken;
                var bridge=window.DJSTAGEPayments;
                if(!bridge || typeof bridge.openDirect !== 'function' || typeof t !== 'string') return;
                try {
                  var target=new URL(item.href,document.baseURI);
                  if(target.protocol!=='https:' || !target.hostname ||
                     target.username || target.password ||
                     (target.port && target.port!=='443') ||
                     target.hostname==='djstage.pl') return;
                  e.preventDefault();
                  e.stopImmediatePropagation();
                  bridge.openDirect(t,target.href);
                } catch(_) {
                  // If parsing fails, don't block browser's native link behavior.
                }
              }, true);
            })();
            """;

    private final class TrustedPaymentBridge {
        private boolean verifiedToken(String token) {
            return token != null && MessageDigest.isEqual(
                    token.getBytes(StandardCharsets.UTF_8),
                    paymentToken.getBytes(StandardCharsets.UTF_8));
        }
        private boolean onPaymentPage() {
            if (web == null || web.getUrl() == null) return false;
            Uri uri = Uri.parse(web.getUrl());
            return isPortal(uri) && "/djkatalog/promotions.php".equals(uri.getPath());
        }
        @JavascriptInterface public void openDirect(String token, String href) {
            if (!verifiedToken(token)) return;
            runOnUiThread(() -> {
                if (!onPaymentPage()) return;
                Uri destination;
                try { destination = Uri.parse(href); }
                catch (Exception e) { destination = null; }
                if (!isPaymentUrlSafe(destination)) {
                    Toast.makeText(MainActivity.this, "Nieprawidłowy adres płatności.", Toast.LENGTH_LONG).show();
                    return;
                }
                final Uri trusted = destination;
                // The link must match the server-rendered anchor, not an arbitrary JS argument.
                web.evaluateJavascript(
                    "(function(){var a=document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link');return a&&a.href?a.href:'';})()",
                    result -> {
                        try {
                            String expected = new JSONArray("[" + result + "]").getString(0);
                            if (trusted.toString().equals(expected)) {
                                openExternalHttps(trusted);
                            } else {
                                Toast.makeText(MainActivity.this, "Adres płatności został zmieniony.", Toast.LENGTH_LONG).show();
                            }
                        } catch (Exception ignored) {
                            Toast.makeText(MainActivity.this, "Nie można odczytać adresu płatności.", Toast.LENGTH_LONG).show();
                        }
                    });
            });
        }
        // Compatibility with PAYFIX60 JavaScript if the new capture hook did not run.
        @JavascriptInterface public void openFromButton(String token) {
            if (!verifiedToken(token)) return;
            runOnUiThread(() -> {
                if (!onPaymentPage()) return;
                web.evaluateJavascript(
                    "(function(){var a=document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link');return a&&a.href?a.href:'';})()",
                    result -> {
                        try {
                            String href = new JSONArray("[" + result + "]").getString(0);
                            openExternalHttps(Uri.parse(href));
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Brak poprawnego odnośnika płatności.", Toast.LENGTH_LONG).show();
                        }
                    });
            });
        }
    }

    // Keep the original v3.1.0 native UI styling and panel navigation.
    // This is the same portal-side CSS/JS injection found in the shipped v3.1.0 APK.
    private static final String V310_UI_JS =
        "(function(){var d=document;d.documentElement.classList.add('dj-app-v310');" +
        "var head=d.head||d.documentElement;" +
        "if(!d.getElementById('djv310css')){" +
        "var l=d.createElement('link');l.id='djv310css';l.rel='stylesheet';" +
        "l.href='/djkatalog/app/dj_app_v310.css?v=310';head.appendChild(l);}" +
        "if(!d.getElementById('djv310js')){" +
        "var s=d.createElement('script');s.id='djv310js';" +
        "s.src='/djkatalog/app/dj_app_v310.js?v=310';s.defer=true;head.appendChild(s);}})();";

    private final class PaymentWebViewClient extends WebViewClient {
        @Override public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (url != null && url.startsWith("https://djstage.pl/djkatalog/")) {
                view.evaluateJavascript(V310_UI_JS, null);
                view.evaluateJavascript("window.djstageNativePaymentToken=" + JSONObject.quote(paymentToken) + ";", null);
                view.evaluateJavascript(PAYMENT_CLICK_JS, null);
            }
        }
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) return false;
            Uri uri = request.getUrl();
            if (isPortal(uri)) return false;
            if (uri != null && "https".equalsIgnoreCase(uri.getScheme())) {
                openExternalHttps(uri);
            } else if (uri != null && "about".equalsIgnoreCase(uri.getScheme())) {
                return false;
            } else {
                Toast.makeText(MainActivity.this, "Zablokowano niebezpieczny link.", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
    }

    private final class PaymentChromeClient extends WebChromeClient {
        @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            // Handle target=_blank, but never load arbitrary PSP sites inside the app.
            if (!isUserGesture) return false;
            WebView popup = new WebView(MainActivity.this);
            popup.getSettings().setJavaScriptEnabled(false);
            popup.setWebViewClient(new WebViewClient() {
                private boolean dispatched = false;
                private void dispatch(Uri uri) {
                    if (dispatched || uri == null || "about".equalsIgnoreCase(uri.getScheme())) return;
                    dispatched = true;
                    if (isPortal(uri)) web.loadUrl(uri.toString());
                    else if ("https".equalsIgnoreCase(uri.getScheme())) openExternalHttps(uri);
                    popup.post(popup::destroy);
                }
                @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    if (!r.isForMainFrame()) return false;
                    dispatch(r.getUrl());
                    return true;
                }
                @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap favicon) {
                    dispatch(Uri.parse(url));
                }
            });
            WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
            t.setWebView(popup);
            resultMsg.sendToTarget();
            return true;
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Uri back = verifiedReturn(intent);
        if (back != null && web != null) {
            leftForPayment = false;
            web.loadUrl(back.toString());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        // Resume does not assert the payment was successful. Server status is authoritative.
        if (leftForPayment && web != null) {
            leftForPayment = false;
            // Avoid reopening the payment handoff page and creating a redirect loop.
            web.loadUrl("https://djstage.pl/djkatalog/promotions.php#historia");
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (web != null) {
            frame.removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
