package me.lovkar.thieves.client;

import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.ButtonImage;
import com.ldtteam.blockui.controls.Text;
import com.ldtteam.blockui.views.ScrollingList;
import com.minecolonies.core.client.gui.AbstractModuleWindow;
import me.lovkar.thieves.Thieves;
import me.lovkar.thieves.colony.SightingsModuleView;
import me.lovkar.thieves.network.LookAroundMessage;
import me.lovkar.thieves.network.SendThereMessage;
import me.lovkar.thieves.target.Carrier;
import me.lovkar.thieves.target.Work;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Somewhere to rob - the answer to "do I really have to walk there".
 *
 * <p>Every colony and kingdom the hut can see, plus the nearest camp, village and hoard, sorted
 * near to far, each with what it is worth defending and how jumpy it is. One button sends the
 * thief; the server looks the place up again before it believes a word of it.</p>
 *
 * <p>What he does when he gets there is the button at the top. It says <b>Rob</b> and does nothing
 * else until a War Room stands in the colony, at which point it starts to cycle - rob, scout,
 * sabotage - because those two are the seam between this mod and the war one and have no meaning
 * without it. The server checks that again anyway; this button is a convenience, not a
 * permission.</p>
 *
 * <p>A convoy, a caravan or a bird on the road is always robbed, whatever the button says, and its
 * row sends the war mod's id for it: by the time the packet arrives it is not where the row says.
 * Its first line is its whole name - "a caravan from Oakford to Millbrook" - its second says what
 * it is and how many guards ride with it, and one that belongs to an ally has a red line of its
 * own that says seeing him robbed is betrayal.</p>
 */
public class SightingsWindow extends AbstractModuleWindow<SightingsModuleView> {

    private static final ResourceLocation LAYOUT =
            ResourceLocation.fromNamespaceAndPath(Thieves.MODID, "gui/sightings.xml");

    /** The widths the layout file gives the row's lines: the whole row, and what the Send button leaves (with a gap of its own). */
    private static final int NAME_WIDTH = 154;
    private static final int SIDE_WIDTH = 108;

    private final List<SightingsModuleView.Place> shown = new ArrayList<>();

    /** What the next Send button pressed will ask for. Robbery until somebody says otherwise. */
    private Work work = Work.ROB;

    public SightingsWindow(final SightingsModuleView view) {
        super(view, LAYOUT);
        reorder();

        final ScrollingList list = findPaneOfTypeByID("places", ScrollingList.class);
        if (list != null) {
            list.setDataProvider(new ScrollingList.DataProvider() {
                @Override
                public int getElementCount() {
                    reorder();
                    return shown.size();
                }

                @Override
                public void updateElement(final int index, final Pane row) {
                    fillRow(shown.get(index), row);
                }
            });
        }

        final ButtonImage look = findPaneOfTypeByID("look", ButtonImage.class);
        if (look != null) {
            look.setEnabled(!moduleView.resting());
            look.setHandler(clicked -> {
                PacketDistributor.sendToServer(new LookAroundMessage(buildingView.getID()));
                clicked.setEnabled(false);
            });
        }

        final ButtonImage mode = findPaneOfTypeByID("mode", ButtonImage.class);
        if (mode != null) {
            mode.setEnabled(moduleView.warRoom());
            showMode(mode);
            mode.setHandler(clicked -> {
                work = next(work);
                showMode(mode);
            });
        }
    }

    /**
     * Rob, then scout, then sabotage, then round again.
     *
     * <p>With no War Room the button is dead and this is never reached, but it wraps back to
     * robbery anyway: a hut that loses its War Room while the window is open should not be left
     * holding a verb it can no longer ask for.</p>
     */
    private Work next(final Work from) {
        if (!moduleView.warRoom()) {
            return Work.ROB;
        }
        return switch (from) {
            case ROB -> Work.SCOUT;
            case SCOUT -> Work.SABOTAGE;
            default -> Work.ROB;
        };
    }

    private void showMode(final ButtonImage mode) {
        if (!moduleView.warRoom()) {
            work = Work.ROB;
        }
        mode.setText(Component.translatable("com.colonist_thieves.gui.sightings.mode",
                Component.translatable(work.nameKey())));
    }

    /** Near to far. A thief picks by the walk before he picks by the purse. */
    private void reorder() {
        shown.clear();
        shown.addAll(moduleView.places());
        final BlockPos here = buildingView.getID();
        shown.sort(Comparator.comparingDouble(p -> p.pos().distSqr(here)));
    }

