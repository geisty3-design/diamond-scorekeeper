package com.chadgeist.diamondscorekeeper;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String APP_HOST = "appassets.diamondscorekeeper.local";
    private static final String START_URL = "https://" + APP_HOST + "/index.html";
    private static final String LIVE_CHANNEL_ID = "diamond_live_score";
    private static final int LIVE_NOTIF_ID = 4201;
    private static final int REQ_OPEN_FILE = 1001;
    private static final int REQ_SAVE_JSON = 1002;
    private static final int REQ_POST_NOTIF = 1003;

    private FrameLayout rootLayout;
    private WebView webView;
    private ValueCallback<Uri[]> fileUploadCallback;
    private String pendingJsonContent;
    private boolean askedNotifPermission = false;
    private OnBackInvokedCallback backCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        }

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.parseColor("#EFF3FC"));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            rootLayout.setOnApplyWindowInsetsListener((View v, WindowInsets insets) -> {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars()
                                | WindowInsets.Type.displayCutout()
                                | WindowInsets.Type.ime()
                );
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#EFF3FC"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        configureWebView(webView);
        ensureLiveNotificationChannel();

        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        setContentView(rootLayout);

        applySystemBarAppearance(false);
        registerBackNavigation();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(START_URL);
        }
    }

    private void configureWebView(WebView wv) {
        WebSettings settings = wv.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        wv.addJavascriptInterface(new AndroidBridge(), "AndroidNative");

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return null;
                Uri uri = request.getUrl();
                if (!APP_HOST.equalsIgnoreCase(uri.getHost())) {
                    // External requests (e.g. statsapi.mlb.com live roster sync) use native HTTPS stack
                    return null;
                }

                String path = uri.getPath();
                if (path == null || path.isEmpty() || "/".equals(path)) {
                    path = "/index.html";
                }
                String assetPath = "www/" + (path.startsWith("/") ? path.substring(1) : path);

                try {
                    InputStream stream = getAssets().open(assetPath);
                    String mime = guessMimeType(assetPath);
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Access-Control-Allow-Origin", "*");
                    headers.put("Cache-Control", "no-cache");
                    return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers, stream);
                } catch (Exception e) {
                    byte[] msg = "Not Found".getBytes(StandardCharsets.UTF_8);
                    return new WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            404,
                            "Not Found",
                            new HashMap<>(),
                            new java.io.ByteArrayInputStream(msg)
                    );
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                Uri uri = request.getUrl();
                if (APP_HOST.equalsIgnoreCase(uri.getHost())) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Diamond Scorekeeper")
                        .setMessage(message)
                        .setPositiveButton("OK", (d, w) -> result.confirm())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Confirm")
                        .setMessage(message)
                        .setPositiveButton("OK", (d, w) -> result.confirm())
                        .setNegativeButton("Cancel", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, final JsPromptResult result) {
                final EditText input = new EditText(MainActivity.this);
                input.setSingleLine(true);
                if (defaultValue != null) {
                    input.setText(defaultValue);
                    input.setSelection(defaultValue.length());
                }
                int pad = (int) (18 * getResources().getDisplayMetrics().density);
                FrameLayout container = new FrameLayout(MainActivity.this);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                lp.setMargins(pad, pad / 2, pad, 0);
                input.setLayoutParams(lp);
                container.addView(input);

                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Diamond Scorekeeper")
                        .setMessage(message)
                        .setView(container)
                        .setPositiveButton("Save", (d, w) -> result.confirm(input.getText().toString()))
                        .setNegativeButton("Cancel", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileUploadCallback != null) {
                    fileUploadCallback.onReceiveValue(null);
                }
                fileUploadCallback = filePathCallback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
                try {
                    startActivityForResult(Intent.createChooser(intent, "Import Backup JSON"), REQ_OPEN_FILE);
                    return true;
                } catch (Exception e) {
                    fileUploadCallback = null;
                    return false;
                }
            }
        });
    }

    private void registerBackNavigation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback = this::handleSmartBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    backCallback
            );
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            handleSmartBack();
        }
    }

    private void handleSmartBack() {
        if (webView == null) {
            finish();
            return;
        }
        webView.evaluateJavascript(
                "(function(){ return !!(window.__handleAndroidBack && window.__handleAndroidBack()); })()",
                value -> {
                    if ("true".equals(value)) {
                        return;
                    }
                    if (webView.canGoBack()) {
                        webView.goBack();
                    } else {
                        finish();
                    }
                }
        );
    }

    private void ensureLiveNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                    LIVE_CHANNEL_ID,
                    "Live Game Scoreboard",
                    NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Silent lock-screen and status-bar live score while scoring an active game.");
            ch.setShowBadge(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
    }

    private void applySystemBarAppearance(boolean isDarkTheme) {
        int canvasColor = Color.parseColor(isDarkTheme ? "#070A12" : "#EFF3FC");
        if (rootLayout != null) {
            rootLayout.setBackgroundColor(canvasColor);
        }
        if (webView != null) {
            webView.setBackgroundColor(canvasColor);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(isDarkTheme ? 0 : mask, mask);
            }
        }
    }

    private static String guessMimeType(String path) {
        String lower = path.toLowerCase(Locale.US);
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".webmanifest")) return "application/manifest+json";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_OPEN_FILE) {
            if (fileUploadCallback != null) {
                Uri[] results = null;
                if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
                fileUploadCallback.onReceiveValue(results);
                fileUploadCallback = null;
            }
        } else if (requestCode == REQ_SAVE_JSON) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null && pendingJsonContent != null) {
                try (OutputStream os = getContentResolver().openOutputStream(data.getData(), "wt")) {
                    if (os != null) {
                        os.write(pendingJsonContent.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                        Toast.makeText(this, "Season backup saved!", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "Failed to save file: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            pendingJsonContent = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
        }
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }

    public class AndroidBridge {

        @JavascriptInterface
        public void printScorebook(final String jobName) {
            runOnUiThread(() -> {
                PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (printManager == null || webView == null) return;
                String safeName = (jobName == null || jobName.isEmpty()) ? "Diamond_Scorekeeper" : jobName;
                PrintDocumentAdapter adapter = webView.createPrintDocumentAdapter(safeName);
                PrintAttributes attrs = new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.NA_LETTER.asLandscape())
                        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                        .build();
                printManager.print(safeName, adapter, attrs);
            });
        }

        @JavascriptInterface
        public void saveJsonBackup(final String fileName, final String jsonContent) {
            runOnUiThread(() -> {
                pendingJsonContent = jsonContent;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(Intent.EXTRA_TITLE, fileName != null ? fileName : "diamond-scorekeeper-backup.json");
                try {
                    startActivityForResult(intent, REQ_SAVE_JSON);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Could not open Save dialog", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void shareText(final String title, final String text) {
            runOnUiThread(() -> {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_SUBJECT, title != null ? title : "Game Recap");
                send.putExtra(Intent.EXTRA_TEXT, text != null ? text : "");
                startActivity(Intent.createChooser(send, title != null ? title : "Share Game Recap"));
            });
        }

        @JavascriptInterface
        public void copyToClipboard(final String text) {
            runOnUiThread(() -> {
                ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cb != null) {
                    cb.setPrimaryClip(ClipData.newPlainText("Diamond Scorekeeper", text != null ? text : ""));
                }
            });
        }

        @JavascriptInterface
        public void setKeepScreenOn(final boolean keepOn) {
            runOnUiThread(() -> {
                if (keepOn) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }

        @JavascriptInterface
        public void setImmersiveFullscreen(final boolean enable) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController controller = getWindow().getInsetsController();
                    if (controller != null) {
                        if (enable) {
                            controller.hide(WindowInsets.Type.systemBars());
                            controller.setSystemBarsBehavior(
                                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            );
                        } else {
                            controller.show(WindowInsets.Type.systemBars());
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public void setStatusBarDark(final boolean isDark) {
            runOnUiThread(() -> applySystemBarAppearance(isDark));
        }

        @JavascriptInterface
        public void haptic(final String kind) {
            runOnUiThread(() -> {
                if (webView == null) return;
                int constant = HapticFeedbackConstants.CLOCK_TICK;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if ("confirm".equalsIgnoreCase(kind)) {
                        constant = HapticFeedbackConstants.CONFIRM;
                    } else if ("reject".equalsIgnoreCase(kind)) {
                        constant = HapticFeedbackConstants.REJECT;
                    }
                }
                webView.performHapticFeedback(constant);
            });
        }

        @JavascriptInterface
        public void updateLiveScoreNotification(final String title, final String subtitle) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                        if (!askedNotifPermission) {
                            askedNotifPermission = true;
                            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST_NOTIF);
                        }
                        return;
                    }
                }
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm == null) return;

                Intent openIntent = new Intent(MainActivity.this, MainActivity.class);
                openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent pi = PendingIntent.getActivity(
                        MainActivity.this,
                        0,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? new Notification.Builder(MainActivity.this, LIVE_CHANNEL_ID)
                        : new Notification.Builder(MainActivity.this);

                builder.setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle(title != null ? title : "Live Game")
                        .setContentText(subtitle != null ? subtitle : "")
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setVisibility(Notification.VISIBILITY_PUBLIC)
                        .setCategory(Notification.CATEGORY_STATUS)
                        .setColor(Color.parseColor("#2151EC"))
                        .setContentIntent(pi);

                nm.notify(LIVE_NOTIF_ID, builder.build());
            });
        }

        @JavascriptInterface
        public void clearLiveScoreNotification() {
            runOnUiThread(() -> {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.cancel(LIVE_NOTIF_ID);
                }
            });
        }

        @JavascriptInterface
        public String getAppVersion() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "4.1.0";
            }
        }

        @JavascriptInterface
        public void downloadAndInstallApk(final String downloadUrl) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
                runOnUiThread(() -> {
                    Toast.makeText(
                            MainActivity.this,
                            "Enable 'Install unknown apps' for Diamond Scorekeeper, then tap Update again.",
                            Toast.LENGTH_LONG
                    ).show();
                    Intent perm = new Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName())
                    );
                    perm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(perm);
                });
                return;
            }

            new Thread(() -> {
                HttpURLConnection conn = null;
                try {
                    File targetFile = ApkUpdateProvider.getCachedApkFile(MainActivity.this);
                    conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(12000);
                    conn.setReadTimeout(20000);
                    conn.setRequestProperty("User-Agent", "DiamondScorekeeper-Updater/4.1.0");

                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) {
                        throw new IllegalStateException("HTTP " + code);
                    }

                    long total = conn.getContentLengthLong();
                    long downloaded = 0L;
                    int lastPct = -1;

                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(targetFile)) {
                        byte[] buf = new byte[8192];
                        int read;
                        while ((read = in.read(buf)) > 0) {
                            out.write(buf, 0, read);
                            downloaded += read;
                            if (total > 0) {
                                int pct = (int) Math.min(100, (downloaded * 100L) / total);
                                if (pct != lastPct) {
                                    lastPct = pct;
                                    final int reportPct = pct;
                                    runOnUiThread(() -> {
                                        if (webView != null) {
                                            webView.evaluateJavascript(
                                                    "window.__onApkUpdateProgress && window.__onApkUpdateProgress(" + reportPct + ")",
                                                    null
                                            );
                                        }
                                    });
                                }
                            }
                        }
                    }

                    runOnUiThread(() -> {
                        if (webView != null) {
                            webView.evaluateJavascript(
                                    "window.__onApkUpdateProgress && window.__onApkUpdateProgress(100)",
                                    null
                            );
                        }
                        Intent installIntent = new Intent(Intent.ACTION_VIEW);
                        installIntent.setDataAndType(
                                ApkUpdateProvider.getContentUri(),
                                "application/vnd.android.package-archive"
                        );
                        installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(installIntent);
                    });
                } catch (Exception e) {
                    final String err = e.getMessage() != null ? e.getMessage().replace("'", "") : "Download failed";
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "Update failed: " + err, Toast.LENGTH_LONG).show();
                        if (webView != null) {
                            webView.evaluateJavascript(
                                    "window.__onApkUpdateError && window.__onApkUpdateError('" + err + "')",
                                    null
                            );
                        }
                    });
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }).start();
        }
    }
}
