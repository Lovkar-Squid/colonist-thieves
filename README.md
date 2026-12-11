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
raid on your own colony the following night. The managers of your own colony are told in chat too.

## What a Hideout can rob

- **Places:** a barbarian camp, a village, a temple or other hoard, a Waking World kingdom and, only
  if the server allows it, another player's colony. Use a Mark on it and hand the Mark in at the
  Hideout. The Hideout's *Somewhere to rob* window can also send a thief at what it has heard of.
- **Things on the road, with Colonies at War:** a **convoy** from a War Room, a **caravan** from a
  Caravan Post, and the **pigeons** and **eagles** that fly between Caravan Posts. These are not found
  by walking there: the Hideout lists whatever passes within reach, and you press Send. See below.

A Hideout is never offered its own colony's traffic, nor anything on its way to its own colony.

## Settings

These are server settings. They are in the world's `serverconfig/colonist_thieves-server.toml`, under
`[thieves]`, and are best changed with the server stopped. The ones marked "war mod" only do anything
with Colonies at War installed.

| Key | Default | Range | What it does |
| --- | --- | --- | --- |
| `allowPlayerColonyTheft` | off | on / off | Allows Marks on colonies owned by other players. Off, because on a shared server it turns the mod from flavour into PvP, and that has to be a decision, not a surprise. |
| `maxStacksFromPlayerColony` | 3 | 1 - 27 | The most item stacks one job can take out of another player's warehouse. |
| `retaliation` | on | on / off | A thief who is caught brings a raid down on his own colony the following night. |
| `tellTheVictim` | on | on / off | Tells the robbed colony's owner when a thief was seen or caught. A clean job is never announced. |
| `convoyRange` | 160 | 16 - 2000 | War mod: how far, in blocks, a level 1 Hideout watches the road. Each level above the first adds a quarter of this again, so a level 5 Hideout at the default watches 320 blocks. |
| `convoyEscortWeight` | 8 | 0 - 100 | War mod: what each guard riding with a convoy or caravan adds to what a thief has to beat. |
| `allowConvoyTheft` | on | on / off | War mod: lets a Hideout send a thief at another colony's convoy or caravan. It is a switch of its own, not `allowPlayerColonyTheft`, because a convoy always belongs to another colony. Off, and no convoy on the server is offered. |
| `allowBirdTheft` | on | on / off | War mod 0.4.0: lets a Hideout send a thief at a pigeon or an eagle in flight. Off, and birds are never offered; caravans and convoys stay as they were. |
| `pigeonWatch` | 45 | 0 - 100 | War mod 0.4.0: what a thief has to beat to snare a pigeon, before the heat on that flight is added. A bird has no escort to count, so this stands in for one. |
| `eagleWatch` | 70 | 0 - 100 | War mod 0.4.0: the same for an eagle, which is much harder to take than a pigeon. |
| `offerAlliesCaravans` | on | on / off | War mod 0.4.0: offers an ally's convoys, caravans and birds, marked *your ally*. Off, and an ally's traffic is never offered at all. |

## Commands

All `/thieves` commands need operator rights (permission level 2). Most of them work on the colony
you are standing in, which must have a Hideout.

| Command | What it does |
| --- | --- |
| `/thieves here`, `/thieves at <x> <z>` | Print what the mod thinks of a place: its garrison, its walls, its wealth, what a thief has to roll against and what an army would. |
| `/thieves pin <x> <z> [kind]` | Pin the place there to the Hideout's board, as a Mark would. Give a kind to force one where nothing is recognised. |
| `/thieves send <rob\|scout\|sabotage> <x> <z> [kind]` | The same, with the job named. |
| `/thieves convoy` | List what your Hideout can see on the road - convoys, caravans and birds, nearest first - each with its id, what it is, its guards, its distance and heading, and how many stacks it carries. An ally's ends with a warning. |
| `/thieves convoy <id>` | Send a thief at one, the same as pressing Send. |
| `/thieves log` | The Hideout's last twenty nights, newest first. |
| `/thieves intel`, `/thieves stats` | What the colony has learned by scouting; the Hideout's statistics. |
| `/thieves mode <auto\|manual>`, `/thieves caution <bold\|careful\|quiet>` | Whether the thief finds his own work, and how careful he is about hopeless jobs. |
| `/thieves forget` | Forget the measured wall scores, so that they are measured again. |

