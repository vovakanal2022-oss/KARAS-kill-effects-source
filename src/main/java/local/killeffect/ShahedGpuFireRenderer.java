package local.killeffect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import local.killeffect.ShahedFireUniforms;
import local.killeffect.ShahedNoiseAtlas;
import local.killeffect.ShahedVisual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ShahedGpuFireRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger((String)Karas.ID);
    private static final Identifier VERTEX = Identifier.fromNamespaceAndPath((String)Karas.ID, (String)"core/shahed_fullscreen");
    private static final Identifier FRAGMENT = Identifier.fromNamespaceAndPath((String)Karas.ID, (String)"core/shahed_fire");
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform("ShahedFire", UniformType.UNIFORM_BUFFER).withUniform("SceneDepth", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("NoiseAtlas", UniformType.COMBINED_IMAGE_SAMPLER).build();
    private static final RenderPipeline PIPELINE = RenderPipelines.register((RenderPipeline)RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[0]).withLocation(Identifier.fromNamespaceAndPath((String)Karas.ID, (String)"shahed_fire")).withVertexShader(VERTEX).withFragmentShader(FRAGMENT).withBindGroupLayout(LAYOUT).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)).withDepthStencilState(Optional.of(new DepthStencilState(CompareOp.ALWAYS_PASS, false))).withCull(false).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).build());
    private static GpuTexture noiseTexture;
    private static GpuTextureView noiseView;
    private static GpuSampler noiseSampler;
    private static GpuSampler depthSampler;
    private static boolean pipelineFailureLogged;
    private static final List<GpuBuffer> frameUniforms;
    private static final List<ByteBuffer> uniformData = new ArrayList<ByteBuffer>();
    private static final Vector3f FORWARD = new Vector3f();

    private ShahedGpuFireRenderer() {
    }

    static void register() {
    }

    static boolean render(RenderPass pass, ShahedVisual visual, long now, Matrix4f inverseViewProjection, Vec3 camera) {
        CompiledRenderPipeline compiled;
        StrikeKind kind = visual.kind();
        long real = now - visual.startedAtNanos();
        if (real < kind.flightNanos || real >= kind.fireEndNanos() || noiseTexture == null || noiseTexture.isClosed()) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.gameRenderer.mainRenderTarget().getDepthTextureView() == null) {
            return false;
        }
        Vec3 cameraLocal = camera.subtract(visual.origin());
        double tau = (double)(real - kind.flightNanos) * 1.0E-9;
        ShahedVolume.FireParameters parameters = visual.blast().fireParameters(cameraLocal, tau);
        if (ShahedGpuFireRenderer.outOfView(parameters, visual.blast().scale(), cameraLocal, inverseViewProjection)) {
            return false;
        }
        int slot = frameUniforms.size();
        while (uniformData.size() <= slot) {
            uniformData.add(ByteBuffer.allocateDirect(416));
        }
        ByteBuffer data = uniformData.get(slot);
        ShahedFireUniforms.fire(data, inverseViewProjection, cameraLocal, 1.0, tau, parameters, false, ShahedGpuFireRenderer.detail(parameters, visual.blast().scale(), cameraLocal), (float)visual.blast().scale());
        try {
            compiled = RenderSystem.getCompiledPipeline((RenderPipeline)PIPELINE);
        } catch (IllegalStateException exception) {
            if (!pipelineFailureLogged) {
                pipelineFailureLogged = true;
                LOGGER.error("KARAS fire pipeline could not be compiled; the 3D model will continue rendering", (Throwable)exception);
            }
            return false;
        }
        GpuBuffer uniform = RenderSystem.getDevice().createBuffer(() -> "KARAS fire uniforms", 128, data);
        frameUniforms.add(uniform);
        pass.pushDebugGroup(() -> "KARAS volumetric fire");
        pass.setPipeline(compiled);
        pass.setUniform("ShahedFire", uniform);
        pass.setUniform("SceneDepth", minecraft.gameRenderer.mainRenderTarget().getDepthTextureView(), depthSampler);
        pass.setUniform("NoiseAtlas", noiseView, noiseSampler);
        pass.draw(3, 1, 0, 0);
        pass.popDebugGroup();
        return true;
    }

    /**
     * Ray-march density for this fire. Far explosions cover few pixels, so their steps can be longer
     * without a visible change; the ultra preset never reduces anything.
     */
    private static float detail(ShahedVolume.FireParameters p, double scale, Vec3 cameraLocal) {
        float base = KarasConfig.fireQuality();
        if (KarasConfig.quality == 3) {
            return base;
        }
        double dx = p.boundCenter().x * scale - cameraLocal.x;
        double dy = p.boundCenter().y * scale - cameraLocal.y;
        double dz = p.boundCenter().z * scale - cameraLocal.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz) / Math.max(1.0, scale);
        float far = (float)Math.clamp(1.3 - distance / 56.0, 0.5, 1.0);
        return Math.max(0.3f, base * far);
    }

    /** True when the whole fire volume is behind the camera or beyond the configured distance: the full-screen pass is skipped. */
    private static boolean outOfView(ShahedVolume.FireParameters p, double scale, Vec3 cameraLocal, Matrix4f inverseViewProjection) {
        double radius = Math.max(p.boundRadius(), p.surgeBoundRadius() + 1.0) * scale + 1.0;
        double cx = p.boundCenter().x * scale - cameraLocal.x;
        double cy = p.boundCenter().y * scale - cameraLocal.y;
        double cz = p.boundCenter().z * scale - cameraLocal.z;
        double distance = Math.sqrt(cx * cx + cy * cy + cz * cz);
        if (distance - radius > (double)KarasConfig.renderDistance) {
            return true;
        }
        if (distance <= radius) {
            return false;
        }
        Vector3f forward = inverseViewProjection.transformProject(FORWARD.set(0.0f, 0.0f, -1.0f));
        double length = Math.sqrt((double)(forward.x * forward.x + forward.y * forward.y + forward.z * forward.z));
        if (!(length > 1.0E-6) || Double.isNaN(length)) {
            return false;
        }
        double along = (cx * (double)forward.x + cy * (double)forward.y + cz * (double)forward.z) / length;
        return along < -radius;
    }

    static void prepareResources() {
        ShahedGpuFireRenderer.ensureNoise();
    }

    private static boolean ensureNoise() {
        if (noiseTexture != null && !noiseTexture.isClosed()) {
            return true;
        }
        CompletableFuture<ByteBuffer> pending = ShahedNoiseAtlas.data();
        if (!pending.isDone()) {
            return false;
        }
        ByteBuffer data = pending.join().duplicate();
        GpuDevice device = RenderSystem.getDevice();
        noiseTexture = device.createTexture("KARAS volume noise", 5, GpuFormat.RG8_UNORM, 528, 528, 1, 1);
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.writeToTexture(noiseTexture, data, 0, 0, 0, 0, 528, 528);
        encoder.submit();
        noiseView = device.createTextureView(noiseTexture);
        noiseSampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
        depthSampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        return true;
    }

    static void endFrame() {
        for (GpuBuffer buffer : frameUniforms) {
            buffer.close();
        }
        frameUniforms.clear();
    }

    static void close() {
        ShahedGpuFireRenderer.endFrame();
        if (noiseView != null) {
            noiseView.close();
        }
        if (noiseTexture != null) {
            noiseTexture.close();
        }
        if (noiseSampler != null) {
            noiseSampler.close();
        }
        if (depthSampler != null) {
            depthSampler.close();
        }
        noiseView = null;
        noiseTexture = null;
        noiseSampler = null;
        depthSampler = null;
        pipelineFailureLogged = false;
    }

    static {
        frameUniforms = new ArrayList<GpuBuffer>();
    }
}

