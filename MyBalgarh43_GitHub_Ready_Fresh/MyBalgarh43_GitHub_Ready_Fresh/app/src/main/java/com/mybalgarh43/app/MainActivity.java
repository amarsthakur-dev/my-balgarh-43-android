package com.mybalgarh43.app;

import android.Manifest;
import android.os.Build;
import com.google.firebase.messaging.FirebaseMessaging;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Environment;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.view.View;

import org.json.JSONObject;

import java.util.UUID;
import java.io.ByteArrayOutputStream;
import android.util.Base64;

public class MainActivity extends Activity {
    private static final String HOME = "https://mybalgarh43.pages.dev/";
    private static final String HOST = "mybalgarh43.pages.dev";
    private static final int REQ_FILE = 101;
    private static final int REQ_LOCATION = 102;
    private static final int REQ_NOTIFICATIONS = 103;
    private static final int REQ_CAMERA_CAPTURE = 104;

    private WebView webView;
    private ValueCallback<Uri[]> fileChooserCallback;
    private Uri cameraOutputUri;
    private File cameraOutputFile;
    private GeolocationPermissions.Callback geoCallback;
    private String geoOrigin;
    private String pendingNonce;
    private String pendingIdToken;
    private boolean homePageReady;
    private String nativeCameraTarget;
    private ProgressBar loading;

    private final String offlineHtml = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
            + "<body style='font-family:sans-serif;text-align:center;padding:40px 20px;color:#123b32'>"
            + "<div style='font-size:52px'>📶</div><h2>इंटरनेट कनेक्शन उपलब्ध नहीं है</h2>"
            + "<p>इंटरनेट चालू करके दोबारा कोशिश करें।</p>"
            + "<button onclick=\"location.href='" + HOME + "'\" style='padding:12px 22px;border:0;border-radius:9px;background:#123b32;color:white'>Retry</button>"
            + "</body></html>";

    public class AndroidBridge {
        @JavascriptInterface
        public String getFcmToken() {
            return getSharedPreferences("ward43_push", MODE_PRIVATE).getString("fcm_token", "");
        }

        @JavascriptInterface
        public void captureCamera(String target) {
            runOnUiThread(() -> {
                nativeCameraTarget = (target == null || target.isEmpty()) ? "complaint" : target;
                try {
                    launchNativeCamera();
                } catch (Exception e) {
                    deliverNativeCameraError();
                }
            });
        }

