package me.lovkar.thieves.target;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import me.lovkar.thieves.ThievesConfig;
import me.lovkar.thieves.compat.War;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * The road past the Hideout: the Colonies at War convoys, caravans and birds a thief could go out
 * and meet.
 *
 * <p>A convoy is the one target that cannot be found by standing somewhere. It is on its way from
 * one War Room to another colony or a kingdom, it is somewhere different every second, and in a few
 * minutes it will have arrived. So it is never looked up by position the way {@link Targets#at}
 * looks up a camp: it is asked for by the war mod's own id, within reach of one Hideout, every time
 * anybody needs to know where it is.</p>
 *
 * <p>Two rules live here and nowhere else. A Hideout only watches the road so far - the configured
 * range, a quarter more for every level the hut has above the first - and it never offers a convoy
 * its own colony sent: robbing yourself is not a strategy. A convoy <i>coming to</i> this colony is
 * somebody else's goods until it arrives, and is offered like any other.</p>
 *
 * <p>Since Colonies at War 0.4.0 the road carries three more things, and the war mod says which is
 * which ({@link Carrier}). A caravan is read by its escort like a convoy; a pigeon or an eagle has
 * none and is read by how hard it is to snare. Two switches in the config keep either out of the
 * list - birds, and an <b>ally's</b> traffic. An ally's is offered by default and marked, because a
 * thief who is seen robbing an ally does not cost standing, he betrays the alliance: the war mod
 * decides that, and this only has to say it before anybody presses Send.</p>
 */
public final class Convoys {
    private Convoys() {
    }

    /** What each Hideout level above the first adds to the range, as a share of the base. */
    public static final float RANGE_PER_LEVEL = 0.25f;

    /**
     * One thing on the road the Hideout can see: how many guards ride with it, how much it carries,
     * what it is, and whether it is an ally's - in which case being seen robbing it is betrayal.
     */
    public record Seen(Target target, int escort, int stacks, Carrier kind, boolean ally) {
        /** A convoy of nobody's ally, as every sighting was before 0.3.0 ended. */
        public Seen(final Target target, final int escort, final int stacks) {
            this(target, escort, stacks, target.carrierKind(), false);
        }
    }

    /** How far a Hideout of this level watches the road, in blocks. */
    public static int range(final int hideoutLevel) {
        final int base = ThievesConfig.convoyRange();
        return Math.round(base * (1f + RANGE_PER_LEVEL * Math.max(0, hideoutLevel - 1)));
    }

    /**
     * Everything on the road within this Hideout's reach that is not its own colony's.
     *
     * <p>Empty, and quietly so, when the war mod is missing or is one from before convoys had a
     * road: the Hideout simply has nothing on the road to offer. A war mod that has convoys and
     * caravans but not yet the 0.4.0 bridge shows them all as plain convoys.</p>
     */
    public static List<Seen> offered(final ServerLevel level, final BlockPos hideout, final int hideoutLevel,
                                     final IColony mine) {
        final List<Seen> out = new ArrayList<>();
        if (level == null || hideout == null || !ThievesConfig.allowConvoyTheft() || !War.convoys()) {
            return out;
        }
        for (final long[] row : War.travellersNear(level, hideout, range(hideoutLevel))) {
            if (row == null || row.length < 8 || row[0] == 0L) {
                continue;
            }
            if (mine != null && row[1] == mine.getID()) {
                continue;                          // never its own colony's convoy
            }
            if (mine != null && row[2] == mine.getID()) {
                continue;                          // nor one bringing goods to it: they are on their way anyway
            }
            final Carrier carrier = row.length >= 9 ? Carrier.byRow(row[8]) : Carrier.CONVOY;
            if (carrier.bird() && !ThievesConfig.allowBirdTheft()) {
                continue;
            }
            // an ally is a colony, and a kingdom is none: row[2] == 0 never makes anything allied
            final boolean ally = mine != null && row[1] > 0L && War.allied(mine, (int) row[1]);
            if (ally && !ThievesConfig.offerAlliesCaravans()) {
                continue;
            }
            final Target target = Target.ofConvoy(level.dimension(),
                    new BlockPos((int) row[5], (int) row[6], (int) row[7]),
                    name(level, carrier, row[1], row[2]), row[0], (int) row[1], carrier);
            out.add(new Seen(target, (int) row[3], (int) row[4], carrier, ally));
        }
        return out;
    }

    /** That one convoy, if it is on the road within reach and not this colony's own; else null. */
    public static Seen find(final ServerLevel level, final BlockPos hideout, final int hideoutLevel,
                            final IColony mine, final long id) {
        if (id == 0L) {
            return null;
        }
        for (final Seen seen : offered(level, hideout, hideoutLevel, mine)) {
            if (seen.target().convoy() == id) {
                return seen;
            }
        }
        return null;
    }

    /**
     * The same job, aimed at where the convoy is as he sets out.
     *
     * <p>The board keeps the place a convoy was when it was pinned; by the time a thief takes the
     * job it has moved on. His trip is reckoned from where it is now. If it is no longer within
     * reach the job is left as it was - he goes anyway, and finds the road empty.</p>
     */
    public static Job onTheRoad(final ServerLevel level, final Job job, final BlockPos hideout,
                                final int hideoutLevel, final IColony mine) {
        if (job == null || job.target().kind() != TargetKind.CONVOY) {
            return job;
        }
        final Seen now = find(level, hideout, hideoutLevel, mine, job.target().convoy());
        return now == null ? job : new Job(job.target().movedTo(now.target().pos()), job.work());
    }

    /**
     * "a convoy from Ironhold to Oakford" - the sending colony first, then where it is going. A
     * convoy bound for a Waking World kingdom has no colony at the far end, and the war mod does
     * not say which kingdom, so it is going to "a kingdom".
     */
    public static String name(final ServerLevel level, final long from, final long to) {
        return name(level, Carrier.CONVOY, from, to);
    }

    /** "a caravan from Oakford to Millbrook", "a pigeon from ...", "an eagle from ...". */
    public static String name(final ServerLevel level, final Carrier carrier, final long from, final long to) {
        return carrier.article() + " from " + colonyName(level, from) + " to "
                + (to == 0L ? "a kingdom" : colonyName(level, to));
    }

    private static String colonyName(final ServerLevel level, final long id) {
        try {
            final IColony colony = IColonyManager.getInstance().getColonyByDimension((int) id, level.dimension());
            if (colony != null && colony.getName() != null && !colony.getName().isEmpty()) {
                return colony.getName();
            }
        } catch (final Throwable ignored) {
            // a colony the manager cannot find is still somebody's
        }
        return "colony " + id;
    }
}
