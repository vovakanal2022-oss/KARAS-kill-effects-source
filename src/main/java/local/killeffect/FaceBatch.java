package local.killeffect;

import java.util.List;

/** Flat, allocation-free copy of a face list for the per-frame hot loop. */
final class FaceBatch {
    final int count;
    /** 12 doubles per face: a, b, c, d. */
    final double[] vertices;
    final double[] normals;
    final double[] centers;
    final int[] material;
    final int[] piece;
    final double[] dust;
    final double[] seams;
    final double[] soot;
    final double[] edge;
    /** exp(-edge / 0.045): how strongly a face glows at a torn edge; constant per face. */
    final double[] ember;

    FaceBatch(List<ShahedMesh.Face> faces) {
        int n = faces.size();
        this.count = n;
        this.vertices = new double[n * 12];
        this.normals = new double[n * 3];
        this.centers = new double[n * 3];
        this.material = new int[n];
        this.piece = new int[n];
        this.dust = new double[n];
        this.seams = new double[n];
        this.soot = new double[n];
        this.edge = new double[n];
        this.ember = new double[n];
        int i = 0;
        for (ShahedMesh.Face f : faces) {
            int v = i * 12;
            this.vertices[v] = f.a().x; this.vertices[v + 1] = f.a().y; this.vertices[v + 2] = f.a().z;
            this.vertices[v + 3] = f.b().x; this.vertices[v + 4] = f.b().y; this.vertices[v + 5] = f.b().z;
            this.vertices[v + 6] = f.c().x; this.vertices[v + 7] = f.c().y; this.vertices[v + 8] = f.c().z;
            this.vertices[v + 9] = f.d().x; this.vertices[v + 10] = f.d().y; this.vertices[v + 11] = f.d().z;
            this.normals[i * 3] = f.normal().x; this.normals[i * 3 + 1] = f.normal().y; this.normals[i * 3 + 2] = f.normal().z;
            this.centers[i * 3] = f.center().x; this.centers[i * 3 + 1] = f.center().y; this.centers[i * 3 + 2] = f.center().z;
            this.material[i] = f.material();
            this.piece[i] = f.piece();
            this.dust[i] = f.paint().dust();
            this.seams[i] = f.paint().seams();
            this.soot[i] = f.paint().soot();
            this.edge[i] = f.edge();
            this.ember[i] = Math.exp(-f.edge() / 0.045);
            ++i;
        }
    }
}
