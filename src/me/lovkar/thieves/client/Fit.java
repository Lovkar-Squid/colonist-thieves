package me.lovkar.thieves.client;

import com.ldtteam.blockui.controls.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Put one line of text into a pane without it running past the edge.
 *
 * <p>A BlockUI text does not wrap unless it is told to, and it does not clip either: a line that is
 * too long simply keeps going, under the next button and out of the list. Most lines in these
 * windows are short and known, but a name on a road - "a caravan from Ironhold Reach to Millbrook" -
 * is as long as two colonies' names make it, and nobody chose those. So a line is measured with the
 * real font and, if it does not fit, drawn smaller; and if even the smallest legible size does not
 * hold it, cut short with dots rather than left to spill.</p>
 */
final class Fit {
    private Fit() {
    }

    /**
     * Set the text, at {@code base} scale if it fits in {@code width} pixels, smaller (never below
     * {@code least}) if it does not, and with an ellipsis if it still does not.
     *
     * @param width  the pane's width as the layout file gives it
     * @param base   the scale the pane is meant to be read at
     * @param least  the smallest scale that is still worth reading
     */
    static void line(final Text pane, final MutableComponent text, final int width, final double base,
                     final double least) {
        final Font font = Minecraft.getInstance().font;
        final int wide = Math.max(1, font.width(text));
        double scale = base;
        MutableComponent shown = text;
        if (wide * base > width) {
            scale = Math.max(least, width / (double) wide);
            if (wide * scale > width) {
                // out of room even at the smallest size: cut it and say so
                final String plain = text.getString();
                final int room = (int) Math.floor(width / scale) - font.width("...");
                shown = Component.literal(font.plainSubstrByWidth(plain, Math.max(0, room)) + "...")
                        .withStyle(text.getStyle());
            }
        }
        pane.setTextScale(scale);
        pane.setText(shown);
    }
}
