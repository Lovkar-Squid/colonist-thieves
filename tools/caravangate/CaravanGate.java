package me.lovkar.caravangate;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import me.lovkar.thieves.Thieves;
import me.lovkar.thieves.ThievesConfig;
import me.lovkar.thieves.ai.EntityAIWorkThief;
import me.lovkar.thieves.assess.Assessment;
import me.lovkar.thieves.colony.BoardModule;
import me.lovkar.thieves.colony.BuildingHideout;
import me.lovkar.thieves.colony.JobThief;
import me.lovkar.thieves.colony.LedgerModule;
import me.lovkar.thieves.colony.SightingsModule;
import me.lovkar.thieves.colony.ThievesResearch;
import me.lovkar.thieves.compat.War;
import me.lovkar.thieves.job.Heist;
import me.lovkar.thieves.job.Interception;
import me.lovkar.thieves.job.Outcome;
import me.lovkar.thieves.network.SendThereMessage;
import me.lovkar.thieves.target.Carrier;
import me.lovkar.thieves.target.ConvoyIds;
import me.lovkar.thieves.target.Convoys;
import me.lovkar.thieves.target.Job;
import me.lovkar.thieves.target.Target;
import me.lovkar.thieves.target.TargetKind;
import me.lovkar.thieves.target.Work;
import me.lovkar.war.Warfare;
import me.lovkar.war.api.WarBridge;
import me.lovkar.war.campaign.Campaigns;
import me.lovkar.war.campaign.Caravans;
import me.lovkar.war.colony.BuildingCaravanPost;
import me.lovkar.war.colony.CaravanBayModule;
import me.lovkar.war.colony.Standing;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rig gate for T1 (0.3.0): the Hideout and the caravans and birds of Colonies at War 0.4.0.
 *
 * <p>Three colonies. Oakford sends a caravan with two guards, a pigeon and an eagle to Millbrook,
 * 800 blocks east; Ashgrove stands 250 blocks along that road with a level 3 Hideout and a thief
 * hired into it on paper (so his own AI never runs and never takes what the gate pins). Oakford
 * sends all three the war mod's own way: goods in its level 4 Caravan Post, lines on the post's
 * bay for Millbrook, {@code Caravans.send} with two of its War Room's knights for the caravan and
 * by pigeon and by eagle for the birds, and the carter's walk out marked done so the war mod's
 * clock puts the caravan on the road. The only stand-in is the clock: each trip's times are moved
 * so it is a quarter of the way along now (the war mod's own gates move them the same way to
 * reach an arrival). Everything the thief does with them goes through the mod's own code: the Hideout's
 * list ({@code SightingsModule.everything}) and what it sends to the client, the board's wire, the
 * Send button's server half, the roll and the take ({@code Interception.intercept}) and the books
 * ({@code EntityAIWorkThief.reckon}).</p>
 *
 * <p>What it proves: the list shows each by kind and name; a bird is hidden when birds are off; the
 * watch each is read at; a pigeon gives one stack, a caravan never more than half; an ally's
 * caravan carries the mark (on the list, the board and the wire), is hidden when allies are off,
 * and a seen theft from it ends the alliance and costs Ashgrove with Millbrook, and the log says it
 * was an ally's; a war mod with only the ten 0.3.0 methods still shows the caravan, as a convoy;
 * and a save without the new keys reads as a convoy that is nobody's ally.</p>
 */
@Mod("caravangate")
public final class CaravanGate {
    private static final Logger LOGGER = LoggerFactory.getLogger("caravangate");
    private static final int SETUP = 40;
    private static final int HIRE = 60;
    /** Long enough after the hire for the knights to stand in the world, fit to go. */
    private static final int RUN = 200;
    private static final int TIMEOUT = 600;
    private static final String CARAVAN = "a caravan from Oakford to Millbrook";
    private static final String PIGEON = "a pigeon from Oakford to Millbrook";
    private static final String EAGLE = "an eagle from Oakford to Millbrook";

    private int tick;
    private MinecraftServer server;
    private ServerLevel level;
    private IColony oakford;
    private IColony millbrook;
    private IColony ashgrove;
    private BlockPos oakCentre;
    private BlockPos millCentre;
    private BlockPos ashCentre;
    private BuildingHideout hideout;
    private IBuilding room;
    private BuildingCaravanPost oakPost;
    private ICitizenData thief;
    private Caravans.Trip caravan;
    private Caravans.Trip pigeon;
    private Caravans.Trip eagle;
    private int fails;
    private int checks;
    private boolean finished;

    public CaravanGate(final IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(this::onTick);
    }

    private void check(final String what, final boolean ok, final Object detail) {
        checks++;
        if (!ok) {
            fails++;
        }
        LOGGER.info("[caravangate] CHECK {}: {} {}", what, ok ? "OK" : "FAIL", detail);
    }

    private void onTick(final ServerTickEvent.Post e) {
        if (finished) {
            return;
        }
        tick++;
        server = e.getServer();
        try {
            if (tick == SETUP) {
                setUp();
            } else if (tick == HIRE) {
                hire();
            } else if (tick == RUN) {
                run();
                finish();
            }
            if (!finished && tick >= TIMEOUT) {
                check("the gate ran to the end", false, "timed out at tick " + tick);
                finish();
            }
        } catch (final Throwable t) {
            LOGGER.error("[caravangate] the probe broke at tick {}", tick, t);
            check("probe runs", false, t.toString());
            finish();
        }
    }

    private void finish() {
        finished = true;
        War.convoyBridgeForTests(null);
        setBool("BIRD_THEFT", true);
        setBool("ALLIES_CARAVANS", true);
        LOGGER.info("[caravangate] {} checks, {} failed", checks, fails);
        LOGGER.info("[caravangate] RESULT {}", fails == 0 && checks > 0 ? "PASS" : "FAIL");
        server.halt(false);
    }

    // ------------------------------------------------------------------ the three colonies

