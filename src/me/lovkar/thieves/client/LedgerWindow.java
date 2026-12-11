package me.lovkar.thieves.client;

import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.Text;
import com.ldtteam.blockui.views.ScrollingList;
import com.minecolonies.core.client.gui.AbstractModuleWindow;
import me.lovkar.thieves.Counts;
import me.lovkar.thieves.Thieves;
import me.lovkar.thieves.colony.LedgerModuleView;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * The hut's log: every night the Hideout remembers, newest first.
 *
 * <p>What a player wants from a log like this is a pattern - which places pay, which places have
 * started expecting him - so each row says where, what came home, and how it went, and the header
 * counts how many of the remembered nights ended badly.</p>
 */
public class LedgerWindow extends AbstractModuleWindow<LedgerModuleView> {

    private static final ResourceLocation LAYOUT =
            ResourceLocation.fromNamespaceAndPath(Thieves.MODID, "gui/ledger.xml");

    public LedgerWindow(final LedgerModuleView view) {
        super(view, LAYOUT);

        final ScrollingList nights = findPaneOfTypeByID("nights", ScrollingList.class);
        if (nights != null) {
            nights.setDataProvider(new ScrollingList.DataProvider() {
                @Override
                public int getElementCount() {
                    return moduleView.rows().size();
                }

                @Override
                public void updateElement(final int index, final Pane row) {
                    fillRow(moduleView.rows().get(index), row);
                }
            });
        }
        summarise();
    }

    private void summarise() {
        final Text header = findPaneOfTypeByID("summary", Text.class);
        if (header == null) {
            return;
        }
        // all time, as the hut keeps them: the twenty rows below are only the newest nights, and a
        // header that summed them would go down every time an old night fell off the end
        Fit.line(header, Component.translatable("com.colonist_thieves.gui.ledger.summary",
                Counts.of("night", moduleView.nights()), Counts.of("item", moduleView.items()),
                Counts.of("time", moduleView.caught())), 164, 0.8, 0.6);
    }

    /** Both kinds of line in a row are drawn at this one size, whatever the name's length. */
    static final double LINE = 0.75;
    /** The height of a row in the layout file; what is in it is centred in that. */
    private static final int ROW = 28;
    /** A line's height at {@link #LINE}, and the room between the night and its result. */
    private static final double LINE_HIGH = 9 * LINE;
    private static final int GAP = 1;

    private void fillRow(final LedgerModuleView.Row night, final Pane row) {
        final Text place = row.findPaneOfTypeByID("place", Text.class);
        final Text result = row.findPaneOfTypeByID("result", Text.class);
        int lines = 1;
        if (place != null) {
            // a name two colonies long takes a second line; it is never drawn smaller than its neighbours
            lines = Fit.wrapped(place, Component.translatable("com.colonist_thieves.gui.ledger.place",
                    night.day(), night.place().isEmpty()
                            ? Component.translatable("com.colonist_thieves.kind." + night.kind())
                            : Component.literal(night.place())), 150, 2, LINE, LINE);
        }
        if (result != null) {
            // a night's takings are worth printing when there were meant to be any; a scout who
            // came home with nothing has not failed, and the log should not read as though he had
            final boolean robbery = night.work().isEmpty() || "rob".equals(night.work());
            final MutableComponent outcome = Component.translatable("com.colonist_thieves.outcome." + night.outcome());
            // a night spent on an ally's road says so plainly, whatever came of it
            final MutableComponent line = night.ally()
                    ? Component.translatable("com.colonist_thieves.gui.ledger.result_ally", outcome, night.items())
                    : robbery
                    ? Component.translatable("com.colonist_thieves.gui.ledger.result", outcome, night.items())
                    : Component.translatable("com.colonist_thieves.gui.ledger.result_work",
                            Component.translatable("com.colonist_thieves.work." + night.work()), outcome);
            Fit.line(result, line.withStyle(colourOf(night.outcome())), 150, LINE, LINE);
        }
        // the night and its result sit together, and the pair in the middle of the row
        final int top = (int) Math.round((ROW - (lines * LINE_HIGH + GAP + LINE_HIGH)) / 2);
        if (place != null) {
            place.setPosition(3, top);
        }
        if (result != null) {
            result.setPosition(3, top + (int) Math.ceil(lines * LINE_HIGH) + GAP);
        }
    }

    private static ChatFormatting colourOf(final String outcome) {
        return switch (outcome) {
            case "caught" -> ChatFormatting.DARK_RED;
            case "spotted" -> ChatFormatting.GOLD;
            case "empty" -> ChatFormatting.DARK_GRAY;
            default -> ChatFormatting.DARK_GREEN;
        };
    }
}
