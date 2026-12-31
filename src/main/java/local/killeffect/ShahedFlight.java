package local.killeffect;

import net.minecraft.world.phys.Vec3;

final class ShahedFlight {
    static final double NOSE_OFFSET = 1.72;
    private static final int SEGMENTS = 256;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final long FRAME_STEP_NANOS = 30000000L;
    /** Share of the shark's path parameter spent swimming under the ground before the breach. */
    private static final double SHARK_RUN = 0.6;
    /** Van timeline as shares of the drive: arrival, the grab, and pulling away. */
    private static final double VAN_ARRIVE = VanScene.ARRIVE;
    private static final double VAN_GRAB = VanScene.INSIDE;
    private static final double VAN_LEAVE = VanScene.LEAVE;
    private final Vec3 start;
    private final Vec3 climb;
    private final Vec3 dive;
    private final Vec3 end;
    private final Vec3 impact;
    private final Vec3 impactForward;
    private final double[] distances = new double[257];
    private final StrikeKind kind;
    private final Vec3 weave;
    private final double weavePhase;
    /** Fish paths: leap start, breach point and re-entry point (model origin positions). */
    private Vec3 leapStart = Vec3.ZERO;
    private Vec3 breach = Vec3.ZERO;
    private Vec3 reentry = Vec3.ZERO;
    private double leapHeight;
    private long emergeNanos;
    private long biteNanos = Long.MAX_VALUE;

    ShahedFlight(Vec3 cameraOffset, float targetHeight, boolean approachesFromLeft) {
        this(cameraOffset, targetHeight, approachesFromLeft, StrikeKind.SHAHED);
    }

    ShahedFlight(Vec3 cameraOffset, float targetHeight, boolean approachesFromLeft, StrikeKind kind) {
        this.kind = kind;
        Vec3 flat = new Vec3(cameraOffset.x, 0.0, cameraOffset.z);
        Vec3 towardCamera = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        Vec3 away = towardCamera.scale(-1.0);
        Vec3 across = new Vec3(-towardCamera.z, 0.0, towardCamera.x).scale(approachesFromLeft ? 1.0 : -1.0);
        this.weave = across;
        this.weavePhase = approachesFromLeft ? 0.4 : 2.1;
        switch (kind) {
            case BALLISTIC -> {
                // steep, almost straight re-entry from high altitude with a slight ballistic curve
                this.impact = new Vec3(0.0, 0.3, 0.0);
                this.start = away.scale(30.0).add(across.scale(-9.0)).add(0.0, 88.0, 0.0);
                Vec3 line = this.start.subtract(this.impact);
                this.climb = this.impact.add(line.scale(0.66)).add(across.scale(1.5)).add(0.0, 2.5, 0.0);
                this.dive = this.impact.add(line.scale(0.3)).add(0.0, 1.0, 0.0);
            }
            case FPV -> {
                // low, fast, weaving run that pops up and dives on the target
                this.impact = new Vec3(0.0, (double)Math.max(0.45f, targetHeight * 0.6f), 0.0);
                this.start = away.scale(36.0).add(across.scale(-11.0)).add(0.0, 9.5, 0.0);
                this.climb = away.scale(15.0).add(across.scale(9.5)).add(0.0, 2.2, 0.0);
                Vec3 heading = new Vec3(this.climb.x, 0.0, this.climb.z).normalize();
                this.dive = this.impact.add(heading.scale(5.2)).add(0.0, 4.4, 0.0);
            }
            case KARAS -> {
                // a leap out of the ground: one parabola from the breach point onto the target
                this.impact = new Vec3(0.0, (double)Math.max(0.5f, targetHeight * 0.55f), 0.0);
                this.leapStart = away.scale(3.0).add(across.scale(-8.5)).add(0.0, -1.3, 0.0);
                this.leapHeight = 6.2;
                Vec3 fall = this.impact.subtract(this.leapStart).add(0.0, -4.0 * this.leapHeight, 0.0).normalize();
                this.reentry = this.impact.subtract(fall.scale(kind.noseOffset));
                this.breach = this.leapStart;
                this.start = this.leapStart;
                this.climb = this.leapStart;
                this.dive = this.impact.subtract(fall);
            }
            case SHARK -> {
                // circles in under the ground with only the fin showing, breaches through the target, dives back in
                this.leapStart = away.scale(5.0).add(across.scale(-10.0)).add(0.0, -0.95, 0.0);
                Vec3 flatRun = new Vec3(-this.leapStart.x, 0.0, -this.leapStart.z).normalize();
                this.breach = flatRun.scale(-3.3).add(0.0, -0.95, 0.0);
                this.reentry = flatRun.scale(3.6).add(0.0, -2.4, 0.0);
                this.leapHeight = 2.9;
                this.impact = new Vec3(this.reentry.x * 0.8, 0.15, this.reentry.z * 0.8);
                this.start = this.leapStart;
                this.climb = this.breach;
                this.dive = this.reentry.subtract(flatRun).add(0.0, 1.0, 0.0);
            }
            case VAN -> {
                // drives in across the view, stops beside the target with its door towards it, then leaves
                Vec3 stop = away.scale(1.75);
                this.breach = stop;
                this.leapStart = stop.add(across.scale(-26.0));
                this.reentry = stop.add(across.scale(46.0));
                this.impact = new Vec3(this.reentry.x, 0.3, this.reentry.z);
                this.start = this.leapStart;
                this.climb = stop;
                this.dive = this.reentry.subtract(across);
                this.biteNanos = Math.round(1.9E9 * VAN_GRAB);
            }
            default -> {
                this.impact = new Vec3(0.0, (double)Math.max(0.5f, targetHeight * 0.55f), 0.0);
                this.start = away.scale(34.0).add(across.scale(-6.0)).add(0.0, 16.0, 0.0);
                this.climb = away.scale(14.0).add(across.scale(16.0)).add(0.0, 15.0, 0.0);
                Vec3 diveHeading = new Vec3(this.climb.x, 0.0, this.climb.z).normalize();
                this.dive = this.impact.add(diveHeading.scale(6.5)).add(0.0, 9.5, 0.0);
            }
        }
        this.impactForward = (kind == StrikeKind.SHARK || kind == StrikeKind.VAN ? this.reentry : this.impact).subtract(this.dive).normalize();
        this.end = this.impact.subtract(this.impactForward.scale(kind.noseOffset));
        Vec3 previous = this.start;
        for (int i = 1; i <= 256; ++i) {
            Vec3 next = this.position((double)i / 256.0);
            this.distances[i] = this.distances[i - 1] + previous.distanceTo(next);
            previous = next;
        }
        if (kind == StrikeKind.SHARK) {
            // when does the shark break the surface, and when do the jaws reach the victim?
            Vec3 victim = new Vec3(0.0, (double)Math.max(0.5f, targetHeight * 0.55f), 0.0);
            boolean surfaced = false;
            for (long time = 0L; time <= 1900000000L; time += 10000000L) {
                Vec3 point = this.sample(time);
                if (!surfaced && time > 600000000L && point.y > -0.35) {
                    surfaced = true;
                    this.emergeNanos = time;
                }
                // the jaws run about two blocks ahead of the model origin
                if (surfaced && this.biteNanos == Long.MAX_VALUE && point.distanceToSqr(victim) <= 4.4) {
                    this.biteNanos = time;
                }
            }
        }
    }

