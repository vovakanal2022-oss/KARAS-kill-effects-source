package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Effect-specific extras drawn with plain coloured quads: rocket plume, vapour trail and ground shock ring. */
final class StrikeExtras {
    private static final int TRAIL_SEGMENTS = 44;
    private static final long TRAIL_STEP = 20000000L;

    private StrikeExtras() {
    }

    static void approach(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, ShahedFlight.Frame frame, Vec3 offset, long elapsed, int alpha) {
        if (visual.kind() == StrikeKind.VAN) {
            StrikeExtras.roadDust(visual, pose, out, frame, offset, elapsed, (double)alpha / 255.0);
            return;
        }
        if (visual.kind().cold) {
            // breach: spray and ripples where the fish breaks through the ground
            long emerge = visual.flight().emergeNanos();
            if (elapsed >= emerge) {
                double age = (double)(elapsed - emerge) * 1.0E-9 * ((double)visual.kind().flightNanos / 1.9E9);
                Vec3 breach = visual.flight().breachPoint();
                StrikeExtras.splash(visual, pose, out, offset, breach, age, visual.kind() == StrikeKind.SHARK ? 1.15 : 0.8, 11);
            }
            return;
        }
        if (visual.kind() != StrikeKind.BALLISTIC) {
            return;
        }
        double fade = (double)alpha / 255.0;
        StrikeExtras.trail(visual, pose, out, offset, elapsed, fade, 0.0);
        StrikeExtras.plume(visual, pose, out, frame, (double)elapsed * 1.0E-9, fade);
    }

    static void aftermath(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, Vec3 offset, double tau) {
        if (visual.kind() == StrikeKind.VAN) {
            return;
        }
        if (visual.kind().cold) {
            ShahedFlight flight = visual.flight();
            Vec3 hit = visual.kind() == StrikeKind.SHARK ? flight.reentryPoint() : new Vec3(flight.impactPoint().x, 0.0, flight.impactPoint().z);
            StrikeExtras.splash(visual, pose, out, offset, hit, tau, visual.kind() == StrikeKind.SHARK ? 1.5 : 1.25, 29);
            // the breach splash is still settling when the fish lands
            double breachAge = tau + (double)(1900000000L - flight.emergeNanos()) * 1.0E-9 * ((double)visual.kind().flightNanos / 1.9E9);
            StrikeExtras.splash(visual, pose, out, offset, flight.breachPoint(), breachAge, visual.kind() == StrikeKind.SHARK ? 1.15 : 0.8, 11);
            return;
        }
        if (visual.kind() != StrikeKind.BALLISTIC) {
            return;
        }
        if (tau < 2.2 && KarasConfig.smoke) {
            StrikeExtras.trail(visual, pose, out, offset, 1900000000L, 1.0 - ShahedTiming.smooth(0.0, 2.2, tau), tau);
        }
        if (tau < 0.9 && visual.ground().cellCount() > 0) {
            StrikeExtras.shockRing(visual, pose, out, tau);
        }
    }

    /** Engine flame: a bright core inside a longer, flickering outer cone. */
    private static void plume(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, ShahedFlight.Frame frame, double seconds, double fade) {
        double flicker = 0.85 + 0.15 * Math.sin(seconds * 71.0 + visual.phase()) * Math.sin(seconds * 37.0);
        StrikeExtras.cone(pose, out, frame, 0.21, 3.4 * flicker, StrikeExtras.argb(0.78 * fade, 1.0, 0.62, 0.2), StrikeExtras.argb(0.0, 1.0, 0.3, 0.04));
        StrikeExtras.cone(pose, out, frame, 0.13, 1.5 * flicker, StrikeExtras.argb(0.95 * fade, 1.0, 0.97, 0.86), StrikeExtras.argb(0.0, 1.0, 0.75, 0.35));
    }

    private static void cone(PoseStack.Pose pose, VertexConsumer out, ShahedFlight.Frame frame, double radius, double length, int rootColor, int tipColor) {
        int sides = 12;
        Vec3 root = frame.position().add(frame.forward().scale(MissileMesh.TAIL_X + 0.04));
        Vec3 tip = root.subtract(frame.forward().scale(length));
        for (int i = 0; i < sides; ++i) {
            double a = Math.PI * 2 * (double)i / (double)sides;
            double b = Math.PI * 2 * (double)(i + 1) / (double)sides;
            Vec3 pa = root.add(frame.up().scale(radius * Math.sin(a))).add(frame.side().scale(radius * Math.cos(a)));
            Vec3 pb = root.add(frame.up().scale(radius * Math.sin(b))).add(frame.side().scale(radius * Math.cos(b)));
            ShahedVisual.vertex(pose, out, pa, rootColor);
            ShahedVisual.vertex(pose, out, pb, rootColor);
            ShahedVisual.vertex(pose, out, tip, tipColor);
            ShahedVisual.vertex(pose, out, tip, tipColor);
        }
    }

