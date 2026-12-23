package io.github.iixtapout.rebuildrome.military.tactics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Where every man of a formation stands, relative to the anchor (middle of the front rank) and the facing.
 * {@code right}/{@code forward} are blocks; ranks behind the first have negative {@code forward}. Pure (unit-tested).
 */
public final class FormationLayout {
    private FormationLayout() {}

    public record Slot(double right, double forward, int rank, int file, Stance stance) {}

    /** What a man can do in the block; the order in which front places are given away. */
    public enum Kind { OFFICER, SHIELD_SPEAR, SHIELD, PIKE, SPEAR, OTHER }

    /** A soldier with his position, for {@link #assign}. */
    public record Man(double x, double z, Kind kind) {}

    /** Files (men per rank) the block wants for {@code n} men. */
    public static int preferredFiles(Tactic t, int n) {
        if (n <= 0) return 0;
        return switch (t) {
            case TESTUDO -> Math.max(3, (int) Math.ceil(Math.sqrt(n)));
            case SHIELDWALL -> (int) Math.ceil(n / (double) (n < 6 ? 1 : n <= 20 ? 2 : 3));
            case PHALANX -> (int) Math.ceil(n / (double) (n < 9 ? 2 : n < 20 ? 3 : n < 40 ? 4 : 5));
            case WEDGE -> (int) Math.ceil((Math.sqrt(8 * n + 1) - 1) / 2);     // 1, 2, 3, 4 …
            case LOOSE -> n;
        };
    }

    static double fileSpacing(Tactic t) {
        return t == Tactic.PHALANX || t == Tactic.WEDGE ? 0.95 : t == Tactic.TESTUDO ? 0.82 : 0.85;
    }

    static double rankSpacing(Tactic t) {
        return t == Tactic.TESTUDO || t == Tactic.WEDGE ? 0.95 : 1.1;
    }

    /** Width of the block in blocks. */
    public static double width(Tactic t, int files) {
        return files * fileSpacing(t);
    }

    public static List<Slot> layout(Tactic t, int n) {
        return layout(t, n, preferredFiles(t, n));
    }

    /** As above but at most {@code maxFiles} wide (narrow gates and bridges); men who do not fit form more ranks. */
    public static List<Slot> layout(Tactic t, int n, int maxFiles) {
        List<Slot> out = new ArrayList<>(n);
        if (n <= 0 || t == Tactic.LOOSE) return out;
        int files = Math.max(1, Math.min(preferredFiles(t, n), maxFiles));
        if (t == Tactic.WEDGE) return wedge(n, files);
        int ranks = (int) Math.ceil(n / (double) files);
        double fs = fileSpacing(t), rs = rankSpacing(t);
        for (int r = 0, left = n; r < ranks; r++) {
            int inRank = Math.min(files, left);
            left -= inRank;
            for (int f = 0; f < inRank; f++) {
                double right = (f - (inRank - 1) / 2.0) * fs;
                out.add(new Slot(right, -r * rs, r, f, stance(t, r, f, inRank, files)));
            }
        }
        return out;
    }

    /** One man in front, one more in every rank behind him; the outer men hold their shields to the enemy. */
    private static List<Slot> wedge(int n, int files) {
        List<Slot> out = new ArrayList<>(n);
        double fs = fileSpacing(Tactic.WEDGE), rs = rankSpacing(Tactic.WEDGE);
        for (int r = 0; out.size() < n; r++) {
            int inRank = Math.min(Math.min(r + 1, files), n - out.size());
            for (int f = 0; f < inRank; f++)
                out.add(new Slot((f - (inRank - 1) / 2.0) * fs, -r * rs, r, f, f == 0 || f == inRank - 1 ? Stance.SHIELD_FRONT : Stance.CARRIED));
        }
        return out;
    }

    /** The same places with the room that horses need. */
    public static List<Slot> mounted(List<Slot> slots) {
        return slots.stream().map(s -> new Slot(s.right() * 2.5, s.forward() * 2.8, s.rank(), s.file(), Stance.LANCE_UP)).toList();
    }

