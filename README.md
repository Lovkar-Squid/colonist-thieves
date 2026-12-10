# Colonist Thieves

A MineColonies profession that robs other people's settlements.

Build a **Hideout**, hire a **Thief**, craft a **Mark** and use it on somewhere worth robbing — a
barbarian camp, a village, a temple, a Waking World kingdom, or, if the server allows it, a
neighbour's colony. Hand the mark in at the Hideout and your thief slips out for the night. He
comes home clean, seen, or not at all.

## What it actually does

**Every place is judged by what is really there.** Not a difficulty slider: guards actually hired,
military buildings at the level they actually are, wall that is actually standing, what the
warehouse actually holds, and MineColonies' own raid level as the honest baseline. A camp's
garrison is the barbarians standing in it; a Waking World kingdom answers with its own tier, wall
arcs and catapults, because the kingdom already knows.

**Every item stolen comes out of a datapack loot table.** `colonist_thieves:theft/<kind>`, with
`colonist_thieves:theft/structure/<namespace>/<path>` overriding it for one exact structure. Which
structures are robbable is a tag — `#colonist_thieves:camp`, `#colonist_thieves:village`,
`#colonist_thieves:hoard` — so a modpack can make a new kind of settlement worth robbing without a
line of Java.

**A clean job costs nothing.** Standing with another colony falls only when the thief is *caught or
seen*; a clean night is genuinely free, which makes stealth the whole game. What always rises is
**heat** on the place itself, so no camp can be farmed: it cools eight points a day, and there is
always somewhere else to go.

**Getting caught has consequences.** No loot, a wounded thief, the victim told who it was, and a
raid on your own colony the following night.

## Settings

`allowPlayerColonyTheft` is **off** by default. On a shared server this mod is flavour until
somebody turns that on, and then it is PvP — that has to be a decision, not a surprise.
`maxStacksFromPlayerColony`, `retaliation` and `tellTheVictim` are the other three. With Colonies
at War there are two more: `convoyRange` (160 blocks) is how far a level 1 Hideout watches the road
for convoys, and `convoyEscortWeight` (8) is what each guard riding with a convoy adds to the watch.
`allowConvoyTheft` (on) switches convoy robbing off for the whole server. A Hideout is never offered its
own colony's convoys, nor one on its way to its own colony. Since 0.3.0 and Colonies at War 0.4.0 there
are four more: `allowBirdTheft` (on), `pigeonWatch` (45), `eagleWatch` (70) and `offerAlliesCaravans`
(on); see below.

`/thieves here` and `/thieves at <x> <z>` print what the mod thinks of a place: its garrison, its
walls, its wealth, what a thief has to roll against and what an army would. `/thieves convoy` lists
what your Hideout can see on the road - convoys, caravans and birds, each with what it is, its guards and whether it is an ally's - and `/thieves convoy <id>` sends a thief at one.

## With Colonies at War

The two are built to fit and neither depends on the other. With the war mod installed it owns
standing, it knows exactly how much wall a colony has, and a thief can be sent scouting or
sabotaging ahead of a campaign. Without it the thief keeps his own lighter versions of all of that.

### Convoys and caravans

**Convoys can be robbed on the road.** From Colonies at War 0.3.0, the goods one colony sends
another travel by convoy, and the Hideout's list shows every convoy passing within reach - 160
blocks from a level 1 Hideout, a quarter more for every level above that - named for where it is
going: *a convoy from Ironhold to Oakford*. Your own colony's convoys are never on it. Send a thief
and he goes at once rather than after dark, because a convoy will not wait for nightfall. If it has
arrived or gone on out of reach by the time he gets to the road, he comes home with nothing and the
log says so. If it is there, it is the ordinary roll with the escort as the whole of the defence:
each guard makes it harder, and a convoy with no escort is the easiest target there is. A clean job
takes part of the cargo and costs nothing; seen, he takes less and the sending colony's standing
falls; caught, he takes nothing and it falls further. However it goes, no convoy ever loses more
than half of what it set out with.

**So can caravans.** Colonies at War 0.4.0 sends goods between colonies by caravan from a Caravan
Post, with a carter and an escort. The Hideout lists one the same way - *a caravan from Oakford to
Millbrook*, and under it *caravan, 2 guards* - and it is the same roll, the escort the whole of the defence.

**And birds.** A Caravan Post's pigeons and eagles fly the same road with no escort at all. A thief
can snare one: a pigeon is read at a watch of 45 and an eagle at 70 (`pigeonWatch`, `eagleWatch`),
against the ordinary roll, and a bird gives up one stack at most. `allowBirdTheft` switches it off.

**An ally's traffic is marked.** Robbing a colony's convoy, caravan or bird when it is your ally is
not like robbing anybody else: a thief who gets away clean costs nothing, but a thief who is seen or
caught betrays the alliance. It ends at once, and every colony that saw it thinks less of yours. The
Hideout still offers it - *your ally - betrayal if seen*, in red, on the list and on the board - and
the log says *your ally's* beside the night. `offerAlliesCaravans` (on) decides whether it is offered
at all. With only Colonies at War 0.3.0 the Hideout sees convoys and nothing else.

## Building

See [BUILDING.md](BUILDING.md). Plain `javac`, no Gradle; the blueprints are generated from Python.

Made by Lovkar & Claude.
