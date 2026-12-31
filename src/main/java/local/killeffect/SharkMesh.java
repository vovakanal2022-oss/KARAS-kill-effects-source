package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Great white shark with an open, toothed jaw, countershading, gill slits and the full set of fins. */
final class SharkMesh {
    private static final int SIDES = 20;
    private static final double HINGE_X = 1.5;
    private static final double HINGE_Y = -0.16;
    private static final double GAPE = Math.toRadians(-27.0);
    /** x, half height, half width, vertical offset. */
    private static final double[][] BODY = new double[][]{
        {2.62, 0.0, 0.0, 0.05}, {2.56, 0.07, 0.07, 0.05}, {2.4, 0.17, 0.17, 0.05}, {2.15, 0.28, 0.27, 0.04}, {1.85, 0.38, 0.35, 0.03}, {HINGE_X, 0.46, 0.42, 0.02},
        {1.1, 0.52, 0.46, 0.0}, {0.6, 0.55, 0.47, 0.0}, {0.0, 0.52, 0.43, 0.0}, {-0.6, 0.43, 0.34, 0.01}, {-1.15, 0.31, 0.24, 0.02},
        {-1.65, 0.2, 0.15, 0.03}, {-2.05, 0.13, 0.09, 0.04}, {-2.3, 0.1, 0.06, 0.05}};
    static final List<ShahedMesh.Face> AIRFRAME = SharkMesh.airframe();
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final List<ShahedMesh.Piece> PIECES = SharkMesh.pieces();

    private SharkMesh() {
    }

    private static Vec3 skin(int station, double angle) {
        double[] s = BODY[station];
        return new Vec3(s[0], s[3] + s[1] * Math.sin(angle), s[2] * Math.cos(angle));
    }

    /** Lower-jaw points swing open around the jaw hinge. */
    private static Vec3 jaw(Vec3 p) {
        double sin = Math.sin(GAPE);
        double cos = Math.cos(GAPE);
        double dx = p.x - HINGE_X;
        double dy = p.y - HINGE_Y;
        return new Vec3(HINGE_X + dx * cos - dy * sin, HINGE_Y + dx * sin + dy * cos, p.z);
    }

