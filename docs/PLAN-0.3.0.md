# Colonist Thieves 0.3.0 — plan

Copied on 10 Dec 2026 from Colonies at War's `docs/PLAN-0.4.0.md` (the 0.4.0 release builds both
mods together): its ground rules, test rig, the bridge and caravan decisions Thieves depends on, the
owner's answers, and chunk T1, which is this release. The Colonies at War repo is
`D:/Claude/caw-040/repo`. For compiling and the rig, T1 uses a frozen copy of its built jar,
`D:/Claude/thieves-030/caw-jar/colonies_at_war-0.4.0.jar` (the CaW clone is rebuilt while T1 runs).
Heading levels are kept.

## Ground rules (every chunk, every reviewer)

- English in the repo: code, comments, docs, lang, commit messages.
- **No private names** anywhere in code, docs, renders, test data, probe names or log lines: no
  private player, colony or world name from the owner's worlds, no Windows user name, and no path that
  contains one. The list of names to grep for is in the session hand-over note outside the repo; the
  orchestrator gives it to every reviewer. It is not written here, because this file is public.
  - Test colonies are "Oakford", "Millbrook", "Ashgrove", "Farrow".
  - Fake players are "oakford_owner" and the like.
- **Custom names on MineColonies entities.** Never give one a translatable custom name: its melee AI
  turns the name into a damage type, and every blow throws.
  - Wrap every name as `Component.empty().append(name)`.
  - This covers the pack llama and anything a caravan spawns.
- **Voice lines for a new job.** A new citizen job needs the voice-line lend in
  `Warfare.lendVoiceLines`. MineColonies crashes the server tick for a job with no voice lines. The
  Carter speaks with the Courier's lines, like the Explorer.
- **A new hut block joins `Warfare.BUILDING_BE`'s block list**, or its block entity is never made.
- **Village-folk counts exclude `AbstractEntityCitizen`.** This applies to every count of mobs or folk
  near a place: the pack llama is not folk, and a colony's citizens are not a village's.
- **Saves.** Every save change reads a 0.3.0 save. New NBT keys are optional on read, with defaults
  that mean "as in 0.3.0".
  - 0.3.0 `ALLIED` pairs stay allied with no notice running.
  - War Room convoys already on the road finish exactly as in 0.3.0.
  - Never save an `ItemStack` whose count is over its max stack size: the item codec refuses counts
    over 99. A manifest line saves `kind` (count 1) and an int `count`. A list of goods saves real
    stacks, split at the max stack size.
- **`WarBridge` only grows.** The ten existing methods keep their exact names, parameter types,
  return types and row shapes. New methods use only JDK, Minecraft and MineColonies types.
- **No compile or load dependency on another mod**, as before. Colonist Thieves and The Waking World
  are reached by reflection, registry ids and tags only.
- **Player-facing text** is English and has a lang key in `en_us.json`. Letters are stored as key +
  args, so they translate when read.
- **Every GUI action has a command twin.** In-game tests cannot click windows (synthetic clicks never
  reach the game). `/caravan ...` is open to players, with rank checks. `/war ...` stays op-only
  (permission 2).
- **No Ink fee, no cost to send.** The owner said sending is free.
- **Line endings.** Both clones are checked out with LF endings (`core.autocrlf false`). Builders stage
  only the files their chunk names (`git add <path>`, never `git add -A`) and keep LF endings.

## Test rig (Windows)

- **Build:**
  `powershell -NoProfile -ExecutionPolicy Bypass -File "D:/Claude/addon-rig-caw040/build-addon.ps1" -Repo "D:/Claude/caw-040/repo" [-Probe <name>] [-ExtraCp <jar>]`
  - It writes `colonies_at_war-0.4.0.jar` in the repo root.
  - With `-Probe`, it also writes `D:/Claude/addon-rig-caw040/probes/<name>.jar`, built from
    `tools/<name>/*.java` + `tools/<name>/res/`.
  - The probe has its own `META-INF/neoforge.mods.toml`: modId = the probe name, depending on
    `colonies_at_war` and `minecolonies`, side SERVER.
  - It compiles against the pack's MineColonies 1.1.1445 and Structurize 1.0.840
    (`addon-rig-caw040/basemods`).
- **Run:**
  `powershell -NoProfile -ExecutionPolicy Bypass -File "D:/Claude/addon-rig-caw040/run-rig.ps1" -Name <name> -Jars "<jar>,<jar>" -ErrorMatch "(?i)colonies_at_war|colonist_thieves|me\.lovkar|<name>"`
  - It starts a NeoForge 21.1.249 dedicated server: flat world, no players, a fresh world every run,
    one run at a time.
  - The probe logs `[<name>] CHECK <what>: OK|FAIL <detail>` lines, then `[<name>] RESULT PASS|FAIL`,
    then calls `server.halt(false)`.
  - Exit 0 = RIG PASS. The log is in `D:/Claude/addon-rig-caw040/riglogs/<name>-latest.log`.
  - `-Mode <word>` and `-Config <dir>` work as in 0.3.0.