    StrikeKind kind() {
        return this.kind;
    }

    /** Where the van parks, relative to the effect origin. */
    Vec3 stopPoint() {
        return this.breach;
    }

    /** Horizontal direction the van drives in. */
    Vec3 driveDirection() {
        return new Vec3(this.impactForward.x, 0.0, this.impactForward.z).normalize();
    }

    /** Engine time at which a fish breaks the surface (0 for the carp, which starts its leap at once). */
    long emergeNanos() {
        return this.emergeNanos;
    }

    /** Engine time after which the replayed victim is gone (the shark's bite); never for other effects. */
    long biteNanos() {
        return this.biteNanos;
    }

    /** Where a fish breaks the ground surface, relative to the effect origin. */
    Vec3 breachPoint() {
        return new Vec3(this.breach.x, 0.0, this.breach.z);
    }

    /** Where the shark dives back in, relative to the effect origin. */
    Vec3 reentryPoint() {
        return new Vec3(this.reentry.x, 0.0, this.reentry.z);
    }

    Vec3 impactPoint() {
        return this.impact;
    }

    Vec3 approachStart() {
        return this.start;
    }

    Vec3 retreatDirection() {
        if (this.kind == StrikeKind.VAN) {
            // the victim backs away from the van that has pulled up
            return new Vec3(-this.breach.x, 0.0, -this.breach.z).normalize();
        }
        return new Vec3(this.impactForward.x, 0.0, this.impactForward.z).normalize();
    }

    /** Position of the model origin at an engine time, clamped to the flight. */
    Vec3 positionAt(long elapsedNanos) {
        return this.sample(Math.clamp(elapsedNanos, 0L, 1900000000L));
    }

