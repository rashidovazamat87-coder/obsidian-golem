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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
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

    static class Path {
        final List<Vec3d> dashes = new ArrayList<>();
        Vec3d start;
        Vec3d hit;
        double top;
        int ticks;
    }

    /** Repeats the movement of a thrown shell: move, then drag, then gravity. */
    private static Path path(Minecraft mc, EntityCannon cannon) {
        boolean aiming = cannon.getAimerId() == mc.player.getEntityId();
        float yaw = aiming ? mc.player.rotationYaw : cannon.getAimYaw();
        float pitch = aiming ? EntityCannon.clampPitch(mc.player.rotationPitch) : cannon.getAimPitch();
        int size = cannon.getCannonSize();
        Vec3d aim = Vec3d.fromPitchYaw(pitch, yaw);
        double reach = cannon.width / 2.0D + 0.8D;
        Vec3d pos = cannon.getPositionVector()
                .addVector(0.0D, cannon.height * 0.7D, 0.0D).add(aim.scale(reach));
        Vec3d speed = aim.scale(EntityCannon.SPEED[size]);
        Path path = new Path();
        path.start = pos;
        path.top = pos.y;
        for (int i = 0; i < 300 && path.hit == null && pos.y > 0; i++) {
            Vec3d next = pos.add(speed);
            RayTraceResult result = mc.world.rayTraceBlocks(pos, next);
            if (result != null) {
                path.hit = result.hitVec;
                next = path.hit;
            }
            path.dashes.add(pos);
            path.dashes.add(pos.add(next.subtract(pos).scale(0.5D)));
            pos = next;
            path.top = Math.max(path.top, pos.y);
            path.ticks = i + 1;
            speed = speed.scale(0.99D).addVector(0.0D, -0.05D, 0.0D);
        }
        return path;
    }

    private static void flight(Minecraft mc, EntityCannon cannon) {
        int size = cannon.getCannonSize();
        Path path = path(mc, cannon);
        lines(path.dashes, 0.95F, 0.55F, 0.15F);
        if (path.hit != null) {
            Vec3d hit = path.hit;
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

    /** Angle, height and landing point, while aiming or looking at a cannon. */
    @SubscribeEvent
    public static void hud(RenderGameOverlayEvent.Text event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        EntityCannon cannon = aimedBy(mc.player);
        if (cannon == null && mc.objectMouseOver != null && mc.objectMouseOver.entityHit instanceof EntityCannon) {
            cannon = (EntityCannon) mc.objectMouseOver.entityHit;
        }
        if (cannon == null) {
            return;
        }
        boolean aiming = cannon.getAimerId() == mc.player.getEntityId();
        float yaw = aiming ? mc.player.rotationYaw : cannon.getAimYaw();
        float pitch = aiming ? EntityCannon.clampPitch(mc.player.rotationPitch) : cannon.getAimPitch();
        Path path = path(mc, cannon);
        List<String> text = new ArrayList<>();
        text.add(String.format("Burchak: %.1f\u00B0   Yo'nalish: %.0f\u00B0", -pitch, ((yaw % 360) + 360) % 360));
        text.add(String.format("Eng baland nuqta: %.0f blok", path.top - path.start.y));
        if (path.hit == null) {
            text.add("Tushish joyi: aniqlanmadi (juda uzoq)");
        } else {
            double dx = path.hit.x - cannon.posX;
            double dz = path.hit.z - cannon.posZ;
            text.add(String.format("Tushish: X %d  Y %d  Z %d", MathHelper.floor(path.hit.x),
                    MathHelper.floor(path.hit.y), MathHelper.floor(path.hit.z)));
            text.add(String.format("Masofa: %.0f blok   Balandlik farqi: %+.0f",
                    Math.sqrt(dx * dx + dz * dz), path.hit.y - cannon.posY));
            text.add(String.format("Uchish vaqti: %.1f s", path.ticks / 20.0F));
        }
        for (int i = 0; i < text.size(); i++) {
            mc.fontRenderer.drawStringWithShadow(text.get(i), 4, 30 + i * 11, 0xFFE08A);
        }
    }

    /** A small flame on the lighter in the player's hand. */
    @SubscribeEvent
    public static void lighterFlame(TickEvent.ClientTickEvent event) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (event.phase != TickEvent.Phase.END || player == null || Minecraft.getMinecraft().isGamePaused()
                || player.ticksExisted % 4 != 0 || player.getHeldItemMainhand().getItem() != CannonMod.lighter) {
            return;
        }
        Vec3d look = player.getLookVec();
        Vec3d side = Vec3d.fromPitchYaw(0.0F, player.rotationYaw + 90.0F);
        Vec3d at = player.getPositionEyes(1.0F).add(look.scale(0.8D)).add(side.scale(0.38D))
                .addVector(0.0D, -0.22D, 0.0D);
        player.world.spawnParticle(EnumParticleTypes.FLAME, at.x, at.y, at.z, 0.0D, 0.005D, 0.0D);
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
