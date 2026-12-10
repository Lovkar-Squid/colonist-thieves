# Colonist Thieves 0.3.0 (10 Dec 2026)

Colonies at War 0.4.0 puts caravans and two messenger birds on the road. The Hideout now sees
them, by what they are, and a thief can go and meet any of them.

**A caravan is on the board like a convoy, and named like one.** *A caravan from Oakford to
Millbrook.* Its second line says what it is and how many ride with it, *caravan, 2 guards - 140m NE*,
and it is rolled exactly as a convoy is: each guard makes it harder, a clean job takes part of the
cargo and costs nothing, seen costs the sender some standing, caught costs more, and it never
loses more than half of what it set out with. A War Room's convoy reads *convoy* in the same place.

**Birds can be snared, but not for much.** A pigeon and an eagle have no escort to count, so each is
read as a flat watch instead: `pigeonWatch` (45) and `eagleWatch` (70), plus whatever heat there is on
that flight. A bird gives up one stack at most, however the night went, and the war mod still stops
at half of what it carries. *A pigeon from Oakford to Millbrook*, *an eagle from Oakford to
Millbrook*. If the server would rather keep its messengers safe, `allowBirdTheft = false` takes
them off the list and leaves caravans and convoys as they were.

**An ally's caravan is offered, and marked.** A line in red under it, *your ally - betrayal if
seen*, on the Hideout's list and again on the board once it is pinned. Press Send and the answer
says it plainly: *is your ally's. It is on the board, but a thief who is seen robbing it betrays the
alliance, and the alliance ends on the spot. Drop it from the board to call him off.* That is the
war mod's rule and not ours: a thief who gets away clean costs nothing, as ever; a thief who is
seen or caught is a betrayal, the alliance is over at once, and every colony that saw it thinks
less of yours. The log keeps the mark: *was caught, 0 item(s) - your ally's*. A server that does
not want its players tempted can set `offerAlliesCaravans = false`, and an ally's convoys, caravans
and birds are never offered at all.

**Long names fit.** Nothing in the Hideout's three windows runs past its edge any more. A name two
colonies long is drawn smaller, down to a size that can still be read, and cut short with dots
after that; the board, the log and the list all do it.

**`/thieves convoy` says what it lists.** Each row now carries what it is and whether it is an
ally's: `a caravan from Oakford to Millbrook - caravan, 140 blocks, 2 guard(s), 3 stack(s)`.

**Old saves and old war mods are fine.** A job on the board from 0.2.1 has no kind of its own and
reads as a convoy, which is what it was; a log from 0.2.1 has no allies in it. With Colonies at War
0.3.0 the Hideout sees convoys and nothing else, as before. With 0.4.0's war mod and none of the
three new bridge calls, caravans still show, as plain convoys, and nobody is anybody's ally.

Checked on the headless test server (`tools/caravangate`, with Colonies at War 0.4.0): a caravan
with two guards, a pigeon and an eagle, sent from Oakford's Caravan Post, pass Ashgrove's Hideout and are listed, each by its own name;
with `allowBirdTheft` off only the caravan is; the watches read 16, 45 and 70; a clean job on the pigeon
takes one stack and no more than half; Ashgrove ally to Oakford sees the red line on all three,
loses it when `offerAlliesCaravans` is off, and a forced catch ends the alliance, drops Millbrook's
standing with Ashgrove, and writes *your ally's* in the log. `tools/convoygate` still passes
against Colonies at War 0.4.0.
