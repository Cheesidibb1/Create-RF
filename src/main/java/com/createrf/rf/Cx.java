package com.createrf.rf;

/** Minimal immutable complex number, enough for Fresnel coefficients and coherent multipath sums. */
public record Cx(double re, double im) {
    public static final Cx ZERO = new Cx(0, 0);
    public static final Cx ONE = new Cx(1, 0);

    public static Cx polar(double mag, double phase) {
        return new Cx(mag * Math.cos(phase), mag * Math.sin(phase));
    }

    public Cx add(Cx o) { return new Cx(re + o.re, im + o.im); }
    public Cx sub(Cx o) { return new Cx(re - o.re, im - o.im); }
    public Cx mul(Cx o) { return new Cx(re * o.re - im * o.im, re * o.im + im * o.re); }
    public Cx mul(double k) { return new Cx(re * k, im * k); }

    public Cx div(Cx o) {
        double d = o.re * o.re + o.im * o.im;
        if (d == 0) return new Cx(Double.POSITIVE_INFINITY, 0);
        return new Cx((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d);
    }

    public double abs() { return Math.hypot(re, im); }
    public double arg() { return Math.atan2(im, re); }

    /** Principal square root. */
    public Cx sqrt() {
        double m = abs();
        double r = Math.sqrt((m + re) / 2.0);
        double i = Math.sqrt(Math.max(0, (m - re) / 2.0));
        return new Cx(r, im < 0 ? -i : i);
    }
}
