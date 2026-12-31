package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Short-range ballistic missile: ogive nose, marking bands, cable duct, four tail fins and an engine nozzle. */
final class MissileMesh {
    static final double RADIUS = 0.34;
    static final double TAIL_X = -2.8;
    static final double NOSE_X = 2.8;
    private static final double TAIL_CUT = -1.6;
    private static final int SIDES = 28;
    static final List<ShahedMesh.Face> AIRFRAME = MissileMesh.airframe();
    static final FaceBatch AIRFRAME_BATCH = new FaceBatch(AIRFRAME);
    static final List<ShahedMesh.Piece> PIECES = MissileMesh.pieces();
    static final StrikeKind.Rotor[] ROTORS = new StrikeKind.Rotor[0];

    private MissileMesh() {
    }

    private static List<ShahedMesh.Face> airframe() {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        ArrayList<double[]> stations = new ArrayList<double[]>();
        // engine nozzle and boat tail
        stations.add(new double[]{TAIL_X, 0.2, 102.0});
        stations.add(new double[]{-2.64, 0.27, 102.0});
        stations.add(new double[]{-2.6, 0.3, 114.0});
        stations.add(new double[]{-2.56, RADIUS, 100.0});
        // cylindrical body with service rings
        stations.add(new double[]{-2.1, RADIUS, 100.0});
        stations.add(new double[]{TAIL_CUT, RADIUS, 114.0});
        stations.add(new double[]{-1.57, RADIUS, 100.0});
        stations.add(new double[]{-0.8, RADIUS, 100.0});
        stations.add(new double[]{-0.1, RADIUS, 114.0});
        stations.add(new double[]{-0.07, RADIUS, 100.0});
        stations.add(new double[]{0.5, RADIUS, 103.0});
        stations.add(new double[]{0.62, RADIUS, 104.0});
        stations.add(new double[]{0.7, RADIUS, 103.0});
        stations.add(new double[]{0.82, RADIUS, 100.0});
        // ogive nose cone
        double base = 0.9;
        double length = NOSE_X - base;
        double[] along = new double[]{0.0, 0.12, 0.25, 0.38, 0.5, 0.62, 0.72, 0.81, 0.89, 0.95, 0.985, 1.0};
        for (int i = 0; i < along.length; ++i) {
            double u = along[i];
            double radius = u >= 1.0 ? 0.0 : RADIUS * Math.pow(1.0 - Math.pow(u, 1.7), 0.8);
            stations.add(new double[]{base + length * u, radius, u < 0.25 ? 100.0 : (u < 0.95 ? 101.0 : 102.0)});
        }
        MeshKit.lathe(faces, stations.toArray(new double[0][]), SIDES, 0.0, 0.0, 0, TAIL_CUT, 3);
        MeshKit.disc(faces, TAIL_X, 0.2, SIDES, 0.0, 0.0, true, 102, 3);
        // cable ducts along the body
        MeshKit.box(faces, -0.95, RADIUS + 0.018, 0.0, 1.45, 0.022, 0.05, 100, 0);
        MeshKit.box(faces, -0.95, -RADIUS - 0.018, 0.0, 1.45, 0.022, 0.05, 100, 0);
        // four swept tail fins, set at 45 degrees
        for (int i = 0; i < 4; ++i) {
            double angle = Math.PI * 0.25 + Math.PI * 0.5 * (double)i;
            MissileMesh.fin(faces, angle, Math.cos(angle) < 0.0 ? 1 : 2);
        }
        return List.copyOf(faces);
    }

    private static void fin(List<ShahedMesh.Face> out, double angle, int piece) {
        Vec3 radial = new Vec3(0.0, Math.sin(angle), Math.cos(angle));
        Vec3 normal = new Vec3(0.0, Math.cos(angle), -Math.sin(angle)).scale(0.022);
        double rootIn = RADIUS - 0.02;
        double tip = RADIUS + 0.5;
        Vec3 rootTrail = radial.scale(rootIn).add(-2.58, 0.0, 0.0);
        Vec3 rootLead = radial.scale(rootIn).add(-1.78, 0.0, 0.0);
        Vec3 tipTrail = radial.scale(tip).add(-2.58, 0.0, 0.0);
        Vec3 tipLead = radial.scale(tip).add(-2.28, 0.0, 0.0);
        Vec3[] lower = new Vec3[]{rootTrail.subtract(normal), rootLead.subtract(normal), tipLead.subtract(normal), tipTrail.subtract(normal)};
        Vec3[] upper = new Vec3[]{rootTrail.add(normal), rootLead.add(normal), tipLead.add(normal), tipTrail.add(normal)};
        ShahedMesh.face(out, upper[0], upper[1], upper[2], upper[3], true, 102, piece);
        ShahedMesh.face(out, lower[0], lower[1], lower[2], lower[3], false, 102, piece);
        for (int i = 0; i < 4; ++i) {
            int next = (i + 1) % 4;
            ShahedMesh.face(out, lower[i], lower[next], upper[next], upper[i], true, 114, piece);
        }
    }

    private static List<ShahedMesh.Piece> pieces() {
        ArrayList<ShahedMesh.Piece> pieces = new ArrayList<ShahedMesh.Piece>(11);
        pieces.add(MeshKit.piece(AIRFRAME, 1, new Vec3(-2.2, 0.0, -RADIUS), 0.3));
        pieces.add(MeshKit.piece(AIRFRAME, 2, new Vec3(-2.2, 0.0, RADIUS), 0.3));
        pieces.add(MeshKit.piece(AIRFRAME, 3, new Vec3(TAIL_CUT, 0.0, 0.0), RADIUS + 0.02));
        Random random = new Random(7723L);
        for (int id = 4; id < 12; ++id) {
            double x = -1.5 + (double)random.nextFloat() * 3.2;
            double around = Math.PI * 2 * (double)random.nextFloat();
            double radius = x > 0.9 ? RADIUS * 0.7 : RADIUS;
            Vec3 normal = new Vec3(0.0, Math.sin(around), Math.cos(around));
            Vec3 center = normal.scale(radius).add(x, 0.0, 0.0);
            Vec3 tangent = normal.cross(new Vec3(1.0, 0.0, 0.0));
            pieces.add(MeshKit.shard(random, id, center, normal, tangent, 0.2 + (double)random.nextFloat() * 0.26, radius, id % 3 == 0 ? 114 : 100));
        }
        return List.copyOf(pieces);
    }
}
