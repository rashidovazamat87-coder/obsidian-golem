package uz.azamat.cannonmod2;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class RenderShell extends Render<EntityShell> {
    public RenderShell(RenderManager manager) {
        super(manager);
    }

    @Override
    public void doRender(EntityShell shell, double x, double y, double z, float yaw, float partial) {
        boolean stone = shell.getShellSize() == EntityCannon.CATAPULT;
        double r = stone ? 0.55 : 0.14 + shell.getShellSize() * 0.09;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.2, z);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        for (int i = 0; i < 8; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 8;
            double b = -Math.PI / 2 + Math.PI * (i + 1) / 8;
            Shapes.tube(Math.sin(a) * r, Math.cos(a) * r, Math.sin(b) * r, Math.cos(b) * r, stone ? Shapes.STONE : Shapes.IRON);
        }
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityShell entity) {
        return null;
    }
}
