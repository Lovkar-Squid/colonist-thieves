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
less of yours. The log keeps the mark: *was caught, 0 items - your ally's*. A server that does
not want its players tempted can set `offerAlliesCaravans = false`, and an ally's convoys, caravans
and birds are never offered at all.

**Long names fit.** Nothing in the Hideout's three windows runs past its edge any more. A name two
colonies long is drawn smaller, down to a size that can still be read, and cut short with dots
after that; the board, the log and the list all do it.

**`/thieves convoy` says what it lists, and in words a person can type.** Each row is read the way
the Somewhere to rob window reads it: `c10  a caravan from Oakford to Millbrook - 2 guards, 107m NE,
3 stacks`, and an ally's ends with *your ally: if he is seen, it is betrayal*. A caravan or a bird is
shown by a short id, `c10`, instead of a thirteen-digit number, and every command that takes an id
takes `c10`, `C10`, `#c10`, a War Room convoy's plain number, and the old long number. Tab completion
offers the ones on the road.

**The log's header no longer goes down.** *20 nights, 601 items, caught 3 times* counts everything
the Hideout has ever written down, not just the twenty nights still listed, so a good haul can only
raise it. An old save starts the totals from the nights it has. Counts read as English now: *1 night,
1 item*, never *night(s)*, in the windows, the chat and the log.

**The war mod hears what was robbed.** When a thief is seen robbing an ally, the reason sent to
Colonies at War says *caravan*, *pigeon* or *eagle* (or *convoy*) instead of always *convoy*; 0.4.0
words its news from it, and an older war mod prints the word as it is.

**Nothing hides under the tab strip.** The tabs on the left of the Hideout's windows covered the first
pixels of the paper, and cut the first letter off *On the books* and *Marks waiting*. Every pane of
the board, the log and the list now starts clear of the strip, and still ends inside the paper.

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
