package local.killeffect;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

record ShahedSurface(Vec3 origin, BlockPos block) {
    private static final double SEARCH_DEPTH = 12.0;

    static ShahedSurface find(ClientLevel level, Entity target, Vec3 feet, boolean onGround) {
        Vec3 end;
        Vec3 start = onGround ? feet.add(0.0, 0.02, 0.0) : feet;
        BlockHitResult hit = level.clip(new ClipContext(start, end = feet.subtract(0.0, onGround ? 0.1 : 12.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return new ShahedSurface(feet, null);
        }
        Vec3 origin = onGround ? feet : new Vec3(feet.x, hit.getLocation().y, feet.z);
        return new ShahedSurface(origin, hit.getBlockPos());
    }
}

