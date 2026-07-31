package com.scholar.learning;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

public class MainActivity extends AppCompatActivity {
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String APP_ORIGIN = "https://" + APP_HOST;
    private static final String APP_URL = APP_ORIGIN + "/assets/scholar.html";
    private static final int MAX_EXPORT_BYTES = 5 * 1024 * 1024;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private String pendingExportContent;
    private ActivityResultLauncher<Intent> filePickerLauncher;
    private ActivityResultLauncher<Intent> exportLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerActivityLaunchers();
        setContentView(R.layout.activity_main);
        configureWebView();
        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) webView.loadUrl(APP_URL);
    }

    private void registerActivityLaunchers() {
        filePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    ValueCallback<Uri[]> callback = filePathCallback;
                    filePathCallback = null;
                    if (callback == null) return;
                    Uri[] uris = WebChromeClient.FileChooserParams.parseResult(result.getResultCode(), result.getData());
                    callback.onReceiveValue(uris);
                });
        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    String content = pendingExportContent;
                    pendingExportContent = null;
                    if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || content == null) return;
                    Uri uri = result.getData().getData();
                    if (uri == null) return;
                    try (OutputStream stream = getContentResolver().openOutputStream(uri, "w")) {
                        if (stream == null) throw new IOException("Could not open destination");
                        stream.write(content.getBytes(StandardCharsets.UTF_8));
                        Toast.makeText(this, "Course exported", Toast.LENGTH_SHORT).show();
                    } catch (IOException error) {
                        Toast.makeText(this, "Export failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        webView = findViewById(R.id.webview);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setUserAgentString(settings.getUserAgentString() + " Scholar/3.0");
        settings.setSafeBrowsingEnabled(true);
        boolean debuggable = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        WebView.setWebContentsDebuggingEnabled(debuggable);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false);

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        webView.setWebViewClient(new WebViewClientCompat() {
            @Override
            public @Nullable WebResourceResponse shouldInterceptRequest(
                    @NonNull WebView view, @NonNull WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(@NonNull WebView view, @NonNull WebResourceRequest request) {
                Uri uri = request.getUrl();
                int port = uri.getPort();
                if ("https".equalsIgnoreCase(uri.getScheme()) && APP_HOST.equalsIgnoreCase(uri.getHost()) && (port == -1 || port == 443)) return false;
                if ("https".equalsIgnoreCase(uri.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (ActivityNotFoundException ignored) { Toast.makeText(MainActivity.this, "No browser available", Toast.LENGTH_SHORT).show(); }
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try { filePickerLauncher.launch(params.createIntent()); }
                catch (RuntimeException error) {
                    ValueCallback<Uri[]> failed = filePathCallback;
                    filePathCallback = null;
                    if (failed != null) failed.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "No file picker available", Toast.LENGTH_SHORT).show();
                    return true;
                }
                return true;
            }
        });

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(
                    webView,
                    "ScholarNative",
                    Collections.singleton(APP_ORIGIN),
                    (view, message, sourceOrigin, isMainFrame, replyProxy) -> handleNativeMessage(message, sourceOrigin, isMainFrame));
        }
        installBackHandler();
    }

    private void handleNativeMessage(WebMessageCompat message, Uri sourceOrigin, boolean isMainFrame) {
        if (!isMainFrame || sourceOrigin == null || !APP_ORIGIN.equalsIgnoreCase(sourceOrigin.toString())) return;
        String raw = message.getData();
        if (raw == null) return;
        try {
            JSONObject payload = new JSONObject(raw);
            if (!"saveJson".equals(payload.optString("type"))) return;
            String content = payload.optString("content", "");
            if (content.isEmpty() || content.getBytes(StandardCharsets.UTF_8).length > MAX_EXPORT_BYTES) {
                Toast.makeText(this, "Course export is empty or too large", Toast.LENGTH_LONG).show();
                return;
            }
            String filename = sanitizeFilename(payload.optString("filename", "scholar-course.json"));
            synchronized (this) {
                if (pendingExportContent != null) {
                    Toast.makeText(this, "Finish or cancel the current export first", Toast.LENGTH_SHORT).show();
                    return;
                }
                pendingExportContent = content;
            }
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, filename);
            runOnUiThread(() -> {
                try {
                    exportLauncher.launch(intent);
                } catch (RuntimeException error) {
                    pendingExportContent = null;
                    Toast.makeText(MainActivity.this, "No document saver available", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (JSONException error) {
            Toast.makeText(this, "Invalid export request", Toast.LENGTH_SHORT).show();
        }
    }

    private String sanitizeFilename(String value) {
        String cleaned = value.replaceAll("[^a-zA-Z0-9._-]", "-");
        if (cleaned.length() > 80) cleaned = cleaned.substring(0, 80);
        if (cleaned.isEmpty() || cleaned.startsWith(".")) cleaned = "scholar-course";
        if (!cleaned.endsWith(".json")) cleaned += ".json";
        return cleaned;
    }

    private void installBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                webView.evaluateJavascript("Boolean(window.scholarBack && window.scholarBack())", handled -> {
                    if (!"true".equals(handled)) {
                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                    }
                });
            }
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        filePathCallback = null;
        pendingExportContent = null;
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
        }
        super.onDestroy();
    }
}