    /** Camera-facing ribbon along the flown path: hot near the engine, then a widening white vapour trail. */
    private static void trail(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, Vec3 offset, long elapsed, double fade, double age) {
        if (fade <= 0.004) {
            return;
        }
        ShahedFlight flight = visual.flight();
        double shadeBase = 0.55 + 0.45 * visual.ambient();
        Vec3 previous = null;
        Vec3 previousSide = null;
        int previousColor = 0;
        int previousCore = 0;
        for (int k = 0; k <= TRAIL_SEGMENTS; ++k) {
            long time = elapsed - (long)k * TRAIL_STEP - 60000000L;
            if (time < 0L) break;
            double u = (double)k / (double)TRAIL_SEGMENTS;
            Vec3 point = flight.positionAt(time);
            Vec3 next = flight.positionAt(Math.max(0L, time - TRAIL_STEP));
            Vec3 direction = point.subtract(next);
            Vec3 view = offset.add(point).scale(-1.0);
            Vec3 across = direction.cross(view);
            double length = across.length();
            if (length < 1.0E-6) continue;
            double width = 0.2 + 1.5 * u + 0.5 * age;
            Vec3 side = across.scale(width / length);
            double heat = Math.exp(-(double)k / 2.5) * (age > 0.0 ? 0.0 : 1.0);
            double opacity = fade * 0.5 * Math.pow(1.0 - u, 1.4) * ShahedTiming.smooth(0.0, 0.08, u + 0.03);
            double shade = shadeBase * 0.88;
            int color = StrikeExtras.argb(opacity * 0.55, shade + heat * 0.3, shade + heat * 0.05, shade - heat * 0.3);
            int core = StrikeExtras.argb(opacity, shade + 0.08 + heat * 0.3, shade + 0.08, shade + 0.08 - heat * 0.35);
            if (previous != null) {
                // soft outer ribbon
                ShahedVisual.vertex(pose, out, previous.subtract(previousSide), previousColor & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, previous.add(previousSide), previousColor & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, point.add(side), color & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, point.subtract(side), color & 0xFFFFFF);
                // two halves so the opacity peaks on the centre line
                ShahedVisual.vertex(pose, out, previous.subtract(previousSide.scale(0.85)), previousCore & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, previous, previousCore);
                ShahedVisual.vertex(pose, out, point, core);
                ShahedVisual.vertex(pose, out, point.subtract(side.scale(0.85)), core & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, previous, previousCore);
                ShahedVisual.vertex(pose, out, previous.add(previousSide.scale(0.85)), previousCore & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, point.add(side.scale(0.85)), core & 0xFFFFFF);
                ShahedVisual.vertex(pose, out, point, core);
            }
            previous = point;
            previousSide = side;
            previousColor = color;
            previousCore = core;
        }
    }

    /** Dust ring racing outwards along the ground right after a heavy impact. */
    private static void shockRing(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, double tau) {
        double scale = visual.blast().scale();
        double radius = 11.0 * scale * (1.0 - Math.exp(-tau / 0.24));
        double width = 0.5 + 2.2 * tau;
        double opacity = 0.34 * (1.0 - ShahedTiming.smooth(0.05, 0.9, tau));
        double shade = 0.6 + 0.3 * visual.ambient();
        int mid = StrikeExtras.argb(opacity, shade, shade * 0.95, shade * 0.86);
        int clear = mid & 0xFFFFFF;
        int segments = 48;
        double inner = Math.max(0.0, radius - width);
        double outer = radius + width * 0.45;
        for (int i = 0; i < segments; ++i) {
            double a = Math.PI * 2 * (double)i / (double)segments;
            double b = Math.PI * 2 * (double)(i + 1) / (double)segments;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            ShahedVisual.vertex(pose, out, inner * ca, 0.07, inner * sa, clear);
            ShahedVisual.vertex(pose, out, inner * cb, 0.07, inner * sb, clear);
            ShahedVisual.vertex(pose, out, radius * cb, 0.11, radius * sb, mid);
            ShahedVisual.vertex(pose, out, radius * ca, 0.11, radius * sa, mid);
            ShahedVisual.vertex(pose, out, radius * ca, 0.11, radius * sa, mid);
            ShahedVisual.vertex(pose, out, radius * cb, 0.11, radius * sb, mid);
            ShahedVisual.vertex(pose, out, outer * cb, 0.07, outer * sb, clear);
            ShahedVisual.vertex(pose, out, outer * ca, 0.07, outer * sa, clear);
        }
    }