    private Vec3 sample(long elapsedNanos) {
        double time = Math.clamp((double)elapsedNanos / 1.9E9, 0.0, 1.0);
        if (this.kind == StrikeKind.VAN) {
            // brake to a halt beside the target, wait, then accelerate away
            if (time < VAN_ARRIVE) {
                double u = 1.0 - time / VAN_ARRIVE;
                return this.leapStart.lerp(this.breach, 1.0 - u * u);
            }
            if (time < VAN_LEAVE) {
                return this.breach;
            }
            double v = (time - VAN_LEAVE) / (1.0 - VAN_LEAVE);
            return this.breach.lerp(this.reentry, v * v);
        }
        double distance = this.distances[256] * (0.55 * time + 0.45 * time * time);
        int low = 0;
        int high = 256;
        while (high - low > 1) {
            int mid = low + high >>> 1;
            if (this.distances[mid] <= distance) {
                low = mid;
                continue;
            }
            high = mid;
        }
        double span = this.distances[high] - this.distances[low];
        double t = ((double)low + (span > 1.0E-6 ? (distance - this.distances[low]) / span : 0.0)) / 256.0;
        Vec3 point = this.position(t);
        if (this.kind.cold && this.kind != StrikeKind.VAN) {
            // tail-beat: the whole body snakes a little from side to side
            double beat = this.kind == StrikeKind.SHARK ? 0.16 : 0.12;
            Vec3 side = new Vec3(-this.impactForward.z, 0.0, this.impactForward.x);
            point = point.add(side.scale(beat * Math.sin(time * (this.kind == StrikeKind.SHARK ? 26.0 : 34.0) + this.weavePhase)));
        }
        if (this.kind == StrikeKind.FPV) {
            // pilot corrections: lateral weave and bobbing that die out before the final dive
            double fade = 1.0 - ShahedTiming.smooth(0.62, 0.97, time);
            double ease = ShahedTiming.smooth(0.0, 0.12, time) * fade;
            point = point.add(this.weave.scale(0.75 * ease * Math.sin(time * 15.5 + this.weavePhase))).add(0.0, 0.38 * ease * Math.sin(time * 22.0 + 2.0 * this.weavePhase), 0.0);
        }
        return point;
    }

    private Vec3 position(double t) {
        if (this.kind == StrikeKind.VAN) {
            return t < 0.5 ? this.leapStart.lerp(this.breach, t * 2.0) : this.breach.lerp(this.reentry, (t - 0.5) * 2.0);
        }
        if (this.kind == StrikeKind.KARAS) {
            return this.leapStart.lerp(this.reentry, t).add(0.0, 4.0 * this.leapHeight * t * (1.0 - t), 0.0);
        }
        if (this.kind == StrikeKind.SHARK) {
            if (t < SHARK_RUN) {
                double u = t / SHARK_RUN;
                return this.leapStart.lerp(this.breach, u).add(this.weave.scale(2.4 * Math.sin(Math.PI * u) * (1.0 - u)));
            }
            double v = (t - SHARK_RUN) / (1.0 - SHARK_RUN);
            return this.breach.lerp(this.reentry, v).add(0.0, 4.0 * this.leapHeight * v * (1.0 - v), 0.0);
        }
        double u = 1.0 - t;
        return this.start.scale(u * u * u).add(this.climb.scale(3.0 * u * u * t)).add(this.dive.scale(3.0 * u * t * t)).add(this.end.scale(t * t * t));
    }

    Frame frame(long elapsedNanos, double phase) {
        long time = Math.clamp(elapsedNanos, 0L, 1900000000L);
        Vec3 current = this.sample(time);
        Vec3 previous = this.sample(time - 30000000L);
        Vec3 next = this.sample(time + 30000000L);
        Vec3 tangent = next.subtract(previous);
        Vec3 forward = tangent.lengthSqr() < 1.0E-8 ? this.impactForward : tangent.normalize();
        Vec3 side = forward.cross(UP);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : side.normalize();
        Vec3 up = side.cross(forward).normalize();
        Vec3 acceleration = previous.add(next).subtract(current.scale(2.0)).scale(1111.111111111111);
        double t = (double)time * 1.0E-9;
        double bank = Math.clamp(0.75 * Math.atan2(acceleration.dot(side), 9.8), -0.8, 0.8) + 0.05 * Math.sin(6.1 * t + phase) + 0.025 * Math.sin(14.3 * t + 2.0 * phase);
        if (this.kind == StrikeKind.VAN) {
            // a road vehicle stays level
            bank = 0.0;
        }
        if (this.kind == StrikeKind.BALLISTIC) {
            // spin-stabilised body: slow roll instead of banking
            bank = 0.9 * t + phase;
        }
        Vec3 rolledUp = up.scale(Math.cos(bank)).add(side.scale(Math.sin(bank)));
        Vec3 rolledSide = forward.cross(rolledUp).normalize();
        double pitch = 0.02 * Math.sin(9.7 * t + 3.0 * phase);
        if (this.kind == StrikeKind.VAN) {
            // nose dips under braking and lifts when pulling away
            pitch = Math.clamp(acceleration.dot(forward) * 0.0022, -0.05, 0.04);
        }
        Vec3 pitchedForward = forward.scale(Math.cos(pitch)).add(rolledUp.scale(Math.sin(pitch))).normalize();
        Vec3 pitchedUp = rolledSide.cross(pitchedForward).normalize();
        return new Frame(current, pitchedForward, pitchedUp, rolledSide);
    }

    record Frame(Vec3 position, Vec3 forward, Vec3 up, Vec3 side) {
        Vec3 rotate(Vec3 point) {
            return this.forward.scale(point.x).add(this.up.scale(point.y)).add(this.side.scale(point.z));
        }
    }
}

