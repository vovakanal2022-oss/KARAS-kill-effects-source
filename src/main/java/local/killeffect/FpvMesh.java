package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * FPV attack quadcopter: carbon X-frame, four motors with spinning props, battery, camera,
 * video antenna and an RPG warhead with contact wires strapped underneath.
 */
final class FpvMesh {
    /** Nose-down attitude of a quad flying fast forward. */
    static final double TILT = Math.toRadians(-22.0);
    private static final double ARM = 0.33;
    private static final double WARHEAD_Y = -0.092;
    static final List<ShahedMesh.Face> AIRFRAME = MeshKit.pitched(FpvMesh.airframe(), TILT);
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final List<ShahedMesh.Piece> PIECES = FpvMesh.pieces();
    static final StrikeKind.Rotor[] ROTORS = FpvMesh.rotors();

    private FpvMesh() {
    }

    private static List<ShahedMesh.Face> airframe() {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        // frame plates
        MeshKit.box(faces, 0.0, -0.018, 0.0, 0.21, 0.011, 0.085, 105, 3);
        MeshKit.box(faces, -0.01, 0.046, 0.0, 0.175, 0.009, 0.07, 105, 3);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                MeshKit.box(faces, 0.15 * (double)sx, 0.014, 0.055 * (double)sz, 0.008, 0.024, 0.008, 114, 3);
            }
        }
        // arms, motors and prop nuts
        double diagonal = Math.sqrt(0.5);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int piece = sz < 0 ? 1 : 2;
                Vec3 along = new Vec3(diagonal * (double)sx, 0.0, diagonal * (double)sz);
                Vec3 up = new Vec3(0.0, 1.0, 0.0);
                Vec3 across = along.cross(up);
                Vec3 middle = along.scale(0.255).add(0.0, -0.016, 0.0);
                MeshKit.box(faces, middle, along.scale(0.215), up.scale(0.012), across.scale(0.03), 105, piece);
                double mx = ARM * (double)sx;
                double mz = ARM * (double)sz;
                MeshKit.cylinderY(faces, mx, -0.004, 0.02, mz, 0.058, 12, 112, piece);
                MeshKit.cylinderY(faces, mx, 0.02, 0.078, mz, 0.05, 12, 106, piece);
                MeshKit.cylinderY(faces, mx, 0.078, 0.1, mz, 0.014, 8, 114, piece);
            }
        }
        // battery with label and strap
        MeshKit.box(faces, -0.02, 0.103, 0.0, 0.165, 0.047, 0.06, 107, 3);
        MeshKit.box(faces, -0.05, 0.103, 0.0, 0.07, 0.0485, 0.0615, 108, 3);
        MeshKit.box(faces, 0.075, 0.1, 0.0, 0.016, 0.052, 0.066, 112, 3);
        // camera pod and lens
        MeshKit.box(faces, 0.215, 0.03, 0.0, 0.032, 0.032, 0.036, 112, 3);
        MeshKit.box(faces, 0.252, 0.036, 0.0, 0.008, 0.019, 0.019, 113, 3);
        // video antenna on a stalk, receiver whiskers
        MeshKit.box(faces, new Vec3(-0.215, 0.15, 0.035), new Vec3(0.006, 0.0, 0.0), new Vec3(-0.02, 0.1, 0.0), new Vec3(0.0, 0.0, 0.006), 112, 3);
        MeshKit.cylinderY(faces, -0.236, 0.245, 0.275, 0.035, 0.026, 10, 111, 3);
        MeshKit.box(faces, new Vec3(-0.2, 0.07, -0.05), new Vec3(0.004, 0.0, 0.0), new Vec3(-0.03, 0.05, -0.03), new Vec3(0.0, 0.0, 0.004), 112, 3);
        // warhead: sustainer tube, shaped charge body, ballistic cone and fuze
        double[][] warhead = new double[][]{
            {-0.44, 0.0, 114.0}, {-0.435, 0.024, 114.0}, {-0.4, 0.031, 109.0}, {0.02, 0.031, 109.0}, {0.06, 0.04, 109.0},
            {0.13, 0.082, 109.0}, {0.2, 0.104, 109.0}, {0.3, 0.108, 111.0}, {0.325, 0.108, 109.0}, {0.42, 0.104, 109.0},
            {0.56, 0.074, 109.0}, {0.7, 0.042, 110.0}, {0.74, 0.033, 110.0}, {0.8, 0.03, 114.0}, {0.86, 0.022, 114.0}, {0.885, 0.0, 114.0}};
        MeshKit.lathe(faces, warhead, 16, WARHEAD_Y, 0.0, 0, -9.0, 0);
        // zip ties holding the warhead, contact wires in front of the fuze
        MeshKit.box(faces, -0.12, -0.06, 0.0, 0.011, 0.062, 0.05, 111, 3);
        MeshKit.box(faces, 0.1, -0.06, 0.0, 0.011, 0.068, 0.092, 111, 3);
        for (int side = -1; side <= 1; side += 2) {
            MeshKit.box(faces, new Vec3(0.95, WARHEAD_Y, 0.03 * (double)side), new Vec3(0.075, 0.0, 0.018 * (double)side), new Vec3(0.0, 0.004, 0.0), new Vec3(0.0, 0.0, 0.004), 110, 0);
        }
        return faces;
    }

    private static StrikeKind.Rotor[] rotors() {
        StrikeKind.Rotor[] rotors = new StrikeKind.Rotor[4];
        double sin = Math.sin(TILT);
        double cos = Math.cos(TILT);
        int i = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                Vec3 hub = MeshKit.rotZ(new Vec3(ARM * (double)sx, 0.094, ARM * (double)sz), sin, cos);
                rotors[i] = new StrikeKind.Rotor(hub.x, hub.y, hub.z, 1, 0.016, 0.2, sz < 0 ? 1 : 2, 20, 0.9 * (double)i);
                ++i;
            }
        }
        return rotors;
    }

    private static List<ShahedMesh.Piece> pieces() {
        ArrayList<ShahedMesh.Piece> pieces = new ArrayList<ShahedMesh.Piece>(11);
        pieces.add(MeshKit.piece(AIRFRAME, 1, new Vec3(0.0, 0.0, -0.08), 0.06));
        pieces.add(MeshKit.piece(AIRFRAME, 2, new Vec3(0.0, 0.0, 0.08), 0.06));
        pieces.add(MeshKit.piece(AIRFRAME, 3, new Vec3(0.1, -0.06, 0.0), 0.1));
        Random random = new Random(4409L);
        for (int id = 4; id < 12; ++id) {
            Vec3 center = new Vec3((double)random.nextFloat() * 0.6 - 0.25, (double)random.nextFloat() * 0.12 - 0.08, (double)random.nextFloat() * 0.6 - 0.3);
            double lean = Math.PI * 2 * (double)random.nextFloat();
            Vec3 normal = new Vec3(0.35 * Math.cos(lean), 1.0, 0.35 * Math.sin(lean)).normalize();
            Vec3 tangent = normal.cross(new Vec3(1.0, 0.0, 0.0)).normalize();
            boolean casing = id % 2 == 0;
            pieces.add(MeshKit.shard(random, id, center, normal, tangent, 0.07 + (double)random.nextFloat() * 0.07, casing ? 0.11 : 0.0, casing ? 109 : 105));
        }
        return List.copyOf(pieces);
    }
}
