package io.github.iixtapout.rebuildrome.military.tactics;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FormationLayoutTest {
    private static final List<Tactic> BLOCKS = List.of(Tactic.SHIELDWALL, Tactic.TESTUDO, Tactic.PHALANX, Tactic.WEDGE);

    @Test
    void everyManHasHisOwnPlaceWithRoomForHisShoulders() {
        for (Tactic t : BLOCKS) for (int n = 1; n <= 80; n++) {
            var slots = FormationLayout.layout(t, n);
            assertEquals(n, slots.size(), t + " " + n);
            for (int i = 0; i < n; i++) for (int k = i + 1; k < n; k++) {
                double d = Math.hypot(slots.get(i).right() - slots.get(k).right(), slots.get(i).forward() - slots.get(k).forward());
                assertTrue(d >= 0.8, t + " " + n + ": men " + i + "/" + k + " only " + d + " apart");   // soldiers are 0.6 wide
            }
        }
    }

    @Test
    void testudoIsClosedInFrontAtTheSidesAndAbove() {
        var slots = FormationLayout.layout(Tactic.TESTUDO, 16);          // 4 × 4
        assertEquals(4, slots.stream().filter(s -> s.stance() == Stance.SHIELD_FRONT).count());
        assertEquals(3, slots.stream().filter(s -> s.stance() == Stance.SHIELD_LEFT).count());
        assertEquals(3, slots.stream().filter(s -> s.stance() == Stance.SHIELD_RIGHT).count());
        assertEquals(6, slots.stream().filter(s -> s.stance() == Stance.SHIELD_ROOF).count());
        assertTrue(slots.stream().filter(s -> s.stance() == Stance.SHIELD_LEFT).allMatch(s -> s.right() < 0));
        assertTrue(slots.stream().filter(s -> s.stance() == Stance.SHIELD_RIGHT).allMatch(s -> s.right() > 0));
    }

    @Test
    void narrowGateMakesTheBlockDeeperNotSmaller() {
        var slots = FormationLayout.layout(Tactic.PHALANX, 18, 3);
        assertEquals(18, slots.size());
        assertEquals(5, slots.stream().mapToInt(FormationLayout.Slot::rank).max().orElseThrow());
        assertTrue(slots.stream().allMatch(s -> Math.abs(s.right()) <= 1.0));
    }

    @Test
    void facingFollowsMinecraftYaw() {
        var front = new FormationLayout.Slot(1, 2, 0, 0, Stance.SHIELD_FRONT);
        assertArrayEquals(new double[]{-1, 2}, FormationLayout.world(front, 0, 0, 0), 1e-9);      // south: right hand is west
        assertArrayEquals(new double[]{-2, -1}, FormationLayout.world(front, 0, 0, 90), 1e-9);    // west: right hand is north
    }

    @Test
    void phalanxPutsShieldsInFrontAndPikesBehind() {
        var men = new ArrayList<FormationLayout.Man>();
        var rnd = new Random(3);
        for (int i = 0; i < 12; i++) men.add(new FormationLayout.Man(rnd.nextDouble() * 20, rnd.nextDouble() * 20,
                i % 3 == 0 ? FormationLayout.Kind.SHIELD_SPEAR : FormationLayout.Kind.PIKE));
        var slots = FormationLayout.layout(Tactic.PHALANX, 12);
        int[] a = FormationLayout.assign(Tactic.PHALANX, slots, men, 10, 10, 30);
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < 12; i++) {
            assertTrue(used.add(a[i]) && a[i] >= 0, "slot given twice or not at all");
            if (men.get(i).kind() == FormationLayout.Kind.SHIELD_SPEAR) assertEquals(0, slots.get(a[i]).rank());
        }
    }

    @Test
    void officerRightCornerStandardInTheMiddle() {
        var men = new ArrayList<FormationLayout.Man>();
        for (int i = 0; i < 9; i++) men.add(new FormationLayout.Man(i, 0, i == 4 ? FormationLayout.Kind.OFFICER
                : i == 7 ? FormationLayout.Kind.OTHER : FormationLayout.Kind.SHIELD));
        var slots = FormationLayout.layout(Tactic.TESTUDO, 9);
        int[] a = FormationLayout.assign(Tactic.TESTUDO, slots, men, 0, 0, 0);
        assertEquals(0, slots.get(a[4]).rank());
        assertEquals(slots.stream().mapToDouble(FormationLayout.Slot::right).max().orElseThrow(), slots.get(a[4]).right());
        assertEquals(1, slots.get(a[7]).rank());
        assertEquals(0, slots.get(a[7]).right(), 1e-9);
    }
}
