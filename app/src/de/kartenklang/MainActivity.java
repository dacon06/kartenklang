package de.kartenklang;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity implements Scanner.Listener, SensorEventListener {
    private static final int BG = 0xFF14161F, CARD = 0xFF232735, ACCENT = 0xFFFFC857, TEXT = 0xFFF4F4F6, DIM = 0xFFA3A8B8;
    private static final int PICK_FOLDER = 1, PICK_FILE = 2, ASK_CAMERA = 3;

    private enum Screen { HOME, SCAN, PLAY, LIST }

    private Screen screen = Screen.HOME;
    private List<Song> songs = new ArrayList<>();
    private Library library;
    private Song current;
    private boolean revealed, scanning;
    private MediaPlayer player;
    private YouTube tube;
    private boolean down;
    private String tubeError;
    private AudioFocusRequest focus;
    private Scanner scanner;
    private TextView hint;
    private Button playButton;
    private String pickFor;
    private int listPos;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        library = new Library(this);
        try {
            songs = Song.read(getAssets().open("songs.csv"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (state != null) pickFor = state.getString("pickFor");
        home();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("pickFor", pickFor);
    }

    // ---------- Bildschirme ----------

    /** Verdeckte Runde mit YouTube: Der Player läuft nur, solange das Handy auf dem Bildschirm liegt. */
    private void turnOver() {
        screen = Screen.PLAY;
        LinearLayout v = column();
        if (tubeError != null) {
            v.addView(text("Das Video zu Karte " + current.nr + " läuft gerade nicht.", 24, TEXT, true));
            v.addView(text(tubeError, 16, DIM, false));
        } else {
            v.addView(text(tube == null ? "Handy umdrehen" : "Welches Jahr? Welcher Song?", 30, ACCENT, true));
            v.addView(text(tube == null ? "Leg es mit dem Bildschirm nach unten auf den Tisch. Dann startet der Song."
                    : "Zum Weiterhören wieder umdrehen.", 18, TEXT, false));
            if (tube != null && !tube.started()) {
                v.addView(text("Der Song ist noch nicht gestartet (Status " + tube.last() + "). Dreh das Handy noch einmal um und warte kurz.", 15, DIM, false));
            }
        }
        v.addView(space(36));
        v.addView(button("Aufdecken", tubeError == null, this::revealVideo));
        if (tubeError != null) v.addView(button("Nächste Karte", true, this::scan));
        setContentView(v);
    }

    private void showPlayer() {
        if (tube == null) {
            try {
                tube = new YouTube(this, library.video(current.nr), library.start(current.nr), code -> {
                    tubeError = code.equals("netz") ? "Hat das Handy Internet?" : "Unter „Songs zuordnen“ kannst du einen anderen Link eintragen. (Fehler " + code + ")";
                    if (!revealed) turnOver();
                });
            } catch (IOException | RuntimeException e) {
                tubeError = "Auf diesem Handy fehlt „Android System WebView“.";
                turnOver();
                return;
            }
        }
        detach();
        setContentView(tube);
        tube.play();
        YouTube t = tube;
        t.postDelayed(() -> {
            if (tube != t || t.loaded() || tubeError != null || revealed) return;
            tubeError = "YouTube antwortet nicht. Hat das Handy Internet?";
            turnOver();
        }, 15000);
    }

    private void revealVideo() {
        revealed = true;
        LinearLayout v = column();
        v.addView(text(current.year, 72, ACCENT, true));
        v.addView(text(current.title, 28, TEXT, true));
        v.addView(text(current.artist, 20, DIM, false));
        v.addView(space(20));
        if (tube != null && tubeError == null) {
            detach();
            v.addView(tube, new LinearLayout.LayoutParams(-1, dp(220)));
            tube.allowLinks();
            tube.play();
            v.addView(space(14));
            v.addView(button("Von vorn", false, () -> { if (tube != null) tube.restart(); }));
        }
        v.addView(button("Nächste Karte", true, this::scan));
        setContentView(v);
    }

    private void detach() {
        if (tube.getParent() != null) ((ViewGroup) tube.getParent()).removeView(tube);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float z = e.values[2]; // etwa -9,8, wenn der Bildschirm nach unten zeigt
        boolean now = down ? z < -6.5f : z < -8f;
        if (now == down) return;
        down = now;
        if (screen != Screen.PLAY || revealed || tubeError != null || current == null || player != null) return;
        if (down) showPlayer();
        else if (tube != null) { tube.pause(); turnOver(); }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    private void home() {
        stop();
        screen = Screen.HOME;
        LinearLayout v = column();
        v.addView(text("Kartenklang", 34, TEXT, true));
        int n = library.count(songs);
        v.addView(text(n + " von " + songs.size() + " Songs bereit", 17, DIM, false));
        v.addView(space(36));
        if (n > 0) v.addView(button("Karte scannen", true, this::scan));
        v.addView(button("Eigene Musik einlesen", false, this::pickFolder));
        v.addView(button("Songs zuordnen", false, this::list));
        if (n > 0) v.addView(text("„Songs zuordnen“ zeigt alle Titel und Jahre.", 14, DIM, false));
        setContentView(v);
    }

    private void scan() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, ASK_CAMERA);
            return;
        }
        stop();
        screen = Screen.SCAN;
        FrameLayout v = new FrameLayout(this);
        v.setBackgroundColor(Color.BLACK);
        scanner = new Scanner(this, this);
        v.addView(scanner, new FrameLayout.LayoutParams(-1, -1));
        View frame = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setStroke(dp(4), ACCENT);
        g.setCornerRadius(dp(18));
        frame.setBackground(g);
        v.addView(frame, new FrameLayout.LayoutParams(dp(Scanner.FRAME_DP), dp(Scanner.FRAME_DP), Gravity.CENTER));
        hint = text("QR-Code der Karte in den Rahmen halten", 17, TEXT, true);
        hint.setBackgroundColor(0xB014161F);
        hint.setPadding(dp(16), dp(20), dp(16), dp(28));
        v.addView(hint, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(v);
        TextView h = hint;
        h.postDelayed(() -> {
            if (screen == Screen.SCAN && hint == h && h.getText().toString().startsWith("QR-Code")) {
                h.setText("Noch kein Code erkannt. Nur ein Code soll im Rahmen sein und ihn gut ausfüllen. Halte das Handy ruhig.");
            }
        }, 7000);
    }

    private void play() {
        screen = Screen.PLAY;
        LinearLayout v = column();
        if (revealed) {
            v.addView(text(current.year, 72, ACCENT, true));
            v.addView(text(current.title, 28, TEXT, true));
            v.addView(text(current.artist, 20, DIM, false));
        } else {
            v.addView(text("?", 110, ACCENT, true));
            v.addView(text("Welches Jahr? Welcher Song?", 20, TEXT, false));
        }
        v.addView(space(36));
        playButton = button("", false, this::toggle);
        v.addView(playButton);
        v.addView(button("Von vorn", false, () -> { if (player != null) { player.seekTo(0); start(); } }));
        if (!revealed) v.addView(button("Aufdecken", true, () -> { revealed = true; play(); }));
        else v.addView(button("Nächste Karte", true, this::scan));
        setContentView(v);
        label();
    }

    private void list() {
        stop();
        screen = Screen.LIST;
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setFitsSystemWindows(true);
        TextView head = text("Songs zuordnen", 24, TEXT, true);
        head.setPadding(dp(16), dp(18), dp(16), dp(2));
        v.addView(head);
        TextView sub = text("Antippen, um eine Datei oder einen YouTube-Link zu wählen. Fehlende Songs stehen oben.", 14, DIM, false);
        sub.setPadding(dp(16), 0, dp(16), dp(10));
        v.addView(sub);
        List<Song> rows = new ArrayList<>();
        for (Song s : songs) if (!library.ready(s.nr)) rows.add(s);
        for (Song s : songs) if (library.ready(s.nr)) rows.add(s);
        ListView lv = new ListView(this);
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int i) { return rows.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                TextView t = old instanceof TextView ? (TextView) old : text("", 16, TEXT, false);
                Song s = rows.get(i);
                boolean ok = library.ready(s.nr);
                t.setGravity(Gravity.START);
                t.setPadding(dp(16), dp(11), dp(16), dp(11));
                t.setTextColor(ok ? TEXT : ACCENT);
                t.setText((!ok ? "fehlt  " : library.video(s.nr) != null ? "▶  " : "✓  ") + s.title + "\n" + s.artist + ", " + s.year + "  (Karte " + s.nr + ")"
                        + (library.video(s.nr) != null && library.start(s.nr) > 0 ? "  ab " + StartTime.format(library.start(s.nr)) : ""));
                return t;
            }
        });
        lv.setOnItemClickListener((p, view, i, id) -> {
            pickFor = rows.get(i).nr;
            listPos = lv.getFirstVisiblePosition();
            new AlertDialog.Builder(this).setTitle(rows.get(i).title)
                    .setItems(library.video(pickFor) == null ? new String[]{"Datei vom Handy", "YouTube-Link einfügen"}
                            : new String[]{"Datei vom Handy", "YouTube-Link einfügen", "Startzeit im Video"}, (d, which) -> {
                        if (which == 0) open(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), PICK_FILE);
                        else if (which == 1) askLink();
                        else askStart();
                    }).show();
        });
        v.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        lv.setSelection(listPos);
        setContentView(v);
    }

    private void askLink() {
        EditText in = new EditText(this);
        in.setHint("https://youtu.be/…");
        in.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("YouTube-Link").setView(in).setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", (d, w) -> {
                    String id = YouTube.id(in.getText().toString());
                    if (id == null) { message("Das ist kein Link zu einem YouTube-Video."); return; }
                    library.setVideo(pickFor, id);
                    library.setStart(pickFor, StartTime.fromLink(in.getText().toString()));
                    list();
                }).show();
    }

    private void askStart() {
        EditText in = new EditText(this);
        in.setHint("zum Beispiel 0:35");
        in.setSingleLine(true);
        in.setText(StartTime.format(library.start(pickFor)));
        in.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this).setTitle("Song beginnt bei").setView(in).setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", (d, w) -> {
                    int t = StartTime.parse(in.getText().toString());
                    if (t < 0) { message("Bitte so eingeben: 0:35"); return; }
                    library.setStart(pickFor, t);
                    list();
                }).show();
    }

    // ---------- Scannen ----------

    @Override public void onCode(String code) {
        if (screen != Screen.SCAN) return;
        Song s = null;
        for (Song x : songs) if (code.equals("MK-" + x.nr)) s = x;
        if (s == null) { hint.setText("Das ist keine Karte aus diesem Spiel."); return; }
        Uri u = library.uri(s.nr);
        // Nur die Nummer nennen, sonst wäre der Titel verraten
        if (!library.ready(s.nr)) { hint.setText("Für Karte " + s.nr + " gibt es noch keinen Song."); return; }
        current = s;
        revealed = false;
        if (u != null) { load(u); return; }
        stop();
        tubeError = null;
        turnOver();
        if (down) showPlayer();
    }

    @Override public void onScanError(String error) {
        if (screen == Screen.SCAN) hint.setText("Fehler beim Lesen: " + error);
    }

    @Override public void onCameraError() {
        if (screen == Screen.SCAN) hint.setText("Die Kamera lässt sich nicht öffnen. Benutzt sie gerade eine andere App?");
    }

    // ---------- Abspielen ----------

    private void load(Uri u) {
        stop();
        AudioAttributes attr = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attr)
                .setOnAudioFocusChangeListener(c -> { if (c < 0 && c != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) pause(); }).build();
        MediaPlayer p = new MediaPlayer();
        player = p;
        p.setAudioAttributes(attr);
        p.setOnPreparedListener(x -> { if (player == p) { play(); start(); } });
        p.setOnCompletionListener(x -> label());
        p.setOnErrorListener((x, a, b) -> { if (player == p) broken(); return true; });
        try {
            p.setDataSource(this, u);
            p.prepareAsync();
        } catch (IOException | RuntimeException e) {
            broken();
        }
    }

    private void broken() {
        String nr = current.nr;
        home();
        message("Die Musikdatei für Karte " + nr + " lässt sich nicht abspielen. Wurde sie verschoben oder gelöscht? Lies den Musikordner neu ein.");
    }

    private void start() {
        if (player == null) return;
        getSystemService(AudioManager.class).requestAudioFocus(focus);
        player.start();
        label();
    }

    private void pause() {
        if (player != null && screen == Screen.PLAY && player.isPlaying()) player.pause();
        label();
    }

    private void toggle() {
        if (player == null) return;
        if (player.isPlaying()) pause(); else start();
    }

    private void label() {
        if (playButton != null && player != null && screen == Screen.PLAY) playButton.setText(player.isPlaying() ? "Pause" : "Abspielen");
    }

    private void stop() {
        if (scanner != null) { scanner.close(); scanner = null; }
        if (player != null) { player.release(); player = null; }
        if (tube != null) { detach(); tube.destroy(); tube = null; }
        if (focus != null) { getSystemService(AudioManager.class).abandonAudioFocusRequest(focus); focus = null; }
    }

    // ---------- Musikordner ----------

    private void pickFolder() { open(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_FOLDER); }

    private void open(Intent i, int code) {
        try { startActivityForResult(i, code); }
        catch (ActivityNotFoundException e) { message("Auf diesem Handy fehlt die Dateiauswahl."); }
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (SecurityException e) { message("Die App darf auf diesen Ort nicht dauerhaft zugreifen. Bitte wähle einen Ordner im Handyspeicher."); return; }
        if (req == PICK_FILE && pickFor != null) { library.set(pickFor, u); pickFor = null; list(); }
        if (req == PICK_FOLDER) readFolder(u);
    }

    private void readFolder(Uri tree) {
        if (scanning) return;
        scanning = true;
        TextView t = text("Musikordner wird durchsucht …", 18, TEXT, false);
        t.setPadding(dp(24), dp(28), dp(24), dp(28));
        AlertDialog d = new AlertDialog.Builder(this).setView(t).setCancelable(false).show();
        new Thread(() -> {
            String msg;
            try {
                int files = library.scan(tree, songs, (a, b) -> runOnUiThread(() -> t.setText("Datei " + a + " von " + b)));
                int n = library.count(songs);
                msg = files + " Musikdateien gefunden, " + n + " von " + songs.size() + " Karten sind bereit."
                        + (n < songs.size() ? "\n\nFehlende Songs findest du unter „Songs zuordnen“ ganz oben." : "");
            } catch (RuntimeException e) {
                msg = "Der Ordner ließ sich nicht lesen. Bitte wähle ihn noch einmal aus.";
            }
            String m = msg;
            runOnUiThread(() -> {
                scanning = false;
                if (isDestroyed()) return;
                d.dismiss();
                home();
                message(m);
            });
        }).start();
    }

    // ---------- System ----------

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        if (req != ASK_CAMERA) return;
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) scan();
        else message("Ohne Kamera kann die App keine Karten scannen. Du kannst sie in den Android-Einstellungen der App erlauben.");
    }

    @Override protected void onResume() {
        super.onResume();
        SensorManager m = getSystemService(SensorManager.class);
        Sensor s = m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (s != null) m.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
    }

    @Override protected void onPause() {
        getSystemService(SensorManager.class).unregisterListener(this);
        super.onPause();
    }

    @Override protected void onStop() {
        super.onStop();
        pause();
        if (tube != null) { tube.pause(); if (!revealed) { down = false; turnOver(); } }
        if (screen == Screen.SCAN) home(); // Kamera freigeben
    }

    @Override protected void onDestroy() { stop(); super.onDestroy(); }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (screen == Screen.HOME) super.onBackPressed(); else home();
    }

    // ---------- Bausteine ----------

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackgroundColor(BG);
        v.setPadding(dp(24), dp(24), dp(24), dp(24));
        return v;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(4), 0, dp(4));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private View space(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        return v;
    }

    private Button button(String s, boolean primary, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(19);
        b.setTextColor(primary ? BG : TEXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? ACCENT : CARD);
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(62));
        p.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(p);
        b.setOnClickListener(x -> r.run());
        return b;
    }

    private void message(String s) { new AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK", null).show(); }
}
