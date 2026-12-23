package de.kartenklang;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity implements Scanner.Listener {
    private static final int BG = 0xFF14161F, CARD = 0xFF232735, ACCENT = 0xFFFFC857, TEXT = 0xFFF4F4F6, DIM = 0xFFA3A8B8;
    private static final int PICK_FOLDER = 1, PICK_FILE = 2, ASK_CAMERA = 3;

    private enum Screen { HOME, SCAN, PLAY, LIST }

    private Screen screen = Screen.HOME;
    private List<Song> songs = new ArrayList<>();
    private Library library;
    private Song current;
    private boolean revealed, scanning;
    private MediaPlayer player;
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

    private void home() {
        stop();
        screen = Screen.HOME;
        LinearLayout v = column();
        v.addView(text("Kartenklang", 34, TEXT, true));
        int n = library.count(songs);
        v.addView(text(n == 0 ? "Wähle zuerst den Ordner mit deiner Musik." : n + " von " + songs.size() + " Songs bereit", 17, DIM, false));
        v.addView(space(36));
        if (n > 0) v.addView(button("Karte scannen", true, this::scan));
        v.addView(button(n == 0 ? "Musikordner wählen" : "Musikordner neu einlesen", n == 0, this::pickFolder));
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
        v.addView(frame, new FrameLayout.LayoutParams(dp(250), dp(250), Gravity.CENTER));
        hint = text("QR-Code der Karte in den Rahmen halten", 17, TEXT, true);
        hint.setBackgroundColor(0xB014161F);
        hint.setPadding(dp(16), dp(20), dp(16), dp(28));
        v.addView(hint, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(v);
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
        TextView sub = text("Antippen, um eine Datei von Hand zu wählen. Songs ohne Datei stehen oben.", 14, DIM, false);
        sub.setPadding(dp(16), 0, dp(16), dp(10));
        v.addView(sub);
        List<Song> rows = new ArrayList<>();
        for (Song s : songs) if (library.uri(s.nr) == null) rows.add(s);
        for (Song s : songs) if (library.uri(s.nr) != null) rows.add(s);
        ListView lv = new ListView(this);
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int i) { return rows.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup parent) {
                TextView t = old instanceof TextView ? (TextView) old : text("", 16, TEXT, false);
                Song s = rows.get(i);
                boolean ok = library.uri(s.nr) != null;
                t.setGravity(Gravity.START);
                t.setPadding(dp(16), dp(11), dp(16), dp(11));
                t.setTextColor(ok ? TEXT : ACCENT);
                t.setText((ok ? "✓  " : "fehlt  ") + s.title + "\n" + s.artist + ", " + s.year + "  (Karte " + s.nr + ")");
                return t;
            }
        });
        lv.setOnItemClickListener((p, view, i, id) -> {
            pickFor = rows.get(i).nr;
            listPos = lv.getFirstVisiblePosition();
            Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
            open(in, PICK_FILE);
        });
        v.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        lv.setSelection(listPos);
        setContentView(v);
    }

    // ---------- Scannen ----------

    @Override public void onCode(String code) {
        if (screen != Screen.SCAN) return;
        Song s = null;
        for (Song x : songs) if (code.equals("MK-" + x.nr)) s = x;
        if (s == null) { hint.setText("Das ist keine Karte aus diesem Spiel."); return; }
        Uri u = library.uri(s.nr);
        // Nur die Nummer nennen, sonst wäre der Titel verraten
        if (u == null) { hint.setText("Für Karte " + s.nr + " fehlt die Musikdatei."); return; }
        current = s;
        revealed = false;
        load(u);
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

    @Override protected void onStop() {
        super.onStop();
        pause();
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
