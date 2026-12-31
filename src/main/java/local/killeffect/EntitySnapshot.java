package local.killeffect;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

record EntitySnapshot(LivingEntityRenderState state, EntityRenderer<?, ?> renderer, int light) {
    EntitySnapshot(LivingEntityRenderState state) {
        this(state, null, 0);
    }
}

