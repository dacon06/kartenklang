package de.kartenklang;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Ordnet Musikdateien anhand von Tags und Dateinamen den Karten zu. */
final class Matcher {
    static final class Track {
        final String id, name, title, artist;
        /** name = Dateiname mit Endung; title/artist aus den Tags oder null. */
        Track(String id, String name, String title, String artist) {
            this.id = id; this.name = name; this.title = title; this.artist = artist;
        }
    }

    private static final Set<String> FILLER = new HashSet<>(Arrays.asList(
            "the", "and", "his", "her", "die", "der", "das", "feat", "ft", "featuring", "orchestra", "of", "with", "mit", "und"));
    private static final Set<String> OTHER_VERSION = new HashSet<>(Arrays.asList(
            "live", "remix", "karaoke", "cover", "instrumental", "tribute", "unplugged", "acoustic", "demo", "mix", "ii"));

    /** Mindestpunktzahl: Titel und Künstler müssen passen, oder der Titel allein, wenn die Datei keinen Künstler nennt. */
    private static final int MIN = 60;

    static Map<String, String> match(List<Song> songs, List<Track> tracks) {
        Map<String, Integer> titleCount = new HashMap<>();
        for (Song s : songs) titleCount.merge(squash(core(s.title)), 1, Integer::sum);
        List<Object[]> hits = new ArrayList<>();
        for (Track t : tracks) {
            for (Song s : songs) {
                int p = score(s, t, titleCount.get(squash(core(s.title))) == 1);
                if (p >= MIN) hits.add(new Object[]{p, s.nr, t.id});
            }
        }
        Collections.sort(hits, (a, b) -> (Integer) b[0] - (Integer) a[0]);
        Map<String, String> out = new HashMap<>();
        Set<String> used = new HashSet<>();
        for (Object[] h : hits) {
            if (out.containsKey((String) h[1]) || used.contains((String) h[2])) continue;
            out.put((String) h[1], (String) h[2]);
            used.add((String) h[2]);
        }
        return out;
    }

    static int score(Song s, Track t, boolean uniqueTitle) {
        String base = t.name.replaceFirst("\\.[A-Za-z0-9]{2,4}$", "").replace('_', ' ');
        String file = norm(base);
        boolean tagged = t.title != null && !t.title.trim().isEmpty();
        int best = 0;
        for (String want : titles(s.title)) {
            if (tagged) {
                if (squash(norm(t.title)).equals(squash(want))) best = Math.max(best, 100);
                else if (squash(core(t.title)).equals(squash(want))) best = Math.max(best, 95);
            }
            if (squash(file.replaceFirst("^\\d{1,3} ", "")).equals(squash(want))) best = Math.max(best, 90);
            else if (words(file, want)) {
                // Je mehr vom Dateinamen durch Titel und Künstler erklärt ist, desto besser.
                Set<String> rest = new LinkedHashSet<>(Arrays.asList(file.split(" ")));
                rest.removeAll(Arrays.asList(want.split(" ")));
                rest.removeAll(Arrays.asList(norm(s.artist).split(" ")));
                rest.removeAll(FILLER);
                int extra = 0;
                for (String w : rest) if (!w.matches("\\d+")) extra++;
                best = Math.max(best, 85 - 5 * Math.min(extra, 6));
            }
        }
        if (best == 0) return 0;

        String tagArtist = t.artist == null ? "" : norm(t.artist);
        if (tagArtist.equals("unknown") || tagArtist.equals("unknown artist")) tagArtist = "";
        boolean artistOk = artist(s, tagArtist) || artist(s, file);
        if (!artistOk) {
            // Kein Künstler angegeben: nur bei exaktem, eindeutigem Titel gelten lassen.
            return tagArtist.isEmpty() && uniqueTitle && best >= 90 ? MIN : 0;
        }
        Set<String> have = new HashSet<>(Arrays.asList((file + " " + norm(tagged ? t.title : "")).split(" ")));
        have.removeAll(Arrays.asList(norm(s.title).split(" ")));
        have.retainAll(OTHER_VERSION);
        return best + 50 - (have.isEmpty() ? 0 : 30);
    }

    private static boolean artist(Song s, String have) {
        if (have.isEmpty()) return false;
        String all = s.artist + (s.title.equals("Layla") ? " & Eric Clapton" : "");
        for (String part : all.split("(?i) feat\\. | & | and ")) {
            String p = norm(part);
            if (words(have, p) || (squash(p).length() > 2 && squash(have).contains(squash(p)))) return true;
            List<String> need = new ArrayList<>(Arrays.asList(p.split(" ")));
            need.removeAll(FILLER);
            // Nachname oder Bandname reicht, z. B. "Gundermann" oder "Toten Hosen".
            if (!need.isEmpty()) {
                String last = need.get(need.size() - 1);
                if (last.length() > 3 && words(have, last)) return true;
            }
        }
        return false;
    }

    private static Set<String> titles(String title) {
        Set<String> out = new LinkedHashSet<>();
        out.add(norm(title));
        out.add(core(title));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(([^)]{12,})\\)").matcher(title);
        if (m.find()) out.add(norm(m.group(1)));
        out.remove("");
        return out;
    }

    /** Titel ohne Klammerzusätze und Anhänge wie " - Remastered 2011". */
    static String core(String s) {
        String c = norm(s.replaceAll("\\([^)]*\\)|\\[[^]]*\\]", " ").replaceFirst("\\s-\\s.*$", ""));
        return c.isEmpty() ? norm(s) : c;
    }

    static String norm(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace("ß", "ss"), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace("ae", "a").replace("oe", "o").replace("ue", "u")
                .replaceAll("['’‘`´ʻ.\"“”„]", "")
                .replace("&", " and ")
                .replaceAll("[^\\p{L}\\p{N}]+", " ");
        return n.trim();
    }

    private static String squash(String s) { return s.replace(" ", ""); }

    private static boolean words(String hay, String needle) {
        return !needle.isEmpty() && (" " + hay + " ").contains(" " + needle + " ");
    }
}
