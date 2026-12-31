package local.killeffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Small procedural modelling helpers shared by the missile and FPV drone models. */
final class MeshKit {
    private MeshKit() {
    }

    /** Body of revolution around an axis parallel to X through (cy, cz). stations: {x, radius, material}. */
    static void lathe(List<ShahedMesh.Face> out, double[][] stations, int sides, double cy, double cz, int piece, double pieceBelowX, int pieceBelow) {
        for (int i = 1; i < stations.length; ++i) {
            double x0 = stations[i - 1][0];
            double x1 = stations[i][0];
            double r0 = stations[i - 1][1];
            double r1 = stations[i][1];
            int material = (int)stations[i - 1][2];
            int id = x1 <= pieceBelowX ? pieceBelow : piece;
            for (int j = 0; j < sides; ++j) {
                double a = Math.PI * 2 * (double)j / (double)sides;
                double b = Math.PI * 2 * (double)((j + 1) % sides) / (double)sides;
                ShahedMesh.face(out, ring(x0, r0, a, cy, cz), ring(x1, r1, a, cy, cz), ring(x1, r1, b, cy, cz), ring(x0, r0, b, cy, cz), false, material, id);
            }
        }
    }

    /** Flat disc closing a lathe end; facing -X when {@code back}. */
    static void disc(List<ShahedMesh.Face> out, double x, double radius, int sides, double cy, double cz, boolean back, int material, int piece) {
        Vec3 center = new Vec3(x, cy, cz);
        for (int j = 0; j < sides; ++j) {
            double a = Math.PI * 2 * (double)j / (double)sides;
            double b = Math.PI * 2 * (double)((j + 1) % sides) / (double)sides;
            Vec3 pa = ring(x, radius, a, cy, cz);
            Vec3 pb = ring(x, radius, b, cy, cz);
            ShahedMesh.face(out, center, pa, pb, pb, !back, material, piece);
        }
    }

    static Vec3 ring(double x, double radius, double angle, double cy, double cz) {
        return new Vec3(x, cy + radius * Math.sin(angle), cz + radius * Math.cos(angle));
    }

    /** Box from a centre and three half-extent vectors (ux, uy, uz must be right handed). */
    static void box(List<ShahedMesh.Face> out, Vec3 c, Vec3 ux, Vec3 uy, Vec3 uz, int material, int piece) {
        side(out, c, ux, uy, uz, material, piece);
        side(out, c, uy, uz, ux, material, piece);
        side(out, c, uz, ux, uy, material, piece);
    }

    static void box(List<ShahedMesh.Face> out, double cx, double cy, double cz, double hx, double hy, double hz, int material, int piece) {
        box(out, new Vec3(cx, cy, cz), new Vec3(hx, 0.0, 0.0), new Vec3(0.0, hy, 0.0), new Vec3(0.0, 0.0, hz), material, piece);
    }

    /** The +A and -A faces of a box whose other half-extents are B and C (A = B x C direction). */
    private static void side(List<ShahedMesh.Face> out, Vec3 c, Vec3 a, Vec3 b, Vec3 cc, int material, int piece) {
        Vec3 p = c.add(a);
        ShahedMesh.face(out, p.subtract(b).subtract(cc), p.add(b).subtract(cc), p.add(b).add(cc), p.subtract(b).add(cc), false, material, piece);
        Vec3 q = c.subtract(a);
        ShahedMesh.face(out, q.subtract(b).subtract(cc), q.add(b).subtract(cc), q.add(b).add(cc), q.subtract(b).add(cc), true, material, piece);
    }

