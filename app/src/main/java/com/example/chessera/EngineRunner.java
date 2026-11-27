package com.example.chessera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import java.io.File;

public class EngineRunner {
    private WebView webView;
    private EngineCallback callback;
    private String loadedEngineFileName = "";

    public interface EngineCallback {
        void onMessageReceived(String message);
    }

    public EngineRunner(Context context, EngineCallback callback) {
        this.callback = callback;

        new Handler(Looper.getMainLooper()).post(() -> {
            webView = new WebView(context);
            WebSettings settings = webView.getSettings();

            settings.setJavaScriptEnabled(true);
            settings.setAllowFileAccess(true);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccessFromFileURLs(true);
            settings.setAllowUniversalAccessFromFileURLs(false);
            settings.setGeolocationEnabled(false);
            settings.setDomStorageEnabled(false);

            webView.setWebViewClient(new android.webkit.WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                    return true;
                }
            });
            webView.setWebChromeClient(new WebChromeClient());
            webView.addJavascriptInterface(new EngineBridge(), "AndroidBridge");
        });
    }

    public String getLoadedEngineFileName() {
        return loadedEngineFileName;
    }

    public void startEngine(Context context) {
        startEngine(context, EngineDownloader.FILE_NAME);
    }

    public void startEngine(Context context, String engineFileName) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (engineFileName == null || engineFileName.isEmpty()
                    || engineFileName.contains("..")
                    || engineFileName.contains("/")
                    || engineFileName.contains("\\")) {
                return;
            }
            File engineFile = new File(context.getFilesDir(), "engines/" + engineFileName);
            if (!engineFile.exists() || engineFile.length() < 4096) {
                if (callback != null) callback.onMessageReceived("Error: Engine file missing: " + engineFileName);
                return;
            }
            loadedEngineFileName = engineFileName;
            String fileUrl = "file://" + engineFile.getAbsolutePath();

            String htmlCode = "<html><body>" +
                    "<script>" +
                    "   if (window.engineWorker) { try { window.engineWorker.terminate(); } catch(e) {} }" +
                    "   var engineWorker;" +
                    "   try {" +
                    "       engineWorker = new Worker('" + fileUrl + "');" +
                    "       window.engineWorker = engineWorker;" +
                    "       engineWorker.onmessage = function(event) {" +
                    "           var msg = event.data ? event.data : event;" +
                    "           AndroidBridge.receiveMessage(String(msg));" +
                    "       };" +
                    "       engineWorker.onerror = function(err) {" +
                    "           AndroidBridge.receiveMessage('Worker Error: ' + err.message);" +
                    "       };" +
                    "   } catch(e) {" +
                    "           AndroidBridge.receiveMessage('Catch Error: ' + e);" +
                    "   }" +
                    "   window.sendCmd = function(cmd) {" +
                    "       if (engineWorker) {" +
                    "           engineWorker.postMessage(cmd);" +
                    "       }" +
                    "   };" +
                    "</script>" +
                    "</body></html>";

            webView.loadDataWithBaseURL("file:///", htmlCode, "text/html", "UTF-8", null);
        });
    }

    public void sendCommand(String command) {
        // Ensure karte hain ki command sirf Main Thread se jaye
        new Handler(Looper.getMainLooper()).post(() -> {
            if (webView != null) {
                String safe = command.replace("\\", "\\\\").replace("'", "\\'");
                webView.evaluateJavascript("window.sendCmd('" + safe + "');", null);
            }
        });
    }

    public void destroy() {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (webView != null) {
                try {
                    webView.evaluateJavascript("if (window.engineWorker) { try { window.engineWorker.terminate(); } catch(e) {} }", null);
                    webView.stopLoading();
                    webView.removeJavascriptInterface("AndroidBridge");
                    webView.loadUrl("about:blank");
                    webView.destroy();
                } catch (Exception ignored) {
                }
                webView = null;
            }
            callback = null;
        });
    }

    private class EngineBridge {
        @JavascriptInterface
        public void receiveMessage(String message) {
            if (callback != null) {
                callback.onMessageReceived(message);
            }
        }
    }
}