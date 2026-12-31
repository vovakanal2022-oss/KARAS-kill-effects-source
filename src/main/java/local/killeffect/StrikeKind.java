package local.killeffect;

import java.util.List;

/**
 * The selectable strike effects. All of them run on one engine whose internal clock always
 * puts the impact at {@link ShahedTiming#IMPACT_NANOS}; a kind with a different flight time
 * simply stretches the approach part of that clock ({@link #warp}).
 */
public enum StrikeKind {
    SHAHED("shahed", 1.9, 1.0, 1.72, 3.0f, false),
    BALLISTIC("ballistic", 2.7, 1.75, 2.8, 4.0f, false),
    FPV("fpv", 2.5, 0.62, 1.02, 2.2f, false),
    /** Giant crucian carp leaping out of the ground and belly-flopping on the target. */
    KARAS("karas", 2.2, 1.0, 1.25, 0.0f, true),
    /** Shark circling under the ground, then breaching through the target and diving back. */
    SHARK("shark", 3.4, 1.0, 0.0, 0.0f, true),
    /** A minibus pulls up next to the target, the target is taken inside, and the van drives away. */
    VAN("tck", 5.4, 1.0, 0.0, 0.0f, true);

    public final String key;
    final long flightNanos;
    final double blastScale;
    final double noseOffset;
    final float explosionVolume;
    /** Water effects: no fire, smoke, scorch or glowing wreckage. */
    final boolean cold;
    /** The intact model is a closed solid, so faces turned away from the camera are never visible. */
    final boolean closedHull;

    StrikeKind(String key, double flightSeconds, double blastScale, double noseOffset, float explosionVolume, boolean cold) {
        this.cold = cold;
        this.closedHull = !cold || key.equals("tck");
        this.key = key;
        this.flightNanos = Math.round(flightSeconds * 1.0E9);
        this.blastScale = blastScale;
        this.noseOffset = noseOffset;
        this.explosionVolume = explosionVolume;
    }

    /** Real elapsed time -> engine time (impact at 1.9 s, aftermath in real seconds). */
    long warp(long elapsed) {
        if (this == SHAHED || elapsed <= 0L) {
            return elapsed;
        }
        if (elapsed < this.flightNanos) {
            return (long)((double)elapsed * (1.9E9 / (double)this.flightNanos));
        }
        return ShahedTiming.IMPACT_NANOS + (elapsed - this.flightNanos);
    }

    /** Real duration of the whole effect. */
    long endNanos() {
        return this.flightNanos + 9000000000L;
    }

    /** Real duration until the volumetric fire is over. */
    long fireEndNanos() {
        return this.flightNanos + 2300000000L;
    }

    List<ShahedMesh.Face> airframe() {
        return switch (this) {
            case SHAHED -> ShahedMesh.AIRFRAME;
            case BALLISTIC -> MissileMesh.AIRFRAME;
            case FPV -> FpvMesh.AIRFRAME;
            case KARAS -> CarpMesh.AIRFRAME;
            case SHARK -> SharkMesh.AIRFRAME;
            case VAN -> VanMesh.AIRFRAME;
        };
    }

    FaceBatch airframeBatch() {
        return switch (this) {
            case SHAHED -> ShahedMesh.AIRFRAME_BATCH;
            case BALLISTIC -> MissileMesh.AIRFRAME_BATCH;
            case FPV -> FpvMesh.AIRFRAME_BATCH;
            case KARAS -> CarpMesh.AIRFRAME_BATCH;
            case SHARK -> SharkMesh.AIRFRAME_BATCH;
            case VAN -> VanMesh.AIRFRAME_BATCH;
        };
    }

    ShahedMesh.Piece piece(int piece, double seed) {
        return switch (this) {
            case SHAHED -> ShahedMesh.detached(piece, seed);
            case BALLISTIC -> MissileMesh.PIECES.get(piece - 1);
            case FPV -> FpvMesh.PIECES.get(piece - 1);
            case KARAS -> CarpMesh.PIECES.get(piece - 1);
            case SHARK -> SharkMesh.PIECES.get(piece - 1);
            case VAN -> VanMesh.PIECES.get(piece - 1);
        };
    }

    Rotor[] rotors() {
        return switch (this) {
            case SHAHED -> ShahedMesh.ROTORS;
            case BALLISTIC -> MissileMesh.ROTORS;
            case FPV -> FpvMesh.ROTORS;
            case KARAS, SHARK, VAN -> MissileMesh.ROTORS;
        };
    }

    /** A spinning propeller disc. axis: 0 = spins around model X (pusher), 1 = around model Y (lift rotor). */
    record Rotor(double x, double y, double z, int axis, double hub, double radius, int piece, int slices, double phase) {
    }
}
