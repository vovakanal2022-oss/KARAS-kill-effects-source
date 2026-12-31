package local.killeffect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import local.killeffect.ShahedDebris;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ShahedDebrisTerrain
implements ShahedDebris.Terrain {
    private final Vec3 origin;
    private final Function<BlockPos, List<AABB>> readBoxes;
    private final int minY;
    private final int maxY;
    private final Map<Long, List<AABB>> shapes = new HashMap<Long, List<AABB>>();

    ShahedDebrisTerrain(ClientLevel level, Vec3 origin) {
        this(origin, level.getMinY(), level.getMaxY(), pos -> level.getBlockState(pos).getCollisionShape((BlockGetter)level, pos).toAabbs());
    }

    ShahedDebrisTerrain(Vec3 origin, Function<BlockPos, List<AABB>> readBoxes) {
        this(origin, Integer.MIN_VALUE, Integer.MAX_VALUE, readBoxes);
    }

    ShahedDebrisTerrain(Vec3 origin, int minY, int maxY, Function<BlockPos, List<AABB>> readBoxes) {
        this.origin = origin;
        this.minY = minY;
        this.maxY = maxY;
        this.readBoxes = readBoxes;
    }

    @Override
    public double floor(double x, double z, double top, double bottom) {
        if (top <= bottom) {
            return Double.NEGATIVE_INFINITY;
        }
        double wx = x + this.origin.x;
        double wz = z + this.origin.z;
        int bx = Mth.floor((double)wx);
        int bz = Mth.floor((double)wz);
        double localX = wx - (double)bx;
        double localZ = wz - (double)bz;
        double upper = top + this.origin.y;
        double lower = bottom + this.origin.y;
        double highest = Double.NEGATIVE_INFINITY;
        int last = Math.max(this.minY, Mth.floor((double)lower) - 1);
        for (int y = Math.min(this.maxY, Mth.floor((double)upper)); y >= last; --y) {
            long key = BlockPos.asLong((int)bx, (int)y, (int)bz);
            List<AABB> boxes = this.shapes.get(key);
            if (boxes == null) {
                BlockPos pos = new BlockPos(bx, y, bz);
                boxes = this.readBoxes.apply(pos);
                this.shapes.put(key, boxes);
            }
            for (AABB box : boxes) {
                double surface = (double)y + box.maxY;
                if (!(surface >= lower && surface <= upper && surface > highest && localX >= box.minX && localX <= box.maxX && localZ >= box.minZ && localZ <= box.maxZ)) continue;
                highest = surface;
            }
        }
        return highest - this.origin.y;
    }
}

