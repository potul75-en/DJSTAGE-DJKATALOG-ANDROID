package pl.djstage.djkatalog;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.browser.customtabs.CustomTabsIntent;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * DJ-KATALOG Android V4.2.1. The ONE true application shell is the existing,
 * working Safari/PWA page (/app-djkatalog/ios_safari_v111.php). No duplicate
 * native bottom navigation, no obsolete Android v1 shell.
 *
 * Order creation, provider selection, API keys, callbacks and verification
 * all belong to the existing DJSTAGE production server. The APK only opens
 * server-issued external HTTPS payment URLs in Chrome Custom Tabs.
 */
public final class MainActivity extends Activity {
    private static final String HOST = "djstage.pl";
    private static final String SHELL = "https://djstage.pl/djkatalog/app/android_v420.php";
    private static final String PROMOTIONS = "/djkatalog/promotions.php";
    private static final String ANDROID_RETURN = "/app-djkatalog/payment_return_android.php";
    private static final String PROMOTIONS_URL = "https://djstage.pl/djkatalog/promotions.php#historia";
    private static final String ACTION_RETURN_PAYMENT = "pl.djstage.djkatalog.RETURN_FROM_PAYMENT";
    private static final String AGENT = " DJSTAGE_ANDROID_V4/4.2.1";
    private final String paymentToken = UUID.randomUUID().toString();
    private WebView web;
    private LinearLayout root;
    private TextView addNavButton;
    private String phase = "Nie rozpoczęto";
    private int handoffs = 0;
    private boolean openedExternal = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(7, 16, 30));
        window.setNavigationBarColor(Color.rgb(7, 16, 30));
        // This root consumes top AND bottom insets on every Android release.
        // The Safari web shell's own 6-button footer stays above system gestures.
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(7, 16, 30));
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets safe = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = safe.left; t = safe.top; r = safe.right; b = safe.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(l, t, r, b);
            return insets;
        });

        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(7, 16, 30));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        if (Build.VERSION.SDK_INT >= 26) settings.setSafeBrowsingEnabled(true);
        settings.setUserAgentString(settings.getUserAgentString() + AGENT);
        WebView.setWebContentsDebuggingEnabled(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        PaymentBridge bridge = new PaymentBridge();
        web.addJavascriptInterface(bridge, "DJSTAGEV4");
        web.addJavascriptInterface(new AuthNavBridge(), "DJSTAGEAuth");
        // Compatibility with previously deployed PAYFIX60 checkout JS.
        web.addJavascriptInterface(bridge, "DJSTAGEPayments");
        web.setWebViewClient(new PortalClient());
        web.setWebChromeClient(new PopupClient());
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        // Always-visible six-item native navigation. The web shell's own
        // footer is hidden to avoid a double menu on its home screens.
        LinearLayout navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setBackgroundColor(Color.rgb(7, 26, 42));
        String[] labels = {"Start", "Szukaj", "Dodaj", "Czat", "Panel DJ"};
        String[] glyphs = {"⌂", "⌕", "⊕", "✉", "▣"};
        String[] destinations = {"home", "search", "add", "chat", "dashboard"};
        for (int i = 0; i < labels.length; i++) {
            final String destination = destinations[i];
            TextView entry = new TextView(this);
            entry.setText(glyphs[i] + "\n" + labels[i]);
            entry.setTextSize(10);
            entry.setGravity(Gravity.CENTER);
            entry.setTextColor(i == 0 ? Color.rgb(52, 237, 206) : Color.rgb(241, 247, 250));
            entry.setContentDescription("Nawigacja: " + labels[i]);
            if ("add".equals(destination)) {
                addNavButton=entry;
                entry.setVisibility(View.GONE);
            }
            entry.setOnClickListener(v -> {
                for (int n = 0; n < navigation.getChildCount(); n++)
                    ((TextView)navigation.getChildAt(n)).setTextColor(navigation.getChildAt(n) == v ?
                        Color.rgb(52, 237, 206) : Color.rgb(241, 247, 250));
                // Navigate without reloading the shell, preserving DJ session and
                // state. Native footer remains visible on portal subpages.
                if (web.getUrl() != null && isPortal(Uri.parse(web.getUrl())) &&
                    "/djkatalog/app/android_v420.php".equals(Uri.parse(web.getUrl()).getPath())) {
                    web.evaluateJavascript("window.DJKATALOG_NAV&&window.DJKATALOG_NAV.go("+
                        JSONObject.quote(destination)+")", null);
                } else {
                    web.loadUrl(SHELL + "#" + destination);
                }
            });
            navigation.addView(entry, new LinearLayout.LayoutParams(0, dp(64), 1f));
        }
        root.addView(navigation, new LinearLayout.LayoutParams(-1, dp(64)));
        setContentView(root);
        root.requestApplyInsets();
        Uri returned = verifiedReturn(getIntent());
        // A verified Android App Link should re-open the existing authenticated
        // shell, never the browser's guarded promotions URL. On cold start,
        // the external browser has a separate cookie jar from this WebView.
        if (returned != null) phase = "Promocje i abonament — powrót po płatności";
        web.loadUrl(returned == null ? SHELL : PROMOTIONS_URL);
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + .5f);
    }
    private static boolean isPortal(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) &&
               HOST.equalsIgnoreCase(uri.getHost()) &&
               uri.getUserInfo() == null && (uri.getPort() == -1 || uri.getPort() == 443);
    }
    private static boolean isExternalHttps(Uri uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) &&
               uri.getHost() != null && !uri.getHost().isEmpty() &&
               !isPortal(uri) && uri.getUserInfo() == null &&
               (uri.getPort() == -1 || uri.getPort() == 443);
    }
    private static Uri verifiedReturn(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return null;
        Uri uri = intent.getData();
        if (uri == null) return null;
        // Explicit user-gesture return from Chrome on the DJSTAGE callback page.
        // This is a navigation-only deep link; never infer payment status from it.
        if ("djstage-djkatalog".equalsIgnoreCase(uri.getScheme()) &&
            "return".equalsIgnoreCase(uri.getHost()) &&
            (uri.getPath() == null || uri.getPath().isEmpty() || "/".equals(uri.getPath()))) {
            return Uri.parse(PROMOTIONS_URL);
        }
        return isPortal(uri) && (PROMOTIONS.equals(uri.getPath()) || ANDROID_RETURN.equals(uri.getPath())) ? uri : null;
    }
    private void showDiagnostics() {
        new AlertDialog.Builder(this)
            .setTitle("DJ-KATALOG Android V4.2.1")
            .setMessage("Wersja APK: 4.2.1\n" +
                        "versionCode: 441\n" +
                        "Pakiet: pl.djstage.djkatalog\n" +
                        "Interfejs: Android 4.2.1 UI\n" +
                        "Próby przekazania do przeglądarki: " + handoffs + "\n" +
                        "Ostatni etap: " + phase + "\n\n" +
                        "Status zapłaty potwierdza wyłącznie serwer DJSTAGE.")
            .setPositiveButton("Zamknij", null).show();
    }
    private void openExternal(Uri url) {
        if (!isExternalHttps(url)) {
            phase = "STOP: nieprawidłowy adres HTTPS operatora";
            Toast.makeText(this, "Niedozwolony adres płatności.", Toast.LENGTH_LONG).show();
            return;
        }
        handoffs++;
        try {
            openedExternal = true;
            phase = "Otwieranie operatora w Chrome Custom Tabs";
            // The external Paynow browser cannot be closed by WebView. Give the
            // DJ an explicit, reliable return control in Chrome Custom Tabs.
            Intent back = new Intent(this, MainActivity.class)
                .setAction(ACTION_RETURN_PAYMENT)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent backToApp = PendingIntent.getActivity(this, 4107, back,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Bitmap backIcon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(backIcon);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(5f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(31f, 24f, 14f, 24f, paint);
            canvas.drawLine(14f, 24f, 23f, 14f, paint);
            canvas.drawLine(14f, 24f, 23f, 34f, paint);
            CustomTabsIntent tab = new CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setActionButton(backIcon, "Wróć do aplikacji DJ-KATALOG", backToApp, true)
                .addMenuItem("Wróć do DJ-KATALOG — Promocje i abonament", backToApp)
                .build();
            tab.launchUrl(this, url);
            phase = "Adres przekazany do przeglądarki";
        } catch (ActivityNotFoundException | SecurityException exception) {
            try {
                Intent fallback = new Intent(Intent.ACTION_VIEW, url);
                fallback.addCategory(Intent.CATEGORY_BROWSABLE);
                startActivity(fallback);
                phase = "Adres przekazany do przeglądarki systemowej";
            } catch (ActivityNotFoundException | SecurityException failure) {
                openedExternal = false;
                phase = "STOP: brak przeglądarki Android";
                Toast.makeText(this, "Nie znaleziono przeglądarki HTTPS.", Toast.LENGTH_LONG).show();
            }
        }
    }
    private static final String CLICK_CAPTURE = String.join("",
        "(function(){if(window.__dj401)return;window.__dj401=true;",
        "document.addEventListener('click',function(e){",
        "var a=e.target&&e.target.closest&&e.target.closest('a[href]');",
        "if(!a)return;",
        "var named=a.id==='dk-payment-link'||a.id==='dk-paynow-link';",
        "if(!named && !/przejdź do płatności/i.test(a.textContent||''))return;",
        "var token=window.djstageV4Token;",
        "if(typeof token!=='string'||!window.DJSTAGEV4)return;",
        "try{var u=new URL(a.href,document.baseURI);",
        "if(u.protocol!=='https:'||u.hostname==='djstage.pl'||",
        "u.username||u.password||(u.port&&u.port!=='443'))return;",
        "e.preventDefault();e.stopImmediatePropagation();",
        "window.DJSTAGEV4.open(token,u.href);",
        "}catch(ignore){}",
        "},true);})();"
    );

    // APK navigation rendering only; all roles remain enforced on the server.
    private final class AuthNavBridge {
        @JavascriptInterface public void authenticated(boolean loggedIn) {
            runOnUiThread(() -> {
                if (web==null || addNavButton==null || web.getUrl()==null) return;
                Uri page=Uri.parse(web.getUrl());
                if(isPortal(page) && "/djkatalog/app/android_v420.php".equals(page.getPath()))
                    addNavButton.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
            });
        }
    }
    private final class PaymentBridge {
        @JavascriptInterface public void open(String token, String href) {
            if (token == null || !paymentToken.equals(token)) return;
            runOnUiThread(() -> {
                if (web == null || web.getUrl() == null) return;
                Uri page = Uri.parse(web.getUrl());
                if (!isPortal(page) || !PROMOTIONS.equals(page.getPath())) {
                    phase = "STOP: wywołanie spoza strony płatności";
                    return;
                }
                Uri requested;
                try { requested = Uri.parse(href); }
                catch (Exception error) { phase = "STOP: błędny link"; return; }
                if (!isExternalHttps(requested)) {
                    phase = "STOP: adres operatora nie jest HTTPS";
                    return;
                }
                // Independently verify the DOM link matches the submitted URL.
                web.evaluateJavascript(
                    "(function(){var a=document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link');return a&&a.href?a.href:'';})()",
                    result -> {
                        try {
                            String actual = new JSONArray("[" + result + "]").getString(0);
                            if (requested.toString().equals(actual)) openExternal(requested);
                            else phase = "STOP: niezgodny odnośnik płatności";
                        } catch (Exception error) {
                            phase = "STOP: brak odnośnika płatności";
                        }
                    });
            });
        }
        @JavascriptInterface public void openFromButton(String token) {
            if (token == null || !paymentToken.equals(token)) return;
            runOnUiThread(() -> {
                if (web == null || web.getUrl() == null) return;
                Uri page = Uri.parse(web.getUrl());
                if (!isPortal(page) || !PROMOTIONS.equals(page.getPath())) return;
                web.evaluateJavascript(
                    "(function(){var a=document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link');return a&&a.href?a.href:'';})()",
                    result -> {
                        try {
                            Uri link = Uri.parse(new JSONArray("[" + result + "]").getString(0));
                            openExternal(link);
                        } catch (Exception error) {
                            phase = "STOP: brak linku wybranego operatora";
                        }
                    });
            });
        }
    }
    private final class PortalClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) return false;
            Uri uri = request.getUrl();
            if (isPortal(uri) || (uri != null && "about".equalsIgnoreCase(uri.getScheme()))) return false;
            if (isExternalHttps(uri)) openExternal(uri);
            else {
                phase = "STOP: niedozwolony schemat nawigacji";
                Toast.makeText(MainActivity.this, "Zablokowano zewnętrzny link.", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        @Override public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (url == null) return;
            Uri uri = Uri.parse(url);
            if (isPortal(uri) &&
                ("/djkatalog/".equals(uri.getPath()) ||
                 "/djkatalog/index.php".equals(uri.getPath())) &&
                "panel".equals(uri.getQueryParameter("a"))) {
                // WWW login and its existing CSRF/auth remain authoritative.
                // Reopen the ONE DJ panel within the Android app shell.
                view.loadUrl(SHELL + "#dashboard");
                return;
            }
            if (isPortal(uri) && uri.getPath() != null &&
                ("/djkatalog/".equals(uri.getPath()) ||
                 "/djkatalog/index.php".equals(uri.getPath()) ||
                 "/djkatalog/agenda.php".equals(uri.getPath()))) {
                // Layout-only adaptation of legacy secure forms. Keep POST,
                // CSRF, field validation and ownership checks unchanged.
                view.evaluateJavascript(
                    "(function(){if(document.getElementById('djk-android420-legacy'))return;"
                    + "var css=document.createElement('link');"
                    + "css.id='djk-android420-legacy';css.rel='stylesheet';"
                    + "css.href='/djkatalog/app/android_v420_legacy.css?v=420';"
                    + "document.head.appendChild(css)})()", null);
            }
            if (isPortal(uri) && PROMOTIONS.equals(uri.getPath())) {
                view.evaluateJavascript(
                    "window.djstageV4Token=" + JSONObject.quote(paymentToken) + ";" +
                    "window.djstageNativePaymentToken=" + JSONObject.quote(paymentToken) + ";", null);
                view.evaluateJavascript(CLICK_CAPTURE, null);
                phase = "Ekran operatora gotowy do kliknięcia";
            }
        }
    }
    private final class PopupClient extends WebChromeClient {
        @Override public boolean onCreateWindow(WebView source, boolean dialog,
                                                 boolean isUserGesture, Message resultMsg) {
            if (!isUserGesture) return false;
            WebView popup = new WebView(MainActivity.this);
            popup.getSettings().setJavaScriptEnabled(false);
            popup.setWebViewClient(new WebViewClient() {
                private boolean handled = false;
                private void dispatch(Uri uri) {
                    if (handled || uri == null || "about".equalsIgnoreCase(uri.getScheme())) return;
                    handled = true;
                    if (isPortal(uri)) web.loadUrl(uri.toString());
                    else if (isExternalHttps(uri)) openExternal(uri);
                    else phase = "STOP: odrzucony popup";
                    popup.post(popup::destroy);
                }
                @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                    if (!request.isForMainFrame()) return false;
                    dispatch(request.getUrl());
                    return true;
                }
                @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                    dispatch(Uri.parse(url));
                }
            });
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(popup);
            resultMsg.sendToTarget();
            return true;
        }
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Uri returned = verifiedReturn(intent);
        if (web != null && (returned != null || ACTION_RETURN_PAYMENT.equals(intent.getAction()))) {
            openedExternal = false;
            // This remains inside our authenticated WebView, not Chrome's cookie jar.
            // Returning never marks an order as paid.
            phase = "Promocje i abonament — weryfikacja płatności na serwerze";
            web.loadUrl(PROMOTIONS_URL);
        }
    }
    @Override protected void onResume() {
        super.onResume();
        if (openedExternal && web != null) {
            openedExternal = false;
            // User pressed the native X/Back button in Chrome Custom Tabs.
            // Reload promotions INSIDE the authenticated WebView.
            phase = "Powrót z Paynow — Promocje i abonament w aplikacji";
            web.loadUrl(PROMOTIONS_URL);
        }
    }
    @Override public void onBackPressed() {
        // One history: WebView + app History API, no competing native stack.
        if (web != null && web.canGoBack()) web.goBack();
        else if (web != null) web.loadUrl(SHELL + "#home");
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (web != null) {
            root.removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
