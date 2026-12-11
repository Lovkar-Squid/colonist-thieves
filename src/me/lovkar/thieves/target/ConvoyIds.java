package me.lovkar.thieves.target;

import java.util.Locale;

/**
 * How an id on the road is written for a person, and read back.
 *
 * <p>The war mod numbers a War Room's convoys from one, and everything else it puts on the road -
 * caravans and the two birds - from {@link #FIRST_ID}, a bit past a trillion, so that the two never
 * meet. Nobody wants to type thirteen digits, so an id from that range is shown as {@code c} and its
 * own count: the first is {@code c1}, the tenth {@code c10}. This is the same rule Colonies at War
 * applies on its side, written out here so that nothing has to be loaded from it. A convoy's plain
 * number is shown as it is.</p>
 */
public final class ConvoyIds {
    private ConvoyIds() {
    }

    /** The first id the war mod gives to a caravan or a bird: 1 &lt;&lt; 40. */
    public static final long FIRST_ID = 1L << 40;

    /** "c10" for 1099511627785, "7" for 7. */
    public static String show(final long id) {
        return id >= FIRST_ID ? "c" + (id - FIRST_ID + 1L) : Long.toString(id);
    }

    /**
     * What somebody typed, as an id; 0 when it makes no sense. Takes {@code c10}, {@code C10},
     * {@code #c10}, a plain convoy number and the old long number alike.
     */
    public static long parse(final String text) {
        if (text == null) {
            return 0L;
        }
        String word = text.trim().toLowerCase(Locale.ROOT);
        if (word.startsWith("#")) {
            word = word.substring(1).trim();
        }
        final boolean shortForm = word.startsWith("c");
        if (shortForm) {
            word = word.substring(1);
        }
        if (word.isEmpty() || word.length() > 18) {
            return 0L;
        }
        for (int i = 0; i < word.length(); i++) {
            if (word.charAt(i) < '0' || word.charAt(i) > '9') {
                return 0L;
            }
        }
        final long n = Long.parseLong(word);
        if (n <= 0L) {
            return 0L;
        }
        return shortForm ? FIRST_ID + n - 1L : n;
    }
}
