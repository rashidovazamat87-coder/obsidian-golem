package uz.azamat.cannonmod2;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** The J key, the flight line with its red target, and the tow ropes. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = CannonMod.MODID)
public class AimClient {
    private static EntityCannon aimedBy(EntityPlayer player) {
        for (EntityCannon cannon : player.world.getEntitiesWithinAABB(EntityCannon.class,
                player.getEntityBoundingBox().grow(12.0D))) {
            if (cannon.getAimerId() == player.getEntityId()) {
                return cannon;
            }
        }
        return null;
    }

    static final KeyBinding LOCK = new KeyBinding("Lock cannon aim", Keyboard.KEY_J, "CannonMod2");

    @SubscribeEvent
    public static void keys(TickEvent.ClientTickEvent event) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (event.phase != TickEvent.Phase.END || player == null) {
            return;
        }
        while (LOCK.isPressed()) {
            EntityCannon cannon = aimedBy(player);
            if (cannon != null) {
                CannonMod.network.sendToServer(new LockMessage(cannon.getEntityId()));
            }
        }
    }

    @SubscribeEvent
    public static void draw(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.player == null || viewer == null) {
            return;
        }
        float partial = event.getPartialTicks();
        double vx = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partial;
        double vy = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partial;
        double vz = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partial;

        GlStateManager.pushMatrix();
        GlStateManager.translate(-vx, -vy, -vz);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glLineWidth(4.0F);

        for (EntityCannon cannon : mc.world.getEntitiesWithinAABB(EntityCannon.class,
                viewer.getEntityBoundingBox().grow(48.0D))) {
            Entity horse = mc.world.getEntityByID(cannon.getHorseId());
            if (horse != null) {
                List<Vec3d> rope = new ArrayList<>();
                rope.add(cannon.getPositionVector().addVector(0.0D, 0.3D, 0.0D));
                rope.add(horse.getPositionVector().addVector(0.0D, 1.0D, 0.0D));
                lines(rope, 0.79F, 0.63F, 0.42F);
            }
        }

        EntityCannon cannon = aimedBy(mc.player);
        if (cannon != null) {
            flight(mc, cannon);
        }

        GL11.glLineWidth(1.0F);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    /** Repeats the movement of a thrown shell: move, then drag, then gravity. */
    private static void flight(Minecraft mc, EntityCannon cannon) {
        int size = cannon.getCannonSize();
        Vec3d aim = Vec3d.fromPitchYaw(EntityCannon.clampPitch(mc.player.rotationPitch), mc.player.rotationYaw);
        double reach = cannon.width / 2.0D + 0.8D;
        Vec3d pos = cannon.getPositionVector()
                .addVector(0.0D, cannon.height * 0.7D, 0.0D).add(aim.scale(reach));
        Vec3d speed = aim.scale(EntityCannon.SPEED[size]);
        List<Vec3d> dashes = new ArrayList<>();
        Vec3d hit = null;
        for (int i = 0; i < 200 && hit == null && pos.y > 0; i++) {
            Vec3d next = pos.add(speed);
            RayTraceResult result = mc.world.rayTraceBlocks(pos, next);
            if (result != null) {
                hit = result.hitVec;
                next = hit;
            }
            dashes.add(pos);
            dashes.add(pos.add(next.subtract(pos).scale(0.5D)));
            pos = next;
            speed = speed.scale(0.99D).addVector(0.0D, -0.05D, 0.0D);
        }
        lines(dashes, 0.95F, 0.55F, 0.15F);
        if (hit != null) {
            GlStateManager.disableDepth();
            double r = 0.6D + size * 0.4D;
            List<Vec3d> mark = new ArrayList<>();
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                double b = Math.PI * 2 * (i + 1) / 24;
                mark.add(hit.addVector(Math.cos(a) * r, 0.1D, Math.sin(a) * r));
                mark.add(hit.addVector(Math.cos(b) * r, 0.1D, Math.sin(b) * r));
            }
            mark.add(hit.addVector(-r * 1.5D, 0.1D, 0.0D));
            mark.add(hit.addVector(r * 1.5D, 0.1D, 0.0D));
            mark.add(hit.addVector(0.0D, 0.1D, -r * 1.5D));
            mark.add(hit.addVector(0.0D, 0.1D, r * 1.5D));
            mark.add(hit);
            mark.add(hit.addVector(0.0D, 2.0D, 0.0D));
            lines(mark, 0.9F, 0.15F, 0.15F);
            GlStateManager.enableDepth();
        }
    }

    private static void lines(List<Vec3d> points, float r, float g, float b) {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        for (Vec3d p : points) {
            buffer.pos(p.x, p.y, p.z).color(r, g, b, 1.0F).endVertex();
        }
        tessellator.draw();
    }
}
