package de.kartenklang;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Merkt sich, welche Musikdatei zu welcher Karte gehört. Von Hand gewählte Dateien haben Vorrang. */
final class Library {
    interface Progress { void at(int done, int total); }

    private final Context ctx;
    private final SharedPreferences auto, manual, starts;
    private final Map<String, String> videos = new HashMap<>();
    /** Mitgelieferte Startzeiten, Schlüssel wie bei key(). */
    private final Map<String, Integer> defaults = new HashMap<>();

    Library(Context c) {
        ctx = c.getApplicationContext();
        auto = ctx.getSharedPreferences("auto", 0);
        manual = ctx.getSharedPreferences("manual", 0);
        starts = ctx.getSharedPreferences("starts", 0);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(ctx.getAssets().open("videos.csv"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                String[] f = l.split(";");
                if (f.length < 2) continue;
                videos.put(f[0], f[1]);
                if (f.length > 2) defaults.put(key(f[0], f[1]), Integer.parseInt(f[2]));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Video zur Karte, falls keine Musikdatei da ist. Ein selbst eingefügter Link hat Vorrang vor allem. */
    String video(String nr) {
        String s = manual.getString(nr, "");
        if (s.startsWith("yt:")) return s.substring(3);
        return uri(nr) == null ? videos.get(nr) : null;
    }

    void setVideo(String nr, String id) { manual.edit().putString(nr, "yt:" + id).apply(); }

    /** Die Startzeit gehört zu Karte und Video. Bei einem anderen Video gilt sie nicht mehr. */
    private static String key(String nr, String video) { return nr + ":" + video; }

    int start(String nr) {
        String k = key(nr, video(nr));
        Integer d = defaults.get(k);
        return starts.getInt(k, d == null ? 0 : d);
    }

    void setStart(String nr, int seconds) { starts.edit().putInt(key(nr, video(nr)), seconds).apply(); }

    boolean ready(String nr) { return uri(nr) != null || video(nr) != null; }

    Uri uri(String nr) {
        String s = manual.getString(nr, auto.getString(nr, null));
        return s == null || s.startsWith("yt:") ? null : Uri.parse(s);
    }

    void set(String nr, Uri u) { manual.edit().putString(nr, u.toString()).apply(); }

    int count(List<Song> songs) {
        int n = 0;
        for (Song s : songs) if (ready(s.nr)) n++;
        return n;
    }

    /** Durchsucht den Ordner samt Unterordnern. Läuft im Hintergrund; gibt die Zahl der Musikdateien zurück. */
    int scan(Uri tree, List<Song> songs, Progress progress) {
        List<Uri> uris = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ArrayDeque<String> dirs = new ArrayDeque<>();
        dirs.add(DocumentsContract.getTreeDocumentId(tree));
        String[] cols = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE};
        while (!dirs.isEmpty()) {
            Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirs.poll());
            try (Cursor c = ctx.getContentResolver().query(kids, cols, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                    if (name == null) continue;
                    if (Document.MIME_TYPE_DIR.equals(mime)) dirs.add(id);
                    else if ((mime != null && mime.startsWith("audio/"))
                            || name.matches("(?i).+\\.(mp3|m4a|aac|flac|ogg|opus|wav)")) {
                        uris.add(DocumentsContract.buildDocumentUriUsingTree(tree, id));
                        names.add(name);
                    }
                }
            }
        }
        List<Matcher.Track> tracks = new ArrayList<>();
        for (int i = 0; i < uris.size(); i++) {
            String title = null, artist = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(ctx, uris.get(i));
                title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            } catch (RuntimeException ignored) {
                // Datei ohne lesbare Tags: der Dateiname muss reichen
            }
            try { r.release(); } catch (Exception ignored) { }
            tracks.add(new Matcher.Track(uris.get(i).toString(), names.get(i), title, artist));
            progress.at(i + 1, uris.size());
        }
        Map<String, String> found = new HashMap<>(Matcher.match(songs, tracks));
        SharedPreferences.Editor e = auto.edit().clear();
        for (Map.Entry<String, String> m : found.entrySet()) e.putString(m.getKey(), m.getValue());
        e.apply();
        return uris.size();
    }
}