        @JavascriptInterface
        public void startGoogleLogin() {
            runOnUiThread(() -> {
                String nonce = UUID.randomUUID().toString();
                pendingNonce = nonce;
                getPreferences(MODE_PRIVATE).edit().putString("pending_google_nonce", nonce).apply();
                Uri loginUri = Uri.parse(HOME + "app-login.html").buildUpon()
                        .appendQueryParameter("nonce", nonce).build();
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, loginUri));
                } catch (ActivityNotFoundException ignored) {
                    // Keep the website usable if no browser can handle the URL.
                }
            });
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(18, 59, 50));
        getWindow().setNavigationBarColor(Color.BLACK);

        pendingNonce = getPreferences(MODE_PRIVATE).getString("pending_google_nonce", null);
        createNotificationChannel();
        requestNotificationPermissionIfNeeded();
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token ->
                getSharedPreferences("ward43_push", MODE_PRIVATE).edit().putString("fcm_token", token).apply());

        webView = new WebView(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(18, 59, 50));
        root.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        loading = new ProgressBar(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2);
        lp.gravity = android.view.Gravity.CENTER;
        root.addView(loading, lp);
        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setUserAgentString(settings.getUserAgentString() + " MyBalgarh43Android/1.1");
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return routeUrl(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return routeUrl(Uri.parse(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (loading != null) loading.setVisibility(View.GONE);
                if (url != null && url.startsWith(HOME)) {
                    homePageReady = true;
                    deliverGoogleTokenIfReady();
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    if (loading != null) loading.setVisibility(View.GONE);
                    homePageReady = false;
                    view.loadDataWithBaseURL(HOME, offlineHtml, "text/html", "UTF-8", null);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileChooserCallback != null) fileChooserCallback.onReceiveValue(null);
                fileChooserCallback = callback;
                // Allow the Android system picker so citizens can attach an existing image file.
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    finishFileChooser(null);
                    return true;
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                boolean granted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                if (granted) {
                    callback.invoke(origin, true, false);
                } else {
                    geoCallback = callback;
                    geoOrigin = origin;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
                }
            }
        });

        // Always load the current live Cloudflare site; always load the current website.
        webView.clearCache(true);
        webView.clearHistory();
        webView.loadUrl(HOME);
        handleAuthIntent(getIntent());
    }

    private void launchNativeCamera() throws IOException {
        Intent cameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
        if (cameraIntent.resolveActivity(getPackageManager()) == null) {
            if (fileChooserCallback != null) finishFileChooser(null); else deliverNativeCameraError();
            return;
        }
        File pictures = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (pictures == null) pictures = getCacheDir();
        cameraOutputFile = File.createTempFile("ward43_capture_", ".jpg", pictures);
        cameraOutputUri = FileProvider.getUriForFile(
                this, getPackageName() + ".fileprovider", cameraOutputFile);
        cameraIntent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, cameraOutputUri);
        cameraIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(cameraIntent, REQ_CAMERA_CAPTURE);
    }

    private void finishFileChooser(Uri[] result) {
        if (fileChooserCallback != null) {
            fileChooserCallback.onReceiveValue(result);
            fileChooserCallback = null;
        }
        if (result == null && cameraOutputFile != null) {
            // Keep no abandoned temporary capture after cancellation/failure.
            cameraOutputFile.delete();
            cameraOutputFile = null;
            cameraOutputUri = null;
        }
    }

    private void deliverNativeCameraPhoto() {
        try {
            Bitmap bitmap = BitmapFactory.decodeFile(cameraOutputFile.getAbsolutePath());
            if (bitmap == null) throw new IOException("Could not decode camera image");
            int maxSide = 1600;
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            float scale = Math.min(1f, (float) maxSide / Math.max(w, h));
            Bitmap resized = scale < 1f ? Bitmap.createScaledBitmap(bitmap, Math.round(w * scale), Math.round(h * scale), true) : bitmap;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            resized.compress(Bitmap.CompressFormat.JPEG, 78, out);
            if (resized != bitmap) resized.recycle();
            bitmap.recycle();
            String encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            String target = nativeCameraTarget;
            nativeCameraTarget = null;
            if (webView != null) webView.post(() -> webView.evaluateJavascript(
                    "window.onNativeCameraResult && window.onNativeCameraResult(" + JSONObject.quote(encoded) + "," + JSONObject.quote(target) + ",null);", null));
        } catch (Exception e) {
            deliverNativeCameraError();
        } finally {
            if (cameraOutputFile != null) cameraOutputFile.delete();
            cameraOutputFile = null; cameraOutputUri = null;
        }
    }

    private void deliverNativeCameraError() {
        String target = nativeCameraTarget == null ? "complaint" : nativeCameraTarget;
        nativeCameraTarget = null;
        if (webView != null) webView.post(() -> webView.evaluateJavascript(
                "window.onNativeCameraResult && window.onNativeCameraResult(''," + JSONObject.quote(target) + ",true);", null));
        if (cameraOutputFile != null) cameraOutputFile.delete();
        cameraOutputFile = null; cameraOutputUri = null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    Ward43MessagingService.CHANNEL_ID, "Ward 43 Complaints", android.app.NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("नई नागरिक शिकायतों की सूचना");
            android.app.NotificationManager manager = getSystemService(android.app.NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        }
    }

    private boolean routeUrl(Uri uri) {
        String scheme = uri.getScheme();
        if ("about".equals(scheme)) return false;
        if (("https".equals(scheme) || "http".equals(scheme)) && HOST.equalsIgnoreCase(uri.getHost())) {
            return false;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException ignored) {
        }
        return true;
    }

    private void handleAuthIntent(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        Uri data = intent.getData();
        if (!"mybalgarh43".equals(data.getScheme()) || !"auth".equals(data.getHost())) return;
        String token = data.getQueryParameter("idToken");
        String nonce = data.getQueryParameter("nonce");
        intent.setData(null);
        if (token == null || nonce == null || pendingNonce == null || !pendingNonce.equals(nonce)) return;
        pendingNonce = null;
        getPreferences(MODE_PRIVATE).edit().remove("pending_google_nonce").apply();
        pendingIdToken = token;
        deliverGoogleTokenIfReady();
    }

    private void deliverGoogleTokenIfReady() {
        if (!homePageReady || pendingIdToken == null || webView == null) return;
        String token = pendingIdToken;
        pendingIdToken = null;
        webView.evaluateJavascript("(window.onAppGoogleToken||function(t){window.__pendingAppGoogleToken=t;})("
                + JSONObject.quote(token) + ")", null);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAuthIntent(intent);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE) {
            Uri[] picked = null;
            if (resultCode == RESULT_OK) picked = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            finishFileChooser(picked);
            return;
        }
        if (requestCode == REQ_CAMERA_CAPTURE) {
            boolean success = resultCode == RESULT_OK && cameraOutputFile != null && cameraOutputFile.exists()
                    && cameraOutputFile.length() > 0;
            if (fileChooserCallback != null) {
                if (success && cameraOutputUri != null) finishFileChooser(new Uri[]{cameraOutputUri});
                else finishFileChooser(null);
            } else if (nativeCameraTarget != null) {
                if (success) deliverNativeCameraPhoto(); else deliverNativeCameraError();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION && geoCallback != null) {
            boolean allowed = false;
            for (int result : grantResults) if (result == PackageManager.PERMISSION_GRANTED) allowed = true;
            geoCallback.invoke(geoOrigin, allowed, false);
            geoCallback = null;
            geoOrigin = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
