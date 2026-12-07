package com.thechesspeadoor.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** v6 Chess Realm clock math: phases, monotonic vanilla mapping and its inverse, Trian blend/progress. */
class RealmClockTest {
    @Test
    void phases() {
        assertEquals(28800L, RealmClock.CYCLE);
        assertEquals(RealmClock.Phase.DAY, RealmClock.phaseOf(0));
        assertEquals(RealmClock.Phase.DAY, RealmClock.phaseOf(11999));
        assertEquals(RealmClock.Phase.NIGHT, RealmClock.phaseOf(12000));
        assertEquals(RealmClock.Phase.NIGHT, RealmClock.phaseOf(23999));
        assertEquals(RealmClock.Phase.TRIAN, RealmClock.phaseOf(24000));
        assertEquals(RealmClock.Phase.TRIAN, RealmClock.phaseOf(28799));
        assertEquals(RealmClock.Phase.DAY, RealmClock.phaseOf(28800));
    }

    @Test
    void mappingIsMonotonicAndInvertible() {
        long prev = -1;
        for (long t = 0; t < 3 * RealmClock.CYCLE; t++) {
            long v = RealmClock.toVanilla(t);
            assertTrue(v >= prev, "not monotonic at " + t);
            prev = v;
            long back = RealmClock.fromVanilla(v);
            assertEquals(RealmClock.toVanilla(back), v, "inverse mismatch at " + t);
        }
        assertEquals(12000L, RealmClock.toVanilla(12000));
        assertEquals(23000L, RealmClock.toVanilla(24000));
        assertEquals(24000L, RealmClock.toVanilla(28800));
        for (long v = 0; v < 48000; v += 7) {
            assertEquals(Math.floorDiv(v, 24000L), Math.floorDiv(RealmClock.fromVanilla(v), RealmClock.CYCLE));
        }
    }

    @Test
    void blendAndProgress() {
        assertEquals(0.0F, RealmClock.trianBlend(6000), 1e-6);
        assertEquals(0.0F, RealmClock.trianBlend(23400), 1e-6);
        assertEquals(0.5F, RealmClock.trianBlend(23700), 1e-3);
        assertEquals(1.0F, RealmClock.trianBlend(24000), 1e-6);
        assertEquals(1.0F, RealmClock.trianBlend(28799), 1e-6);
        assertEquals(1.0F, RealmClock.trianBlend(28800), 1e-6);
        assertEquals(0.5F, RealmClock.trianBlend(28800 + 300), 1e-3);
        assertEquals(0.0F, RealmClock.trianBlend(28800 + 600), 1e-6);
        assertEquals(0.0F, RealmClock.trianProgress(20000), 1e-6);
        assertEquals(0.5F, RealmClock.trianProgress(26400), 1e-6);
    }
}
