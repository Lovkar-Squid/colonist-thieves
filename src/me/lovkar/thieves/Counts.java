package me.lovkar.thieves;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A number and the thing it counts, in the right form: "1 night", "20 nights".
 *
 * <p>Every count a player reads goes through here, so that nobody has to read a count with a bracketed plural. The two
 * forms of each noun are lang keys ({@code com.colonist_thieves.count.<noun>.one} and
 * {@code .many}); a zero takes the plural, which is what English does with it.</p>
 */
public final class Counts {
    private Counts() {
    }

    /** "1 night", "20 nights", for the noun {@code night}, {@code item}, {@code stack}, {@code job} ... */
    public static MutableComponent of(final String noun, final long n) {
        return Component.translatable("com.colonist_thieves.count." + noun + (n == 1L ? ".one" : ".many"), n);
    }

    /** The same as plain English for a log line, which has no lang file to go through. */
    public static String plain(final String noun, final long n) {
        return n + " " + noun + (n == 1L ? "" : "s");
    }
}
