package com.jruk8.jmhvalidator.core.script;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Summon shape pins: two or three args, a non-blank loc and mob,
 * balanced appended summon data, bare comma triples, and the equipment
 * key (triple shape, slot enum, chance number, both item shapes).
 */
class TagSummonValidationTest {
    @Test
    void summonArity() {
        assertTrue(TagSummon.opError("summon", null).isPresent());
        assertTrue(TagSummon.opError("summon", "0 100 0").isPresent());
        assertTrue(TagSummon.opError("summon", "a,b,c,d").isPresent());
        assertTrue(TagSummon.opError("summon", "0 100 0,creeper").isEmpty());
        assertTrue(TagSummon.opError("summon", "[0,100,0,world,0,0],creeper").isEmpty());
        assertTrue(TagSummon.opError("summon", "~ ~1 ~,<random-mob>").isEmpty());
        assertTrue(TagSummon.opError("summon", "0 100 0,creeper,Glowing:1b").isEmpty());
    }

    @Test
    void summonMobShape() {
        assertTrue(TagSummon.opError("summon", ",creeper").isPresent());
        assertTrue(TagSummon.opError("summon", "0 100 0,").isPresent());
        assertTrue(TagSummon.opError("summon", "0 100 0,[[name,X]]").isPresent());
        assertTrue(TagSummon.opError("summon", "0 100 0,creeper[[name,X]").isPresent());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,creeper[[name,Boom],[glow,false]]").isEmpty());
    }

    @Test
    void summonEquipmentGolden() {
        assertTrue(TagSummon.opError("summon", "0 100 0,frostbite[[equipment, "
                + "[[head, leather_helmet[color, 9CBDF7], 0.0], "
                + "[mainhand, [ice_ball, 3], 1.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[head, leather_helmet[[color, 9CBDF7],[unbreakable, true]], 0.0]]]]")
                .isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, stick, 1.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[HEAD, stick, 1.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[mainhand, [stick, 2+3], 1.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, []]]").isEmpty());
    }

    @Test
    void summonEquipmentChanceClampStaysSilent() {
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, stick, 5.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, stick, -1.0]]]]").isEmpty());
    }

    @Test
    void summonEquipmentDynamicAbstains() {
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, ?]]").isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, ?, 1.0]]]]").isEmpty());
        assertTrue(TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[?, stick, 1.0]]]]").isEmpty());
    }

    @Test
    void summonEquipmentValueShape() {
        assertEquals("Tag <summon> equipment wants a list of [slot, item, chance] triples.",
                TagSummon.opError("summon", "0 100 0,zombie[[equipment, head]]").orElseThrow());
    }

    @Test
    void summonEquipmentTripleShape() {
        assertEquals("Tag <summon> equipment triples want [slot, item, chance].",
                TagSummon.opError("summon", "0 100 0,zombie[[equipment, [[head, stick]]]]")
                        .orElseThrow());
        assertEquals("Tag <summon> equipment triples want [slot, item, chance].",
                TagSummon.opError("summon",
                        "0 100 0,zombie[[equipment, [[head, stick, 1.0], tail]]]").orElseThrow());
    }

    @Test
    void summonEquipmentSlotEnum() {
        assertEquals("Tag <summon> equipment slot wants head, chest, legs, feet, mainhand, "
                + "or offhand.",
                TagSummon.opError("summon", "0 100 0,zombie[[equipment, [[hat, stick, 1.0]]]]")
                        .orElseThrow());
    }

    @Test
    void summonEquipmentListItems() {
        String want = "Tag <summon> equipment items want a material or [material, qty, ...].";
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, [stick], 1.0]]]]").orElseThrow());
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, [stick, 0], 1.0]]]]").orElseThrow());
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, [stick, abc], 1.0]]]]").orElseThrow());
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, [, 3], 1.0]]]]").orElseThrow());
        assertTrue(TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[mainhand, [stick, 3, native_blob, [color, 9CBDF7]], 1.0]]]]").isEmpty());
        assertEquals(want, TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[mainhand, [stick, 3, [color]], 1.0]]]]").orElseThrow());
    }

    @Test
    void summonEquipmentScalarItems() {
        String want = "Tag <summon> equipment items want a material or [material, qty, ...].";
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[mainhand, '', 1.0]]]]").orElseThrow());
        assertEquals(want, TagSummon.opError("summon",
                "0 100 0,zombie[[equipment, [[head, leather_helmet[color], 0.0]]]]")
                .orElseThrow());
        assertEquals(want, TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[head, leather_helmet[[color, 9CBDF7], stray], 0.0]]]]").orElseThrow());
    }

    @Test
    void summonEquipmentChanceNumber() {
        assertEquals("Tag <summon> equipment chance wants a number.",
                TagSummon.opError("summon",
                        "0 100 0,zombie[[equipment, [[mainhand, stick, lots]]]]").orElseThrow());
    }

    @Test
    void summonEquipmentColorHex() {
        String want = "Tag <summon> equipment color wants [color, hex] with 6 hex chars.";
        assertEquals(want, TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[head, leather_helmet[color, red], 0.0]]]]").orElseThrow());
        assertEquals(want, TagSummon.opError("summon", "0 100 0,zombie[[equipment, "
                + "[[mainhand, [leather_helmet, 1, [color, red]], 1.0]]]]").orElseThrow());
    }

    @Test
    void summonBareCommaTriple() {
        assertTrue(TagSummon.opError("summon", "0,100,0,creeper").isEmpty());
        assertTrue(TagSummon.opError("summon", "~,~1,~,creeper").isEmpty());
        assertTrue(TagSummon.opError("summon", "0,100,0,creeper,Glowing:1b").isEmpty());
        assertTrue(TagSummon.opError("summon", "0,100,creeper").isEmpty());
        assertTrue(TagSummon.opError("summon", "0,100,creeper,zombie").isPresent());
    }
}
