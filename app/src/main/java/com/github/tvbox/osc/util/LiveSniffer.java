package com.github.tvbox.osc.util;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 直播网页源嗅探：频道地址不是直链时，用隐藏 WebView 加载页面，
 * 拦截页面发出的请求，命中视频规则（DefaultConfig 格式表 + 配置 rules，复用 VideoParseRuler）
 * 的第一个地址就是真实流地址。机制与点播页嗅探一致，只是做成独立的一次性工具。
 */
public class LiveSniffer {

    public interface Callback {
        void onFound(String streamUrl, Map<String, String> headers);

        void onFail();
    }

    private static final long TIMEOUT_MS = 20000;
    private static final String[] DIRECT_EXTENSIONS = {
            ".m3u8", ".ts", ".mp4", ".flv", ".mpd", ".mkv", ".avi", ".mov", ".m4v",
            ".webm", ".mp3", ".aac", ".flac", ".m3u", ".mpg", ".mpeg", ".rm", ".rmvb", ".wmv", ".ogg"
    };

    /** 是否可以直接交给播放器的地址（协议型或已知媒体扩展名）。 */
    public static boolean isDirectUrl(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase();
        if (u.startsWith("rtsp://") || u.startsWith("rtmp://") || u.startsWith("udp://")
                || u.startsWith("rtp://") || u.startsWith("file://") || u.startsWith("smb://")
                || u.startsWith("ftp://") || u.startsWith("content://")) {
            return true;
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) return true; // 未知协议不嗅探，交给播放器报错
        String path = u;
        int q = path.indexOf('?');
        if (q > 0) path = path.substring(0, q);
        int frag = path.indexOf('#');
        if (frag > 0) path = path.substring(0, frag);
        for (String ext : DIRECT_EXTENSIONS) {
            if (path.endsWith(ext)) return true;
        }
        return false;
    }

    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean finished = new AtomicBoolean(false);
    private WebView webView;
    private Callback callback;
    private String currentPageUrl;
    private Map<String, String> pageHeaders;

    public LiveSniffer(Activity activity) {
        this.activity = activity;
    }

    public void sniff(final String pageUrl, final Map<String, String> headers, Callback cb) {
        callback = cb;
        currentPageUrl = pageUrl;
        pageHeaders = headers;
        main.post(new Runnable() {
            @Override
            public void run() {
                startWebView(pageUrl, headers);
            }
        });
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                fail();
            }
        }, TIMEOUT_MS);
    }

    private void startWebView(final String pageUrl, Map<String, String> headers) {
        if (finished.get()) return;
        try {
            webView = new WebView(activity);
            webView.setFocusable(false);
            activity.addContentView(webView, new ViewGroup.LayoutParams(1, 1));
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setBlockNetworkImage(true);
            settings.setMediaPlaybackRequiresUserGesture(false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            }
            if (headers != null && headers.containsKey("User-Agent")) {
                settings.setUserAgentString(headers.get("User-Agent"));
            }
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    if (request != null && request.getUrl() != null) {
                        checkUrl(pageUrl, request.getUrl().toString());
                    }
                    return null;
                }

                @SuppressWarnings("deprecation")
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                    checkUrl(pageUrl, url);
                    return null;
                }
            });
            if (headers != null && !headers.isEmpty()) {
                webView.loadUrl(pageUrl, headers);
            } else {
                webView.loadUrl(pageUrl);
            }
        } catch (Throwable th) {
            fail();
        }
    }

    private void checkUrl(String pageUrl, String url) {
        if (finished.get() || url == null) return;
        boolean isVideo;
        try {
            isVideo = VideoParseRuler.checkIsVideoForParse(pageUrl, url);
        } catch (Throwable th) {
            isVideo = false;
        }
        if (isVideo) {
            found(url);
        }
    }

    private void found(final String streamUrl) {
        if (!finished.compareAndSet(false, true)) return;
        main.post(new Runnable() {
            @Override
            public void run() {
                destroyWebView();
                if (callback != null) {
                    Map<String, String> playHeaders = new HashMap<>();
                    if (pageHeaders != null) playHeaders.putAll(pageHeaders);
                    if (!playHeaders.containsKey("Referer") && currentPageUrl != null) {
                        playHeaders.put("Referer", currentPageUrl);
                    }
                    callback.onFound(streamUrl, playHeaders);
                }
            }
        });
    }

    private void fail() {
        if (!finished.compareAndSet(false, true)) return;
        main.post(new Runnable() {
            @Override
            public void run() {
                destroyWebView();
                if (callback != null) callback.onFail();
            }
        });
    }

    /** 取消嗅探（切台时调用）：之后的回调一律不再触发。 */
    public void stop() {
        finished.set(true);
        main.removeCallbacksAndMessages(null);
        main.post(new Runnable() {
            @Override
            public void run() {
                destroyWebView();
            }
        });
        callback = null;
    }

    private void destroyWebView() {
        if (webView != null) {
            try {
                webView.stopLoading();
                webView.loadUrl("about:blank");
                if (webView.getParent() != null) {
                    ((ViewGroup) webView.getParent()).removeView(webView);
                }
                webView.destroy();
            } catch (Throwable th) {
            }
            webView = null;
        }
    }
}
