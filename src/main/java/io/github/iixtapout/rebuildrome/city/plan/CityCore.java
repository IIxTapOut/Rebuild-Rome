package io.github.iixtapout.rebuildrome.city.plan;

import io.github.iixtapout.rebuildrome.settlement.plan.Rect;

import java.util.List;

/**
 * A middle that is laid down beforehand instead of being packed: which great buildings stand beside each other in the first strips of the four
 * quarters (docs/systeme/rom.md). Rome's own lies as it did: the forum between Capitol and Colosseum, the Palatine south of it, the
 * Circus below. Around it the city grows as everywhere.
 *
 * @param radius   how far the city reaches; {@code quarters} = strips from the main street outwards, north-west, north-east, south-west, south-east
 * @param arches   gates of honour over the main streets
 * @param along    width of the promenade on either side of the main street that runs east and west (trees, statues, fountains)
 * @param across   the same for the one that runs north and south
 */
public record CityCore(int radius, List<List<Strip>> quarters, List<Arch> arches, int along, int across) {
    /** Depth away from the main street that runs east and west, without the street behind it. */
    public record Strip(int depth, List<Block> blocks) {}

    /** An insula: its length along the strip, without the street beside it, which is {@code street} wide; a broad one becomes a promenade. */
    public record Block(int length, List<Site> lots, int street) {}

    /** @param side world side the entrance faces (0 north … 3 west); {@code at} = blocks from the corner of the insula at the crossing, −1 = in the middle */
    public record Site(String id, int side, int at) {}

    /** @param leg main street (0 north … 3 west), {@code at} = distance from the crossing */
    public record Arch(String id, int leg, int at) {}

    /** Is this one of its great buildings? */
    public boolean holds(String id) { return sites().anyMatch(s -> s.id.equals(id)); }

    /** Number of its buildings. */
    public int size() { return (int) sites().count(); }

    /** What of it is not among these buildings, each as often as it is missing. */
    public List<String> missing(List<String> there) {
        List<String> left = new java.util.ArrayList<>(there);
        return sites().map(Site::id).filter(id -> !left.remove(id)).toList();
    }

    private java.util.stream.Stream<Site> sites() { return quarters.stream().flatMap(List::stream).flatMap(s -> s.blocks.stream()).flatMap(b -> b.lots.stream()); }

    /** The forum comes first: its quarter. */
    static final int FORUM_QUARTER = 0;

    /** Where a building stands inside its insula. */
    static Rect place(Frame f, int v0, int depth, int u0, int length, CityWish w, Site s) {
        int front = w.front(), deep = w.depth(), b = BlockPacker.SETBACK;
        int local = 0;
        while (f.side(local) != s.side) local++;
        boolean along = local == Frame.V_LOW || local == Frame.V_HIGH;          // the front runs along the strip
        int room = (along ? length : depth) - front, at = s.at < 0 ? room / 2 : s.at;
        return switch (local) {
            case Frame.V_LOW -> f.rect(u0 + at, v0 + b, u0 + at + front - 1, v0 + b + deep - 1);
            case Frame.V_HIGH -> f.rect(u0 + at, v0 + depth - b - deep, u0 + at + front - 1, v0 + depth - b - 1);
            case Frame.U_LOW -> f.rect(u0 + b, v0 + at, u0 + b + deep - 1, v0 + at + front - 1);
            default -> f.rect(u0 + length - b - deep, v0 + at, u0 + length - b - 1, v0 + at + front - 1);
        };
    }
}
