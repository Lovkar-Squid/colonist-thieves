package me.lovkar.thieves.target;

/**
 * What a {@link TargetKind#CONVOY convoy} target actually is, as the war mod tells it apart.
 *
 * <p>Colonies at War 0.4.0 puts four things on the road: a War Room's convoy, a Caravan Post's
 * caravan, and the two messenger birds. To a thief they are all "goods on a road", and they share
 * one kind and one way of being found; what differs is how hard each is to rob. A caravan is read
 * by its escort, exactly as a convoy is. A bird has no escort at all, only the odds of being
 * snared: the pigeon is easier than the eagle, and neither gives up more than one stack.</p>
 *
 * <p>The ids are what a save keeps; {@link #byId} reads anything it does not know, and any save
 * from before caravans, as the plain {@link #CONVOY} it always was.</p>
 */
public enum Carrier {
    /** A War Room's convoy, and what any war mod from before caravans lists. */
    CONVOY("convoy", "a convoy", 0, false),
    /** A caravan from a Caravan Post: a carter, a pack llama and an escort. */
    CARAVAN("caravan", "a caravan", 1, false),
    /** A pigeon from a post's loft: a few stacks, no guard, easy to snare. */
    PIGEON("pigeon", "a pigeon", 2, true),
    /** An eagle from a post's loft: more, faster, and hard to take. */
    EAGLE("eagle", "an eagle", 3, true);

    private final String id;
    private final String article;
    private final int row;
    private final boolean bird;

    Carrier(final String id, final String article, final int row, final boolean bird) {
        this.id = id;
        this.article = article;
        this.row = row;
        this.bird = bird;
    }

    /** What a save and the wire keep. */
    public String id() {
        return id;
    }

    /** "a caravan", "an eagle": how a place on the board is named. */
    public String article() {
        return article;
    }

    /** The war mod's ninth field of a traveller row: 0 convoy, 1 caravan, 2 pigeon, 3 eagle. */
    public int row() {
        return row;
    }

    /** True for a pigeon or an eagle: no escort, and never more than one stack. */
    public boolean bird() {
        return bird;
    }

    /** The carrier with this id; anything unknown, empty or missing is a plain convoy. */
    public static Carrier byId(final String id) {
        for (final Carrier c : values()) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return CONVOY;
    }

    /** The carrier the war mod's ninth field names; anything else is a plain convoy. */
    public static Carrier byRow(final long field) {
        for (final Carrier c : values()) {
            if (c.row == field) {
                return c;
            }
        }
        return CONVOY;
    }
}