- **Probes to copy from:**
  - `tools/roadgate`: two colonies, War Rooms, hired knights, a convoy, the bridge, save mid-road.
  - `tools/capgate`, `targetgate`, `revengegate`.
  - The Thieves clone's `tools/convoygate`.
  - Keep each probe self-contained. Colonies are made the roadgate way (`IColonyManager.createColony`
    with a `FakePlayer` owner, `setChunkForced` around the centre, huts by `setBlock` +
    `addNewBuilding` + `setBuildingLevel`).
- **Static checks:** `bash D:/Claude/caw-040/check-all.sh` runs every `tools/check_*.py`.
  - Run them without `python -I`: they import siblings.
  - `WAR_LIBS=D:/Claude/addon-rig-caw040/warlibs`.
  - `check_war.py` reads our block ids from the built jar, so build before you check.
- **Probe stand-ins.** A probe that needs MineColonies state it cannot reach in a headless world
  injects it through a public static test hook named `...ForTests`. Such a hook never runs outside
  the probe. Examples: a research effect strength, a forced theft outcome.

## Decisions from the Colonies at War plan that Thieves relies on

### Bridge (`WarBridge`, ids)

- **Ids.** Caravan and bird ids start at `Caravans.FIRST_ID = 1L << 40`. War Room convoy ids come from
  `Campaigns.next`, start at 1 and never get near it. Each existing convoy method dispatches on
  `id >= FIRST_ID`.
- **`convoysNear(level, at, range)`** keeps its 8-field row `{id, from, to, escort, stacks, x, y, z}`.
  It now lists War Room convoys **and caravans** on the road out. Never birds. So Thieves 0.2.1 sees
  caravans, by intent.
  - `x, y, z` is the straight-line position post → destination at `(now − departed)/(arrive − departed)`.
- **`convoyCargo`, `convoyEscort`, `robConvoy`** work for any id. For birds: escort 0, rob ≤ half.
- **New in C1:** `public static boolean allied(IColony mine, int theirs)`. True while ALLIED,
  including notice.
- **New in C3:** `public static List<long[]> travellersNear(ServerLevel level, BlockPos at, int range)`.
  It returns 9 fields, `{id, from, to, escort, stacks, x, y, z, kind}`, where kind is 0 for a War Room
  convoy, 1 a caravan, 2 a pigeon, 3 an eagle. It lists convoys, caravans and (from C5) birds.
- **New in C3:** `public static String travellerKind(ServerLevel level, long id)`. It returns
  `"convoy" | "caravan" | "pigeon" | "eagle"`, or `""` for an unknown id or a trip no longer on the
  road.
- The class Javadoc gets a 0.4.0 paragraph. `offend`'s Javadoc gains the betrayal rule.

### War Room convoys and caravans

War Room convoys stay exactly as in 0.3.0. This is owner question 8, and keeping them is the
recommended default.
- `/war convoy`, the convoy tab and the allied ×3 load are unchanged.
- They stay the only way to send to a Waking World kingdom.
- Their save is untouched, so convoys already on the road finish.

The convoy window gets one hint line: "Between colonies, a Caravan Post carries more and gets there
faster as it grows." The two never share a manifest.

### Owner answers (10 Dec 2026, ~16:00)

The owner approved the plan with every recommended answer: 2 (a) 24 hours of server time, 3 (a), 4 (a),
5 (a) War Room guards only, 6 (a), 7 (a), 8 (a) keep both. Question 1 (the look): after the design round he picked **B, the trading post, with copper caps on the
two bird towers** (10 Dec ~18:20), from side-by-side textured renders of A, B and C. The panel's
verdict is in `tools/CARAVANPOST-DESIGN.md` (C2 copies it there). He approved the finished
look on 10 Dec ~21:00 (docs/renders/caravanpost-*.png, after the wagon fix 096860e): the single wide
gatehouse passage and the nose-to-nose wagons stay as built.

**Change to C2's process (approved with the plan):** the design panel runs *before* C2, outside the
chunk script, so the owner can pick from real pictures:
1. Three Sonnet designers, each in its own detached worktree (`D:/Claude/caw-040/design-a|b|c`), build
   candidate A (coaching inn), B (trading post with market stalls) or C (fortified waystation) as a
   `tools/caravanpost.py` with all five levels (L1 and L5 finished, L2-L4 at least blocked out), and
   render L1, L5 and an L5 cutaway with real block textures:
   `bash D:/Claude/caw-040/render/render_post.sh <worktree>/tools <level> <name> [angle] [pitch] [cut_y]`
   (Blender, the Voyager `mcrender.py`; about a minute a picture).
