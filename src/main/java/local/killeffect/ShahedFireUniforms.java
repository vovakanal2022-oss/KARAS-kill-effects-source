package local.killeffect;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import local.killeffect.ShahedVisual;
import local.killeffect.ShahedVolume;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class ShahedFireUniforms {
    static final int FIRE_SIZE = 416;
    static final int UP_SIZE = 80;

    private ShahedFireUniforms() {
    }

    static void fire(ByteBuffer out, Matrix4f inverse, Vec3 cameraLocal, double scale, double tau, ShahedVolume.FireParameters p, boolean zeroToOne, float quality, float blastScale) {
        out.order(ByteOrder.nativeOrder()).clear();
        ShahedFireUniforms.matrix(out, inverse);
        ShahedFireUniforms.vec(out, cameraLocal, scale);
        out.putFloat((float)tau).putFloat((float)p.seed()).putFloat((float)p.ambient()).putFloat(zeroToOne ? 1.0f : 2.0f);
        ShahedFireUniforms.vec(out, ShahedVisual.LIGHT, 0.0);
        ShahedFireUniforms.vec(out, p.wind(), 0.0);
        ShahedFireUniforms.vec(out, p.boundCenter(), p.boundRadius());
        out.putFloat((float)p.crater().x).putFloat((float)p.crater().z).putFloat((float)p.surgeBoundRadius()).putFloat((float)(p.surgeHeight() * 3.5));
        ShahedFireUniforms.vec(out, p.crater(), 0.0);
        ShahedFireUniforms.vec(out, p.domeCenter(), p.domeRadius());
        out.putFloat((float)p.domeDensity()).putFloat((float)p.domeFire()).putFloat((float)p.domeFlash()).putFloat(0.0f);
        ShahedFireUniforms.vec(out, p.puffCenter(), p.puffRadius());
        out.putFloat((float)p.puffDensity()).putFloat((float)p.puffFire()).putFloat(0.0f).putFloat(0.0f);
        out.putFloat((float)p.surgeFront()).putFloat((float)p.surgeHeight()).putFloat((float)p.surgeDensity()).putFloat((float)p.surgeWidth());
        for (int i = 0; i < 8; ++i) {
            ShahedFireUniforms.vec(out, i < p.jetTips().length ? p.jetTips()[i] : p.crater(), i < p.jetThickness().length ? p.jetThickness()[i] : 1.0);
        }
        out.putFloat((float)p.jetRootRadius()).putFloat((float)p.jetEndRadius()).putFloat((float)p.jetDensity()).putFloat((float)p.column());
        out.putFloat((float)p.erode()).putFloat(quality).putFloat(blastScale).putFloat(0.0f);
        out.flip();
    }

    static void up(ByteBuffer out, Matrix4f inverse, double scale, boolean zeroToOne) {
        out.order(ByteOrder.nativeOrder()).clear();
        ShahedFireUniforms.matrix(out, inverse);
        out.putFloat((float)scale).putFloat(zeroToOne ? 1.0f : 2.0f).putFloat(0.0f).putFloat(0.0f);
        out.flip();
    }

    private static void matrix(ByteBuffer out, Matrix4f matrix) {
        matrix.get(out.position(), out);
        out.position(out.position() + 64);
    }

    private static void vec(ByteBuffer out, Vec3 value, double w) {
        out.putFloat((float)value.x).putFloat((float)value.y).putFloat((float)value.z).putFloat((float)w);
    }
}

