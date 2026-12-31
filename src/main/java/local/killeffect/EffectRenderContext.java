package local.killeffect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import local.killeffect.EntitySnapshot;
import net.minecraft.world.phys.Vec3;

record EffectRenderContext(PoseStack poseStack, Vec3 camera, Consumer<BiConsumer<PoseStack.Pose, VertexConsumer>> geometry, Consumer<EntitySnapshot> entities, BiConsumer<String, BiConsumer<PoseStack.Pose, VertexConsumer>> skins, BiConsumer<String, BiConsumer<PoseStack.Pose, VertexConsumer>> effectTextures) {
    void submitQuads(BiConsumer<PoseStack.Pose, VertexConsumer> draw) {
        this.geometry.accept(draw);
    }

    void submitEntity(EntitySnapshot snapshot) {
        this.entities.accept(snapshot);
    }

    void submitSkin(String texture, BiConsumer<PoseStack.Pose, VertexConsumer> draw) {
        this.skins.accept(texture, draw);
    }

    void submitTexture(String texture, BiConsumer<PoseStack.Pose, VertexConsumer> draw) {
        this.effectTextures.accept(texture, draw);
    }
}