2. An Opus judge scores the three against the brief and picks one, with fix notes.
3. The owner sees the pictures and picks.
4. **C2 then builds the picked design**: builder Sonnet, rigor normal (the panel already ran), weight
   heavy; it starts from the chosen worktree's `tools/caravanpost.py`, finishes L2-L4, applies the
   judge's and owner's notes, and renders levels 1-5 + two cutaways (textured, and the flat
   `isorender.py` set for `docs/renders`).

### Owner questions

At most 8. Each is built with the recommended answer first; the others are a config change or a
small follow-up.

1. **The look of the Caravan Post.** C2 makes three candidates and a judge picks one; the renders go
   to the owner.
   - (a) the judge's pick (default);
   - (b) or (c), the other candidates.

   C2 merges only after his answer. Nothing else waits on it.
2. **Notice to leave an alliance.**
   - (a) 24 hours of server time (default);
   - (b) 3 game days (= 1 hour on a server);
   - (c) 7 game days (= 2 h 20 min).
3. **Who sees a betrayal.**
   - (a) both sides' allies and every colony within 1500 blocks (default);
   - (b) every colony on the server;
   - (c) only the victim's allies.
4. **Who may receive a caravan.**
   - (a) any colony not at war with you; trades, asks and help need an alliance (default);
   - (b) allies only.
5. **The escort.**
   - (a) War Room guards only (default). This keeps "tower guards defend, War Room guards campaign".
   - (b) also guards from guard towers and the Barracks. This is a follow-up of about 0.5 points.
6. **Eagles.**
   - (a) post level 4, or level 2 with the Falconry research (default);
   - (b) research only;
   - (c) level 5 only.
7. **Thieves and an ally's caravan.**
   - (a) the Hideout offers it, marked "your ally", and a theft that is seen is betrayal (default:
     `offerAlliesCaravans=true`);
   - (b) never offered.
8. **War Room convoys.**
   - (a) keep both in 0.4.0 (default);
   - (b) War Room convoys to kingdoms only;
   - (c) remove the convoy tab.

## T1 — Colonist Thieves 0.3.0: caravans and birds on the Hideout's board (other repo)

**Intent.**
- The Hideout sees caravans and birds passing, by kind.
- The roll is against the caravan's escort. Birds are harder to take and give at most one stack.
- Robbing an ally is offered but marked, and a seen theft is betrayal (CaW decides that in `offend`).
- Everything degrades cleanly with an older CaW.

- **Repo:** `D:/Claude/thieves-030/repo` (main 67f8050 = 0.2.1). Its static checks:
  `bash D:/Claude/thieves-030/check-all.sh`.
- **id:** `t1-thieves-caravans`
- **WarBridge methods it calls, exactly:**
  - existing, unchanged: `hasWarRoom(IColony)`, `walls(IColony)`, `isOnCampaign(ICitizenData)`,
    `standing(IColony, int)`, `offend(IColony, int, int, String)`, `atWar(IColony, int)`,
    `convoysNear(ServerLevel, BlockPos, int)`, `convoyCargo(ServerLevel, long)`,
    `convoyEscort(ServerLevel, long)`, `robConvoy(ServerLevel, long, int)`;
  - new, each looked up on its own, optional, cached like the convoy four:
    `travellersNear(ServerLevel, BlockPos, int)` (9-field rows), `travellerKind(ServerLevel, long)`,
    `allied(IColony, int)`.

  With CaW 0.3.0 the new three are missing. The board then uses `convoysNear` with kind "convoy",
  exactly as 0.2.1. With 0.4.0 and the new methods hidden by the test hook, caravans still show
  through `convoysNear`, named "a convoy".
