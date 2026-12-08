package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LinkResultTest {
    private static LinkResult at(double hz, double rxDbm) {
        LinkResult r = new LinkResult();
        r.hz = hz;
        r.rxDbm = rxDbm;
        return r;
    }

    @Test
    void lossAddsEveryTermAndMultipathCanHelp() {
        LinkResult r = new LinkResult();
        r.fsplDb = 100;
        r.obstructionDb = 12;
        r.atmosphereDb = 0.5;
        r.extraDb = 3;
        assertEquals(115.5, r.lossDb(), 1e-12);
        r.multipathDb = 6; // constructive interference reduces loss
        assertEquals(109.5, r.lossDb(), 1e-12);
        r.multipathDb = -20; // a deep fade adds loss
        assertEquals(135.5, r.lossDb(), 1e-12);
    }

    @Test
    void friisLinkBudgetEndToEnd() {
        // 5 W into a 10 dBi yagi, 2 km at 146 MHz, 0 dBi receive: 37 + 10 + 0 - FSPL
        LinkResult r = new LinkResult();
        r.hz = 146e6;
        r.txDbm = Rf.wattsToDbm(5);
        r.txGainDb = 10;
        r.fsplDb = Rf.fspl(2_000, 146e6);
        r.rxDbm = r.txDbm + r.txGainDb + r.rxGainDb - r.lossDb();
        assertEquals(-34.8, r.rxDbm, 0.1);
    }

    @Test
    void sMeterUsesHfAndVhfReferenceLevels() {
        assertEquals("S9", at(7e6, -73).sMeter());
        assertEquals("S9", at(146e6, -93).sMeter());
        assertEquals("S8", at(7e6, -79).sMeter());
        assertEquals("S5", at(146e6, -117).sMeter());
        assertEquals("S9", at(7e6, -71).sMeter(), "less than 3 dB over S9 still reads S9");
        assertEquals("S9+12", at(7e6, -61).sMeter());
        assertEquals("S9+20", at(146e6, -73).sMeter());
        assertEquals("S0", at(146e6, -300).sMeter());
    }

    @Test
    void decodableComparesSnrToTheModeThreshold() {
        LinkResult r = new LinkResult();
        r.snrDb = Mode.SSB.minSnrDb;
        assertTrue(r.decodable(Mode.SSB));
        assertFalse(r.decodable(Mode.WFM));
        assertTrue(r.decodable(Mode.CW));
        assertFalse(new LinkResult().decodable(Mode.CW), "a fresh result has no signal");
    }

    @Test
    void describeListsTheBudgetAndNotes() {
        LinkResult r = at(146.52e6, -105);
        r.mode = LinkResult.PathMode.SPACE;
        r.distanceM = 1500;
        r.notes.add("hello");
        var lines = r.describe();
        assertEquals(5, lines.size());
        assertTrue(lines.get(0).contains("146.5200 MHz"));
        assertTrue(lines.get(0).contains("VHF"));
        assertTrue(lines.get(0).contains("1.50 km"));
        assertTrue(lines.get(3).contains("S7"));
        assertEquals("hello", lines.get(4));
    }
}