    /** Water burst: a crown of droplets on ballistic arcs, a central jet, fine mist and spreading ripples. */
    private static void splash(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, Vec3 offset, Vec3 center, double age, double power, int salt) {
        if (age < 0.0 || age > 3.2) {
            return;
        }
        double seed = visual.phase() * 7.0 + (double)salt;
        double light = 0.62 + 0.38 * visual.ambient();
        int drops = 150;
        for (int i = 0; i < drops; ++i) {
            double h1 = ShahedPaint.hash21((double)i * 1.37 + seed, 3.1);
            double h2 = ShahedPaint.hash21((double)i * 2.11 + seed, 7.7);
            double h3 = ShahedPaint.hash21((double)i * 0.73 + seed, 11.9);
            double h4 = ShahedPaint.hash21((double)i * 3.3 + seed, 17.3);
            boolean jet = i % 5 == 0;
            double angle = Math.PI * 2 * h1;
            double out2 = (jet ? 0.5 + 1.2 * h2 : 2.2 + 3.8 * h2) * power;
            double up = (jet ? 8.5 + 5.0 * h3 : 4.0 + 5.5 * h3) * Math.sqrt(power);
            double delay = 0.07 * h4;
            double t = age - delay;
            if (t < 0.0) continue;
            double y = up * t - 9.5 * t * t;
            if (y < -0.05) continue;
            double x = center.x + Math.cos(angle) * out2 * t;
            double z = center.z + Math.sin(angle) * out2 * t;
            double size = (0.05 + 0.09 * h4) * (jet ? 1.3 : 1.0) * (0.8 + 0.4 * power);
            double stretch = 1.0 + Math.min(2.2, Math.abs(up - 19.0 * t) * 0.16);
            double fade = 1.0 - ShahedTiming.smooth(1.6, 2.6, age);
            double shade = light * (0.82 + 0.18 * h3);
            int color = StrikeExtras.argb(0.86 * fade, shade * 0.78, shade * 0.9, shade);
            StrikeExtras.billboard(pose, out, offset, x, center.y + y, z, size, size * stretch, color);
        }
        // mist hanging over the point of entry
        for (int i = 0; i < 14; ++i) {
            double h1 = ShahedPaint.hash21((double)i * 4.7 + seed, 23.1);
            double h2 = ShahedPaint.hash21((double)i * 5.9 + seed, 29.3);
            double angle = Math.PI * 2 * h1;
            double reach = (0.4 + 1.6 * h2) * power * (1.0 - Math.exp(-age * 3.0));
            double rise = (0.5 + 1.4 * h1) * (1.0 - Math.exp(-age * 2.2)) * power;
            double opacity = 0.16 * ShahedTiming.smooth(0.0, 0.15, age) * (1.0 - ShahedTiming.smooth(0.7, 2.4, age));
            if (opacity <= 0.004) continue;
            double size = (0.45 + 0.5 * h2) * power * (0.6 + 0.5 * age);
            StrikeExtras.billboard(pose, out, offset, center.x + Math.cos(angle) * reach, center.y + 0.2 + rise, center.z + Math.sin(angle) * reach, size, size, StrikeExtras.argb(opacity, light * 0.86, light * 0.93, light));
        }
        // ripples
        for (int ring = 0; ring < 3; ++ring) {
            double ringAge = age - 0.16 * (double)ring;
            if (ringAge <= 0.0) continue;
            double radius = (0.5 + 3.6 * power * (1.0 - Math.exp(-ringAge / 0.55)));
            double opacity = 0.42 * (1.0 - ShahedTiming.smooth(0.2, 1.9, ringAge)) / (1.0 + 0.5 * (double)ring);
            if (opacity <= 0.004) continue;
            double width = 0.1 + 0.16 * ringAge;
            int mid = StrikeExtras.argb(opacity, light * 0.8, light * 0.92, light);
            int clear = mid & 0xFFFFFF;
            int segments = 36;
            double inner = Math.max(0.0, radius - width);
            double outer = radius + width;
            for (int i = 0; i < segments; ++i) {
                double a = Math.PI * 2 * (double)i / (double)segments;
                double b = Math.PI * 2 * (double)(i + 1) / (double)segments;
                double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
                double cx = center.x, cy = center.y + 0.04, cz = center.z;
                ShahedVisual.vertex(pose, out, cx + inner * ca, cy, cz + inner * sa, clear);
                ShahedVisual.vertex(pose, out, cx + inner * cb, cy, cz + inner * sb, clear);
                ShahedVisual.vertex(pose, out, cx + radius * cb, cy, cz + radius * sb, mid);
                ShahedVisual.vertex(pose, out, cx + radius * ca, cy, cz + radius * sa, mid);
                ShahedVisual.vertex(pose, out, cx + radius * ca, cy, cz + radius * sa, mid);
                ShahedVisual.vertex(pose, out, cx + radius * cb, cy, cz + radius * sb, mid);
                ShahedVisual.vertex(pose, out, cx + outer * cb, cy, cz + outer * sb, clear);
                ShahedVisual.vertex(pose, out, cx + outer * ca, cy, cz + outer * sa, clear);
            }
        }
    }

