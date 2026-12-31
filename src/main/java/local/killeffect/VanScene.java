package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/**
 * Moving parts of the minibus effect: rolling wheels, the sliding door and the two crew members who
 * step out, take the victim by the arms and walk them into the van.
 * All times are shares of the drive (0 = appears, 1 = gone).
 */
final class VanScene {
    static final double ARRIVE = 0.4;
    static final double DOOR_OPEN = 0.45;
    static final double CREW_AT_VICTIM = 0.52;
    static final double WALK_BACK = 0.555;
    static final double INSIDE = 0.63;
    static final double DOOR_SHUT = 0.68;
    static final double LEAVE = 0.69;
    private static final double[] BASE = new double[12];
    private static final double[] BODY = new double[12];

    private VanScene() {
    }

    static double share(long elapsed) {
        return Math.clamp((double)elapsed / 1.9E9, 0.0, 1.0);
    }

    /** Unit vector from the parked van towards where the victim stood. */
    static Vec3 towardsVictim(ShahedFlight flight) {
        Vec3 stop = flight.stopPoint();
        Vec3 flat = new Vec3(-stop.x, 0.0, -stop.z);
        return flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
    }

    /** Ground point just outside the open door. */
    static Vec3 doorStep(ShahedFlight flight) {
        Vec3 along = flight.driveDirection();
        return flight.stopPoint().add(VanScene.towardsVictim(flight).scale(1.25)).add(along.scale((VanMesh.DOOR_X0 + VanMesh.DOOR_X1) * 0.5));
    }

    /** 0 = victim still free, 1 = inside the van. */
    static double dragged(double share) {
        return ShahedTiming.smooth(WALK_BACK, INSIDE, share);
    }

