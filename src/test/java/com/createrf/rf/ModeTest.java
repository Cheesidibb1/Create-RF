package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ModeTest {
    @Test
    void channelMustBeNarrowerThanATenthOfTheCarrier() {
        assertTrue(Mode.CW.fitsOn(1500));
        assertFalse(Mode.CW.fitsOn(1499));
        assertFalse(Mode.WFM.fitsOn(1e6));
        assertTrue(Mode.WFM.fitsOn(2e6));
        assertTrue(Mode.SSB.fitsOn(7.1e6));
        for (Mode m : Mode.values()) assertTrue(m.fitsOn(100e6), m.toString());
    }

    @Test
    void nextCyclesThroughEveryMode() {
        Mode m = Mode.CW;
        for (int i = 0; i < Mode.values().length; i++) m = m.next();
        assertEquals(Mode.CW, m);
        assertEquals(Mode.CW, Mode.values()[Mode.values().length - 1].next());
    }

    @Test
    void widerVoiceModesNeedMoreSnr() {
        assertTrue(Mode.SSB.minSnrDb < Mode.AM.minSnrDb);
        assertTrue(Mode.NFM.minSnrDb < Mode.WFM.minSnrDb);
        assertTrue(Mode.CW.bandwidthHz < Mode.SSB.bandwidthHz);
        assertFalse(Mode.CW.voice);
        assertFalse(Mode.DATA.voice);
    }
}
