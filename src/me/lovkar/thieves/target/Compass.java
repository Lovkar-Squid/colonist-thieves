package me.lovkar.thieves.target;

import net.minecraft.core.BlockPos;

/** Which way is it: eight points, as much as anybody reads off a line of text. */
public final class Compass {
    private Compass() {
    }

    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    /** "NE", "S" ...; empty when both are the same column. */
    public static String bearing(final BlockPos from, final BlockPos to) {
        final int dx = to.getX() - from.getX();
        final int dz = to.getZ() - from.getZ();
        if (dx == 0 && dz == 0) {
            return "";
        }
        final double angle = Math.toDegrees(Math.atan2(dx, -dz));
        return POINTS[(int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8];
    }

    /** How far, in whole blocks, flat. */
    public static int metres(final BlockPos from, final BlockPos to) {
        return (int) Math.round(Math.sqrt(from.distSqr(to)));
    }
}