    private static Stance stance(Tactic t, int rank, int file, int inRank, int files) {
        return switch (t) {
            case SHIELDWALL -> rank == 0 ? Stance.SHIELD_FRONT : Stance.SHIELD_HIGH;
            case PHALANX -> switch (rank) {
                case 0 -> Stance.SPEAR_LOW;
                case 1 -> Stance.SPEAR_MID;
                case 2 -> Stance.SPEAR_HIGH;
                default -> Stance.SPEAR_UP;
            };
            case TESTUDO -> {
                if (rank == 0) yield Stance.SHIELD_FRONT;
                if (inRank == files && files >= 3) {                       // only full ranks have closed flanks
                    if (file == 0) yield Stance.SHIELD_LEFT;
                    if (file == inRank - 1) yield Stance.SHIELD_RIGHT;
                }
                yield Stance.SHIELD_ROOF;
            }
            case WEDGE -> Stance.SHIELD_FRONT;
            case LOOSE -> Stance.NONE;
        };
    }

    /**
     * Gives every man a slot: {@code result[i]} is the slot index of man i. Front ranks go to the best suited men, and
     * among those to the nearest, so nobody crosses the whole block. A phalanx wants shields in front and the long
     * pikes behind them; men without a shield end up in the middle.
     */
    public static int[] assign(Tactic t, List<Slot> slots, List<Man> men, double anchorX, double anchorZ, double yaw) {
        int[] result = new int[men.size()];
        java.util.Arrays.fill(result, -1);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) order.add(i);
        // front rank first (tortoise: all outer places first), in a rank from the middle outwards
        order.sort(Comparator.<Integer>comparingInt(i -> t == Tactic.TESTUDO && slots.get(i).stance() == Stance.SHIELD_ROOF ? 1 : 0).thenComparingInt(i -> slots.get(i).rank()).thenComparingDouble(i -> Math.abs(slots.get(i).right())));
        // the officer stands at the right end of the front rank – and at the point of a wedge
        int corner = -1;
        for (int i = 0; i < slots.size(); i++)
            if (slots.get(i).rank() == 0 && (corner < 0 || slots.get(i).right() > slots.get(corner).right())) corner = i;
        for (int m = 0; m < men.size() && corner >= 0; m++)
            if (men.get(m).kind() == Kind.OFFICER) { result[m] = corner; order.remove((Integer) corner); break; }
        // men without shield or spear (the eagle bearer): in the middle of the block
        int middle = Math.max(1, slots.stream().mapToInt(Slot::rank).max().orElse(0) / 2);
        for (int m = 0; m < men.size(); m++) {
            if (men.get(m).kind() != Kind.OTHER || result[m] >= 0) continue;
            int best = -1;
            for (int s : order)
                if (slots.get(s).rank() >= 1 && (best < 0 || rankFile(slots.get(s), middle) < rankFile(slots.get(best), middle))) best = s;
            if (best < 0) continue;
            result[m] = best;
            order.remove((Integer) best);
        }
        for (int s : order) {
            double[] p = world(slots.get(s), anchorX, anchorZ, yaw);
            int best = -1;
            double bestScore = Double.MAX_VALUE;
            for (int m = 0; m < men.size(); m++) {
                if (result[m] >= 0) continue;
                Man man = men.get(m);
                double score = Math.hypot(man.x() - p[0], man.z() - p[1]) + 1000.0 * suitability(t, man.kind(), slots.get(s).rank());
                if (score < bestScore) { bestScore = score; best = m; }
            }
            if (best >= 0) result[best] = s;
        }
        return result;
    }

    private static double rankFile(Slot s, int middle) {
        return Math.abs(s.rank() - middle) * 100 + Math.abs(s.right());
    }

    /** 0 = belongs here, higher = rather not. */
    private static int suitability(Tactic t, Kind k, int rank) {
        if (t == Tactic.PHALANX) return switch (k) {
            case OFFICER, SHIELD_SPEAR -> rank == 0 ? 0 : 1;
            case PIKE -> rank == 0 ? 1 : 0;
            case SPEAR -> 2;
            case SHIELD -> 3;
            case OTHER -> 4;
        };
        return switch (k) {
            case OFFICER, SHIELD, SHIELD_SPEAR -> 0;
            case SPEAR, PIKE -> 1;
            case OTHER -> 2;
        };
    }

    /** World position {x, z} of a slot. Yaw as in Minecraft: 0 = south (+z), 90 = west (−x). */
    public static double[] world(Slot s, double anchorX, double anchorZ, double yaw) {
        double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
        return new double[]{anchorX - sin * s.forward() - cos * s.right(), anchorZ + cos * s.forward() - sin * s.right()};
    }
}
