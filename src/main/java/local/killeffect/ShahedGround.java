package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Scorch / crater overlay. Cell corners shared between neighbouring cells are sampled and
 * shaded only once ({@code samples} + {@code quads} index list).
 */
final class ShahedGround {
    static final ShahedGround EMPTY = new ShahedGround(List.of(), new ShahedGroundPaint[0], new int[0]);
    private static final double CRACK_RADIUS = 4.2;
    private final List<Contact> contacts;
    private final ShahedGroundPaint[] samples;
    private final int[] quads;
    private final int[] colors;
    private boolean shaded;

    private ShahedGround(List<Contact> contacts, ShahedGroundPaint[] samples, int[] quads) {
        this.contacts = contacts;
        this.samples = samples;
        this.quads = quads;
        this.colors = new int[samples.length];
    }

    List<Contact> contacts() {
        return this.contacts;
    }

    int cellCount() {
        return this.quads.length / 4;
    }

    static ShahedGround capture(ClientLevel level, ShahedSurface surface, double seed, double scale) {
        if (surface == null || surface.block() == null) {
            return EMPTY;
        }
        Vec3 origin = surface.origin();
        BlockPos base = surface.block();
        ArrayList<Contact> contacts = new ArrayList<Contact>();
        Builder cells = new Builder(origin, seed, scale);
        int extent = (int)Math.ceil(4.7 * scale);
        int groundY = (int)Math.floor(origin.y - 0.01);
        for (int x = base.getX() - extent; x <= base.getX() + extent; ++x) {
            block1: for (int z = base.getZ() - extent; z <= base.getZ() + extent; ++z) {
                float dx = (float)((double)x + 0.5 - origin.x);
                float dz = (float)((double)z + 0.5 - origin.z);
                float distance = (float)((double)((float)Math.sqrt(dx * dx + dz * dz)) / scale);
                int stage = Math.round(9.5f - 2.3f * distance + (ShahedGround.cellNoise(x, z, 2) - 0.5f) * 3.0f);
                double crackLimit = 4.2 + (double)((ShahedGround.cellNoise(x, z, 1) - 0.5f) * 1.2f);
                if ((double)distance > Math.max(4.2, crackLimit) || !level.hasChunkAt(x, z)) continue;
                for (int y = groundY + 1; y >= groundY - 2; --y) {
                    if (y < level.getMinY() || y > level.getMaxY()) continue;
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty()) continue block1;
                    List<AABB> shape = state.getCollisionShape((BlockGetter)level, pos).toAabbs();
                    if (shape.isEmpty()) continue;
                    if (state.getRenderShape() != RenderShape.MODEL) continue block1;
                    double top = 0.0;
                    for (AABB box : shape) {
                        top = Math.max(top, box.maxY);
                    }
                    if (stage >= 0 && (double)distance <= crackLimit) {
                        contacts.add(new Contact(pos, state, Math.min(stage, 9), distance, (double)pos.getY() + top));
                    }
                    if (!((double)distance <= 4.2)) continue block1;
                    cells.addCells(pos, shape);
                    continue block1;
                }
            }
        }
        contacts.sort(Comparator.comparingDouble(Contact::distance));
        return new ShahedGround(List.copyOf(contacts), cells.samples.toArray(new ShahedGroundPaint[0]), cells.quads.stream().mapToInt(Integer::intValue).toArray());
    }

    static float cellNoise(int x, int z, int salt) {
        long hash = (long)x * 73856093L ^ (long)z * 19349663L ^ (long)salt * 83492791L;
        hash ^= hash >>> 13;
        hash *= 1540483477L;
        hash ^= hash >>> 15;
        return (float)(hash & 0xFFFFL) / 65535.0f;
    }

    void render(PoseStack.Pose pose, VertexConsumer vertices, double tau, double ambient, boolean reshade) {
        ShahedGroundPaint[] samples = this.samples;
        if (samples.length == 0) {
            return;
        }
        ShahedGroundPaint.Frame frame = new ShahedGroundPaint.Frame(tau);
        int[] colors = this.colors;
        if (reshade || !this.shaded) {
            this.shaded = true;
            for (int i = 0; i < samples.length; ++i) {
                colors[i] = samples[i].color(frame, ambient);
            }
        }
        int[] quads = this.quads;
        for (int i = 0; i < quads.length; i += 4) {
            // fully transparent cells are invisible: do not send them to the GPU at all
            if (((colors[quads[i]] | colors[quads[i + 1]] | colors[quads[i + 2]] | colors[quads[i + 3]]) & 0xFF000000) == 0) continue;
            for (int k = i; k < i + 4; ++k) {
                int index = quads[k];
                Vec3 p = samples[index].position();
                vertices.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(colors[index]);
            }
        }
    }

    private record Corner(double x, double y, double z) {
    }

    private static final class Builder {
        final Vec3 origin;
        final double seed;
        final double scale;
        final int grid;
        final HashMap<Corner, Integer> lookup = new HashMap<Corner, Integer>();
        final ArrayList<ShahedGroundPaint> samples = new ArrayList<ShahedGroundPaint>();
        final ArrayList<Integer> quads = new ArrayList<Integer>();

        Builder(Vec3 origin, double seed, double scale) {
            this.origin = origin;
            this.seed = seed;
            this.scale = scale;
            this.grid = scale == 1.0 ? 4 : Math.clamp((int)Math.round(4.0 / scale), 2, 6);
        }

        void addCells(BlockPos block, List<AABB> shape) {
            double x = (double)block.getX() - this.origin.x;
            double y = (double)block.getY() - this.origin.y;
            double z = (double)block.getZ() - this.origin.z;
            int grid = this.grid;
            for (int u = 0; u < grid; ++u) {
                for (int v = 0; v < grid; ++v) {
                    double x0 = (double)u / (double)grid;
                    double x1 = (double)(u + 1) / (double)grid;
                    double z0 = (double)v / (double)grid;
                    double z1 = (double)(v + 1) / (double)grid;
                    double px = (x0 + x1) * 0.5;
                    double pz = (z0 + z1) * 0.5;
                    AABB top = null;
                    for (AABB box : shape) {
                        if (!(px >= box.minX && px < box.maxX && pz >= box.minZ && pz < box.maxZ && (top == null || box.maxY > top.maxY))) continue;
                        top = box;
                    }
                    if (top == null) continue;
                    double height = y + top.maxY + 0.012;
                    double ax = x + Math.max(x0, top.minX);
                    double bx = x + Math.min(x1, top.maxX);
                    double az = z + Math.max(z0, top.minZ);
                    double bz = z + Math.min(z1, top.maxZ);
                    this.quads.add(this.point(ax, height, az));
                    this.quads.add(this.point(ax, height, bz));
                    this.quads.add(this.point(bx, height, bz));
                    this.quads.add(this.point(bx, height, az));
                }
            }
        }

        private int point(double x, double y, double z) {
            Corner key = new Corner(x, y, z);
            Integer index = this.lookup.get(key);
            if (index == null) {
                index = this.samples.size();
                this.samples.add(ShahedGroundPaint.sample(new Vec3(x, y, z), ShahedVisual.LIGHT, this.seed, 1.0 / this.scale));
                this.lookup.put(key, index);
            }
            return index;
        }
    }

    record Contact(BlockPos block, BlockState state, int stage, double distance, double top) {
    }
}
