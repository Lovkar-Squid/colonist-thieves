package me.lovkar.thieves;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The few things a server owner has to be able to decide.
 *
 * <p>Deliberately short. Robbing another player's colony is <b>off</b> until somebody turns it
 * on, because a mod that lets a stranger empty your warehouse by default is a mod that gets
 * removed from the pack on the first evening.</p>
 */
public final class ThievesConfig {
    private ThievesConfig() {
    }

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue PLAYER_COLONIES;
    private static final ModConfigSpec.BooleanValue RETALIATION;
    private static final ModConfigSpec.IntValue MAX_STEAL;
    private static final ModConfigSpec.BooleanValue TELL_THE_VICTIM;
    private static final ModConfigSpec.IntValue CONVOY_RANGE;
    private static final ModConfigSpec.IntValue ESCORT_WEIGHT;
    private static final ModConfigSpec.BooleanValue CONVOY_THEFT;
    private static final ModConfigSpec.BooleanValue BIRD_THEFT;
    private static final ModConfigSpec.IntValue PIGEON_WATCH;
    private static final ModConfigSpec.IntValue EAGLE_WATCH;
    private static final ModConfigSpec.BooleanValue ALLIES_CARAVANS;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Colonist Thieves").push("thieves");
        PLAYER_COLONIES = builder
                .comment("Allow marks on colonies owned by other players. Off by default: on a shared server",
                        "this turns the mod from flavour into PvP, and that has to be somebody's decision.")
                .define("allowPlayerColonyTheft", false);
        MAX_STEAL = builder
                .comment("At most this many item stacks may be taken out of another player's warehouse in one job.")
                .defineInRange("maxStacksFromPlayerColony", 3, 1, 27);
        RETALIATION = builder
                .comment("A thief who is caught brings a raid down on his own colony the following night.")
                .define("retaliation", true);
        TELL_THE_VICTIM = builder
                .comment("Tell the robbed colony's owner when a thief is caught or seen. A clean job is never",
                        "announced - that is the whole point of a clean job.")
                .define("tellTheVictim", true);
        CONVOY_RANGE = builder
                .comment("With Colonies at War: how far from a level 1 Hideout, in blocks, a passing convoy can be",
                        "intercepted. Every Hideout level above the first adds a quarter of this again.")
                .defineInRange("convoyRange", 160, 16, 2000);
        ESCORT_WEIGHT = builder
                .comment("With Colonies at War: how much each guard riding with a convoy adds to what a thief has",
                        "to beat. A convoy with no escort is the easiest target there is.")
                .defineInRange("convoyEscortWeight", 8, 0, 100);
        CONVOY_THEFT = builder
                .comment("With Colonies at War: a Hideout may send a thief at another colony's convoy on the road.",
                        "On by default. It is a switch of its own and not allowPlayerColonyTheft, because a convoy",
                        "always belongs to another colony: turn this off to keep every convoy on this server safe.")
                .define("allowConvoyTheft", true);
        BIRD_THEFT = builder
                .comment("With Colonies at War 0.4.0: a Hideout may send a thief at a pigeon or an eagle on its",
                        "flight. A bird has no escort and gives up one stack at most. Turn this off to keep every",
                        "bird safe while caravans and convoys stay fair game (allowConvoyTheft still covers all three).")
                .define("allowBirdTheft", true);
        PIGEON_WATCH = builder
                .comment("With Colonies at War 0.4.0: what a thief has to beat to snare a pigeon, 0-100, before the",
                        "heat on that flight is added. A bird has no escort to count, so this stands in for one.")
                .defineInRange("pigeonWatch", 45, 0, 100);
        EAGLE_WATCH = builder
                .comment("With Colonies at War 0.4.0: the same for an eagle, which is faster, stronger and",
                        "far harder to take than a pigeon.")
                .defineInRange("eagleWatch", 70, 0, 100);
        ALLIES_CARAVANS = builder
                .comment("With Colonies at War 0.4.0: the Hideout offers the convoys, caravans and birds of an ally,",
                        "marked 'your ally'. A thief who is seen robbing one of them betrays the alliance: it ends at",
                        "once and everybody who saw it thinks less of you. Turn this off and an ally's traffic is",
                        "never offered at all.")
                .define("offerAlliesCaravans", true);
        builder.pop();
        SPEC = builder.build();
    }

    public static boolean allowPlayerColonyTheft() {
        return read(PLAYER_COLONIES, false);
    }

    public static boolean retaliation() {
        return read(RETALIATION, true);
    }

    public static boolean tellTheVictim() {
        return read(TELL_THE_VICTIM, true);
    }

    public static int maxStacksFromPlayerColony() {
        return read(MAX_STEAL, 3);
    }

    /** How far a level 1 Hideout watches the road for convoys, in blocks. */
    public static int convoyRange() {
        return read(CONVOY_RANGE, 160);
    }

    /** What each escort guard adds to a convoy's watch. */
    public static int convoyEscortWeight() {
        return read(ESCORT_WEIGHT, 8);
    }

    public static boolean allowConvoyTheft() {
        return read(CONVOY_THEFT, true);
    }

    /** Whether the Hideout offers pigeons and eagles in flight at all. */
    public static boolean allowBirdTheft() {
        return read(BIRD_THEFT, true);
    }

    /** What a pigeon adds to a thief's roll, standing in for the escort it has not got. */
    public static int pigeonWatch() {
        return read(PIGEON_WATCH, 45);
    }

    /** What an eagle adds to a thief's roll. */
    public static int eagleWatch() {
        return read(EAGLE_WATCH, 70);
    }

    /** Whether an ally's traffic is offered (marked, and a seen theft is betrayal) or hidden. */
    public static boolean offerAlliesCaravans() {
        return read(ALLIES_CARAVANS, true);
    }

    private static boolean read(final ModConfigSpec.BooleanValue value, final boolean fallback) {
        try {
            return value.get();
        } catch (final Throwable t) {
            return fallback;
        }
    }

    private static int read(final ModConfigSpec.IntValue value, final int fallback) {
        try {
            return value.get();
        } catch (final Throwable t) {
            return fallback;
        }
    }
}
