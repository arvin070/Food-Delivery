package com.ammaveetusuvai.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.print.PrintManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JsResult;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** First-party website client. No native JavaScript bridge is exposed. */
public final class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(21, 61, 39);
    private static final int ORANGE = Color.rgb(197, 75, 12);
    private static final int GOLD = Color.rgb(232, 186, 43);
    private static final int BACKGROUND = Color.rgb(242, 248, 243);
    private WebView web;
    private FrameLayout content;
    private LinearLayout root;
    private ProgressBar progress;
    private Button back;
    private View notice;
    private String site = "";
    private String failedUrl;
    private boolean debug;
    private ValueCallback<Uri[]> files;
    private GeolocationPermissions.Callback locationCallback;
    private String locationOrigin;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        debug = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        try (InputStream input = getAssets().open("site.json")) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[1024]; int length;
            while ((length = input.read(buffer)) != -1) bytes.write(buffer, 0, length);
            site = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8)).optString("url", "");
        } catch (Exception ignored) { }
        if (debug) site = getPreferences(MODE_PRIVATE).getString("site", site);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        } else { root.setFitsSystemWindows(true); }
        setContentView(root);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ORANGE));
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        web = new WebView(this);
        web.setBackgroundColor(BACKGROUND);
        content.addView(web, new FrameLayout.LayoutParams(-1, -1));
        configureWebView();
        View line = new View(this);
        line.setBackgroundColor(GOLD);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(2)));
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setPadding(dp(4), dp(2), dp(4), dp(2));
        back = tool(toolbar, "Back", this::goBack);
        tool(toolbar, "Home", () -> loadSite());
        tool(toolbar, "Reload", () -> retry());
        tool(toolbar, "More", this::showMenu);
        root.addView(toolbar);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::goBack);
        }
        if (validOrigin(site) == null) showSetup();
        else if (state == null || web.restoreState(state) == null) loadSite();
    }

    private void configureWebView() {
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setGeolocationEnabled(true);
        settings.setUserAgentString(settings.getUserAgentString() + " AmmaVeetuSuvai/1.0");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        WebView.setWebContentsDebuggingEnabled(debug);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                if (trusted(request.getUrl().toString())) return false;
                openExternal(request.getUrl());
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                hideNotice(); failedUrl = null; progress.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE); back.setEnabled(web.canGoBack());
                CookieManager.getInstance().flush();
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    failedUrl = request.getUrl().toString();
                    showError("We couldn't connect", "Check your internet connection and try again. For a local server, keep your phone and computer on the same Wi-Fi.");
                }
            }
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 500) {
                    failedUrl = request.getUrl().toString();
                    showError("The kitchen will be back soon", "The website is temporarily unavailable. Please try again shortly.");
                }
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showError("Secure connection unavailable", "The website's security certificate could not be verified. Please try again later.");
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int value) { progress.setProgress(value); }
            @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setPositiveButton("OK", (d, w) -> result.confirm())
                    .setOnCancelListener(d -> result.cancel()).show(); return true;
            }
            @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setPositiveButton("Continue", (d, w) -> result.confirm())
                    .setNegativeButton("Cancel", (d, w) -> result.cancel()).setOnCancelListener(d -> result.cancel()).show(); return true;
            }
            @Override public boolean onCreateWindow(WebView view, boolean dialog, boolean userGesture, Message result) {
                if (!userGesture) return false;
                WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override public boolean shouldOverrideUrlLoading(WebView child, WebResourceRequest request) {
                        Uri url = request.getUrl();
                        if (trusted(url.toString())) web.loadUrl(url.toString()); else openExternal(url);
                        child.post(child::destroy); return true;
                    }
                });
                ((WebView.WebViewTransport) result.obj).setWebView(popup); result.sendToTarget(); return true;
            }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (!trusted(web.getUrl())) return false;
                if (files != null) files.onReceiveValue(null);
                files = callback;
                try { startActivityForResult(params.createIntent(), 101); }
                catch (Exception error) { files.onReceiveValue(null); files = null; }
                return true;
            }
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                if (!trusted(origin)) { callback.invoke(origin, false, false); return; }
                if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    callback.invoke(origin, true, false); return;
                }
                if (locationCallback != null) locationCallback.invoke(locationOrigin, false, false);
                locationOrigin = origin; locationCallback = callback;
                requestPermissions(new String[] { Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION }, 102);
            }
        });
    }

    private String validOrigin(String raw) {
        try {
            java.net.URI uri = new java.net.URI(raw);
            String host = uri.getHost();
            if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) return null;
            if (uri.getPath() != null && !uri.getPath().isEmpty() && !uri.getPath().equals("/")) return null;
            boolean local = host.matches("localhost|127\\.0\\.0\\.1|10(?:\\.\\d{1,3}){3}|192\\.168(?:\\.\\d{1,3}){2}|172\\.(?:1[6-9]|2\\d|3[01])(?:\\.\\d{1,3}){2}");
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !(debug && local && "http".equalsIgnoreCase(uri.getScheme()))) return null;
            return uri.getScheme().toLowerCase(Locale.ROOT) + "://" + host.toLowerCase(Locale.ROOT) + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
        } catch (Exception error) { return null; }
    }
    private boolean trusted(String raw) {
        if (raw == null || site.isEmpty()) return false;
        try {
            Uri a = Uri.parse(raw), b = Uri.parse(site);
            return a.getUserInfo() == null && a.getScheme() != null && a.getScheme().equalsIgnoreCase(b.getScheme())
                && a.getHost() != null && a.getHost().equalsIgnoreCase(b.getHost()) && port(a) == port(b);
        } catch (Exception error) { return false; }
    }
    private int port(Uri uri) { return uri.getPort() >= 0 ? uri.getPort() : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80; }
    private void loadSite() {
        if (validOrigin(site) == null) { showSetup(); return; }
        hideNotice(); failedUrl = null; web.loadUrl(site);
    }
    private void retry() {
        if (validOrigin(site) == null) { showSetup(); return; }
        String target = failedUrl != null && trusted(failedUrl) ? failedUrl : trusted(web.getUrl()) ? web.getUrl() : site;
        hideNotice(); web.loadUrl(target);
    }
    private void goBack() { if (web.canGoBack()) { hideNotice(); web.goBack(); } else finish(); }
    @Override public void onBackPressed() { goBack(); }
    private void openExternal(Uri url) {
        String scheme = url.getScheme() == null ? "" : url.getScheme().toLowerCase(Locale.ROOT);
        if (!java.util.Arrays.asList("https", "tel", "mailto", "geo", "upi", "tez", "phonepe", "paytmmp").contains(scheme)) {
            Toast.makeText(this, "This link cannot be opened in the app.", Toast.LENGTH_SHORT).show(); return;
        }
        try { startActivity(new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE)); }
        catch (Exception error) { Toast.makeText(this, "No app is available to open this link.", Toast.LENGTH_SHORT).show(); }
    }
    private LinearLayout panel(String title, String message) {
        hideNotice(); progress.setVisibility(View.GONE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER); box.setPadding(dp(28), dp(20), dp(28), dp(20)); box.setBackgroundColor(BACKGROUND);
        ImageView logo = new ImageView(this); logo.setImageResource(R.drawable.ic_launcher);
        box.addView(logo, new LinearLayout.LayoutParams(dp(88), dp(88)));
        TextView heading = new TextView(this); heading.setText(title); heading.setTextSize(24); heading.setTextColor(GREEN); heading.setGravity(Gravity.CENTER); heading.setPadding(0, dp(20), 0, dp(12)); box.addView(heading);
        TextView body = new TextView(this); body.setText(message); body.setTextSize(16); body.setTextColor(GREEN); body.setGravity(Gravity.CENTER); body.setPadding(0, 0, 0, dp(18)); box.addView(body);
        notice = box; content.addView(box, new FrameLayout.LayoutParams(-1, -1)); return box;
    }
    private void showError(String title, String message) {
        LinearLayout box = panel(title, message); action(box, "Try again", this::retry);
        if (debug) action(box, "Website address", this::showSetup);
    }
    private void showSetup() {
        web.stopLoading();
        LinearLayout box = panel("Amma Veetu Suvai", debug
            ? "Connect this test app to your website. You can use your live HTTPS address or a local server on the same Wi-Fi."
            : "The website address has not been configured. Please contact support for an updated app.");
        if (!debug) return;
        EditText input = new EditText(this); input.setSingleLine(true); input.setText(site); input.setHint("https://your-website.com"); input.setTextSize(16);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        input.setContentDescription("Website address"); box.addView(input, new LinearLayout.LayoutParams(-1, dp(56)));
        action(box, "Connect", () -> {
            String normalized = validOrigin(input.getText().toString().trim());
            if (normalized == null) { input.setError("Use HTTPS, or a private HTTP address for local testing. Include only the origin."); return; }
            site = normalized; getPreferences(MODE_PRIVATE).edit().putString("site", site).apply();
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
            loadSite();
        });
    }
    private void hideNotice() { if (notice != null) { content.removeView(notice); notice = null; } }
    private Button tool(LinearLayout row, String title, Runnable action) {
        Button button = new Button(this); button.setText(title); button.setTextSize(13); button.setAllCaps(false); button.setTextColor(GREEN); button.setMinWidth(0); button.setMinimumWidth(0);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BACKGROUND));
        button.setOnClickListener(v -> action.run()); row.addView(button, new LinearLayout.LayoutParams(0, dp(52), 1)); return button;
    }
    private void action(LinearLayout box, String title, Runnable action) {
        Button button = new Button(this); button.setText(title); button.setAllCaps(false); button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ORANGE)); button.setOnClickListener(v -> action.run()); box.addView(button, new LinearLayout.LayoutParams(-1, dp(56)));
    }
    private void showMenu() {
        String[] items = debug ? new String[] { "Share page", "Open in browser", "Print / save PDF", "Website address" } : new String[] { "Share page", "Open in browser", "Print / save PDF" };
        new AlertDialog.Builder(this).setTitle("Amma Veetu Suvai").setItems(items, (dialog, item) -> {
            if (item == 3) { showSetup(); return; }
            String current = trusted(web.getUrl()) ? web.getUrl() : site;
            if (current.isEmpty()) return;
            if (item == 0) startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, current), "Share page"));
            if (item == 1) {
                // Explicit user action may open a local development site in the browser.
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(current))); } catch (Exception ignored) { }
            }
            if (item == 2) ((PrintManager) getSystemService(PRINT_SERVICE)).print("Amma Veetu Suvai", web.createPrintDocumentAdapter("Amma Veetu Suvai"), null);
        }).show();
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 102 && locationCallback != null) {
            boolean allowed = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            locationCallback.invoke(locationOrigin, allowed && trusted(web.getUrl()), false); locationCallback = null;
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 101 && files != null) { files.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data)); files = null; }
    }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); web.saveState(state); }
    @Override protected void onPause() { web.onPause(); CookieManager.getInstance().flush(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }
    @Override protected void onDestroy() {
        if (files != null) files.onReceiveValue(null);
        if (locationCallback != null) locationCallback.invoke(locationOrigin, false, false);
        web.stopLoading(); content.removeView(web); web.destroy(); super.onDestroy();
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
