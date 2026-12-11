package me.lovkar.thieves.colony;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import me.lovkar.thieves.Thieves;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Makes every Hideout's Sightings list watch the road about once a second.
 *
 * <p>A building module's {@code onColonyTick} runs when MineColonies ticks the colony, and that is
 * far less often than every game tick: with it the window learned of a new caravan 17 to 20 seconds
 * after it came in reach, and its distances moved every 20 to 30. The server tick is the one clock
 * that really runs at 20 per second, so it drives the watch instead - once every
 * {@link SightingsModule#WATCH_EVERY} ticks it visits the Hideouts, which costs a walk over the
 * colonies' buildings and one read of the road per Hideout.</p>
 */
public final class SightingsWatch {
    private SightingsWatch() {
    }

    public static void onServerTick(final ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % SightingsModule.WATCH_EVERY != 0) {
            return;
        }
        try {
            for (final ServerLevel level : event.getServer().getAllLevels()) {
                for (final IColony colony : IColonyManager.getInstance().getColonies(level)) {
                    for (final IBuilding building : colony.getServerBuildingManager().getBuildings().values()) {
                        if (building instanceof BuildingHideout hideout) {
                            final SightingsModule module = hideout.getModule(HideoutModules.SIGHTINGS);
                            if (module != null) {
                                module.watch(colony);
                            }
                        }
                    }
                }
            }
        } catch (final Throwable t) {
            Thieves.LOGGER.warn("[hideout] could not watch the road: {}", t.toString());
        }
    }
}
