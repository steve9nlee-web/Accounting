package com.apledger.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(webView);

        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/index.html");
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    /**
     * JS bridge. @JavascriptInterface methods run on the WebView's dedicated
     * bridge thread (not the UI thread), so blocking network I/O is allowed.
     * Doing the HTTP call natively avoids CORS restrictions that would apply
     * to fetch() from a file:// origin.
     */
    public class Bridge {

        @JavascriptInterface
        public String postJson(String urlStr, String body) {
            HttpURLConnection conn = null;
            try {
                // Apps Script web apps reply with a 302 redirect to
                // script.googleusercontent.com; HttpURLConnection follows
                // same-host redirects only, so handle redirects manually.
                String current = urlStr;
                byte[] payload = body.getBytes(StandardCharsets.UTF_8);
                for (int hop = 0; hop < 5; hop++) {
                    URL url = new URL(current);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(20000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(false);
                    if (hop == 0) {
                        conn.setRequestMethod("POST");
                        conn.setDoOutput(true);
                        conn.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
                        OutputStream os = conn.getOutputStream();
                        os.write(payload);
                        os.close();
                    } else {
                        conn.setRequestMethod("GET");
                    }
                    int code = conn.getResponseCode();
                    if (code >= 300 && code < 400) {
                        String loc = conn.getHeaderField("Location");
                        conn.disconnect();
                        if (loc == null) return "{\"ok\":false,\"error\":\"Redirect without location\"}";
                        current = loc;
                        continue;
                    }
                    InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                    if (in == null) return "{\"ok\":false,\"error\":\"HTTP " + code + "\"}";
                    BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line).append('\n');
                    r.close();
                    return sb.toString();
                }
                return "{\"ok\":false,\"error\":\"Too many redirects\"}";
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                return "{\"ok\":false,\"error\":\"" + msg.replace("\"", "'") + "\"}";
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
    }
}
