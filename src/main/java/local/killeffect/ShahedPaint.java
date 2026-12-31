package local.killeffect;

import local.killeffect.ShahedTiming;
import local.killeffect.ShahedVisual;
import net.minecraft.world.phys.Vec3;

record ShahedPaint(double dust, double seams, double soot) {
    static ShahedPaint sample(Vec3 center, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int material, int piece) {
        double dust = 0.9 + 0.2 * ShahedPaint.noise3(center.x * 5.0 + 3.0, center.y * 5.0 + 3.0, center.z * 5.0 + 3.0);
        double minX = Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x));
        double maxX = Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x));
        double minZ = Math.min(Math.min(a.z, b.z), Math.min(c.z, d.z));
        double maxZ = Math.max(Math.max(a.z, b.z), Math.max(c.z, d.z));
        double lines = 0.0;
        if (material >= 100) {
            lines = 0.0;
        } else if (material <= 1 || material >= 4) {
            lines = Math.max(Math.max(ShahedPaint.band(minX, maxX, 1.27, 0.004), ShahedPaint.band(minX, maxX, 0.55, 0.003)), Math.max(ShahedPaint.band(minX, maxX, -0.35, 0.003), ShahedPaint.band(minX, maxX, -1.1, 0.004)));
            if (center.y > 0.12) {
                if (Math.abs(center.z) < 0.1) {
                    lines = Math.max(lines, Math.max(ShahedPaint.band(minX, maxX, -0.02, 0.003), ShahedPaint.band(minX, maxX, 0.42, 0.003)));
                }
                if (Math.abs(center.x - 0.2) < 0.22) {
                    lines = Math.max(lines, Math.max(ShahedPaint.band(minZ, maxZ, -0.1, 0.003), ShahedPaint.band(minZ, maxZ, 0.1, 0.003)));
                }
            }
        } else if (material == 2) {
            double az = Math.abs(center.z);
            double low = Math.min(Math.abs(minZ), Math.abs(maxZ));
            double high = Math.max(Math.abs(minZ), Math.abs(maxZ));
            lines = ShahedPaint.band(low, high, 0.32, 0.003) * 0.6;
            if (az > 0.42 && az < 1.13) {
                lines = Math.max(lines, ShahedPaint.band(minX, maxX, -1.27, 0.003));
            }
            if (center.x < -1.27) {
                lines = Math.max(lines, Math.max(ShahedPaint.band(low, high, 0.42, 0.003), ShahedPaint.band(low, high, 1.13, 0.003)));
            }
        }
        double shift = (double)piece * 1.7;
        double soot = piece == 0 ? 0.0 : ShahedTiming.smooth(0.35, 0.75, ShahedPaint.fbm3(center.x * 7.0 + shift, center.y * 7.0 + shift, center.z * 7.0 + shift));
        return new ShahedPaint(dust, lines, soot);
    }

    /** Custom albedo table for materials >= 100: r, g, b, gloss, metal(0/1). */
    static final double[][] PALETTE = new double[][]{
        {0.50, 0.58, 0.36, 0.14, 0.0},     // 100 missile body, olive drab
        {0.80, 0.81, 0.78, 0.2, 0.0},     // 101 missile nose cone, radome grey
        {0.13, 0.13, 0.145, 0.3, 1.0},   // 102 dark steel (fins, nozzle)
        {0.90, 0.90, 0.86, 0.16, 0.0},     // 103 white marking band
        {0.74, 0.09, 0.06, 0.16, 0.0},     // 104 red marking band
        {0.04, 0.04, 0.046, 0.28, 0.0},    // 105 carbon fibre
        {0.42, 0.43, 0.47, 0.4, 1.0},      // 106 motor aluminium
        {0.07, 0.09, 0.15, 0.2, 0.0},      // 107 battery shrink wrap
        {0.80, 0.60, 0.07, 0.14, 0.0},     // 108 battery label
        {0.29, 0.35, 0.17, 0.12, 0.0},   // 109 warhead olive
        {0.55, 0.38, 0.16, 0.45, 1.0},     // 110 brass fuze
        {0.66, 0.09, 0.07, 0.12, 0.0},     // 111 red tape
        {0.022, 0.022, 0.024, 0.1, 0.0},   // 112 black plastic
        {0.015, 0.02, 0.05, 0.7, 1.0},     // 113 camera lens
        {0.30, 0.31, 0.30, 0.22, 1.0},     // 114 bare steel
        {0.46, 0.39, 0.13, 0.3, 0.0},      // 115 carp back, olive bronze
        {1.0, 0.8, 0.26, 0.5, 0.0},       // 116 carp scales, gold
        {0.9, 0.63, 0.16, 0.5, 0.0},      // 117 carp scales, darker gold
        {0.96, 0.9, 0.68, 0.3, 0.0},       // 118 carp belly
        {0.78, 0.42, 0.14, 0.25, 0.0},     // 119 carp fins
        {0.02, 0.02, 0.025, 0.9, 1.0},     // 120 eye pupil
        {0.98, 0.84, 0.36, 0.5, 0.0},      // 121 eye ring
        {0.36, 0.42, 0.5, 0.35, 0.0},      // 122 shark back
        {0.93, 0.95, 0.95, 0.3, 0.0},      // 123 shark belly
        {0.62, 0.08, 0.09, 0.3, 0.0},      // 124 mouth
        {1.0, 1.0, 0.95, 0.5, 0.0},        // 125 teeth
        {0.25, 0.3, 0.37, 0.3, 0.0},       // 126 shark fins and gills
        {0.56, 0.64, 0.38, 0.3, 0.0},      // 127 van paint, olive
        {0.05, 0.08, 0.11, 0.9, 1.0},      // 128 glass
        {0.035, 0.035, 0.04, 0.15, 0.0},   // 129 tyre
        {0.55, 0.56, 0.58, 0.5, 1.0},      // 130 hub cap, handles
        {1.0, 0.96, 0.72, 0.6, 0.0},       // 131 headlight
        {0.85, 0.08, 0.06, 0.4, 0.0},      // 132 tail light
        {0.97, 0.97, 0.95, 0.2, 0.0},      // 133 lettering
        {0.09, 0.095, 0.1, 0.25, 0.0},     // 134 dark trim
        {1.0, 0.55, 0.08, 0.5, 0.0},       // 135 indicator amber
        {0.44, 0.5, 0.3, 0.1, 0.0},        // 136 uniform
        {0.2, 0.23, 0.17, 0.15, 0.0},      // 137 vest, balaclava
        {0.9, 0.7, 0.55, 0.1, 0.0},        // 138 skin
        {0.33, 0.3, 0.22, 0.05, 0.0},      // 139 road dirt
        {0.5, 0.62, 0.74, 0.9, 1.0},       // 140 glass reflection
        {1.6, 0.12, 0.08, 0.2, 0.0},       // 141 lit brake lamp
        {1.7, 0.95, 0.1, 0.2, 0.0},        // 142 lit indicator
        {0.12, 0.34, 0.75, 0.1, 0.0},      // 143 patch blue
    };

    /** Allocation-free face shading; the arithmetic matches the original record method step for step. */
    static int shade(double dust, double seams, double soot, int material, int piece, double lx, double ly, double lz, double nx, double ny, double nz, double vx, double vy, double vz, double sx, double sy, double sz, boolean gray, double ambient, int alpha, double tau, double seed, double emberBase, double hotSpot, double heat) {
        double facing = nx * vx + ny * vy + nz * vz;
        boolean inside = facing < 0.0;
        if (inside) {
            nx *= -1.0;
            ny *= -1.0;
            nz *= -1.0;
        }
        double[] custom = material >= 100 ? PALETTE[material - 100] : null;
        boolean metal = custom != null ? custom[4] != 0.0 : material >= 4;
        double sun = Math.max(0.0, nx * sx + ny * sy + nz * sz);
        double sky = 0.55 + 0.45 * ny;
        double shade = (0.4 * sky + 0.8 * sun) * ambient;
        double hx = sx + vx;
        double hy = sy + vy;
        double hz = sz + vz;
        double hl = Math.sqrt(hx * hx + hy * hy + hz * hz);
        double half = hl < (double)1.0E-5f ? 0.0 : Math.max(0.0, nx * (hx / hl) + ny * (hy / hl) + nz * (hz / hl));
        double glossGain = custom != null ? custom[3] : (gray ? 0.22 : 0.1) * (double)(metal ? 2 : 1);
        double gloss = ShahedPaint.pow20(half) * glossGain;
        double rimBase = 1.0 - Math.clamp(nx * vx + ny * vy + nz * vz, 0.0, 1.0);
        double rim = rimBase * rimBase * rimBase * 0.04;
        double spec = (gloss + rim) * ambient;
        double r;
        double g;
        double b;
        if (custom != null) {
            double wear = ShahedPaint.mix(1.0, 0.62, seams) * dust;
            r = custom[0] * wear * shade + spec;
            g = custom[1] * wear * shade + spec;
            b = custom[2] * wear * shade + spec;
        } else {
            double tint = material == 1 ? (gray ? 0.96 : 1.12) : (material == 3 ? 0.96 : 1.0);
            r = ShahedPaint.channel(dust, seams, gray, metal ? 0.07 : 0.05, metal ? 0.2 : 0.55, tint) * shade + spec;
            g = ShahedPaint.channel(dust, seams, gray, metal ? 0.07 : 0.053, metal ? 0.2 : 0.57, tint) * shade + spec;
            b = ShahedPaint.channel(dust, seams, gray, metal ? 0.075 : 0.057, metal ? 0.21 : 0.57, tint) * shade + spec;
        }
        if (tau >= 0.0 && piece > 0) {
            double dark = (1.0 - 0.75 * Math.min(1.0, tau * 5.0) * (0.45 + 0.55 * soot)) * (inside ? 0.4 : 1.0);
            double ember = emberBase * heat;
            double flicker = 0.7 + 0.3 * ShahedPaint.noise2(tau * 11.0, (lx + lz) * 12.0);
            double sparks = 1.8 * flicker * ember;
            double ember2 = ember * ember;
            double hotEdge = ember2 * ember2 * heat;
            double hotGain = heat * heat * 0.8 * flicker;
            double hotSpots = hotSpot * hotGain;
            r = r * dark + sparks + hotEdge + hotSpots;
            g = g * dark + 0.33 * sparks + 0.78 * hotEdge + 0.3 * hotSpots;
            b = b * dark + 0.06 * sparks + 0.45 * hotEdge + 0.05 * hotSpots;
        }
        return alpha << 24 | ShahedVisual.rgb(r, g, b);
    }

    /** Cooling curve of one debris piece; identical for all of its faces. */
    static double heat(int piece, double tau, double seed) {
        return Math.exp(-tau / (1.0 + 0.7 * ShahedPaint.hash11((double)piece * 3.7 + seed)));
    }

    /** Glowing hot-spot pattern of a face; depends only on the face and the effect seed, so it is computed once. */
    static double hotSpot(double lx, double ly, double lz, double seed) {
        double s = seed * 9.0;
        return ShahedTiming.smooth(0.72, 0.9, ShahedPaint.noise3(lx * 14.0 + s, ly * 14.0 + s, lz * 14.0 + s));
    }

    private static double pow20(double x) {
        double x2 = x * x;
        double x4 = x2 * x2;
        double x8 = x4 * x4;
        double x16 = x8 * x8;
        return x16 * x4;
    }

    private static double channel(double dust, double seams, boolean gray, double black, double light, double tint) {
        double base = (gray ? light : black) * tint * dust;
        return ShahedPaint.mix(base, gray ? base * 0.55 : base + 0.03, seams);
    }

    private double channel(boolean gray, double black, double light, double tint) {
        double base = (gray ? light : black) * tint * this.dust;
        return ShahedPaint.mix(base, gray ? base * 0.55 : base + 0.03, this.seams);
    }

    private static double band(double low, double high, double center, double width) {
        if (high - low < 1.0E-8) {
            return Math.abs(low - center) <= width ? 1.0 : 0.0;
        }
        return Math.max(0.0, Math.min(high, center + width) - Math.max(low, center - width)) / (high - low);
    }

    private static double fract(double p) {
        return p - Math.floor(p);
    }

    static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double fade(double a) {
        double t = ShahedPaint.fract(a);
        return t * t * (3.0 - 2.0 * t);
    }

    private static double hash11(double p) {
        p = ShahedPaint.fract(p * 0.1031);
        p *= p + 33.33;
        return ShahedPaint.fract(p * (p + p));
    }

    static double hash21(double x, double y) {
        x = ShahedPaint.fract(x * 0.1031);
        y = ShahedPaint.fract(y * 0.1031);
        double k = x * (y + 33.33) + y * (x + 33.33) + x * (x + 33.33);
        return ShahedPaint.fract((x + y + 2.0 * k) * (x + k));
    }

    private static double hash31(double x, double y, double z) {
        x = ShahedPaint.fract(x * 0.1031);
        y = ShahedPaint.fract(y * 0.1031);
        z = ShahedPaint.fract(z * 0.1031);
        double k = x * (z + 31.32) + y * (y + 31.32) + z * (x + 31.32);
        return ShahedPaint.fract((x + y + 2.0 * k) * (z + k));
    }

    static double noise2(double x, double y) {
        double a = Math.floor(x);
        double b = Math.floor(y);
        double u = ShahedPaint.fade(x);
        return ShahedPaint.mix(ShahedPaint.mix(ShahedPaint.hash21(a, b), ShahedPaint.hash21(a + 1.0, b), u), ShahedPaint.mix(ShahedPaint.hash21(a, b + 1.0), ShahedPaint.hash21(a + 1.0, b + 1.0), u), ShahedPaint.fade(y));
    }

    private static double noise3(double x, double y, double z) {
        double a = Math.floor(x);
        double b = Math.floor(y);
        double c = Math.floor(z);
        double u = ShahedPaint.fade(x);
        double v = ShahedPaint.fade(y);
        return ShahedPaint.mix(ShahedPaint.mix(ShahedPaint.mix(ShahedPaint.hash31(a, b, c), ShahedPaint.hash31(a + 1.0, b, c), u), ShahedPaint.mix(ShahedPaint.hash31(a, b + 1.0, c), ShahedPaint.hash31(a + 1.0, b + 1.0, c), u), v), ShahedPaint.mix(ShahedPaint.mix(ShahedPaint.hash31(a, b, c + 1.0), ShahedPaint.hash31(a + 1.0, b, c + 1.0), u), ShahedPaint.mix(ShahedPaint.hash31(a, b + 1.0, c + 1.0), ShahedPaint.hash31(a + 1.0, b + 1.0, c + 1.0), u), v), ShahedPaint.fade(z));
    }

    private static double fbm3(double x, double y, double z) {
        double v = 0.0;
        for (double a = 0.5; a >= 0.125; a *= 0.5) {
            v += a * ShahedPaint.noise3(x, y, z);
            x = x * 2.07 + 11.3;
            y = y * 2.07 + 11.3;
            z = z * 2.07 + 11.3;
        }
        return v / 0.875;
    }
}