    /** Upright cylinder (axis Y), closed at both ends. */
    static void cylinderY(List<ShahedMesh.Face> out, double cx, double y0, double y1, double cz, double radius, int sides, int material, int piece) {
        Vec3 top = new Vec3(cx, y1, cz);
        Vec3 bottom = new Vec3(cx, y0, cz);
        for (int j = 0; j < sides; ++j) {
            double a = Math.PI * 2 * (double)j / (double)sides;
            double b = Math.PI * 2 * (double)((j + 1) % sides) / (double)sides;
            Vec3 a0 = new Vec3(cx + radius * Math.cos(a), y0, cz + radius * Math.sin(a));
            Vec3 b0 = new Vec3(cx + radius * Math.cos(b), y0, cz + radius * Math.sin(b));
            Vec3 a1 = new Vec3(a0.x, y1, a0.z);
            Vec3 b1 = new Vec3(b0.x, y1, b0.z);
            ShahedMesh.face(out, a0, a1, b1, b0, false, material, piece);
            ShahedMesh.face(out, top, b1, a1, a1, false, material, piece);
            ShahedMesh.face(out, bottom, a0, b0, b0, false, material, piece);
        }
    }

    /** Rotates every face about the Z axis (pitch) and rebuilds paint/normals. */
    static List<ShahedMesh.Face> pitched(List<ShahedMesh.Face> faces, double angle) {
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        ArrayList<ShahedMesh.Face> out = new ArrayList<ShahedMesh.Face>(faces.size());
        for (ShahedMesh.Face f : faces) {
            ShahedMesh.face(out, rotZ(f.a(), sin, cos), rotZ(f.b(), sin, cos), rotZ(f.c(), sin, cos), rotZ(f.d(), sin, cos), false, f.material(), f.piece());
        }
        return out;
    }

    static Vec3 rotZ(Vec3 p, double sin, double cos) {
        return new Vec3(p.x * cos - p.y * sin, p.x * sin + p.y * cos, p.z);
    }

    /** Collects the faces of one piece id into a detachable fragment with glowing torn edges near {@code tear}. */
    static ShahedMesh.Piece piece(List<ShahedMesh.Face> airframe, int id, Vec3 tear, double glowRadius) {
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>();
        Vec3 sum = Vec3.ZERO;
        for (ShahedMesh.Face f : airframe) {
            if (f.piece() != id) continue;
            faces.add(f.withEdge(Math.max(0.0, f.center().distanceTo(tear) - glowRadius)));
            sum = sum.add(f.center());
        }
        if (faces.isEmpty()) {
            throw new IllegalStateException("model has no faces for piece " + id);
        }
        return new ShahedMesh.Piece(sum.scale(1.0 / (double)faces.size()), List.copyOf(faces));
    }

    /** Small torn skin fragment: a fan of triangles around {@code center}, bent with the given curvature radius. */
    static ShahedMesh.Piece shard(Random random, int id, Vec3 center, Vec3 normal, Vec3 tangent, double radius, double curvature, int material) {
        Vec3 bitangent = normal.cross(tangent).normalize();
        int sides = 5 + random.nextInt(2);
        Vec3[] rim = new Vec3[sides];
        for (int j = 0; j < sides; ++j) {
            double a = Math.PI * 2 * ((double)j + 0.6 * (double)random.nextFloat()) / (double)sides;
            double r = radius * (0.55 + 0.6 * (double)random.nextFloat());
            double bend = r * Math.sin(a);
            double curve = curvature <= 0.0 ? 0.0 : -bend * bend / (2.0 * curvature);
            rim[j] = center.add(bitangent.scale(r * Math.cos(a))).add(tangent.scale(bend)).add(normal.scale(curve));
        }
        ArrayList<ShahedMesh.Face> faces = new ArrayList<ShahedMesh.Face>(sides);
        for (int j = 0; j < sides; ++j) {
            Vec3 a = rim[j];
            Vec3 b = rim[(j + 1) % sides];
            faces.add(ShahedMesh.makeFace(center, a, b, b, false, material, id, center.add(a).add(b).scale(0.3333333333333333), 0.02));
        }
        return new ShahedMesh.Piece(center, List.copyOf(faces));
    }
}
