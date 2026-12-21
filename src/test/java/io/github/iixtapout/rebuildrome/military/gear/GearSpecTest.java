package io.github.iixtapout.rebuildrome.military.gear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GearSpecTest {
    @Test
    void plainItem() {
        var s = GearSpec.parse("antiquelegacy:gallea");
        assertEquals("antiquelegacy:gallea", s.item());
        assertNull(s.color());
        assertTrue(s.decorations().isEmpty());
    }

    @Test
    void decoratedAndDyed() {
        var s = GearSpec.parse("antiquelegacy:celtic_tunic#3A5F2A+antiquelegacy:fur_cloak_decoration#594A3A+antiquelegacy:bronze_horns_decoration");
        assertEquals("antiquelegacy:celtic_tunic", s.item());
        assertEquals(0x3A5F2A, s.color());
        assertEquals(2, s.decorations().size());
        assertEquals(0x594A3A, s.decorations().get(0).color());
        assertNull(s.decorations().get(1).color());
        assertEquals("antiquelegacy:gallea", GearSpec.baseItem("antiquelegacy:gallea+antiquelegacy:roman_crest_decoration#B01818"));
    }
}