    private void setUp() {
        level = server.overworld();
        oakCentre = surface(8, 8);
        millCentre = surface(808, 8);
        ashCentre = surface(258, 108);
        for (final BlockPos c : new BlockPos[] {oakCentre, millCentre, ashCentre}) {
            for (int cx = -3; cx <= 3; cx++) {
                for (int cz = -3; cz <= 3; cz++) {
                    level.setChunkForced((c.getX() >> 4) + cx, (c.getZ() >> 4) + cz, true);
                }
            }
        }
        oakford = colony(oakCentre, "Oakford", "caravangate_a");
        millbrook = colony(millCentre, "Millbrook", "caravangate_b");
        ashgrove = colony(ashCentre, "Ashgrove", "caravangate_c");
        check("three colonies are created", oakford != null && millbrook != null && ashgrove != null,
                (oakford == null ? "none" : oakford.getID()) + " / " + (millbrook == null ? "none" : millbrook.getID())
                        + " / " + (ashgrove == null ? "none" : ashgrove.getID()));
        if (oakford == null || millbrook == null || ashgrove == null) {
            return;
        }
        final Block townHall = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("minecolonies", "blockhuttownhall"));
        hut(oakford, oakCentre, townHall);
        hut(millbrook, millCentre, townHall);
        hut(ashgrove, ashCentre, townHall);
        room = hut(oakford, oakCentre.offset(0, 0, 12), Warfare.BLOCK_HUT_WAR_ROOM.get());
        if (room != null) {
            room.setBuildingLevel(2);
        }
        final IBuilding postHut = hut(oakford, oakCentre.offset(10, 0, 0), Warfare.BLOCK_HUT_CARAVAN_POST.get());
        oakPost = postHut instanceof BuildingCaravanPost p ? p : null;
        if (oakPost != null) {
            oakPost.setBuildingLevel(4);
        }
        check("Oakford has a level 2 War Room and a level 4 Caravan Post, which keeps a pigeon and an eagle",
                room != null && room.getBuildingLevel() == 2 && oakPost != null && oakPost.getBuildingLevel() == 4
                        && Caravans.kept(oakPost, Caravans.KIND_PIGEON) > 0 && Caravans.kept(oakPost, Caravans.KIND_EAGLE) > 0,
                room + " / " + oakPost);
        final IBuilding hut = hut(ashgrove, ashCentre.offset(-12, 0, 0), Thieves.BLOCK_HUT.get());
        hideout = hut instanceof BuildingHideout h ? h : null;
        if (hideout != null) {
            hideout.setBuildingLevel(3);
        }
        check("Ashgrove has a level 3 Hideout", hideout != null && hideout.getBuildingLevel() == 3,
                hut + " level " + (hideout == null ? 0 : hideout.getBuildingLevel()));
    }

    private BlockPos surface(final int x, final int z) {
        level.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
    }

    private IColony colony(final BlockPos center, final String name, final String player) {
        final FakePlayer owner = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(player.getBytes()), player));
        owner.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        return IColonyManager.getInstance().createColony(level, center, owner, name, "Medieval Oak");
    }

    private IBuilding hut(final IColony colony, final BlockPos pos, final Block block) {
        level.setBlock(pos, block.defaultBlockState(), 3);
        final BlockEntity te = level.getBlockEntity(pos);
        if (!(te instanceof AbstractTileEntityColonyBuilding hut)) {
            LOGGER.warn("[caravangate] no hut block entity at {} ({})", pos, te);
            return null;
        }
        IBuilding building = colony.getServerBuildingManager().getBuilding(pos);
        if (building == null) {
            building = colony.getServerBuildingManager().addNewBuilding(hut, level);
        }
        if (building != null && building.getBuildingLevel() < 1) {
            building.setBuildingLevel(1);
        }
        LOGGER.info("[caravangate] {} at {} in {}: {}", BuiltInRegistries.BLOCK.getKey(block), pos, colony.getName(),
                building == null ? "not registered" : building.getClass().getSimpleName() + " level " + building.getBuildingLevel());
        return building;
    }

    private void hire() {
        if (hideout == null) {
            check("a Hideout to hire into", false, "missing");
            return;
        }
        // hired on paper only: a thief with a body would run his own AI and take what the gate pins
        thief = ashgrove.getCitizenManager().createAndRegisterCivilianData();
        final WorkerBuildingModule crew = hideout.getFirstModuleOccurance(WorkerBuildingModule.class);
        final boolean hired = crew != null && crew.assignCitizen(thief);
        check("a thief is hired into the Hideout", hired && thief.getJob() instanceof JobThief,
                thief.getName() + " -> " + (thief.getJob() == null ? "no job" : thief.getJob().getClass().getSimpleName()));
        if (room == null || oakPost == null) {
            check("Oakford's War Room and Caravan Post to hire into", false, "missing");
            return;
        }
        // Oakford's men have bodies: the war mod sends only knights who stand in the world, and a carter who is home
        for (int i = 0; i < 3; i++) {
            hireInto(oakford, room, room.getPosition().offset(2, 1, 2 + i));
        }
        hireInto(oakford, oakPost, oakPost.getPosition().offset(-2, 1, 2));
        check("Oakford hires three knights into its War Room and a carter into its Caravan Post",
                room.getAllAssignedCitizen().size() == 3 && Caravans.carters(oakPost).size() == 1,
                room.getAllAssignedCitizen().size() + " knights, " + Caravans.carters(oakPost).size() + " carter");
    }

    private ICitizenData hireInto(final IColony colony, final IBuilding building, final BlockPos at) {
        final WorkerBuildingModule module = building.getFirstModuleOccurance(WorkerBuildingModule.class);
        final ICitizenData data = colony.getCitizenManager().createAndRegisterCivilianData();
        colony.getCitizenManager().spawnOrCreateCitizen(data, level, at);
        final boolean ok = module != null && module.assignCitizen(data);
        LOGGER.info("[caravangate] {} hired into {}: {} -> {}", data.getName(), building.getClass().getSimpleName(), ok,
                data.getJob() == null ? "no job" : data.getJob().getClass().getSimpleName());
        return data;
    }

    // ------------------------------------------------------------------ the road

    /**
     * Oakford sends one trip to Millbrook the war mod's own way: the goods go into its Caravan Post,
     * a line for each on the post's bay, and {@code Caravans.send} orders it out - by caravan with
     * {@code guards} of the War Room's knights, or by a bird. A caravan then waits for its carter to
     * walk it out; the gate marks that walk done and lets the war mod's clock put it on the road.
     */
    private Caravans.Trip send(final String how, final int guards, final ItemStack... goods) {
        final int mill = millbrook.getID();
        final CaravanBayModule bay = CaravanBayModule.of(oakPost);
        final Map<Item, Integer> lines = new LinkedHashMap<>();
        for (final ItemStack stack : goods) {
            InventoryUtils.addItemStackToProvider(oakPost, stack.copy());
            lines.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        final List<String> refused = new ArrayList<>();
        for (final Map.Entry<Item, Integer> line : lines.entrySet()) {
            final String no = bay.add(mill, new ItemStack(line.getKey()), line.getValue(), Caravans.SEND, 0L);
            if (no != null) {
                refused.add(no);
            }
        }
        final Caravans.Sent sent = Caravans.send(level, oakford, oakPost, mill, guards, how);
        final Caravans.Trip t = sent.trip();
        if (t != null && Caravans.LEAVING.equals(t.phase)) {
            Caravans.markReady(t.id);
            Caravans.of(server).tick(server, now());
        }
        LOGGER.info("[caravangate] Oakford sends by {}: {}", how, t == null ? "refused " + sent.reason() + " " + refused
                : t.kind + " #" + t.id + " " + t.phase + ", " + t.guards.length + " guard(s), " + items(t.goods) + " items in "
                        + t.goods.size() + " stack(s), " + t.travel + " ticks one way");
        return t;
    }

    /** The clock, stood in for: the trip set out a quarter of its own way ago, so it is a quarter along now. */
    private void aQuarterAlong(final Caravans.Trip t) {
        final int travel = Math.max(4, t.travel);
        t.departed = now() - travel / 4;
        t.arrive = t.departed + travel;
        t.home = t.arrive + travel;
        Caravans.of(server).setDirty();
    }

    private void run() throws Exception {
        if (hideout == null || thief == null || oakford == null) {
            check("everything is in place", false, "setup failed");
            return;
        }
        final BlockPos post = hideout.getPosition();
        final int weight = ThievesConfig.convoyEscortWeight();
        final int fit = Campaigns.guardsAtHome(oakford);
        caravan = send(Caravans.BY_CARAVAN, 2, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 64),
                new ItemStack(Items.BREAD, 32));
        pigeon = send(Caravans.BY_PIGEON, 0, new ItemStack(Items.BREAD, 16));
        eagle = send(Caravans.BY_EAGLE, 0, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.GOLD_INGOT, 64));
        final long now = now();
        check("Oakford's Caravan Post sends a caravan with 2 guards, a pigeon and an eagle to Millbrook, all on the road",
                caravan != null && pigeon != null && eagle != null
                        && caravan.id >= Caravans.FIRST_ID && pigeon.id >= Caravans.FIRST_ID && eagle.id >= Caravans.FIRST_ID
                        && Caravans.KIND_CARAVAN.equals(caravan.kind) && Caravans.KIND_PIGEON.equals(pigeon.kind)
                        && Caravans.KIND_EAGLE.equals(eagle.kind)
                        && caravan.onTheRoad(now) && pigeon.onTheRoad(now) && eagle.onTheRoad(now)
                        && caravan.guards.length == 2 && pigeon.guards.length == 0 && eagle.guards.length == 0
                        && caravan.from == oakford.getID() && caravan.to == millbrook.getID()
                        && pigeon.to == millbrook.getID() && eagle.to == millbrook.getID()
                        && items(caravan.goods) == 160 && items(pigeon.goods) == 16 && pigeon.goods.size() == 1
                        && items(eagle.goods) == 128,
                fit + " knights fit; " + (caravan == null ? "no caravan" : caravan.phase + " " + caravan.guards.length + "g "
                        + items(caravan.goods)) + " / " + (pigeon == null ? "no pigeon" : pigeon.phase + " " + items(pigeon.goods))
                        + " / " + (eagle == null ? "no eagle" : eagle.phase + " " + items(eagle.goods)));
        if (caravan == null || pigeon == null || eagle == null) {
            return;
        }
        aQuarterAlong(caravan);
        aQuarterAlong(pigeon);
        aQuarterAlong(eagle);
        final BlockPos at = caravan.whereNow(now());
        LOGGER.info("[caravangate] three trips at {}; Hideout at {}, {} blocks off, range {} at level 3", at.toShortString(),
                post.toShortString(), Math.round(Math.hypot(at.getX() - post.getX(), at.getZ() - post.getZ())),
                Convoys.range(3));

        // --- 1. the list shows each by kind and name
        final List<Convoys.Seen> seen = Convoys.offered(level, post, 3, ashgrove);
        final Convoys.Seen c = pick(seen, caravan.id);
        final Convoys.Seen p = pick(seen, pigeon.id);
        final Convoys.Seen g = pick(seen, eagle.id);
        check("1. the Hideout offers three things on the road: a caravan, a pigeon and an eagle, by name",
                seen.size() == 3 && c != null && p != null && g != null
                        && c.kind() == Carrier.CARAVAN && p.kind() == Carrier.PIGEON && g.kind() == Carrier.EAGLE
                        && CARAVAN.equals(c.target().name()) && PIGEON.equals(p.target().name())
                        && EAGLE.equals(g.target().name())
                        && c.target().carrierKind() == Carrier.CARAVAN && p.target().carrierKind() == Carrier.PIGEON
                        && g.target().carrierKind() == Carrier.EAGLE
                        && c.escort() == 2 && p.escort() == 0 && g.escort() == 0 && !c.ally() && !p.ally() && !g.ally(),
                describe(seen));
        check("1. the war mod says the same by its own word for each",
                "caravan".equals(War.travellerKind(level, caravan.id)) && "pigeon".equals(War.travellerKind(level, pigeon.id))
                        && "eagle".equals(War.travellerKind(level, eagle.id)) && "".equals(War.travellerKind(level, 1L)),
                War.travellerKind(level, caravan.id) + " / " + War.travellerKind(level, pigeon.id) + " / "
                        + War.travellerKind(level, eagle.id));

        // the window is built from what the hut last sent; a road that changed has to make it send again
        final SightingsModule watch = hideout.getModuleMatching(SightingsModule.class, m -> true);
        watch.clearDirty();
        watch.onColonyTick(ashgrove);
        final boolean sentForNew = watch.isDirty();
        watch.clearDirty();
        watch.onColonyTick(ashgrove);
        check("1. a thing that has come onto the road makes the Hideout send its list again, once and not every tick",
                sentForNew && !watch.isDirty(), sentForNew + " / " + watch.isDirty());

        // --- 2. birds off: only the caravan
        final boolean birds = setBool("BIRD_THEFT", false);
        final List<Convoys.Seen> noBirds = Convoys.offered(level, post, 3, ashgrove);
        final boolean noBirdsOk = noBirds.size() == 1 && noBirds.get(0).kind() == Carrier.CARAVAN
                && Convoys.find(level, post, 3, ashgrove, pigeon.id) == null;
        setBool("BIRD_THEFT", birds);
        check("2. allowBirdTheft off: only the caravan is listed; back on, all three again",
                noBirdsOk && Convoys.offered(level, post, 3, ashgrove).size() == 3, noBirds.size());

        // --- 3. vigilance by kind, read off the live reading and off the Hideout's list
        final int heatC = me.lovkar.thieves.target.Heat.of(level, c.target().key());
        final int heatP = me.lovkar.thieves.target.Heat.of(level, p.target().key());
        final int heatG = me.lovkar.thieves.target.Heat.of(level, g.target().key());
        final Assessment readC = Assessment.of(level, c.target());
        final Assessment readP = Assessment.of(level, p.target());
        final Assessment readG = Assessment.of(level, g.target());
        final SightingsModule.Sighting rowC = listed(caravan.id);
        final SightingsModule.Sighting rowP = listed(pigeon.id);
        final SightingsModule.Sighting rowG = listed(eagle.id);
        check("3. vigilance: caravan 2 guards x weight plus heat, pigeon pigeonWatch, eagle eagleWatch",
                readC.vigilance() == 2 * weight + heatC && readP.vigilance() == ThievesConfig.pigeonWatch() + heatP
                        && readG.vigilance() == ThievesConfig.eagleWatch() + heatG
                        && ThievesConfig.pigeonWatch() == 45 && ThievesConfig.eagleWatch() == 70
                        && rowC != null && rowP != null && rowG != null && rowC.strength() == readC.vigilance()
                        && rowP.strength() == 45 + heatP && rowG.strength() == 70 + heatG
                        && rowC.guards() == 2 && rowP.guards() == 0 && readC.garrisonAway() == 2 && readP.garrisonAway() == 0,
                readC.vigilance() + " / " + readP.vigilance() + " / " + readG.vigilance());

        // --- 7. a 0.2.1-shaped target (no carrier key at all) is a convoy; and what it writes now is read back
        final CompoundTag fresh = c.target().save();
        final CompoundTag older = fresh.copy();
        older.remove("carrier");
        final Target oldTarget = Target.load(older);
        final Target newTarget = Target.load(fresh);
        final CompoundTag plain = Target.ofConvoy(level.dimension(), at(), "a convoy from Oakford to Millbrook", 7L,
                oakford.getID()).save();
        check("7. a 0.2.1 target with no carrier key reads as a convoy; a caravan and a plain convoy save as they should",
                fresh.contains("carrier") && "caravan".equals(fresh.getString("carrier")) && !older.contains("carrier")
                        && oldTarget != null && oldTarget.carrierKind() == Carrier.CONVOY && oldTarget.convoy() == caravan.id
                        && oldTarget.kind() == TargetKind.CONVOY && newTarget != null
                        && newTarget.carrierKind() == Carrier.CARAVAN && !plain.contains("carrier"),
                oldTarget == null ? "lost" : oldTarget.carrier() + " / " + (newTarget == null ? "lost" : newTarget.carrier()));
        final Job oldJob = Job.load(withoutCarrier(new Job(c.target(), Work.ROB).save()));
        check("7. ...and so does a 0.2.1 board job", oldJob != null && oldJob.target().carrierKind() == Carrier.CONVOY
                && oldJob.work() == Work.ROB, oldJob == null ? "lost" : oldJob.target().carrier());

        // --- 4. the take: a pigeon gives one stack and at most half; a caravan at most half of what it set out with
        final int skill = 30;
        final Heist pigeonJob = Heist.begin(new Job(p.target(), Work.ROB), post, now(), skill, 3, 0f);
        final Interception.Result pigeonTake = Interception.intercept(level, pigeonJob, post, 3, ashgrove, 0, 0, luck(Integer.MAX_VALUE));
        final int pigeonItems = items(pigeonTake.take());
        check("4. a clean job on the pigeon: one stack at most, and at most half of what it carries",
                pigeonTake.outcome() == Outcome.CLEAN && pigeonTake.take().size() == 1 && pigeonItems > 0 && pigeonItems <= 8
                        && Interception.stacksFor(Outcome.CLEAN, skill, 3) > 1
                        && Interception.stacksFor(Carrier.PIGEON, Outcome.CLEAN, skill, 3) == 1
                        && Interception.stacksFor(Carrier.EAGLE, Outcome.SPOTTED, skill, 3) == 1,
                pigeonTake.outcome().id() + ", " + pigeonTake.take().size() + " stack(s), " + pigeonItems + " of 16 items");
        final Heist caravanJob = Heist.begin(new Job(c.target(), Work.ROB), post, now(), skill, 3, 0f);
        final Interception.Result caravanTake = Interception.intercept(level, caravanJob, post, 3, ashgrove, 0, 0, luck(Integer.MAX_VALUE));
        final int caravanItems = items(caravanTake.take());
        check("4. a clean job on the caravan: robbed through robConvoy, never more than half of 160",
                caravanTake.outcome() == Outcome.CLEAN && caravanItems > 0 && caravanItems <= 80
                        && caravanTake.take().size() <= Interception.stacksFor(Outcome.CLEAN, skill, 3)
                        && items(War.convoyCargo(level, caravan.id)) == 160 - caravanItems,
                caravanTake.outcome().id() + ", " + caravanTake.take().size() + " stack(s), " + caravanItems + " of 160 items, left "
                        + items(War.convoyCargo(level, caravan.id)));
        reckon(caravanJob, caravanTake, ashgrove);
        final BuildingHideout.Entry first = hideout.ledger().get(0);
        check("4. the log names the caravan, and it is nobody's ally", first.place().equals(CARAVAN)
                && "caravan".equals(first.kind()) && "clean".equals(first.outcome()) && !first.ally()
                && first.line().contains("(caravan)") && !first.line().contains("ally"), first.line());
        // a second job takes what is left up to the half and no more
        final Heist again = Heist.begin(new Job(c.target(), Work.ROB), post, now(), skill, 3, 0f);
        final Interception.Result more = Interception.intercept(level, again, post, 3, ashgrove, 0, 0, luck(Integer.MAX_VALUE));
        check("4. a second clean job cannot take past half of what the caravan set out with",
                caravanItems + items(more.take()) <= 80, caravanItems + " + " + items(more.take()));

        // a pigeon on the board as a plain convoy (a job written before the board knew kinds) is still a bird on the road
        final Target pigeonAsConvoy = Target.ofConvoy(level.dimension(), p.target().pos(), p.target().name(), pigeon.id,
                oakford.getID());
        final Interception.Result plainPigeon = Interception.intercept(level,
                Heist.begin(new Job(pigeonAsConvoy, Work.ROB), post, now(), skill, 3, 0f), post, 3, ashgrove, 0, 0,
                luck(Integer.MAX_VALUE));
        check("4. a pigeon pinned as a plain convoy is still read and robbed as a bird",
                pigeonAsConvoy.carrierKind() == Carrier.CONVOY && plainPigeon.outcome() == Outcome.CLEAN
                        && plainPigeon.take().size() <= 1 && pigeonItems + items(plainPigeon.take()) <= 8
                        && plainPigeon.there().vigilance() == ThievesConfig.pigeonWatch()
                                + me.lovkar.thieves.target.Heat.of(level, p.target().key()),
                plainPigeon.outcome().id() + ", " + plainPigeon.take().size() + " stack(s), watch "
                        + plainPigeon.there().vigilance());

        // --- 8. the Hideout's own sightings and board: what it writes to the client, read back
        final RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        hideout.getModuleMatching(SightingsModule.class, m -> true).serializeToView(wire);
        final List<Place> view = readPlaces(wire);
        final Place vc = place(view, caravan.id);
        final Place vp = place(view, pigeon.id);
        final Place vg = place(view, eagle.id);
        final Place vo = place(view, oakford.getID(), true);
        check("8. the Hideout's sightings read back with kinds, guards and no ally mark",
                wire.readableBytes() == 0 && vc != null && vp != null && vg != null
                        && "caravan".equals(vc.carrier()) && "pigeon".equals(vp.carrier()) && "eagle".equals(vg.carrier())
                        && vc.guards() == 2 && vp.guards() == 0 && !vc.ally() && !vp.ally() && !vg.ally()
                        && CARAVAN.equals(vc.name()) && vc.strength() == 2 * weight + me.lovkar.thieves.target.Heat.of(level, c.target().key())
                        && vc.convoy() == caravan.id
                        && vo != null && vo.carrier().isEmpty() && vo.convoy() == 0L && !vo.ally(),
                view.size() + " places, unread " + wire.readableBytes());

        // --- 6. a war mod with only the ten 0.3.0 methods: the caravan still shows, as a convoy
        War.convoyBridgeForTests(TenMethods.class);
        try {
            final List<Convoys.Seen> old = Convoys.offered(level, post, 3, ashgrove);
            final Convoys.Seen oldC = pick(old, caravan.id);
            final String oldName = "a convoy from Oakford to Millbrook";
            check("6. the ten-method war mod: only the caravan shows, named a convoy, no bird, nobody's ally",
                    old.size() == 1 && oldC != null && oldC.kind() == Carrier.CONVOY && oldName.equals(oldC.target().name())
                            && oldC.target().carrierKind() == Carrier.CONVOY && !oldC.ally() && War.convoys()
                            && "convoy".equals(War.travellerKind(level, caravan.id)) && !War.allied(ashgrove, oakford.getID()),
                    describe(old));
            final Interception.Result oldTake = Interception.intercept(level,
                    Heist.begin(new Job(oldC.target(), Work.ROB), post, now(), skill, 3, 0f), post, 3, ashgrove, 0, 0,
                    luck(Integer.MAX_VALUE));
            check("6. ...and he can still meet it on the road", oldTake.outcome() == Outcome.CLEAN, oldTake.outcome().id());
        } finally {
            War.convoyBridgeForTests(null);
        }
        check("6. with the real war mod back the three are named by kind again",
                Convoys.offered(level, post, 3, ashgrove).size() == 3, Convoys.offered(level, post, 3, ashgrove).size());

        // --- 5. an ally's caravan
        final boolean allied = Standing.ally(ashgrove, oakford.getID());
        check("5. Ashgrove and Oakford ally by the war mod's own call", allied && WarBridge.allied(ashgrove, oakford.getID())
                && War.allied(ashgrove, oakford.getID()) && !War.allied(ashgrove, millbrook.getID()), allied);
        final List<Convoys.Seen> mates = Convoys.offered(level, post, 3, ashgrove);
        final Convoys.Seen mateC = pick(mates, caravan.id);
        final SightingsModule.Sighting mateRow = listed(caravan.id);
        final RegistryFriendlyByteBuf allyWire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        hideout.getModuleMatching(SightingsModule.class, m -> true).serializeToView(allyWire);
        final List<Place> allyView = readPlaces(allyWire);
        final Place allyPlace = place(allyView, caravan.id);
        check("5. the caravan is listed with the ally mark, on the list and on the wire; the mark is on all three of Oakford's",
                mates.size() == 3 && mateC != null && mateC.ally() && pick(mates, pigeon.id).ally()
                        && pick(mates, eagle.id).ally() && mateRow != null && mateRow.ally()
                        && allyPlace != null && allyPlace.ally() && allyWire.readableBytes() == 0
                        && CARAVAN.equals(mateC.target().name()),
                describe(mates));
        // pinned to the board, the mark is on the board too
        final SendThereMessage.Sent sent = SendThereMessage.send(level, hideout, mateC.target().pos(), caravan.id, Work.ROB.id());
        final Job pinned = boardJob(caravan.id);
        check("5. Send pins the ally's caravan, and the line it answers with warns it is betrayal if seen",
                sent.pinned() && pinned != null && pinned.target().carrierKind() == Carrier.CARAVAN && sent.message() != null
                        && sent.message().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                        && "com.colonist_thieves.gui.sightings.sent.ally".equals(tc.getKey()),
                sent.message() == null ? "no message" : sent.message().getString());
        final RegistryFriendlyByteBuf boardWire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        hideout.getModuleMatching(BoardModule.class, m -> true).serializeToView(boardWire);
        final List<Mark> marks = readMarks(boardWire);
        check("5. ...and the board names it, with the mark", boardWire.readableBytes() == 0 && marks.size() == 1
                        && "caravan".equals(marks.get(0).carrier()) && marks.get(0).ally()
                        && CARAVAN.equals(marks.get(0).name()),
                marks.isEmpty() ? "no marks" : marks.get(0).carrier() + " ally " + marks.get(0).ally());
        // the pinned job survives a save with its carrier; the hut reads a log without the new key as nobody's ally
        final CompoundTag hutSave = hideout.serializeNBT(server.registryAccess());
        final Job back = firstBoardJob(hutSave);
        check("8. the board's job survives a save of the Hideout with its carrier",
                back != null && back.target().carrierKind() == Carrier.CARAVAN && back.target().convoy() == caravan.id,
                back == null ? "lost" : back.target().carrier());
        // the same save as a 0.2.1 hut wrote it: no carrier on the job's target, so it is a convoy
        for (final Tag one : hutSave.getList("board", Tag.TAG_COMPOUND)) {
            ((CompoundTag) one).remove("carrier");
        }
        hideout.deserializeNBT(server.registryAccess(), hutSave);
        check("7. a 0.2.1 Hideout's board (no carrier key) reads back as a convoy that is still the same one",
                hideout.board().size() == 1 && hideout.board().get(0).target().carrierKind() == Carrier.CONVOY
                        && hideout.board().get(0).target().convoy() == caravan.id && hideout.board().get(0).work() == Work.ROB,
                hideout.board().isEmpty() ? "empty" : hideout.board().get(0).target().carrier());
        hideout.takeJob(any -> true);
        // asked not to offer allies: it is gone from the list, and from Send
        final boolean offering = setBool("ALLIES_CARAVANS", false);
        final List<Convoys.Seen> hidden = Convoys.offered(level, post, 3, ashgrove);
        final boolean hiddenOk = hidden.isEmpty() && listed(caravan.id) == null
                && !SendThereMessage.send(level, hideout, BlockPos.ZERO, caravan.id, Work.ROB.id()).pinned();
        setBool("ALLIES_CARAVANS", offering);
        check("5. offerAlliesCaravans off: none of an ally's is listed or can be sent at; back on, it is again",
                hiddenOk && Convoys.offered(level, post, 3, ashgrove).size() == 3, hidden.size());

        // the thief is caught, forced. The war mod reads it as a betrayal
        final int millOfAsh = Standing.between(millbrook, ashgrove.getID());
        final Heist caughtJob = Heist.begin(new Job(c.target(), Work.ROB), post, now(), 0, 1, 0f);
        final Interception.Result caught = Interception.intercept(level, caughtJob, post, 3, ashgrove, 0, 0, luck(0));
        reckon(caughtJob, caught, ashgrove);
        final BuildingHideout.Entry night = hideout.ledger().get(0);
        check("5. a seen theft is betrayal: the alliance is over at once, and Millbrook thinks less of Ashgrove",
                caught.outcome() == Outcome.CAUGHT && caught.take().isEmpty()
                        && !War.allied(ashgrove, oakford.getID()) && !WarBridge.allied(oakford, ashgrove.getID())
                        && Standing.untrusted(ashgrove, oakford.getID())
                        && Standing.between(millbrook, ashgrove.getID()) < millOfAsh,
                caught.outcome().id() + ", allied " + War.allied(ashgrove, oakford.getID()) + ", Millbrook to Ashgrove "
                        + millOfAsh + " -> " + Standing.between(millbrook, ashgrove.getID()));
        check("5. the report line says plainly it was an ally's",
                night.ally() && night.place().equals(CARAVAN) && "caught".equals(night.outcome())
                        && "caravan".equals(night.kind()) && night.line().contains("(caravan)")
                        && night.line().contains("your ally's"), night.line());
        // what the Hideout's log sends to the client keeps the mark
        final RegistryFriendlyByteBuf ledgerWire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        hideout.getModuleMatching(LedgerModule.class, m -> true).serializeToView(ledgerWire);
        final List<Boolean> ledger = readLedger(ledgerWire);
        check("8. ...and so does the log on the wire, with the night before it nobody's",
                ledgerWire.readableBytes() == 0 && ledger.size() == 2 && ledger.get(0) && !ledger.get(1)
                        && wireTotals[0] == hideout.nightsAll() && wireTotals[1] == hideout.itemsAll()
                        && wireTotals[2] == hideout.caughtAll() && wireTotals[0] >= 2 && wireTotals[2] >= 1,
                ledger.size() + " rows, totals " + wireTotals[0] + "/" + wireTotals[1] + "/" + wireTotals[2]);
        // an ally's night is saved with its mark; the same log without that key, a 0.2.1 log, reads as nobody's
        final CompoundTag logSave = hideout.serializeNBT(server.registryAccess());
        final List<Boolean> saved = allyFlags(logSave);
        check("8. an ally's night is saved with the mark, and an ordinary one writes no key at all",
                saved.size() == 2 && saved.get(0) && !saved.get(1) && !firstOrdinaryHasKey(logSave), saved);
        stripAlly(logSave);
        hideout.deserializeNBT(server.registryAccess(), logSave);
        check("7. a log written without the ally key reads back as nobody's ally",
                hideout.ledger().size() == 2 && !hideout.ledger().get(0).ally() && !hideout.ledger().get(1).ally()
                        && hideout.ledger().get(0).place().equals(CARAVAN), hideout.ledger().size());
        check("5. the pair is no longer allied, so the next list has no mark",
                pick(Convoys.offered(level, post, 3, ashgrove), caravan.id) != null
                        && !pick(Convoys.offered(level, post, 3, ashgrove), caravan.id).ally(), "");

        // --- /thieves convoy lists kind and ally; typed as an operator standing in Ashgrove, its reply read
        Standing.ally(ashgrove, oakford.getID());     // allied again, the betrayal forgiven, for the listing
        final List<String> said = new ArrayList<>();
        final net.minecraft.commands.CommandSource ear = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(final net.minecraft.network.chat.Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        final CommandSourceStack op = new CommandSourceStack(ear, Vec3.atCenterOf(ashCentre),
                net.minecraft.world.phys.Vec2.ZERO, level, 4, "caravangate",
                net.minecraft.network.chat.Component.literal("caravangate"), server, null);
        server.getCommands().performPrefixedCommand(op, "thieves convoy");
        final String line = String.join("|", said).replace('\n', '|');
        final String shortCaravan = "c" + (caravan.id - Caravans.FIRST_ID + 1);
        check("/thieves convoy lists each row by its own name, the guards, the way and the ally mark, with short ids",
                line.contains(shortCaravan + "  a caravan from Oakford to Millbrook - 2 guards, ")
                        && line.contains("a pigeon from Oakford to Millbrook - ")
                        && line.contains("an eagle from Oakford to Millbrook - ")
                        && !line.contains("- caravan,") && !line.contains("- pigeon,") && !line.contains("(s)")
                        && line.matches(".*\\d+m [NESW]+, \\d+ stacks?.*")
                        && !line.matches(".*\\d{10,}.*")
                        && line.split("your ally: if he is seen", -1).length == 4,
                line);
        // the id is taken in every spelling: c<n>, C<n>, #c<n>, the old long number
        final long[] spelled = {caravan.id, pigeon.id, eagle.id};
        final String[] typed = {"C" + (caravan.id - Caravans.FIRST_ID + 1), "#c" + (pigeon.id - Caravans.FIRST_ID + 1),
                Long.toString(eagle.id)};
        boolean allTyped = true;
        for (int i = 0; i < 3; i++) {
            while (hideout.takeJob(any -> true) != null) {
                // an empty board, so that nothing already there makes this a duplicate
            }
            said.clear();
            server.getCommands().performPrefixedCommand(op, "thieves convoy " + typed[i]);
            boolean on = false;
            for (final Job j : hideout.board()) {
                on |= j.target().convoy() == spelled[i];
            }
            allTyped &= on;
        }
        check("/thieves convoy takes C<n>, #c<n> and the old long number alike",
                allTyped && ConvoyIds.parse("c10") == Caravans.FIRST_ID + 9 && ConvoyIds.parse("#C10") == Caravans.FIRST_ID + 9
                        && ConvoyIds.parse("1099511627785") == Caravans.FIRST_ID + 9 && ConvoyIds.parse("7") == 7L
                        && ConvoyIds.parse("c0") == 0L && ConvoyIds.parse("cx") == 0L
                        && "c10".equals(ConvoyIds.show(1099511627785L)) && "7".equals(ConvoyIds.show(7L)),
                String.join("|", said));
        // the header counts every night ever written, not the twenty kept: it must not go down
        final long nightsBefore = hideout.nightsAll();
        for (int i = 0; i < 25; i++) {
            hideout.record(BuildingHideout.Entry.robbery("Somewhere", "camp", i, "clean", 2));
        }
        final CompoundTag fullSave = hideout.serializeNBT(server.registryAccess());
        final long itemsKept = hideout.ledger().stream().mapToLong(BuildingHideout.Entry::items).sum();
        check("the log keeps running totals apart from its twenty rows",
                hideout.ledger().size() == 20 && hideout.nightsAll() == nightsBefore + 25 && hideout.itemsAll() >= itemsKept + 30,
                hideout.ledger().size() + " rows, " + hideout.nightsAll() + " nights, " + hideout.itemsAll() + " items");
        fullSave.remove("nightsAll");
        fullSave.remove("itemsAll");
        fullSave.remove("caughtAll");
        hideout.deserializeNBT(server.registryAccess(), fullSave);
        check("a log saved before the totals starts them from the rows it has",
                hideout.nightsAll() == 20 && hideout.itemsAll() == itemsKept, hideout.nightsAll() + " nights, " + hideout.itemsAll() + " items");
    }

    // ------------------------------------------------------------------ the wire, read the way the client reads it

    /*
     * The client's views cannot be loaded on a dedicated server (their windows are client classes),
     * so the three readers below follow the views' own deserialize methods field for field. That
     * the views and the modules agree is tools/check_packets.py's job; that the modules write what
     * they should is this gate's.
     */

    private record Place(String name, String kind, BlockPos pos, int strength, int heat, boolean pinned, int known,
                         long convoy, String carrier, int guards, boolean ally) {
    }

    private record Mark(String name, String kind, BlockPos pos, int heat, String work, String carrier, boolean ally) {
    }

    private static List<Place> readPlaces(final RegistryFriendlyByteBuf buf) {
        final List<Place> out = new ArrayList<>();
        final int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            out.add(new Place(buf.readUtf(), buf.readUtf(), buf.readBlockPos(), buf.readInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readVarInt(), buf.readLong(), buf.readUtf(), buf.readVarInt(), buf.readBoolean()));
        }
        buf.readBoolean();                         // resting
        buf.readBoolean();                         // war room
        return out;
    }

    private static List<Mark> readMarks(final RegistryFriendlyByteBuf buf) {
        final int people = buf.readVarInt();
        for (int i = 0; i < people; i++) {
            buf.readUtf();
            buf.readUtf();
            if (buf.readBoolean()) {
                buf.readUtf();
                buf.readUtf();
                buf.readVarInt();
            }
            buf.readBoolean();
        }
        final List<Mark> out = new ArrayList<>();
        final int pinned = buf.readVarInt();
        for (int i = 0; i < pinned; i++) {
            out.add(new Mark(buf.readUtf(), buf.readUtf(), buf.readBlockPos(), buf.readVarInt(), buf.readUtf(),
                    buf.readUtf(), buf.readBoolean()));
        }
        return out;
    }

    /** The all-time totals the log's packet ends with: nights, items, caught. */
    private static final long[] wireTotals = new long[3];

    /** The ally mark of each night in the log, newest first. */
    private static List<Boolean> readLedger(final RegistryFriendlyByteBuf buf) {
        final List<Boolean> out = new ArrayList<>();
        final int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            buf.readUtf();
            buf.readUtf();
            buf.readVarLong();
            buf.readUtf();
            buf.readVarInt();
            buf.readUtf();
            out.add(buf.readBoolean());
        }
        wireTotals[0] = buf.readVarLong();
        wireTotals[1] = buf.readVarLong();
        wireTotals[2] = buf.readVarLong();
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private long now() {
        return server.overworld().getGameTime();
    }

    private BlockPos at() {
        return caravan.whereNow(now());
    }

    private static CompoundTag withoutCarrier(final CompoundTag tag) {
        tag.remove("carrier");
        return tag;
    }

    private Convoys.Seen pick(final List<Convoys.Seen> from, final long id) {
        for (final Convoys.Seen s : from) {
            if (s.target().convoy() == id) {
                return s;
            }
        }
        return null;
    }

    private static String describe(final List<Convoys.Seen> seen) {
        final StringBuilder out = new StringBuilder();
        for (final Convoys.Seen s : seen) {
            out.append(s.kind().id()).append(s.ally() ? "*" : "").append(" '").append(s.target().name()).append("' ")
                    .append(s.escort()).append("g; ");
        }
        return out.toString();
    }

    private SightingsModule.Sighting listed(final long id) {
        for (final SightingsModule.Sighting s : hideout.getModuleMatching(SightingsModule.class, m -> true)
                .everything(level, ashgrove)) {
            if (s.target().convoy() == id) {
                return s;
            }
        }
        return null;
    }

    private Place place(final List<Place> view, final long id) {
        return place(view, id, false);
    }

    private Place place(final List<Place> view, final long id, final boolean colony) {
        for (final Place p : view) {
            if (colony ? "colony".equals(p.kind()) && p.name().equals("Oakford") : p.convoy() == id) {
                return p;
            }
        }
        return null;
    }

    private Job boardJob(final long id) {
        for (final Job job : hideout.board()) {
            if (job.target().convoy() == id) {
                return job;
            }
        }
        return null;
    }

    /** The first job on the board of a saved Hideout, read back the way the hut reads its own save. */
    private static Job firstBoardJob(final CompoundTag hut) {
        final ListTag list = hut.getList("board", Tag.TAG_COMPOUND);
        return list.isEmpty() ? null : Job.load(list.getCompound(0));
    }

    /** Whether each night in a saved Hideout's log carries the ally mark, newest first. */
    private static List<Boolean> allyFlags(final CompoundTag hut) {
        final List<Boolean> out = new ArrayList<>();
        for (final Tag entry : hut.getList("ledger", Tag.TAG_COMPOUND)) {
            out.add(((CompoundTag) entry).getBoolean("ally"));
        }
        return out;
    }

    /** True if an ordinary night's save has an ally key at all (it should not: it is as a 0.2.1 one). */
    private static boolean firstOrdinaryHasKey(final CompoundTag hut) {
        final ListTag list = hut.getList("ledger", Tag.TAG_COMPOUND);
        return list.size() < 2 || list.getCompound(1).contains("ally");
    }

    private static void stripAlly(final CompoundTag hut) {
        for (final Tag one : hut.getList("ledger", Tag.TAG_COMPOUND)) {
            ((CompoundTag) one).remove("ally");
        }
    }

    /** He is home: the books, through the same call his AI makes. */
    private void reckon(final Heist heist, final Interception.Result result, final IColony mine) {
        EntityAIWorkThief.reckon(level, hideout, mine, heist, result.outcome(), items(result.take()),
                ThievesResearch.Bonuses.of(mine));
    }

    private static int items(final List<ItemStack> goods) {
        int n = 0;
        for (final ItemStack s : goods) {
            n += s.getCount();
        }
        return n;
    }

    /** Set one of the thief's boolean settings by its field name; returns what it was. */
    private static boolean setBool(final String field, final boolean on) {
        try {
            final java.lang.reflect.Field f = ThievesConfig.class.getDeclaredField(field);
            f.setAccessible(true);
            final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue value =
                    (net.neoforged.neoforge.common.ModConfigSpec.BooleanValue) f.get(null);
            final boolean was = value.get();
            value.set(on);
            return was;
        } catch (final ReflectiveOperationException e) {
            LOGGER.warn("[caravangate] could not flip {}: {}", field, e.toString());
            return true;
        }
    }

    /** A night whose one draw of luck is fixed: 0 is the worst there is, anything past the swing the best. */
    private static RandomSource luck(final int draw) {
        return new LegacyRandomSource(1L) {
            @Override
            public int nextInt(final int bound) {
                return Math.max(0, Math.min(bound - 1, draw));
            }
        };
    }

    /**
     * Colonies at War 0.3.0's bridge, as far as the thief can tell: the ten methods of that
     * version and none of the three that 0.4.0 added. The thief's lookups are pointed at this class
     * to prove a war mod without them still shows what is on its road - as convoys.
     */
    public static final class TenMethods {
        private TenMethods() {
        }

        public static boolean hasWarRoom(final IColony colony) {
            return WarBridge.hasWarRoom(colony);
        }

        public static int walls(final IColony colony) {
            return WarBridge.walls(colony);
        }

        public static boolean isOnCampaign(final ICitizenData citizen) {
            return WarBridge.isOnCampaign(citizen);
        }

        public static int standing(final IColony mine, final int theirs) {
            return WarBridge.standing(mine, theirs);
        }

        public static void offend(final IColony mine, final int theirs, final int amount, final String why) {
            WarBridge.offend(mine, theirs, amount, why);
        }

        public static boolean atWar(final IColony mine, final int theirs) {
            return WarBridge.atWar(mine, theirs);
        }

        public static List<long[]> convoysNear(final ServerLevel level, final BlockPos at, final int range) {
            return WarBridge.convoysNear(level, at, range);
        }

        public static List<ItemStack> convoyCargo(final ServerLevel level, final long id) {
            return WarBridge.convoyCargo(level, id);
        }

        public static int convoyEscort(final ServerLevel level, final long id) {
            return WarBridge.convoyEscort(level, id);
        }

        public static List<ItemStack> robConvoy(final ServerLevel level, final long id, final int maxStacks) {
            return WarBridge.robConvoy(level, id, maxStacks);
        }
    }
}
