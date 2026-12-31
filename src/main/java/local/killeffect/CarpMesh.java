package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Crucian carp (карась): deep golden body with a scale pattern, long dorsal fin, forked tail, paired fins and eyes. */
final class CarpMesh {
    private static final int SIDES = 20;
    /** x, half height, half width, vertical offset of the body centre line. */
    private static final double[][] BODY = new double[][]{
        {1.3, 0.0, 0.0, -0.02}, {1.26, 0.09, 0.07, -0.02}, {1.16, 0.2, 0.13, 0.0}, {1.0, 0.32, 0.18, 0.02}, {0.8, 0.43, 0.22, 0.04},
        {0.55, 0.52, 0.25, 0.06}, {0.25, 0.57, 0.26, 0.07}, {-0.05, 0.56, 0.25, 0.06}, {-0.35, 0.49, 0.22, 0.05}, {-0.62, 0.38, 0.17, 0.04},
        {-0.85, 0.26, 0.12, 0.03}, {-1.02, 0.17, 0.08, 0.02}, {-1.14, 0.14, 0.055, 0.02}};
    static final List<ShahedMesh.Face> AIRFRAME = CarpMesh.airframe();
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final List<ShahedMesh.Piece> PIECES = CarpMesh.pieces();

    private CarpMesh() {
    }

    private static Vec3 skin(int station, double angle) {
        double[] s = BODY[station];
        return new Vec3(s[0], s[3] + s[1] * Math.sin(angle), s[2] * Math.cos(angle));
    }

    private static List<ShahedMesh.Face> airframe() {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        for (int i = 1; i < BODY.length; ++i) {
            for (int j = 0; j < SIDES; ++j) {
                double a = Math.PI * 2 * (double)j / (double)SIDES;
                double b = Math.PI * 2 * (double)((j + 1) % SIDES) / (double)SIDES;
                double up = Math.sin((a + Math.PI * 2 * (double)(j + 1) / (double)SIDES) * 0.5);
                // dark back, pale belly, two alternating golds on the flanks as a scale pattern
                int material = up > 0.72 ? 115 : (up < -0.6 ? 118 : ((i + j) % 2 == 0 ? 116 : 117));
                ShahedMesh.face(faces, CarpMesh.skin(i, a), CarpMesh.skin(i - 1, a), CarpMesh.skin(i - 1, b), CarpMesh.skin(i, b), false, material, 3);
            }
        }
        // dorsal fin along the back
        CarpMesh.fin(faces, new double[][]{{0.5, 0.6}, {0.38, 0.94}, {-0.1, 0.98}, {-0.55, 0.78}, {-0.62, 0.44}, {-0.05, 0.6}}, 0.0, 0.0, 3);
        // forked tail
        CarpMesh.fin(faces, new double[][]{{-1.08, 0.02}, {-1.3, 0.3}, {-1.72, 0.62}, {-1.52, 0.04}, {-1.76, -0.56}, {-1.3, -0.27}}, 0.0, 0.0, 3);
        // anal fin
        CarpMesh.fin(faces, new double[][]{{-0.45, -0.38}, {-0.78, -0.2}, {-0.86, -0.56}, {-0.62, -0.62}}, 0.0, 0.0, 3);
        for (int side = -1; side <= 1; side += 2) {
            int piece = side < 0 ? 1 : 2;
            // pectoral and pelvic fins, splayed outwards
            CarpMesh.fin(faces, new double[][]{{0.72, -0.2}, {0.5, -0.24}, {0.24, -0.62}, {0.52, -0.6}}, 0.2 * (double)side, 0.55 * (double)side, piece);
            CarpMesh.fin(faces, new double[][]{{0.02, -0.46}, {-0.2, -0.46}, {-0.36, -0.8}, {-0.1, -0.8}}, 0.14 * (double)side, 0.35 * (double)side, piece);
            // eye: golden ring with a dark pupil, and a gill cover line
            CarpMesh.eye(faces, 0.98, 0.1, 0.185 * (double)side, 0.085, 121, side);
            CarpMesh.eye(faces, 0.985, 0.1, 0.192 * (double)side, 0.045, 120, side);
            ShahedMesh.face(faces, new Vec3(0.74, 0.34, 0.232 * (double)side), new Vec3(0.7, 0.34, 0.24 * (double)side), new Vec3(0.66, -0.2, 0.245 * (double)side), new Vec3(0.7, -0.2, 0.238 * (double)side), false, 115, 3);
        }
        // mouth
        MeshKit.box(faces, 1.285, -0.03, 0.0, 0.012, 0.03, 0.05, 119, 3);
        return List.copyOf(faces);
    }

    /** Thin fin from an outline in the XY plane, pushed sideways by z and leaned by lean * (distance below the first point). */
    private static void fin(List<ShahedMesh.Face> out, double[][] outline, double z, double lean, int piece) {
        Vec3[] points = new Vec3[outline.length];
        for (int i = 0; i < outline.length; ++i) {
            points[i] = new Vec3(outline[i][0], outline[i][1], z + lean * (outline[0][1] - outline[i][1]));
        }
        for (int i = 1; i < points.length - 1; ++i) {
            ShahedMesh.face(out, points[0], points[i], points[i + 1], points[i + 1], false, 119, piece);
        }
    }

    private static void eye(List<ShahedMesh.Face> out, double x, double y, double z, double radius, int material, int side) {
        Vec3 center = new Vec3(x, y, z);
        for (int i = 0; i < 8; ++i) {
            double a = Math.PI * 0.25 * (double)i;
            double b = Math.PI * 0.25 * (double)(i + 1);
            Vec3 pa = new Vec3(x + radius * Math.cos(a), y + radius * Math.sin(a), z);
            Vec3 pb = new Vec3(x + radius * Math.cos(b), y + radius * Math.sin(b), z);
            ShahedMesh.face(out, center, pa, pb, pb, side < 0, material, 3);
        }
    }

    private static List<ShahedMesh.Piece> pieces() {
        ArrayList<ShahedMesh.Piece> pieces = new ArrayList<ShahedMesh.Piece>(11);
        // 1, 2: the paired fins; 3: the whole fish, which bounces and flops after the landing
        pieces.add(MeshKit.piece(AIRFRAME, 1, new Vec3(0.3, -0.4, -0.2), 9.0));
        pieces.add(MeshKit.piece(AIRFRAME, 2, new Vec3(0.3, -0.4, 0.2), 9.0));
        pieces.add(MeshKit.piece(AIRFRAME, 3, Vec3.ZERO, 9.0));
        Random random = new Random(1904L);
        for (int id = 4; id < 12; ++id) {
            double x = -0.6 + (double)random.nextFloat() * 1.3;
            double side = random.nextBoolean() ? 1.0 : -1.0;
            Vec3 normal = new Vec3(0.0, 0.25, side).normalize();
            Vec3 center = new Vec3(x, (double)random.nextFloat() * 0.5 - 0.2, 0.25 * side);
            ShahedMesh.Piece scale = MeshKit.shard(random, id, center, normal, new Vec3(1.0, 0.0, 0.0), 0.09 + (double)random.nextFloat() * 0.07, 0.3, id % 2 == 0 ? 116 : 117);
            pieces.add(scale);
        }
        return List.copyOf(pieces);
    }
}
