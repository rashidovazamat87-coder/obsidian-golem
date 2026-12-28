package uz.azamat.cannonmod2;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class RenderCannon extends Render<EntityCannon> {
    /** How far each cannon jumps back, in blocks. */
    private static final float[] KICK = {0.3F, 0.6F, 1.0F, 0.35F};
    public RenderCannon(RenderManager manager) {
        super(manager);
        shadowSize = 0.6F;
    }

    @Override
    public void doRender(EntityCannon cannon, double x, double y, double z, float yaw, float partial) {
        int size = cannon.getCannonSize();
        float back = 0.0F;
        float jump = 0.0F;
        if (cannon.recoil > 0) {
            float t = EntityCannon.RECOIL_TICKS - cannon.recoil + partial;
            float part = t < 3.0F ? t / 3.0F : Math.max(0.0F, 1.0F - (t - 3.0F) / 27.0F);
            back = KICK[size] * part;
            jump = t < 8.0F ? (float) Math.sin(t / 8.0F * Math.PI) * 6.0F * (size + 1) : 0.0F;
        }
        float scale = EntityCannon.SCALE[size];

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-cannon.rotationYaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.0F, -back);
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();

        if (size == EntityCannon.CATAPULT) {
            catapult(cannon, partial, (back - cannon.rolled) / 0.42F);
        } else {
        // trail and carriage
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.42F, 0.0F);
        GlStateManager.rotate(-18.0F, 1.0F, 0.0F, 0.0F);
        Shapes.box(-0.22, -0.09, -1.15, -0.08, 0.09, 0.15, Shapes.WOOD);
        Shapes.box(0.08, -0.09, -1.15, 0.22, 0.09, 0.15, Shapes.WOOD);
        Shapes.box(-0.26, -0.12, -1.25, 0.26, 0.04, -1.1, Shapes.IRON);
        GlStateManager.popMatrix();
        Shapes.box(-0.36, 0.38, -0.25, -0.24, 0.7, 0.22, Shapes.WOOD);
        Shapes.box(0.24, 0.38, -0.25, 0.36, 0.7, 0.22, Shapes.WOOD);
        Shapes.box(-0.66, 0.37, -0.05, 0.66, 0.47, 0.05, Shapes.IRON);

        wheel(-0.58F, (back - cannon.rolled) / (0.42F * scale));
        wheel(0.58F, (back - cannon.rolled) / (0.42F * scale));

        // barrel
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.66F, 0.0F);
        GlStateManager.rotate(cannon.rotationPitch - jump, 1.0F, 0.0F, 0.0F);
        Shapes.tube(-0.72, 0.07, -0.6, 0.07, Shapes.METAL);
        Shapes.tube(-0.6, 0.2, -0.45, 0.26, Shapes.METAL);
        Shapes.tube(-0.45, 0.26, 0.9, 0.17, Shapes.METAL);
        Shapes.tube(-0.46, 0.29, -0.36, 0.29, Shapes.BRASS);
        Shapes.tube(0.0, 0.245, 0.08, 0.245, Shapes.BRASS);
        Shapes.tube(0.5, 0.215, 0.57, 0.215, Shapes.BRASS);
        Shapes.tube(0.88, 0.23, 1.04, 0.23, Shapes.METAL);
        Shapes.tube(1.041, 0.12, 1.045, 0.12, Shapes.BLACK);
        // touch hole with a brass pan, and the fuse cord
        Shapes.box(-0.07, 0.235, -0.41, 0.07, 0.29, -0.27, Shapes.BRASS);
        Shapes.box(-0.025, 0.29, -0.365, 0.025, 0.295, -0.315, Shapes.BLACK);
        int fuse = cannon.getFuse();
        double cord = fuse > 0 ? 0.17 * fuse / EntityCannon.FUSE_TICKS : 0.17;
        Shapes.box(-0.012, 0.29, -0.352, 0.012, 0.29 + cord, -0.328, Shapes.ROPE);
        if (fuse > 0) {
            double flame = 0.035 + 0.02 * Math.abs(Math.sin((cannon.ticksExisted + partial) * 2.3));
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            Shapes.box(-flame, 0.29 + cord - flame, -0.34 - flame, flame, 0.29 + cord + flame, -0.34 + flame, Shapes.GLOW);
        }
        // trunnions and rivets
        Shapes.box(-0.33, -0.05, -0.05, 0.33, 0.05, 0.05, Shapes.IRON);
        for (int i = 0; i < 8; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate(i * 45.0F, 0.0F, 0.0F, 1.0F);
            Shapes.box(-0.018, 0.285, -0.43, 0.018, 0.31, -0.39, Shapes.IRON);
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
        }

        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    private void catapult(EntityCannon cannon, float partial, float turn) {
        // frame and four wheels
        Shapes.box(-0.55, 0.36, -1.1, -0.4, 0.54, 0.9, Shapes.WOOD);
        Shapes.box(0.4, 0.36, -1.1, 0.55, 0.54, 0.9, Shapes.WOOD);
        for (double z : new double[] {-1.05, -0.45, 0.75}) {
            Shapes.box(-0.55, 0.38, z, 0.55, 0.5, z + 0.12, Shapes.WOOD);
        }
        for (float z : new float[] {-0.75F, 0.6F}) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, 0.0F, z);
            Shapes.box(-0.72, 0.39, -0.045, 0.72, 0.45, 0.045, Shapes.IRON);
            wheel(-0.68F, turn);
            wheel(0.68F, turn);
            GlStateManager.popMatrix();
        }
        // uprights, stop beam and iron straps
        for (double x : new double[] {-0.53, 0.39}) {
            Shapes.box(x, 0.54, 0.22, x + 0.14, 1.6, 0.4, Shapes.WOOD);
            Shapes.box(x + 0.02, 0.54, 0.58, x + 0.12, 1.05, 0.72, Shapes.WOOD);
            Shapes.box(x - 0.005, 0.9, 0.215, x + 0.145, 0.98, 0.405, Shapes.IRON);
        }
        Shapes.box(-0.58, 1.45, 0.2, 0.58, 1.66, 0.42, Shapes.WOOD);
        Shapes.box(-0.2, 1.47, 0.17, 0.2, 1.64, 0.2, Shapes.ROPE);
        // twisted rope bundle that drives the arm
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.58F, 0.12F);
        GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
        Shapes.tube(-0.4, 0.15, 0.4, 0.15, Shapes.ROPE);
        for (double d = -0.36; d < 0.36; d += 0.14) {
            Shapes.tube(d, 0.17, d + 0.05, 0.17, Shapes.ROPE);
        }
        GlStateManager.popMatrix();

        float angle = 6.0F;
        float t = EntityCannon.RECOIL_TICKS - cannon.recoil + partial;
        if (cannon.recoil > 0) {
            angle += t < 4.0F ? 95.0F * t / 4.0F : 95.0F * Math.max(0.0F, 1.0F - (t - 8.0F) / 22.0F);
            angle = Math.min(angle, 101.0F);
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.58F, 0.12F);
        GlStateManager.rotate(angle, 1.0F, 0.0F, 0.0F);
        Shapes.box(-0.08, -0.07, -1.35, 0.08, 0.07, 0.05, Shapes.WOOD);
        for (double z : new double[] {-1.0, -0.6, -0.25}) {
            Shapes.box(-0.09, -0.08, z, 0.09, 0.08, z + 0.07, Shapes.IRON);
        }
        // the spoon
        Shapes.box(-0.24, -0.06, -1.72, 0.24, 0.02, -1.3, Shapes.WOOD);
        Shapes.box(-0.28, -0.04, -1.72, -0.22, 0.16, -1.3, Shapes.WOOD);
        Shapes.box(0.22, -0.04, -1.72, 0.28, 0.16, -1.3, Shapes.WOOD);
        Shapes.box(-0.24, -0.04, -1.76, 0.24, 0.16, -1.7, Shapes.IRON);
        if (cannon.isLoaded()) {
            GlStateManager.translate(0.0F, 0.2F, -1.5F);
            for (int i = 0; i < 8; i++) {
                double a = -Math.PI / 2 + Math.PI * i / 8;
                double b = -Math.PI / 2 + Math.PI * (i + 1) / 8;
                Shapes.tube(Math.sin(a) * 0.25, Math.cos(a) * 0.25, Math.sin(b) * 0.25, Math.cos(b) * 0.25,
                        Shapes.STONE);
            }
        }
        GlStateManager.popMatrix();

        // winch and the holding rope that the lighter burns
        Shapes.box(-0.5, 0.56, -0.98, 0.5, 0.66, -0.86, Shapes.IRON);
        if (cannon.recoil == 0) {
            Shapes.box(-0.02, 0.62, -0.93, 0.02, 0.72, -0.62, Shapes.ROPE);
        }
        // the firing lever on the right side
        float pull = cannon.getFuse() > 0 || cannon.recoil > 0 ? 40.0F : -30.0F;
        Shapes.box(0.55, 0.5, -0.99, 0.75, 0.72, -0.85, Shapes.IRON);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.7F, 0.61F, -0.92F);
        GlStateManager.rotate(pull, 1.0F, 0.0F, 0.0F);
        Shapes.box(-0.03, 0.0, -0.03, 0.03, 0.55, 0.03, Shapes.IRON);
        Shapes.box(-0.055, 0.5, -0.055, 0.055, 0.66, 0.055, Shapes.BRASS);
        GlStateManager.popMatrix();
    }

    private void wheel(float x, float turn) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, 0.42F, 0.0F);
        GlStateManager.rotate((float) -Math.toDegrees(turn), 1.0F, 0.0F, 0.0F);
        for (int i = 0; i < 16; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate(i * 22.5F, 1.0F, 0.0F, 0.0F);
            Shapes.box(-0.06, 0.32, -0.075, 0.06, 0.39, 0.075, Shapes.WOOD);
            Shapes.box(-0.065, 0.39, -0.085, 0.065, 0.42, 0.085, Shapes.IRON);
            if (i % 2 == 0) {
                Shapes.box(-0.03, 0.0, -0.03, 0.03, 0.33, 0.03, Shapes.WOOD);
            }
            GlStateManager.popMatrix();
        }
        Shapes.box(-0.1, -0.09, -0.09, 0.1, 0.09, 0.09, Shapes.IRON);
        Shapes.box(-0.12, -0.04, -0.04, 0.12, 0.04, 0.04, Shapes.BRASS);
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCannon entity) {
        return null;
    }
}
