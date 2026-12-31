package local.killeffect;

import local.killeffect.ShahedTiming;
import net.minecraft.world.phys.Vec3;

record ShahedTargetPose(Vec3 feet, float bodyYaw, float headYaw, float headPitch, float stride, float walkAmount) {
    private static final double STEP_DISTANCE = 0.65;
    private static final double WALK_START = 0.2;
    private static final double WALK_LENGTH = 1.1;
    private static final double ACCEL = 0.25;
    private static final double BRAKE = 0.32;

    static boolean visible(long elapsedNanos) {
        return elapsedNanos >= 0L && elapsedNanos < 1900000000L;
    }

    static ShahedTargetPose sample(long elapsedNanos, Vec3 aircraft, Vec3 initialFeet, Vec3 retreat, float eyeHeight, double approachYaw, float initialBody, float initialHead, float initialPitch, float initialStride) {
        double seconds = (double)elapsedNanos * 1.0E-9;
        Gait gait = ShahedTargetPose.gait(seconds);
        double step = 0.65 * (ShahedTiming.smooth(0.0, 0.42, gait.advance) - ShahedTiming.smooth(0.48, 1.0, gait.advance));
        Vec3 feet = initialFeet.scale(1.0 - gait.advance).add(retreat.scale(step));
        Vec3 look = aircraft.subtract(feet).subtract(0.0, (double)eyeHeight, 0.0);
        double horizontal = Math.hypot(look.x, look.z);
        double wantedYaw = ShahedTargetPose.yawOf(look, approachYaw);
        double wantedPitch = Math.clamp(Math.toDegrees(Math.atan2(-look.y, horizontal)), -85.0, 85.0);
        double yaw = (double)initialBody + ShahedTargetPose.wrap(approachYaw - (double)initialBody) + ShahedTargetPose.wrap(wantedYaw - approachYaw);
        double lookIn = ShahedTiming.smooth(0.0, 0.35, seconds);
        double body = ShahedTargetPose.lerp(initialBody, yaw, ShahedTiming.smooth(0.04, 0.6, seconds));
        double head = ShahedTargetPose.lerp(initialBody + initialHead, yaw, lookIn);
        double pitch = ShahedTargetPose.lerp(initialPitch, wantedPitch, lookIn);
        return new ShahedTargetPose(feet, (float)body, (float)Math.clamp(head - body, -85.0, 85.0), (float)pitch, initialStride + (float)(Math.PI * 4 * gait.advance / 0.6662), (float)(0.65 * gait.weight));
    }

    static double yawOf(Vec3 look, double fallback) {
        return Math.hypot(look.x, look.z) < 1.0E-4 ? fallback : Math.toDegrees(Math.atan2(-look.x, look.z));
    }

    private static double lerp(double start, double end, double amount) {
        return start + amount * (end - start);
    }

    private static double wrap(double angle) {
        return angle - 360.0 * Math.floor((angle + 180.0) / 360.0);
    }

    static Gait gait(double seconds) {
        double t = seconds - 0.2;
        if (t <= 0.0) {
            return new Gait(0.0, 0.0);
        }
        if (t >= 1.1) {
            return new Gait(1.0, 0.0);
        }
        double brakeStart = 0.78;
        double length = 0.8150000000000001;
        if (t < 0.25) {
            return new Gait(t * t / (0.5 * length), t / 0.25);
        }
        if (t <= brakeStart) {
            return new Gait((t - 0.125) / length, 1.0);
        }
        double remain = 1.1 - t;
        return new Gait(1.0 - remain * remain / (0.64 * length), remain / 0.32);
    }

    record Gait(double advance, double weight) {
    }
}

