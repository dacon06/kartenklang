package de.kartenklang;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offizieller eingebetteter YouTube-Player. Er bleibt in der App und wird nie verdeckt abgespielt. */
@SuppressLint({"SetJavaScriptEnabled", "ViewConstructor"})
final class YouTube extends WebView {
    interface Listener { void onPlayerError(String code); }

    private static final Pattern ID = Pattern.compile("(?:v=|youtu\\.be/|shorts/|embed/|live/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])");

    private final Listener listener;
    private boolean linksAllowed;
    /** Letzter gemeldeter Zustand des Players; "1" heißt, der Song lief. */
    private volatile String last = "lädt";
    private volatile boolean started, loaded;

    YouTube(Context c, String video, int start, Listener l) throws IOException {
        super(c);
        listener = l;
        setBackgroundColor(0xFF000000);
        getSettings().setJavaScriptEnabled(true);
        getSettings().setDomStorageEnabled(true);
        getSettings().setMediaPlaybackRequiresUserGesture(false);
        addJavascriptInterface(this, "App");
        setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                // Nichts öffnet sich von allein. Nur ein bewusster Tipp auf den Player nach dem Aufdecken führt zu YouTube.
                if (linksAllowed && r.hasGesture() && "https".equals(r.getUrl().getScheme())) {
                    try { getContext().startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (RuntimeException ignored) { }
                }
                return true;
            }
        });
        // YouTube verlangt eine Herkunftsadresse; bei Apps ist das die umgekehrte App-Kennung.
        loadDataWithBaseURL("https://de.kartenklang", page(c).replace("VIDEO_ID", video).replace("START_SECONDS", String.valueOf(start)), "text/html", "utf-8", null);
    }

    void play() { onResume(); evaluateJavascript("play()", null); }
    void pause() { evaluateJavascript("pause()", null); }
    void restart() { evaluateJavascript("restart()", null); }
    boolean started() { return started; }
    boolean loaded() { return loaded; }
    String last() { return last; }
    void allowLinks() { linksAllowed = true; }

    @JavascriptInterface public void state(String s) {
        last = s;
        loaded = true;
        if (s.equals("1")) started = true;
        if (s.startsWith("error ")) post(() -> listener.onPlayerError(s.substring(6)));
    }

    /** Liest die Video-Kennung aus einem geteilten Link, sonst null. */
    static String id(String link) {
        Matcher m = ID.matcher(link);
        return m.find() ? m.group(1) : null;
    }

    private static String page(Context c) throws IOException {
        try (InputStream in = c.getAssets().open("player.html")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }
}
