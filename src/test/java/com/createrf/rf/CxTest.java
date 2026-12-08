package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CxTest {
    private static final double EPS = 1e-12;

    private static void assertCx(double re, double im, Cx c) {
        assertEquals(re, c.re(), 1e-9, "re of " + c);
        assertEquals(im, c.im(), 1e-9, "im of " + c);
    }

    @Test
    void arithmetic() {
        Cx a = new Cx(1, 2), b = new Cx(3, -1);
        assertCx(4, 1, a.add(b));
        assertCx(-2, 3, a.sub(b));
        assertCx(5, 5, a.mul(b));
        assertCx(2, 4, a.mul(2));
        assertCx(1, 2, a.mul(b).div(b));
    }

    @Test
    void divisionByZeroDoesNotThrow() {
        assertEquals(Double.POSITIVE_INFINITY, Cx.ONE.div(Cx.ZERO).re());
    }

    @Test
    void polarRoundTrip() {
        Cx c = Cx.polar(2.0, Math.PI / 3);
        assertEquals(2.0, c.abs(), EPS);
        assertEquals(Math.PI / 3, c.arg(), EPS);
        assertCx(0, 1, Cx.polar(1, Math.PI / 2));
    }

    @Test
    void principalSquareRoot() {
        assertCx(2, 0, new Cx(4, 0).sqrt());
        assertCx(0, 2, new Cx(-4, 0).sqrt());
        assertCx(1, 1, new Cx(0, 2).sqrt());
        assertCx(1, -1, new Cx(0, -2).sqrt());
        Cx z = new Cx(-3, 7);
        Cx r = z.sqrt();
        assertTrue(r.re() >= 0, "principal root has non-negative real part");
        assertCx(z.re(), z.im(), r.mul(r));
    }
}