    private void fillRow(final SightingsModuleView.Place place, final Pane row) {
        final boolean road = place.convoy() != 0L;
        final Text name = row.findPaneOfTypeByID("place", Text.class);
        if (name != null) {
            // a name on the road is as long as two colonies' names make it: it gets the whole row
            Fit.line(name, place.name().isEmpty()
                    ? Component.translatable("com.colonist_thieves.kind." + place.kind())
                    : Component.literal(place.name()), NAME_WIDTH, 1.0, 0.6);
        }
        final Text where = row.findPaneOfTypeByID("where", Text.class);
        if (where != null) {
            final BlockPos here = buildingView.getID();
            final int metres = (int) Math.round(Math.sqrt(place.pos().distSqr(here)));
            final String bearing = bearing(here, place.pos());
            // what it is is the first word: the kind of place, or what is on the road. A convoy and a
            // caravan say how many ride with them; a bird has nobody to count
            final MutableComponent line;
            if (road && !Carrier.byId(place.carrier()).bird()) {
                line = Component.translatable("com.colonist_thieves.gui.sightings.where_road",
                        Component.translatable("com.colonist_thieves.carrier." + place.carrier()),
                        guards(place.guards()), metres, bearing);
            } else {
                line = Component.translatable("com.colonist_thieves.gui.sightings.where",
                        Component.translatable(road
                                ? "com.colonist_thieves.carrier." + place.carrier()
                                : "com.colonist_thieves.kind." + place.kind()),
                        metres, bearing);
            }
            Fit.line(where, line.withStyle(ChatFormatting.DARK_GRAY), SIDE_WIDTH, 0.8, 0.6);
        }
        final Text risk = row.findPaneOfTypeByID("risk", Text.class);
        if (risk != null) {
            Fit.line(risk, describe(place), SIDE_WIDTH, 0.8, 0.6);
        }
        final Text known = row.findPaneOfTypeByID("known", Text.class);
        if (known != null) {
            // the ally mark has this line's place, so an ally's row never shows both
            known.setText(place.known() <= 0 || place.ally()
                    ? Component.empty()
                    : Component.translatable("com.colonist_thieves.gui.sightings.known", place.known())
                            .withStyle(ChatFormatting.DARK_GREEN));
        }
        // an ally's traffic is marked where nobody can miss it, and in the colour of a warning
        final Text ally = row.findPaneOfTypeByID("ally", Text.class);
        if (ally != null) {
            if (place.ally()) {
                Fit.line(ally, Component.translatable("com.colonist_thieves.gui.ally")
                        .withStyle(ChatFormatting.DARK_RED), NAME_WIDTH, 0.8, 0.6);
            } else {
                ally.setText(Component.empty());
            }
        }
        final ButtonImage send = row.findPaneOfTypeByID("send", ButtonImage.class);
        if (send != null) {
            send.setText(Component.translatable(place.pinned()
                    ? "com.colonist_thieves.gui.sightings.pinned"
                    : "com.colonist_thieves.gui.sightings.send"));
            send.setEnabled(!place.pinned());
            send.setHandler(clicked -> {
                PacketDistributor.sendToServer(new SendThereMessage(buildingView.getID(), place.pos(),
                        (place.convoy() != 0L ? Work.ROB : work).id(), place.convoy()));
                clicked.setEnabled(false);
                clicked.setText(Component.translatable("com.colonist_thieves.gui.sightings.pinned"));
            });
        }
    }

    /** "no guards", "1 guard", "4 guards". */
    private static MutableComponent guards(final int n) {
        return n <= 0
                ? Component.translatable("com.colonist_thieves.gui.sightings.guards.none")
                : n == 1
                ? Component.translatable("com.colonist_thieves.gui.sightings.guards.one")
                : Component.translatable("com.colonist_thieves.gui.sightings.guards.many", n);
    }

    /**
     * What it is worth defending, and how jumpy it is.
     *
     * <p>A place nobody has been to look at yet says so rather than inventing a number: the
     * reading costs a walk round the walls, and "Look around" is the walk.</p>
     */
    private MutableComponent describe(final SightingsModuleView.Place place) {
        if (place.strength() < 0) {
            return Component.translatable("com.colonist_thieves.gui.sightings.unread")
                    .withStyle(ChatFormatting.DARK_GRAY);
        }
        return Component.translatable("com.colonist_thieves.gui.sightings.risk",
                        place.strength(), place.heat())
                .withStyle(place.heat() >= 40 ? ChatFormatting.DARK_RED : ChatFormatting.DARK_GRAY);
    }

    /** Eight points is as much as anybody reads off a line of text. */
    private static String bearing(final BlockPos from, final BlockPos to) {
        final int dx = to.getX() - from.getX();
        final int dz = to.getZ() - from.getZ();
        if (dx == 0 && dz == 0) {
            return "";
        }
        final double angle = Math.toDegrees(Math.atan2(dx, -dz));
        final String[] points = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return points[(int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8];
    }
}
