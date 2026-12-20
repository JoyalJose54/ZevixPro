package com.app.zevix.utils;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Moves every cue time in an .srt or .vtt file earlier or later. */
public final class SubtitleShifter {

    private static final Pattern TIME = Pattern.compile("(?:(\\d{1,3}):)?(\\d{2}):(\\d{2})([,.])(\\d{3})");

    private SubtitleShifter() {}

    /** Returns the shifted text, or null if it holds no .srt / .vtt times. */
    public static String shift(String text, long offsetMs) {
        StringBuilder out = new StringBuilder(text.length() + 64);
        boolean found = false;
        int start = 0;
        while (start < text.length()) {
            int newline = text.indexOf('\n', start);
            int end = newline < 0 ? text.length() : newline + 1;
            String line = text.substring(start, end);
            if (line.contains("-->")) {
                Matcher m = TIME.matcher(line);
                StringBuffer shifted = new StringBuffer();
                while (m.find()) {
                    found = true;
                    long hours = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
                    long ms = ((hours * 60 + Long.parseLong(m.group(2))) * 60 + Long.parseLong(m.group(3))) * 1000
                            + Long.parseLong(m.group(5));
                    ms = Math.max(0, ms + offsetMs);
                    m.appendReplacement(shifted, String.format(Locale.US, "%02d:%02d:%02d%s%03d",
                            ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, m.group(4), ms % 1000));
                }
                m.appendTail(shifted);
                line = shifted.toString();
            }
            out.append(line);
            start = end;
        }
        return found ? out.toString() : null;
    }
}
