package com.munfordvillesports.app;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;

/**
 * Munfordville Sports for Android: a plain web view of https://www.munfordvillesports.com/app.
 * Capacitor's own bridge is not used, because its injected scripts freeze the Wix page (same fix as iOS).
 */
public class MainActivity extends AppCompatActivity {
    static final String START_URL = "https://www.munfordvillesports.com/app";
    static final int FILE_REQ = 4101;

    // In embedded Wix frames, call/email/text links are blocked, so hand them to the top page.
    static final String LINK_JS = "(function(){try{var re=/^(tel|mailto|sms):/i;var send=function(u){try{top.postMessage({mvsOpen:String(u)},'*')}catch(x){}};document.addEventListener('click',function(e){var a=e.target&&e.target.closest?e.target.closest('a[href]'):null;if(a&&re.test(a.getAttribute('href')||'')){e.preventDefault();e.stopPropagation();send(a.href)}},true);var wo=window.open;window.open=function(u){if(u&&re.test(String(u))){send(u);return null}return wo.apply(window,arguments)}}catch(err){}})();";
    // The top page opens those links, which the app then gives to the phone/email/messages app.
    static final String TOP_JS = "(function(){try{if(window.top!==window)return;window.addEventListener('message',function(e){if(e.data&&typeof e.data.mvsOpen==='string'&&/^(tel|mailto|sms):/i.test(e.data.mvsOpen)){window.location.href=e.data.mvsOpen}})}catch(err){}})();";

    WebView web;
    ValueCallback<Uri[]> fileCallback;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.AppTheme_NoActionBar);
        super.onCreate(savedInstanceState);

        // Draw edge to edge, then pad the page so it stays below the clock and above the nav bar.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), root);
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        // Lets the Wix site tell it is running inside the app.
        s.setUserAgentString(s.getUserAgentString() + " MunfordvilleSportsApp/1.0");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, TOP_JS + LINK_JS, Collections.singleton("*"));
        }

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
                if (scheme.equals("http") || scheme.equals("https")) {
                    if (!req.isForMainFrame()) return false;
                    if (opensOutside(u)) { openOutside(u); return true; }
                    return false;
                }
                if (scheme.equals("intent")) {
                    try {
                        Intent i = Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME);
                        startActivity(i);
                    } catch (Exception e) {
                        // ignore
                    }
                    return true;
                }
                // tel:, mailto:, sms:, geo: and other app links go to the phone's apps.
                openOutside(u);
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    startActivityForResult(params.createIntent(), FILE_REQ);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> openOutside(Uri.parse(url)));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (web.canGoBack()) {
                    web.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            Uri data = getIntent() != null ? getIntent().getData() : null;
            web.loadUrl(data != null && "https".equals(data.getScheme()) && isOurSite(data) ? data.toString() : START_URL);
        }
    }

    static boolean isOurSite(Uri u) {
        String h = u.getHost() == null ? "" : u.getHost().toLowerCase();
        return h.equals("munfordvillesports.com") || h.endsWith(".munfordvillesports.com");
    }

    // Maps, social media and video links open in their own apps; everything else (Wix, sign-in, checkout) stays in the app.
    static boolean opensOutside(Uri u) {
        String h = u.getHost() == null ? "" : u.getHost().toLowerCase();
        String p = u.getPath() == null ? "" : u.getPath();
        if (h.equals("maps.google.com") || h.equals("maps.app.goo.gl") || h.equals("goo.gl") || h.equals("maps.apple.com")) return true;
        if ((h.equals("www.google.com") || h.equals("google.com")) && p.startsWith("/maps")) return true;
        String[] social = {"facebook.com", "fb.com", "fb.me", "instagram.com", "youtube.com", "youtu.be", "twitter.com", "x.com", "tiktok.com"};
        for (String d : social) {
            if (h.equals(d) || h.endsWith("." + d)) return true;
        }
        return false;
    }

    void openOutside(Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            // no app can open it
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_REQ && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            fileCallback = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }
}
