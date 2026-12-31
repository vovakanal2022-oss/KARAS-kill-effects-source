package local.killeffect;

import java.util.List;
import java.util.function.Supplier;
import local.killeffect.ShahedVisual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class GameCompat {
    private GameCompat() {
    }

    static boolean shahedGpuGeometry() {
        return false;
    }

    static boolean shahedGpuBlast() {
        return false;
    }

    static void registerShahedGpuRenderer(Supplier<List<ShahedVisual>> ignored) {
    }

    static void initializeShahedGpu() {
    }

    static void registerShahedGpuCleanup() {
    }

    static Vec3 camera(Minecraft client) {
        Entity entity = client.getCameraEntity();
        return entity == null ? Vec3.ZERO : entity.getEyePosition();
    }

    static void renderShahedGpu(Vec3 camera, Matrix4f view, Matrix4f projection) {
    }

    static int skyLight(ClientLevel level, BlockPos pos) {
        return Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
    }

    static DustParticleOptions dust(int color, float scale) {
        return new DustParticleOptions(color, scale);
    }

    static SoundEvent customSound(String path) {
        return SoundEvent.createVariableRangeEvent((Identifier)Identifier.fromNamespaceAndPath((String)Karas.ID, (String)path));
    }
}