- **Files:**
  - `src/me/lovkar/thieves/compat/War.java`: `TRAVELLER_NAMES`/`TYPES` lookups; `travellers()`;
    `travellersNear` (falls back to `convoysNear` rows + kind 0); `travellerKind`; `allied`; the
    existing `convoyBridgeForTests` also clears the new lookups.
  - `src/me/lovkar/thieves/target/Convoys.java`:
    - `offered` uses `travellersNear`; it skips own and own-bound as today;
    - it hides birds when `!allowBirdTheft`, and allies' caravans when `!offerAlliesCaravans`;
    - names: "a caravan from Oakford to Millbrook", "a pigeon from ...", "an eagle from ...";
    - `Seen` gains `kind` and `ally`.
  - `src/me/lovkar/thieves/target/Target.java`: `carrier` string, saved; absent in 0.2.1 saves → "convoy".
  - `src/me/lovkar/thieves/assess/Profiles.java`: vigilance by kind:
    - convoy and caravan: `min(100, guards × convoyEscortWeight + heat)`, as today;
    - pigeon: `pigeonWatch` (45);
    - eagle: `eagleWatch` (70).
  - `src/me/lovkar/thieves/job/Interception.java`: `stacksFor` is capped at 1 for birds.
  - `src/me/lovkar/thieves/ai/EntityAIWorkThief.java`: the report line "this was your ally's
    caravan" when `War.allied` was true at the start; offend is unchanged (CaW applies betrayal).
  - `src/me/lovkar/thieves/colony/SightingsModule.java` + `SightingsModuleView.java`: a kind column
    and an ally mark. Writer and reader change together (`check_packets`).
  - `src/me/lovkar/thieves/ThievesCommands.java`: `/thieves convoy` lists kind and ally.
  - `src/me/lovkar/thieves/ThievesConfig.java`: `allowBirdTheft` true; `pigeonWatch` 45 [0..100];
    `eagleWatch` 70 [0..100]; `offerAlliesCaravans` true.
  - lang; `resources/META-INF/neoforge.mods.toml` version `0.3.0` (the `colonies_at_war` dependency
    stays optional); `docs/CHANGELOG-0.3.0.md`; `README.md` (Convoys → "Convoys and caravans").
  - `tools/caravangate/` (probe).
- **Rig probe `tools/caravangate`.** Built against the CaW jar. Colonies: Oakford, then Millbrook 800
  east, then Ashgrove beside the road with a Hideout level 3 and a thief. Oakford sends a caravan with
  2 guards, a pigeon and an eagle to Millbrook. Ashgrove's Hideout is placed so all three are in range
  at a quarter of the trip. Checks:
  1. `Convoys.offered` lists three entries with kinds caravan, pigeon and eagle, and the right names.
  2. With `allowBirdTheft=false`, only the caravan is listed.
  3. Vigilance: caravan = 2×8 + heat; pigeon 45; eagle 70.
  4. A forced CLEAN on the pigeon gives ≤ 1 stack and ≤ half of it. A CLEAN on the caravan gives
     ≤ half overall.
  5. Ashgrove allied to Oakford (CaW API):
     - the caravan is listed with the ally mark;
     - with `offerAlliesCaravans=false`, it is not listed;
     - a forced CAUGHT on it calls `offend`, and CaW reports the pair no longer allied (`allied`
       false) and Millbrook's standing to Ashgrove lower.
  6. `War.convoyBridgeForTests(<a class with only the ten 0.3.0 methods>)`: the board still lists the
     caravan, kind "convoy", via `convoysNear`.
  7. A 0.2.1-shaped board/ledger target with no `carrier` key reads back as "convoy".
  8. Save → read back the Hideout's sightings with kinds.
- **`tools/check_*.py`** in the Thieves repo: `check_packets` (Sightings pair), `check_lang`,
  `check_views`, `check_intel`.
- **Done when:**
  - `powershell -NoProfile -ExecutionPolicy Bypass -File "D:/Claude/addon-rig-caw040/build-addon.ps1" -Repo "D:/Claude/thieves-030/repo" -Probe caravangate -ExtraCp "D:/Claude/thieves-030/caw-jar/colonies_at_war-0.4.0.jar"`
    builds;
  - `bash D:/Claude/thieves-030/check-all.sh` passes;
  - `powershell -NoProfile -ExecutionPolicy Bypass -File "D:/Claude/addon-rig-caw040/run-rig.ps1" -Name caravangate -Jars "D:/Claude/thieves-030/repo/colonist_thieves-0.3.0.jar,D:/Claude/thieves-030/caw-jar/colonies_at_war-0.4.0.jar,D:/Claude/addon-rig-caw040/probes/caravangate.jar" -ErrorMatch "(?i)colonies_at_war|colonist_thieves|me\.lovkar|caravangate"`
    exits 0;
  - `convoygate` (rebuilt with `-Probe convoygate -ExtraCp` the same jar) still passes against CaW
    0.4.0.
- **Out of scope:**
  - Thieves robbing kingdoms' convoys;
  - new thief jobs;
  - any change to `offend`'s meaning on the Thieves side;
  - Thieves 0.2.1 users (they see caravans by design, birds never).
- **Builder:** Sonnet. No Opus reason: reflection additions on the existing optional-lookup pattern
  and a small change to the roll.
- **Rigor:** normal. **Weight:** normal.
- **dependsOn:** `c5-birds` (birds in the bridge, for its probe).
