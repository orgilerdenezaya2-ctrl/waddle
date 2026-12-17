package io.github.waddlepip;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;

public class MainActivity extends Activity {
  private WebView web;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().setStatusBarColor(0xFF000000);
    getWindow().setNavigationBarColor(0xFF000000);
    web = new WebView(this);
    web.setBackgroundColor(0xFF000000);
    WebSettings ws = web.getSettings();
    ws.setJavaScriptEnabled(true);
    ws.setDomStorageEnabled(true);
    ws.setDatabaseEnabled(true);
    ws.setMediaPlaybackRequiresUserGesture(false);
    web.addJavascriptInterface(new Bridge(), "WaddleNative");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        String host = u.getHost() == null ? "" : u.getHost();
        if (host.endsWith("github.io") || host.endsWith("firebaseapp.com") || host.endsWith("google.com")) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
        return true;
      }
    });
    setContentView(web);
    if (state != null) web.restoreState(state);
    else web.loadUrl(Store.APP_URL + hash(getIntent()));
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    Store.schedule(this);
  }

  private static String hash(Intent i) {
    String h = i == null ? null : i.getStringExtra("hash");
    return h == null ? "" : "#" + h;
  }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    String h = hash(i);
    if (!h.isEmpty()) web.evaluateJavascript("location.hash='" + h.substring(1) + "'", null);
  }

  @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }

  @Override public void onBackPressed() {
    if (web.canGoBack()) web.goBack(); else super.onBackPressed();
  }

  final class Bridge {
    @JavascriptInterface public String version() { return "1"; }

    @JavascriptInterface public void setWidgetData(String json) {
      try {
        JSONObject d = new JSONObject(json);
        String rt = d.optString("refreshToken");
        if (!rt.isEmpty()) Store.prefs(MainActivity.this).edit().putString("rt", rt).apply();
        Store.save(MainActivity.this, d);
        Widgets.updateAll(getApplicationContext());
      } catch (Exception ignored) { }
    }

    @JavascriptInterface public void testNotification() {
      Tick.notify(getApplicationContext(), "Waddle", "Test reminder. Pip says hi!");
    }
  }
}
