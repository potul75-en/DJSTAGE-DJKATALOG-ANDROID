package pl.djstage.djkatalog;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import androidx.browser.customtabs.CustomTabsIntent;
import android.os.Bundle;
import android.os.Build;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.JavascriptInterface;
import android.os.Message;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONArray;
import java.util.UUID;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;

public class MainActivity extends Activity {
  private static final String HOME="https://djstage.pl/djkatalog/app/mobile_v310.php";
  private static final String HOST="djstage.pl";
  private static final String RETURN_PATH="/djkatalog/promotions.php";
  private static final String UA_MARKER=" DJSTAGEAPP/3.1.6";
  private final String paymentToken=UUID.randomUUID().toString();
  private String paymentStage="Nie rozpoczęto";
  private int paymentClicks=0;
  private WebView web;
  private LinearLayout root;
  private final int ink=Color.rgb(190,218,229), accent=Color.rgb(65,237,203);
  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

  @Override public void onCreate(Bundle state){
    super.onCreate(state);
    getWindow().setStatusBarColor(Color.rgb(7,15,30));
    getWindow().setNavigationBarColor(Color.rgb(7,15,30));
    root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff07101e);
    root.setOnApplyWindowInsetsListener((view,insets)->{
      int top,bottom,left,right;
      if(Build.VERSION.SDK_INT>=30){
        Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
        top=safe.top;bottom=safe.bottom;left=safe.left;right=safe.right;
      }else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();left=0;right=0;}
      // Keep all Android app navigation ABOVE the Android system navigation/gesture bar.
      view.setPadding(left,top,right,bottom);
      return insets;
    });

    web=new WebView(this);
    WebSettings settings=web.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setSupportMultipleWindows(true);
    settings.setJavaScriptCanOpenWindowsAutomatically(false);
    settings.setUserAgentString(settings.getUserAgentString()+UA_MARKER);
    settings.setDomStorageEnabled(true);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    if(Build.VERSION.SDK_INT>=26)settings.setSafeBrowsingEnabled(true);
    WebView.setWebContentsDebuggingEnabled(false);
    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
    web.setBackgroundColor(0xff07101e);
    web.addJavascriptInterface(new PaymentBridge(),"DJSTAGENativePayment");
    web.setWebChromeClient(new PaymentPopupClient());
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
        if (!request.isForMainFrame()) return false;
        Uri uri=request.getUrl();
        if (isDjCatalog(uri)) return false;
        if ("about".equalsIgnoreCase(uri.getScheme())) return false;
        if (isExternalHttps(uri)) {
          openPaymentTab(uri);
        } else {
          setPaymentStage("STOP: niezaufany schemat nawigacji");
          Toast.makeText(MainActivity.this,"Zablokowano niebezpieczny odnośnik.",Toast.LENGTH_SHORT).show();
        }
        return true;
      }
      @Override public void onPageFinished(WebView view,String url){
        if(url==null||!url.startsWith("https://djstage.pl/djkatalog/"))return;
        // Install a defensive one-click handoff on the payment screen.
        // The ordinary server-side link still works if the injected listener is absent.
        if (url.startsWith("https://djstage.pl/djkatalog/promotions.php")) {
          view.evaluateJavascript("window.djstagePaymentToken="+JSONObject.quote(paymentToken)+";",null);
          view.evaluateJavascript(PAYMENT_CAPTURE_JS,null);
          setPaymentStage("Strona płatności załadowana");
        }
        if(url.contains("/djkatalog/app/mobile_v310.php")){
          view.evaluateJavascript("document.documentElement.classList.add('dj-native-nav');",null);
        }else{
          // Android app-only styling; public WWW keeps its original presentation.
          // Do NOT set main width globally: profile gallery & booking fit their parents.
          view.evaluateJavascript("(function(){var d=document;d.documentElement.classList.add('dj-app-v310');"
            +"var head=d.head||d.documentElement;"
            +"if(!d.getElementById('djv310css')){var l=d.createElement('link');l.id='djv310css';l.rel='stylesheet';"
            +"l.href='/djkatalog/app/dj_app_v310.css?v=310';head.appendChild(l);}"
            +"if(!d.getElementById('djv310js')){var s=d.createElement('script');s.id='djv310js';"
            +"s.src='/djkatalog/app/dj_app_v310.js?v=310';s.defer=true;head.appendChild(s);}})();",null);
        }
      }
    });

    root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
    LinearLayout nav=new LinearLayout(this);
    nav.setOrientation(LinearLayout.HORIZONTAL);
    nav.setBackgroundColor(0xff10273b);
    nav.setPadding(dp(2),dp(3),dp(2),dp(3));
    addNav(nav,"⌂","Start","home");
    addNav(nav,"⌕","Szukaj","search");
    addNav(nav,"♡","Ulubione","favorites");
    addNav(nav,"☏","Czat","chat");
    addNav(nav,"▣","Panel DJ","dashboard");
    addNav(nav,"♙","Profil","profile");
    // Discreet native version badge. Does not cover the original buttons.
    TextView version=new TextView(this);
    version.setText("DJ-KATALOG Android 3.1.6  •  diagnostyka");
    version.setTextSize(9);
    version.setTextColor(0xffa8c8d5);
    version.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
    version.setPadding(dp(4),0,dp(12),0);
    version.setBackgroundColor(0xff07101e);
    version.setOnClickListener(v->showPaymentStatus());
    root.addView(version,new LinearLayout.LayoutParams(-1,dp(15)));
    root.addView(nav,new LinearLayout.LayoutParams(-1,dp(61)));
    setContentView(root);
    root.requestApplyInsets();
    web.loadUrl(HOME);
  }

  private void addNav(LinearLayout nav,String icon,String title,String page){
    LinearLayout button=new LinearLayout(this);
    button.setGravity(Gravity.CENTER);
    button.setOrientation(LinearLayout.VERTICAL);
    button.setMinimumHeight(dp(50));
    TextView symbol=new TextView(this);
    symbol.setGravity(Gravity.CENTER);
    symbol.setText(icon);symbol.setTextSize(21);symbol.setTextColor(accent);
    TextView text=new TextView(this);
    text.setGravity(Gravity.CENTER);
    text.setSingleLine(true);text.setTextSize(9);text.setTextColor(ink);text.setText(title);
    button.addView(symbol,new LinearLayout.LayoutParams(-1,dp(26)));
    button.addView(text,new LinearLayout.LayoutParams(-1,dp(20)));
    button.setContentDescription(title);
    button.setOnClickListener(v->navigateNative(page));
    nav.addView(button,new LinearLayout.LayoutParams(0,-1,1));
  }
  /** Native navigation calls the active SPA, rather than changing only an inert hash. */
  private void navigateNative(String page){
    if(!("home".equals(page)||"search".equals(page)||"favorites".equals(page)
      ||"chat".equals(page)||"dashboard".equals(page)||"profile".equals(page)))return;
    String current=web.getUrl();
    if(current!=null&&current.startsWith(HOME)){
      web.evaluateJavascript("(function(){return !!(window.DJKATALOG_NAV&&window.DJKATALOG_NAV.go('"+page+"'));})()",value->{
        if(!"true".equals(value)&&web!=null)web.loadUrl(HOME+"#"+page);
      });
    }else{web.loadUrl(HOME+"#"+page);}
  }
  private static boolean isPortal(Uri uri){
    return uri!=null && "https".equalsIgnoreCase(uri.getScheme()) &&
      HOST.equalsIgnoreCase(uri.getHost()) && uri.getUserInfo()==null;
  }
  private static boolean isDjCatalog(Uri uri){
    return isPortal(uri)&&uri.getPath()!=null&&uri.getPath().startsWith("/djkatalog/");
  }
  private static boolean isExternalHttps(Uri uri){
    if(uri==null || !"https".equalsIgnoreCase(uri.getScheme()) ||
       uri.getHost()==null || uri.getHost().isEmpty() || isPortal(uri) ||
       uri.getUserInfo()!=null) return false;
    int p=uri.getPort();
    return p==-1 || p==443;
  }
  private void setPaymentStage(String stage){ paymentStage=stage; }
  private void showPaymentStatus(){
    new AlertDialog.Builder(this)
      .setTitle("DJ-KATALOG • Android 3.1.6")
      .setMessage("Natywna aplikacja: 3.1.6 (316)\\n" +
        "Pakiet: pl.djstage.djkatalog\\n" +
        "Kliknięcia płatności: "+paymentClicks+"\\n" +
        "Ostatni etap: "+paymentStage+"\\n\\n" +
        "Status zapłaty potwierdza wyłącznie serwer.")
      .setPositiveButton("Zamknij",null).show();
  }
  private void openPaymentTab(Uri url){
    if(!isExternalHttps(url)){
      setPaymentStage("STOP: adres nie jest zewnętrznym HTTPS");
      Toast.makeText(this,"Nieprawidłowy adres operatora.",Toast.LENGTH_LONG).show();
      return;
    }
    paymentClicks++;
    try {
      CustomTabsIntent tab=new CustomTabsIntent.Builder().setShowTitle(true).build();
      setPaymentStage("Otwieranie Custom Tabs");
      tab.launchUrl(this,url);
      setPaymentStage("Przekazano HTTPS do przeglądarki");
    } catch (ActivityNotFoundException | SecurityException ex){
      try {
        Intent fallback=new Intent(Intent.ACTION_VIEW,url);
        fallback.addCategory(Intent.CATEGORY_BROWSABLE);
        startActivity(fallback);
        setPaymentStage("Przekazano do przeglądarki systemowej");
      } catch (ActivityNotFoundException | SecurityException e){
        setPaymentStage("STOP: brak dostępnej przeglądarki");
        Toast.makeText(this,"Brak dostępnej przeglądarki HTTPS.",Toast.LENGTH_LONG).show();
      }
    }
  }

  private final class PaymentBridge {
    @JavascriptInterface public void open(String token,String link){
      if(token==null || !paymentToken.equals(token))return;
      runOnUiThread(()->{
        Uri current=Uri.parse(web==null||web.getUrl()==null?"":web.getUrl());
        if(!isPortal(current)||!RETURN_PATH.equals(current.getPath()))return;
        Uri destination;
        try{destination=Uri.parse(link);}catch(Exception ex){return;}
        if(!isExternalHttps(destination))return;
        // Independently compare requested destination with the current
        // server-rendered link. Never trust arbitrary iframe URLs.
        web.evaluateJavascript(
          "(function(){var a=document.getElementById('dk-payment-link')||document.getElementById('dk-paynow-link');return a&&a.href?a.href:'';})()",
          result->{
            try {
              String actual=new JSONArray("["+result+"]").getString(0);
              if(destination.toString().equals(actual))openPaymentTab(destination);
              else setPaymentStage("STOP: niezgodny adres płatności");
            }catch(Exception e){setPaymentStage("STOP: brak adresu płatności w stronie");}
          });
      });
    }
  }

  private static final String PAYMENT_CAPTURE_JS =
    "(function(){if(window.__djPayNative316)return;window.__djPayNative316=1;"+
    "document.addEventListener('click',function(e){"+
    "var a=e.target&&e.target.closest&&e.target.closest('#dk-payment-link,#dk-paynow-link');"+
    "if(!a||!a.href||!window.DJSTAGENativePayment||!window.djstagePaymentToken)return;"+
    "try{var u=new URL(a.href,document.baseURI);"+
    "if(u.protocol!=='https:'||!u.hostname||u.username||u.password||"+
    "(u.port&&u.port!=='443')||u.hostname==='djstage.pl')return;"+
    "e.preventDefault();e.stopImmediatePropagation();"+
    "window.DJSTAGENativePayment.open(window.djstagePaymentToken,u.href);"+
    "}catch(_){}} ,true);})();";

  private final class PaymentPopupClient extends WebChromeClient {
    @Override public boolean onCreateWindow(WebView parent,boolean dialog,
      boolean isUserGesture,Message msg){
      if(!isUserGesture)return false;
      WebView popup=new WebView(MainActivity.this);
      popup.getSettings().setJavaScriptEnabled(false);
      popup.setWebViewClient(new WebViewClient(){
        boolean finished=false;
        private void dispatch(Uri uri){
          if(finished || uri==null || "about".equalsIgnoreCase(uri.getScheme()))return;
          finished=true;
          if(isDjCatalog(uri)) web.loadUrl(uri.toString());
          else if(isExternalHttps(uri))openPaymentTab(uri);
          else setPaymentStage("STOP: niedozwolona nawigacja popup");
          popup.post(popup::destroy);
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
          if(!r.isForMainFrame())return false;
          dispatch(r.getUrl());return true;
        }
        @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
          dispatch(Uri.parse(url));
        }
      });
      WebView.WebViewTransport t=(WebView.WebViewTransport)msg.obj;
      t.setWebView(popup);
      msg.sendToTarget();
      return true;
    }
  }

  @Override protected void onNewIntent(Intent intent){
    super.onNewIntent(intent);
    setIntent(intent);
    Uri uri=intent==null?null:intent.getData();
    if(uri!=null && isPortal(uri) && RETURN_PATH.equals(uri.getPath()) && web!=null){
      setPaymentStage("Powrót z operatora; status sprawdza serwer");
      web.loadUrl(uri.toString());
    }
  }

  @Override public void onBackPressed(){
    if(web!=null&&web.canGoBack()){web.goBack();return;}
    super.onBackPressed();
  }
  @Override protected void onDestroy(){
    if(web!=null){root.removeView(web);web.destroy();web=null;}
    super.onDestroy();
  }
}