    private static List<ShahedMesh.Face> airframe() {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        for (int i = 1; i < BODY.length; ++i) {
            boolean head = BODY[i][0] >= HINGE_X;
            for (int j = 0; j < SIDES; ++j) {
                double a = Math.PI * 2 * (double)j / (double)SIDES;
                double b = Math.PI * 2 * (double)((j + 1) % SIDES) / (double)SIDES;
                double up = Math.sin((a + Math.PI * 2 * (double)(j + 1) / (double)SIDES) * 0.5);
                int material = up > -0.22 ? 122 : 123;
                Vec3 p0 = SharkMesh.skin(i, a), p1 = SharkMesh.skin(i - 1, a), p2 = SharkMesh.skin(i - 1, b), p3 = SharkMesh.skin(i, b);
                if (head && up < -0.3) {
                    // lower jaw, opened
                    ShahedMesh.face(faces, SharkMesh.jaw(p0), SharkMesh.jaw(p1), SharkMesh.jaw(p2), SharkMesh.jaw(p3), false, 123, 0);
                    continue;
                }
                ShahedMesh.face(faces, p0, p1, p2, p3, false, material, 0);
            }
        }
        // inside of the mouth: palate under the snout, tongue floor on the jaw, dark red throat
        double jawY = HINGE_Y - 0.06;
        for (int i = 1; i < BODY.length && BODY[i][0] >= HINGE_X; ++i) {
            double x0 = BODY[i][0], x1 = BODY[i - 1][0];
            double w0 = BODY[i][2] * 0.9, w1 = BODY[i - 1][2] * 0.9;
            Vec3 a = new Vec3(x0, jawY, -w0), b = new Vec3(x1, jawY, -w1), c = new Vec3(x1, jawY, w1), d = new Vec3(x0, jawY, w0);
            ShahedMesh.face(faces, a, b, c, d, true, 124, 0);
            ShahedMesh.face(faces, SharkMesh.jaw(a), SharkMesh.jaw(b), SharkMesh.jaw(c), SharkMesh.jaw(d), false, 124, 0);
            if (x1 > 2.5) continue;
            // teeth: upper row points down, lower row points up
            for (int side = -1; side <= 1; side += 2) {
                for (int k = 0; k < 2; ++k) {
                    double t0 = (double)k * 0.5, t1 = t0 + 0.5, tm = t0 + 0.25;
                    Vec3 r0 = new Vec3(x0 + (x1 - x0) * t0, jawY, (w0 + (w1 - w0) * t0) * (double)side);
                    Vec3 r1 = new Vec3(x0 + (x1 - x0) * t1, jawY, (w0 + (w1 - w0) * t1) * (double)side);
                    Vec3 tip = new Vec3(x0 + (x1 - x0) * tm, jawY - 0.13, (w0 + (w1 - w0) * tm) * (double)side * 0.97);
                    ShahedMesh.face(faces, r0, r1, tip, tip, false, 125, 0);
                    Vec3 tipUp = new Vec3(tip.x, jawY + 0.12, tip.z);
                    ShahedMesh.face(faces, SharkMesh.jaw(r0), SharkMesh.jaw(r1), SharkMesh.jaw(tipUp), SharkMesh.jaw(tipUp), false, 125, 0);
                }
            }
        }
        // front teeth across the snout tip and chin
        for (int k = -2; k < 2; ++k) {
            double z0 = (double)k * 0.07, z1 = z0 + 0.07;
            Vec3 r0 = new Vec3(2.42, jawY, z0), r1 = new Vec3(2.42, jawY, z1), tip = new Vec3(2.41, jawY - 0.12, z0 + 0.035);
            ShahedMesh.face(faces, r0, r1, tip, tip, false, 125, 0);
            Vec3 tipUp = new Vec3(2.41, jawY + 0.11, z0 + 0.035);
            ShahedMesh.face(faces, SharkMesh.jaw(r0), SharkMesh.jaw(r1), SharkMesh.jaw(tipUp), SharkMesh.jaw(tipUp), false, 125, 0);
        }
        Vec3 throatTop = new Vec3(HINGE_X, jawY, 0.0);
        ShahedMesh.face(faces, new Vec3(HINGE_X, jawY, -0.38), new Vec3(HINGE_X, jawY, 0.38), SharkMesh.jaw(new Vec3(HINGE_X + 0.5, jawY, 0.3)), SharkMesh.jaw(new Vec3(HINGE_X + 0.5, jawY, -0.3)), false, 124, 0);
        // fins
        SharkMesh.fin(faces, new double[][]{{0.55, 0.5}, {-0.05, 1.42}, {-0.32, 1.38}, {-0.42, 0.5}}, 0.0, 0.0);
        SharkMesh.fin(faces, new double[][]{{-1.3, 0.28}, {-1.5, 0.5}, {-1.62, 0.2}}, 0.0, 0.0);
        SharkMesh.fin(faces, new double[][]{{-1.35, -0.22}, {-1.55, -0.45}, {-1.65, -0.14}}, 0.0, 0.0);
        // crescent tail: long upper lobe, shorter lower lobe
        SharkMesh.fin(faces, new double[][]{{-2.22, 0.05}, {-2.5, 0.42}, {-3.12, 1.1}, {-2.78, 0.2}, {-2.92, -0.62}, {-2.5, -0.22}}, 0.0, 0.0);
        for (int side = -1; side <= 1; side += 2) {
            // swept pectoral fins, angled down and out
            SharkMesh.fin(faces, new double[][]{{1.05, -0.3}, {0.45, -0.34}, {-0.25, -0.98}, {0.1, -0.92}}, 0.4 * (double)side, 1.25 * (double)side);
            SharkMesh.fin(faces, new double[][]{{-0.75, -0.32}, {-1.05, -0.3}, {-1.2, -0.56}, {-0.98, -0.56}}, 0.26 * (double)side, 0.6 * (double)side);
            // eye and gill slits
            Vec3 eye = new Vec3(2.02, 0.19, 0.3 * (double)side);
            for (int i = 0; i < 8; ++i) {
                double a = Math.PI * 0.25 * (double)i, b = Math.PI * 0.25 * (double)(i + 1);
                Vec3 pa = new Vec3(eye.x + 0.055 * Math.cos(a), eye.y + 0.055 * Math.sin(a), eye.z);
                Vec3 pb = new Vec3(eye.x + 0.055 * Math.cos(b), eye.y + 0.055 * Math.sin(b), eye.z);
                ShahedMesh.face(faces, eye, pa, pb, pb, side < 0, 120, 0);
            }
            for (int k = 0; k < 4; ++k) {
                double x = 1.28 - 0.13 * (double)k;
                double z = (0.455 + 0.004 * (double)k) * (double)side;
                ShahedMesh.face(faces, new Vec3(x, 0.2, z), new Vec3(x - 0.035, 0.2, z), new Vec3(x - 0.075, -0.16, z), new Vec3(x - 0.04, -0.16, z), false, 126, 0);
            }
        }
        return List.copyOf(faces);
    }

    private static void fin(List<ShahedMesh.Face> out, double[][] outline, double z, double lean) {
        Vec3[] points = new Vec3[outline.length];
        for (int i = 0; i < outline.length; ++i) {
            points[i] = new Vec3(outline[i][0], outline[i][1], z + lean * (outline[0][1] - outline[i][1]));
        }
        for (int i = 1; i < points.length - 1; ++i) {
            ShahedMesh.face(out, points[0], points[i], points[i + 1], points[i + 1], false, 126, 0);
        }
    }

    /** The shark itself dives back underground; what stays behind are a few lost teeth. */
    private static List<ShahedMesh.Piece> pieces() {
        ArrayList<ShahedMesh.Piece> pieces = new ArrayList<ShahedMesh.Piece>(11);
        Random random = new Random(808L);
        for (int id = 1; id < 12; ++id) {
            Vec3 center = new Vec3((double)random.nextFloat() * 0.6 - 0.3, (double)random.nextFloat() * 0.3, (double)random.nextFloat() * 0.6 - 0.3);
            double lean = Math.PI * 2 * (double)random.nextFloat();
            Vec3 normal = new Vec3(0.4 * Math.cos(lean), 1.0, 0.4 * Math.sin(lean)).normalize();
            Vec3 tangent = normal.cross(new Vec3(1.0, 0.0, 0.0)).normalize();
            pieces.add(MeshKit.shard(random, id, center, normal, tangent, 0.07 + (double)random.nextFloat() * 0.04, 0.0, 125));
        }
        return List.copyOf(pieces);
    }
}
