package de.kartenklang;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Eine Karte. Die Nummer steht als "MK-<nr>" im QR-Code und darf sich nie ändern. */
final class Song {
    final String nr, year, title, artist;

    Song(String nr, String year, String title, String artist) {
        this.nr = nr; this.year = year; this.title = title; this.artist = artist;
    }

    static List<Song> read(InputStream in) throws IOException {
        List<Song> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            r.readLine(); // Kopfzeile
            for (String l; (l = r.readLine()) != null; ) {
                String[] f = l.split(";");
                if (f.length == 4) out.add(new Song(f[0], f[1], f[2], f[3]));
            }
        }
        return out;
    }
}
