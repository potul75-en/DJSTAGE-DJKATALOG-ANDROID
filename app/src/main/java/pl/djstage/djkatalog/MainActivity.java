package pl.djstage.djkatalog;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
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
 * DJ-KATALOG Android 3.1.5 — payment handoff.
 * The DJ interface (chat, calendar, profile, bottom navigation) remains the
 * existing live website: https://djstage.pl/djkatalog/app/mobile_v310.php.
 * Payments are ALWAYS created and verified on the server, never by this APK.
 */
public final class MainActivity extends Activity {
    private static final String HOST = "djstage.pl";
    private static final String HOME = "https://djstage.pl/djkatalog/app/mobile_v310_restored.php";
    private static final String RETURN_PATH = "/djkatalog/promotions.php";
    private static final String UA_MARKER = " DJSTAGEAPP/3.1.5";
    private WebView web;
    private FrameLayout frame;
    private TextView versionStrip;
    private LinearLayout nativeNav;
    private static final int NAV_BG=Color.rgb(7,20,35);
    private static final int NAV_TURQUOISE=Color.rgb(65,242,206);
    private String lastPaymentPhase = "Nie rozpoczęto płatności";
    private String currentPagePath = "Start";
    private int clickCount = 0;
    private boolean leftForPayment = false;
    private final String paymentToken = UUID.randomUUID().toString();

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(7, 15, 30));
        getWindow().setNavigationBarColor(Color.rgb(7, 15, 30));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(7, 15, 30));
        // System bar padding belongs to the full native root, not the WebView.
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return insets;
            });
        }
        versionStrip = new TextView(this);
        versionStrip.setText("DJ-KATALOG  •  APK 3.1.5  •  dotknij: diagnostyka");
        versionStrip.setTextSize(11);
        versionStrip.setTypeface(null, Typeface.BOLD);
        versionStrip.setTextColor(Color.rgb(4, 39, 44));
        versionStrip.setBackgroundColor(Color.rgb(55, 231, 201));
        versionStrip.setGravity(Gravity.CENTER);
        int stripHeight = Math.round(30 * getResources().getDisplayMetrics().density);
        root.addView(versionStrip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, stripHeight));
        versionStrip.setOnClickListener(v -> showPaymentDiagnostics());
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.rgb(7, 15, 30));
        root.addView(frame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        addRestoredNativeNav(root);
        setContentView(root);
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



    /** Recreates the six native tabs of the original signed DJ-KATALOG 3.1.0 FINAL.
     * The web layer supplies chat, agenda, gallery, and all authenticated data.
     * The native nav stays outside WebView, above Android's system gesture area.
     */
    private void addRestoredNativeNav(LinearLayout root) {
        nativeNav = new LinearLayout(this);
        nativeNav.setOrientation(LinearLayout.HORIZONTAL);
        nativeNav.setBackgroundColor(NAV_BG);
        nativeNav.setGravity(Gravity.CENTER_VERTICAL);
        nativeNav.setPadding(dp(2),dp(3),dp(2),dp(4));
        addNav("⌂", "Start", "home");
        addNav("⌕", "Szukaj", "search");
        addNav("♡", "Ulubione", "favorites");
        addNav("☏", "Czat", "chat");
        addNav("♙", "Profil", "profile");
        addNav("▦", "Panel DJ", "dashboard");
        root.addView(nativeNav,new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,dp(68)));
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private void addNav(String symbol, String label, String page) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setContentDescription(label);
        TextView ico = new TextView(this);
        ico.setText(symbol);
        ico.setTextSize(22);
        ico.setTextColor(NAV_TURQUOISE);
        ico.setGravity(Gravity.CENTER);
        TextView cap = new TextView(this);
        cap.setText(label);
        cap.setTextSize(10);
        cap.setTextColor(Color.rgb(193,216,231));
        cap.setGravity(Gravity.CENTER);
        cap.setSingleLine(true);
        cell.addView(ico);
        cell.addView(cap);
        cell.setOnClickListener(v -> navigateNative(page));
        nativeNav.addView(cell,new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT,1f));
    }
    private void navigateNative(String page) {
        if (web == null) return;
        if (!("home".equals(page)||"search".equals(page)||"favorites".equals(page)||
              "chat".equals(page)||"profile".equals(page)||"dashboard".equals(page))) return;
        // On an already loaded screen, use the original DJKATALOG_NAV contract;
        // when inside login, order/payment or DJ panel return to the proper shell.
        Uri current=Uri.parse(web.getUrl()==null?"":web.getUrl());
        if (isPortal(current)&&"/djkatalog/app/mobile_v310_restored.php".equals(current.getPath())) {
            String cmd = "(function(){return !!(window.DJKATALOG_NAV&&window.DJKATALOG_NAV.go('"+page+"'));})()";
            web.evaluateJavascript(cmd, ok -> {
                if (!"true".equals(ok)) web.loadUrl(HOME+"#"+page);
            });
        } else web.loadUrl(HOME+"#"+page);
    }

    private void diagnostic(String status) {
        lastPaymentPhase = status;
        if (versionStrip != null) versionStrip.setContentDescription(
                "DJ-KATALOG APK 3.1.5, status płatności: " + status +
                ". Dotknij, aby zobaczyć diagnostykę.");
    }

    private void showPaymentDiagnostics() {
        String message = "Wersja aplikacji (APK): 3.1.5\n" +
                "versionCode: 314\n" +
                "Pakiet: pl.djstage.djkatalog\n" +
                "Ostatnia strona: " + currentPagePath + "\n" +
                "Przechwycone kliknięcia: " + clickCount + "\n" +
                "Ostatni etap: " + lastPaymentPhase + "\n\n" +
                "Nie jest to potwierdzenie zapłaty. Stan transakcji sprawdza serwer.\n" +
                "Diagnostyka nie zawiera danych osobowych, tokenów ani adresów płatności.";
        new AlertDialog.Builder(this)
                .setTitle("DJ-KATALOG — diagnostyka płatności")
                .setMessage(message)
                .setPositiveButton("Zamknij", (dialog, which) -> dialog.dismiss())
                .show();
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
        diagnostic("Otwieranie operatora");
        if (!isPaymentUrlSafe(url)) {
            diagnostic("STOP: adres operatora odrzucony");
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
            diagnostic("Custom Tabs: przekazano do przeglądarki");
        } catch (ActivityNotFoundException | SecurityException ex) {
            // The AndroidX library normally falls back to default browser; be explicit.
            try {
                Intent browser = new Intent(Intent.ACTION_VIEW, url);
                browser.addCategory(Intent.CATEGORY_BROWSABLE);
                leftForPayment = true;
                startActivity(browser);
                diagnostic("Przekazano do przeglądarki systemowej");
            } catch (ActivityNotFoundException | SecurityException ignored) {
                leftForPayment = false;
                diagnostic("STOP: brak przeglądarki Android");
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
                try { if(typeof bridge.recordClick === 'function') bridge.recordClick(t); } catch(_) {}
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
        @JavascriptInterface public void recordClick(String token) {
            if (!verifiedToken(token)) return;
            runOnUiThread(() -> { clickCount++; diagnostic("Kliknięcie odebrane przez Android"); });
        }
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
            if (!verifiedToken(token)) { diagnostic("STOP: nieprawidłowe potwierdzenie kliknięcia"); return; }
            runOnUiThread(() -> {
                diagnostic("Odebrano żądanie otwarcia płatności");
                if (!onPaymentPage()) { diagnostic("STOP: ekran płatności nie jest główną stroną WebView"); return; }
                Uri destination;
                try { destination = Uri.parse(href); }
                catch (Exception e) { destination = null; }
                if (!isPaymentUrlSafe(destination)) {
                    diagnostic("STOP: link do operatora nie jest poprawnym HTTPS");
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
                                diagnostic("STOP: adres strony i przycisku niezgodny");
                                Toast.makeText(MainActivity.this, "Adres płatności został zmieniony.", Toast.LENGTH_LONG).show();
                            }
                        } catch (Exception ignored) {
                            diagnostic("STOP: nie można odczytać adresu z przycisku");
                            Toast.makeText(MainActivity.this, "Nie można odczytać adresu płatności.", Toast.LENGTH_LONG).show();
                        }
                    });
            });
        }
        // Compatibility with PAYFIX60 JavaScript if the new capture hook did not run.
        @JavascriptInterface public void openFromButton(String token) {
            if (!verifiedToken(token)) { diagnostic("STOP: brak potwierdzenia mostka JS"); return; }
            runOnUiThread(() -> {
                clickCount++;
                diagnostic("Wywołanie kompatybilności PAYFIX60");
                if (!onPaymentPage()) { diagnostic("STOP: brak strony promotions.php"); return; }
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
                Uri loaded = Uri.parse(url);
                if ("/djkatalog/app/mobile_v310_restored.php".equals(loaded.getPath())) {
                    view.evaluateJavascript("document.documentElement.classList.add('dj-native-nav');", null);
                }
                currentPagePath = loaded.getPath() == null ? "?" : loaded.getPath();
                diagnostic("Załadowano stronę portalu");
                view.evaluateJavascript(V310_UI_JS, null);
                view.evaluateJavascript("window.djstageNativePaymentToken=" + JSONObject.quote(paymentToken) + ";", null);
                view.evaluateJavascript(PAYMENT_CLICK_JS, null);
                if ("/djkatalog/promotions.php".equals(loaded.getPath())) {
                    view.evaluateJavascript(
                        "(function(){return !!(document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link'));})()",
                        result -> diagnostic("true".equals(result)
                            ? "Ekran płatności: przycisk znaleziony"
                            : "Ekran płatności: brak przycisku"));
                }
            }
        }
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) return false;
            Uri uri = request.getUrl();
            if (isPortal(uri)) return false;
            if (uri != null && "https".equalsIgnoreCase(uri.getScheme())) {
                diagnostic("Przekierowanie WebView do operatora");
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
            diagnostic("Powrót z operatora; sprawdzanie statusu na serwerze");
            web.loadUrl(back.toString());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        // Resume does not assert the payment was successful. Server status is authoritative.
        if (leftForPayment && web != null) {
            leftForPayment = false;
            diagnostic("Wrócono z przeglądarki; status sprawdza serwer");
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