    static void draw(ShahedVisual visual, PoseStack.Pose pose, VertexConsumer out, ShahedFlight.Frame frame, Vec3 offset, long elapsed, int alpha) {
        ShahedFlight flight = visual.flight();
        double share = VanScene.share(elapsed);
        double[] m = ShahedVisual.transform();
        System.arraycopy(m, 0, BASE, 0, 12);
        // wheels roll with the distance driven
        double rolled = -flight.positionAt(elapsed).distanceTo(flight.positionAt(0L)) / VanMesh.WHEEL_RADIUS;
        if (share > LEAVE) {
            rolled = -rolled;
        }
        double sin = Math.sin(rolled);
        double cos = Math.cos(rolled);
        for (int axle = -1; axle <= 1; axle += 2) {
            for (int side = -1; side <= 1; side += 2) {
                VanScene.place(BASE, m, VanMesh.WHEEL_X * (double)axle, VanMesh.WHEEL_RADIUS, VanMesh.WHEEL_Z * (double)side, cos, sin);
                visual.drawLoose(pose, out, VanMesh.WHEEL, offset, alpha, true);
            }
        }
        // the door on the victim's side slides back, and closes again once everyone is in
        Vec3 toVictim = VanScene.towardsVictim(flight);
        int side = toVictim.dot(frame.side()) >= 0.0 ? 1 : -1;
        int index = side > 0 ? 1 : 0;
        double open = ShahedTiming.smooth(ARRIVE + 0.01, DOOR_OPEN, share) - ShahedTiming.smooth(INSIDE + 0.005, DOOR_SHUT, share);
        System.arraycopy(BASE, 0, m, 0, 12);
        // the door on the far side simply stays shut
        visual.drawLoose(pose, out, VanMesh.DOOR[1 - index], offset, alpha, false);
        if (open > 0.01) {
            visual.drawLoose(pose, out, VanMesh.INTERIOR[index], offset, alpha, false);
        }
        double slide = -1.3 * open;
        double lift = 0.07 * Math.min(1.0, open * 6.0) * (double)side;
        m[9] = BASE[9] + BASE[0] * slide + BASE[6] * lift;
        m[10] = BASE[10] + BASE[1] * slide + BASE[7] * lift;
        m[11] = BASE[11] + BASE[2] * slide + BASE[8] * lift;
        visual.drawLoose(pose, out, VanMesh.DOOR[index], offset, alpha, false);
        // brake lamps while slowing down and standing, hazard lights blinking while parked
        System.arraycopy(BASE, 0, m, 0, 12);
        if (share > ARRIVE * 0.45 && share < LEAVE) {
            visual.drawLoose(pose, out, VanMesh.BRAKE_LIGHTS, offset, alpha, true);
        }
        if (share > ARRIVE && share < LEAVE && Math.sin(share * 190.0) > 0.0) {
            visual.drawLoose(pose, out, VanMesh.HAZARDS[0], offset, alpha, true);
            visual.drawLoose(pose, out, VanMesh.HAZARDS[1], offset, alpha, true);
        }
        // the crew
        double out2 = ShahedTiming.smooth(DOOR_OPEN, CREW_AT_VICTIM, share);
        double back = VanScene.dragged(share);
        if (share > DOOR_OPEN && share < INSIDE) {
            Vec3 along = flight.driveDirection();
            Vec3 step = VanScene.doorStep(flight);
            Vec3 victim = Vec3.ZERO.add(toVictim.scale(0.15));
            boolean walking = out2 < 1.0 || back > 0.0;
            for (int flank = -1; flank <= 1; flank += 2) {
                Vec3 from = step.add(along.scale(0.32 * (double)flank)).add(0.0, 0.38, 0.0).subtract(toVictim.scale(0.5));
                Vec3 beside = victim.add(along.scale(0.52 * (double)flank)).subtract(toVictim.scale(0.2));
                Vec3 at = back > 0.0 ? beside.lerp(from, back) : from.lerp(beside, out2);
                double bob = walking ? 0.05 * Math.abs(Math.sin(share * 140.0 + (double)flank)) : 0.0;
                // face the victim on the way out and while holding them; they back up to the van together
                VanScene.stand(m, at.x, at.y + bob, at.z, toVictim);
                System.arraycopy(m, 0, BODY, 0, 12);
                visual.drawLoose(pose, out, VanMesh.FIGURE_BODY, offset, alpha, true);
                // legs stride while walking; arms swing on the way out, then stay raised to hold the victim
                double stride = walking ? 0.55 * Math.sin(share * 140.0 + (double)flank) : 0.0;
                double reach = ShahedTiming.smooth(0.75, 1.0, out2);
                for (int limb = -1; limb <= 1; limb += 2) {
                    double leg = stride * (double)limb;
                    VanScene.place(BODY, m, 0.0, VanMesh.HIP_Y, 0.1 * (double)limb, Math.cos(leg), Math.sin(leg));
                    visual.drawLoose(pose, out, VanMesh.FIGURE_LEG, offset, alpha, true);
                    double arm = -stride * (double)limb * (1.0 - reach) + 1.3 * reach;
                    VanScene.place(BODY, m, 0.0, VanMesh.SHOULDER_Y, 0.27 * (double)limb, Math.cos(arm), Math.sin(arm));
                    visual.drawLoose(pose, out, VanMesh.FIGURE_ARM, offset, alpha, true);
                }
            }
        }
        System.arraycopy(BASE, 0, m, 0, 12);
    }

    /** A part hinged on the Z axis of frame {@code b}: moved to the joint and turned by the given angle. */
    private static void place(double[] b, double[] m, double x, double y, double z, double cos, double sin) {
        for (int i = 0; i < 3; ++i) {
            m[i] = b[i] * cos + b[3 + i] * sin;
            m[3 + i] = -b[i] * sin + b[3 + i] * cos;
            m[6 + i] = b[6 + i];
            m[9 + i] = b[9 + i] + b[i] * x + b[3 + i] * y + b[6 + i] * z;
        }
    }

    /** Upright transform at a point, model +X turned towards {@code facing}. */
    private static void stand(double[] m, double x, double y, double z, Vec3 facing) {
        m[0] = facing.x; m[1] = 0.0; m[2] = facing.z;
        m[3] = 0.0; m[4] = 1.0; m[5] = 0.0;
        m[6] = -facing.z; m[7] = 0.0; m[8] = facing.x;
        m[9] = x; m[10] = y; m[11] = z;
    }
}
