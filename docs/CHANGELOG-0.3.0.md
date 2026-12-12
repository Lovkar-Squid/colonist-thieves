# Colonist Thieves 0.3.0 (12 Dec 2026)

Made for Colonies at War 0.4.1. Its 0.4.0, which put the caravans and birds on the road, was not released on its own, so where this page says 0.4.0, 0.4.1 is meant too.

## Robbing caravans and birds on the road

Colonies at War 0.4.0 puts caravans and two messenger birds on the road beside the War Room's
convoys. The Hideout now sees all of them, by what they are, and a thief can go and meet any of them.
The same rules as 0.2.0 hold: he goes when it passes, not after dark, and the road may be empty when
he gets there.

**A caravan is on the list like a convoy, and named like one.** *A caravan from Oakford to
Millbrook.* Its second line says what it is and how many ride with it, *caravan, 2 guards - 140m NE*.
It is rolled exactly as a convoy is, with the escort as the whole of the defence: each guard makes it
harder, a clean job takes part of the cargo and costs nothing, seen costs the sending colony some
standing, caught costs more, and it never loses more than half of what it set out with. A War Room's
convoy reads *convoy* in the same place. As before, a Hideout is never offered its own colony's
traffic, nor anything on its way to its own colony.

**Birds can be snared, but not for much.** A pigeon and an eagle have no escort to count, so each is
read as a flat watch instead: `pigeonWatch` (45) and `eagleWatch` (70), plus whatever heat there is on
that flight. A bird gives up one stack at most, however the night went, and the war mod still stops
at half of what it carries. *A pigeon from Oakford to Millbrook*, *an eagle from Oakford to
Millbrook*. If the server would rather keep its messengers safe, `allowBirdTheft = false` takes
them off the list and leaves caravans and convoys as they were.

**Short ids.** A caravan or a bird is shown by a short id, `c10`, instead of a thirteen-digit number.
Every command that takes an id takes `c10`, `C10`, `#c10`, a War Room convoy's plain number, and the
old long number, and tab completion offers the ones on the road. `/thieves convoy` says what it lists,
in the words the window uses: `c10  a caravan from Oakford to Millbrook - 2 guards, 107m NE, 3
stacks`.

## Allies, and betrayal

**An ally's traffic is offered, and marked.** An ally's convoy, caravan or bird is on the list with a
line in red under it, *your ally - betrayal if seen*, and the line stays on the board once it is
pinned. Press Send and the answer says it plainly: *is your ally's. It is on the board, but a thief
who is seen robbing it betrays the alliance, and the alliance ends on the spot. Drop it from the
board to call him off.*

**Seen and caught are both betrayal.** That is the war mod's rule, and not ours. A thief who gets
away clean costs nothing, as ever. A thief who is seen has taken something, and a thief who is caught
has taken nothing; either way the alliance is over at once, and every colony that saw it thinks less
of yours. The two differ only in what is said afterwards: the reason sent to Colonies at War is
*caravan*, *pigeon*, *eagle* or *convoy* for a thief who got away with goods, and *caravan-caught* and
so on for one who was held, so that neither colony is told that goods were taken when he took
nothing. 0.4.0 words its letters from the reason, and an older war mod prints it as it is.

The log keeps the mark: *was caught, 0 items - your ally's*. A server that does not want its players
tempted can set `offerAlliesCaravans = false`, and an ally's convoys, caravans and birds are never
offered at all.

## The Hideout's windows and log

**The Somewhere to rob window keeps up with the road.** The hut now watches the road every second and
sends its list again when something appears, goes, or changes hands, and every ten seconds while
anything is on it so the distances keep up. Before this the list was sent only when something on the
board changed, and a convoy leaving or arriving changed nothing, so a caravan that set out after you
last pinned or looked around was in `/thieves convoy` and missing from the window. Whatever the
command lists, the window lists too.

**Long names fit.** Nothing in the three windows runs past its edge any more. On the list and the
board a name two colonies long is drawn smaller, down to a size that can still be read, and cut short
with dots after that. In the log a long name wraps onto a second line instead.

**The log reads in one line style.** The night and its result used to be drawn at two sizes, and each
row shrank on its own when its name was long, so a list mixed three. Every row now has the same small
size for both lines, the result sits right under the night, and the pair is centred in the row; a
one-line night no longer has its result drawn over it.

**Nothing hides under the tab strip.** The tabs on the left of the windows covered the first pixels
of the paper, and cut the first letter off *On the books* and *Marks waiting*. Every pane of the
board, the log and the list now starts clear of the strip, and still ends inside the paper.

**The log's header no longer goes down.** *20 nights, 601 items, caught 3 times* counts everything
the Hideout has ever written down, not just the twenty nights still listed, so a good haul can only
raise it. An old save starts the totals from the nights it has. Counts read as English now: *1 night,
1 item*, never *night(s)*, in the windows, the chat and the log.

**The log names what it was.** A night on a caravan reads *(caravan)*, a pigeon *(pigeon)*, an eagle
*(eagle)*, in `/thieves log` and in the log's own record; only a War Room's convoy says *convoy*. An
old night keeps what it was written as.

**You hear when your thief is caught.** The Hideout colony's managers get one line in chat, *Edric was
caught robbing a caravan from Oakford to Millbrook.* (*...snaring a pigeon...* for a bird), as the
victim has always been told. The colony that sent the caravan hears of a thief who was seen or caught,
and only then.

## Settings

Four new server settings, all with Colonies at War 0.4.0: `allowBirdTheft` (on), `pigeonWatch` (45),
`eagleWatch` (70) and `offerAlliesCaravans` (on). `convoyRange` (160), `convoyEscortWeight` (8) and
`allowConvoyTheft` (on) cover caravans too. The README has the whole table.

## Older versions

A job on the board from 0.2.1 has no kind of its own and reads as a convoy, which is what it was; a
log from 0.2.1 has no allies in it. With Colonies at War 0.3.0 the Hideout sees convoys and nothing
else, as before. With 0.4.0's war mod and none of the three new bridge calls, caravans still show, as
plain convoys, and nobody is anybody's ally.

Checked on the headless test server (`tools/caravangate`, with Colonies at War 0.4.0): a caravan
with two guards, a pigeon and an eagle, sent from Oakford's Caravan Post, pass Ashgrove's Hideout and
are listed, each by its own name; with `allowBirdTheft` off only the caravan is; the watches read 16,
45 and 70; a clean job on the pigeon takes one stack and no more than half; Ashgrove ally to Oakford
sees the red line on all three, loses it when `offerAlliesCaravans` is off, and a forced catch ends
the alliance, drops Millbrook's standing with Ashgrove, and writes *your ally's* in the log.
`tools/convoygate` still passes against Colonies at War 0.4.0.
