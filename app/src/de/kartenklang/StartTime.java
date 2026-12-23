package de.kartenklang;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Startzeiten von Videos, immer in Sekunden. */
final class StartTime {
    private static final Pattern INPUT = Pattern.compile("(?:(\\d{1,3}):([0-5]\\d)|(\\d{1,4}))");
    private static final Pattern LINK = Pattern.compile("[?&#](?:t|start)=(?:(\\d{1,2})h)?(?:(\\d{1,3})m)?(?:(\\d{1,5})s?)?(?=$|[&#])");

    private StartTime() { }

    /** Versteht "1:05" und "65". Leer heißt von vorn, -1 heißt unverständlich. */
    static int parse(String s) {
        s = s.trim();
        if (s.isEmpty()) return 0;
        Matcher m = INPUT.matcher(s);
        if (!m.matches()) return -1;
        return m.group(3) != null ? Integer.parseInt(m.group(3)) : num(m.group(1)) * 60 + num(m.group(2));
    }

    /** Startzeit aus einem Link wie "...?t=65" oder "...&t=1m5s", sonst 0. */
    static int fromLink(String link) {
        Matcher m = LINK.matcher(link.trim());
        return m.find() ? num(m.group(1)) * 3600 + num(m.group(2)) * 60 + num(m.group(3)) : 0;
    }

    static String format(int seconds) { return seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60; }

    private static int num(String s) { return s == null ? 0 : Integer.parseInt(s); }
}