The road is listed with short ids. A War Room's convoy is shown by its plain number, `7`. A caravan or a
bird is shown as `c` and its own count, `c10`, instead of a thirteen-digit number. Wherever an id is
wanted you can type `c10`, `C10`, `#c10`, a convoy's plain number, or the old long number, and Tab
offers the ones on the road. A row of the list looks like this:

    c10  a caravan from Oakford to Millbrook - 2 guards, 107m NE, 3 stacks

## With Colonies at War

The two are built to fit and neither depends on the other. With the war mod installed it owns
standing, it knows exactly how much wall a colony has, and a thief can be sent scouting or
sabotaging ahead of a campaign. Without it the thief keeps his own lighter versions of all of that.

### Convoys and caravans

**Convoys can be robbed on the road.** From Colonies at War 0.3.0, the goods one colony sends
another travel by convoy, and the Hideout's list shows every convoy passing within reach - 160
blocks from a level 1 Hideout and 40 more for every level above that - named for where it is
going: *a convoy from Ironhold to Oakford*. Send a thief and he goes at once rather than after dark,
because a convoy will not wait for nightfall. If it has arrived or gone on out of reach by the time he
gets to the road, he comes home with nothing and the log says so. If it is there, it is the ordinary
roll with the escort as the whole of the defence: each guard makes it harder, and a convoy with no
escort is the easiest target there is. A clean job takes part of the cargo and costs nothing; seen,
he takes less and the sending colony's standing falls; caught, he takes nothing and it falls further.
However it goes, no convoy ever loses more than half of what it set out with.

**So can caravans.** Colonies at War 0.4.0 sends goods between colonies by caravan from a Caravan
Post, with a carter and an escort. The Hideout lists one the same way - *a caravan from Oakford to
Millbrook*, and under it *caravan, 2 guards* - and it is the same roll, the escort the whole of the
defence.

**And birds.** A Caravan Post's pigeons and eagles fly the same road with no escort at all. A thief
can snare one: a pigeon is read at a watch of 45 and an eagle at 70 (`pigeonWatch`, `eagleWatch`),
plus the heat on that flight, against the ordinary roll, and a bird gives up one stack at most.
`allowBirdTheft` switches it off.

### Allies and betrayal

Robbing an ally's convoy, caravan or bird is not like robbing anybody else, so the Hideout marks it:
*your ally - betrayal if seen*, in red, on the list and on the board, and pressing Send answers with the warning
in plain words. A thief who gets away clean costs nothing, as ever. A thief who is **seen**
or **caught** betrays the alliance: it ends at once, and every colony that saw it thinks less of
yours. (A thief who is seen has taken something; one who is caught has taken nothing, and the war mod
words its news to match.) Drop the job from the board to call him off. The log says *your ally's*
beside the night. `offerAlliesCaravans` decides whether an ally's traffic is offered at all.

With only Colonies at War 0.3.0 the Hideout sees convoys and nothing else, and nobody is anybody's
ally. With a 0.4.0 war mod that lacks the newer calls, caravans still show, as plain convoys.

## The Hideout's windows

The Hideout has three tabs. **The board** shows the thieves on the books and the Marks waiting, with
the heat on each; an ally's mark carries its red line there too. **The log** keeps the last twenty
nights, each with its result and what it was (*caravan*, *pigeon*, *eagle*, *convoy*), under a header
that counts every night, item and catch the Hideout has ever written down. **Somewhere to rob** lists
what the thief has heard of and what is on the road, and keeps up with the road by itself.

## Building

See [BUILDING.md](BUILDING.md). Plain `javac`, no Gradle; the blueprints are generated from Python.

Made by Lovkar & Claude.
