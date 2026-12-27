package uz.azamat.minetv;

import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

public class RenderTV extends TileEntitySpecialRenderer<TileTV> {

    @Override
    public void render(TileTV tv, double x, double y, double z, float partial, int destroy, float alpha) {
        IBlockState state = tv.getWorld().getBlockState(tv.getPos());
        if (state.getBlock() != MineTV.tv) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 1.0, z + 0.5);
        GlStateManager.rotate(-state.getValue(BlockHorizontal.FACING).getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        // the screen glows in the dark
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        GlStateManager.disableTexture2D();
        quad(2.12, -0.02, 2.39, 0.0, 0.04F);
        GlStateManager.enableTexture2D();

        if (tv.playing) {
            Video video = Video.get(tv.channel);
            int texture = video.frame(tv.time(video));
            if (texture >= 0) {
                GlStateManager.bindTexture(texture);
                quad(2.0, 0.06, 2.31, 0.01, 1.0F);
            }
        }

        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    private static void quad(double halfWidth, double bottom, double top, double depth, float shade) {
        GlStateManager.color(shade, shade, shade, 1.0F);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        b.pos(-halfWidth, bottom, depth).tex(0, 1).endVertex();
        b.pos(halfWidth, bottom, depth).tex(1, 1).endVertex();
        b.pos(halfWidth, top, depth).tex(1, 0).endVertex();
        b.pos(-halfWidth, top, depth).tex(0, 0).endVertex();
        t.draw();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
