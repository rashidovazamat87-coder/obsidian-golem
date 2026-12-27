package uz.azamat.cannonmod2;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class RenderCannon extends Render<EntityCannon> {
    private static final float[] SCALE = {0.85F, 1.0F, 1.45F};
    /** How far each cannon jumps back, in blocks. */
    private static final float[] KICK = {0.3F, 0.5F, 1.0F};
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
        float scale = SCALE[size];

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-cannon.rotationYaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.0F, -back);
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();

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

        GlStateManager.enableCull();
        GlStateManager.enableLighting();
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