    /** Dust kicked up behind a moving vehicle: puffs left along the driven path that swell and fade. */
    private static void roadDust(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, ShahedFlight.Frame frame, Vec3 offset, long elapsed, double fade) {
        if (!KarasConfig.smoke) {
            return;
        }
        ShahedFlight flight = visual.flight();
        double shade = 0.5 + 0.3 * visual.ambient();
        int puffs = 22;
        long step = 45000000L;
        for (int k = 1; k <= puffs; ++k) {
            long time = elapsed - (long)k * step;
            if (time < 0L) break;
            Vec3 here = flight.positionAt(time);
            Vec3 before = flight.positionAt(Math.max(0L, time - step));
            double speed = here.distanceTo(before);
            if (speed < 0.02) continue;
            double age = (double)k / (double)puffs;
            double h1 = ShahedPaint.hash21((double)(time / step) * 1.7 + visual.phase(), 5.3);
            double h2 = ShahedPaint.hash21((double)(time / step) * 2.9 + visual.phase(), 9.1);
            double opacity = fade * 0.3 * Math.min(1.0, speed * 1.6) * (1.0 - age) * (1.0 - age);
            if (opacity <= 0.004) continue;
            double size = 0.28 + 1.1 * age;
            Vec3 back = here.subtract(frame.forward().scale(2.1)).add(frame.side().scale((h1 - 0.5) * 1.7));
            int color = StrikeExtras.argb(opacity, shade * 0.95, shade * 0.88, shade * 0.76);
            StrikeExtras.billboard(pose, out, offset, back.x, 0.25 + size * 0.6 + h2 * 0.3 + age * 0.5, back.z, size, size * 0.8, color);
        }
    }

    /** Camera-facing quad (upright), for droplets and mist. */
    private static void billboard(PoseStack.Pose pose, VertexConsumer out, Vec3 offset, double x, double y, double z, double halfWidth, double halfHeight, int color) {
        double vx = offset.x + x;
        double vz = offset.z + z;
        double length = Math.sqrt(vx * vx + vz * vz);
        double rx = length < 1.0E-6 ? 1.0 : -vz / length;
        double rz = length < 1.0E-6 ? 0.0 : vx / length;
        ShahedVisual.vertex(pose, out, x - rx * halfWidth, y - halfHeight, z - rz * halfWidth, color);
        ShahedVisual.vertex(pose, out, x + rx * halfWidth, y - halfHeight, z + rz * halfWidth, color);
        ShahedVisual.vertex(pose, out, x + rx * halfWidth, y + halfHeight, z + rz * halfWidth, color);
        ShahedVisual.vertex(pose, out, x - rx * halfWidth, y + halfHeight, z - rz * halfWidth, color);
    }

    private static int argb(double alpha, double r, double g, double b) {
        return ShahedVisual.channel(alpha) << 24 | ShahedVisual.rgb(r, g, b);
    }
}
