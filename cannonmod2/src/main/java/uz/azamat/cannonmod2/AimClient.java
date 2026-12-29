package uz.azamat.cannonmod2;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Three aim modes (B switches): LOOK follows the view, TOP moves a target from above,
 * SIGHT looks along the barrel for close fighting.
 */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = CannonMod.MODID)
public class AimClient {
    static final KeyBinding LOCK = new KeyBinding("Lock cannon aim", Keyboard.KEY_J, "CannonMod2");
    static final KeyBinding MODE = new KeyBinding("Change aim mode", Keyboard.KEY_B, "CannonMod2");
    private static final int LOOK = 0;
    private static final int TOP = 1;
    private static final int SIGHT = 2;
    private static final String[] NAMES = {"1: Qarab nishonga olish", "2: Yuqoridan", "3: Pritsel"};
    private static final double CAMERA_HEIGHT = 32.0D;
    private static final double MAX_DISTANCE = 70.0D;

    private static int mode = LOOK;
    private static int cannonId = -1;
    private static EntityOtherPlayerMP camera;
    private static double targetX;
    private static double targetZ;
    private static float viewYaw;
    private static float solvedYaw;
    private static float solvedPitch;
    private static double miss;
    private static boolean changed;
    private static boolean jumped;
    private static boolean jumpWasDown = true;
    private static int ignoreUntil;
    private static EntityPlayer lastPlayer;

    private static EntityCannon aimedBy(EntityPlayer player) {
        if (player.ticksExisted < ignoreUntil) {
            return null;
        }
        for (EntityCannon cannon : player.world.getEntitiesWithinAABB(EntityCannon.class,
                player.getEntityBoundingBox().grow(16.0D))) {
            if (cannon.getAimerId() == player.getEntityId()) {
                return cannon;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void input(InputUpdateEvent event) {
        if (cannonId == -1) {
            return;
        }
        MovementInput move = event.getMovementInput();
        if (mode == TOP && camera != null) {
            // the joystick moves the target instead of the player
            double yaw = Math.toRadians(viewYaw);
            double forward = MathHelper.clamp(move.moveForward, -1.0F, 1.0F);
            double left = MathHelper.clamp(move.moveStrafe, -1.0F, 1.0F);
            if (forward != 0 || left != 0) {
                targetX += (-Math.sin(yaw) * forward + Math.cos(yaw) * left) * 0.6D;
                targetZ += (Math.cos(yaw) * forward + Math.sin(yaw) * left) * 0.6D;
                changed = true;
            }
        }
        if (move.jump && !jumpWasDown) {
            jumped = true;
        }
        jumpWasDown = move.jump;
        move.jump = false;
        if (mode != LOOK) {
            move.moveForward = 0;
            move.moveStrafe = 0;
            move.sneak = false;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (mc.player == null || mc.world == null) {
            camera = null;
            cannonId = -1;
            return;
        }
        // after death or rejoining, the tick count starts again from zero
        if (mc.player != lastPlayer) {
            lastPlayer = mc.player;
            ignoreUntil = 0;
            stop(mc);
        }
        boolean lock = false;
        while (LOCK.isPressed()) {
            lock = true;
        }
        boolean next = false;
        while (MODE.isPressed()) {
            next = true;
        }
        EntityCannon cannon = aimedBy(mc.player);
        if (cannon == null || mc.player.isDead) {
            stop(mc);
            return;
        }
        if (cannonId != cannon.getEntityId() || (camera != null && camera.world != mc.world)) {
            stop(mc);
            mode = LOOK;
            start(mc, cannon);
        } else if (next) {
            mode = (mode + 1) % 3;
            stop(mc);
            start(mc, cannon);
        }

        boolean fire = false;
        if (jumped) {
            // in the sight jump shoots, in the other modes it confirms
            if (mode == SIGHT) {
                fire = true;
            } else {
                lock = true;
            }
            jumped = false;
        }

        if (mode == TOP) {
            double dx = targetX - cannon.posX;
            double dz = targetZ - cannon.posZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > MAX_DISTANCE) {
                targetX = cannon.posX + dx * MAX_DISTANCE / distance;
                targetZ = cannon.posZ + dz * MAX_DISTANCE / distance;
            }
            // solving is costly, so at most five times a second
            if (lock || (changed && mc.player.ticksExisted % 4 == 0)) {
                solve(mc, cannon);
                changed = false;
            }
        } else {
            solvedYaw = mc.player.rotationYaw;
            solvedPitch = EntityCannon.clampPitch(cannon.getCannonSize(), mc.player.rotationPitch);
            miss = 0;
        }

        if (lock || fire || mc.player.ticksExisted % 2 == 0) {
            CannonMod.network.sendToServer(new AimMessage(cannonId, solvedYaw, solvedPitch, lock, fire));
        }
        if (lock) {
            stop(mc);
            // do not reopen the view before the server answers
            ignoreUntil = mc.player.ticksExisted + 20;
        } else if (camera != null) {
            place(mc, cannon);
        }
    }

    private static void start(Minecraft mc, EntityCannon cannon) {
        cannonId = cannon.getEntityId();
        viewYaw = mc.player.rotationYaw;
        solvedYaw = cannon.getAimYaw();
        solvedPitch = cannon.getAimPitch();
        miss = 0;
        jumped = false;
        jumpWasDown = true;
        changed = true;
        mc.player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(
                "Nishon rejimi " + NAMES[mode] + "  (B: almashtirish)"), true);
        if (mode == LOOK) {
            return;
        }
        if (mode == TOP) {
            Vec3d forward = Vec3d.fromPitchYaw(0.0F, viewYaw);
            Path current = path(mc, cannon, solvedYaw, solvedPitch);
            targetX = current.hit != null ? current.hit.x : cannon.posX + forward.x * 20.0D;
            targetZ = current.hit != null ? current.hit.z : cannon.posZ + forward.z * 20.0D;
        }
        camera = new EntityOtherPlayerMP(mc.world, mc.player.getGameProfile());
        place(mc, cannon);
        mc.setRenderViewEntity(camera);
    }

    private static void stop(Minecraft mc) {
        cannonId = -1;
        if (camera != null) {
            camera = null;
            mc.setRenderViewEntity(mc.player);
        }
    }

    private static void place(Minecraft mc, EntityCannon cannon) {
        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        if (mode == TOP) {
            x = targetX;
            z = targetZ;
            y = mc.world.getHeight(MathHelper.floor(x), MathHelper.floor(z)) + CAMERA_HEIGHT;
            yaw = viewYaw;
            pitch = 90.0F;
        } else {
            // just above the end of the barrel
            Vec3d at = cannon.muzzle(Vec3d.fromPitchYaw(solvedPitch, solvedYaw));
            x = at.x;
            y = at.y + 0.35D;
            z = at.z;
            yaw = mc.player.rotationYaw;
            pitch = mc.player.rotationPitch;
        }
        y -= camera.getEyeHeight();
        camera.setLocationAndAngles(x, y, z, yaw, pitch);
        camera.prevPosX = camera.lastTickPosX = x;
        camera.prevPosY = camera.lastTickPosY = y;
        camera.prevPosZ = camera.lastTickPosZ = z;
        camera.prevRotationYaw = camera.rotationYawHead = camera.prevRotationYawHead = yaw;
        camera.prevRotationPitch = pitch;
    }

    /** Keeps the sight turning smoothly between ticks, and zooms it. */
    @SubscribeEvent
    public static void sightView(EntityViewRenderEvent.CameraSetup event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mode == SIGHT && camera != null && mc.player != null) {
            event.setYaw(mc.player.rotationYaw + 180.0F);
            event.setPitch(mc.player.rotationPitch);
        }
    }

    @SubscribeEvent
    public static void zoom(EntityViewRenderEvent.FOVModifier event) {
        if (mode == SIGHT && camera != null) {
            event.setFOV(35.0F);
        }
    }

    /** Finds the angle whose flight lands closest to the target: coarse first, then fine. */
    private static void solve(Minecraft mc, EntityCannon cannon) {
        solvedYaw = (float) Math.toDegrees(Math.atan2(-(targetX - cannon.posX), targetZ - cannon.posZ));
        boolean catapult = cannon.getCannonSize() == EntityCannon.CATAPULT;
        float low = catapult ? -70.0F : -50.0F;
        float high = catapult ? -15.0F : 15.0F;
        miss = Double.MAX_VALUE;
        for (float p = high; p >= low; p -= 3.0F) {
            attempt(mc, cannon, p);
        }
        float best = solvedPitch;
        for (float p = Math.max(low, best - 3.0F); p <= Math.min(high, best + 3.0F); p += 0.4F) {
            attempt(mc, cannon, p);
        }
    }

    private static void attempt(Minecraft mc, EntityCannon cannon, float pitch) {
        Path path = path(mc, cannon, solvedYaw, pitch);
        if (path.hit == null) {
            return;
        }
        double dx = path.hit.x - targetX;
        double dz = path.hit.z - targetZ;
        double error = Math.sqrt(dx * dx + dz * dz);
        if (error < miss) {
            miss = error;
            solvedPitch = pitch;
        }
    }

    static class Path {
        final List<Vec3d> dashes = new ArrayList<>();
        Vec3d start;
        Vec3d hit;
        double top;
        int ticks;
    }

    /** Repeats the movement of a thrown shell: move, then drag, then gravity. */
    private static Path path(Minecraft mc, EntityCannon cannon, float yaw, float pitch) {
        Vec3d aim = Vec3d.fromPitchYaw(pitch, yaw);
        Vec3d pos = cannon.muzzle(aim);
        Vec3d speed = aim.scale(EntityCannon.SPEED[cannon.getCannonSize()]);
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
                mc.player.getEntityBoundingBox().grow(48.0D))) {
            Entity horse = mc.world.getEntityByID(cannon.getHorseId());
            if (horse != null) {
                List<Vec3d> rope = new ArrayList<>();
                rope.add(cannon.getPositionVector().addVector(0.0D, 0.3D, 0.0D));
                rope.add(horse.getPositionVector().addVector(0.0D, 1.0D, 0.0D));
                lines(rope, 0.79F, 0.63F, 0.42F);
            }
        }

        EntityCannon cannon = aimedBy(mc.player);
        if (cannon != null && cannonId != -1) {
            Path path = path(mc, cannon, solvedYaw, solvedPitch);
            if (mode != SIGHT) {
                lines(path.dashes, 0.95F, 0.55F, 0.15F);
            }
            if (path.hit != null) {
                target(path.hit, 0.6D + (cannon.getCannonSize() % 3) * 0.4D);
            }
        }

        GL11.glLineWidth(1.0F);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static void target(Vec3d hit, double r) {
        GlStateManager.disableDepth();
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
        lines(mark, 0.9F, 0.15F, 0.15F);
        GlStateManager.enableDepth();
    }

    /** Angle, height and landing point, while aiming or looking at a cannon. */
    @SubscribeEvent
    public static void hud(RenderGameOverlayEvent.Text event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return;
        }
        EntityCannon cannon = aimedBy(mc.player);
        boolean aiming = cannon != null && cannonId != -1;
        if (cannon == null && mc.objectMouseOver != null && mc.objectMouseOver.entityHit instanceof EntityCannon) {
            cannon = (EntityCannon) mc.objectMouseOver.entityHit;
        }
        if (cannon == null) {
            return;
        }
        if (aiming && mode == SIGHT) {
            sight(mc);
        }
        float yaw = aiming ? solvedYaw : cannon.getAimYaw();
        float pitch = aiming ? solvedPitch : cannon.getAimPitch();
        Path path = path(mc, cannon, yaw, pitch);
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
        if (aiming) {
            text.add("Rejim " + NAMES[mode] + " | B: almashtirish");
            if (mode == SIGHT) {
                text.add("Sakrash: otish (yoqgich qo'lda) | J: chiqish");
            } else {
                text.add((mode == TOP ? "Joystik: nishon | " : "") + "Sakrash yoki J: tasdiqlash");
            }
            if (miss > 3.0D) {
                text.add("Bu joyga yetmaydi (juda uzoq, yaqin yoki to'siq bor)");
            }
        }
        for (int i = 0; i < text.size(); i++) {
            mc.fontRenderer.drawStringWithShadow(text.get(i), 4, 30 + i * 11, 0xFFE08A);
        }
    }

    /** Iron sight: a ring, fine cross hairs and drop marks below the centre. */
    private static void sight(Minecraft mc) {
        ScaledResolution screen = new ScaledResolution(mc);
        int cx = screen.getScaledWidth() / 2;
        int cy = screen.getScaledHeight() / 2;
        int r = screen.getScaledHeight() / 3;
        int color = 0xFF101010;
        for (int i = 0; i < 360; i += 2) {
            int x = cx + (int) Math.round(Math.cos(Math.toRadians(i)) * r);
            int y = cy + (int) Math.round(Math.sin(Math.toRadians(i)) * r);
            Gui.drawRect(x - 1, y - 1, x + 2, y + 2, color);
        }
        Gui.drawRect(cx - r, cy, cx - 6, cy + 1, color);
        Gui.drawRect(cx + 6, cy, cx + r, cy + 1, color);
        Gui.drawRect(cx, cy - r, cx + 1, cy - 6, color);
        Gui.drawRect(cx, cy + 6, cx + 1, cy + r, color);
        for (int i = 1; i <= 3; i++) {
            Gui.drawRect(cx - 8 + i, cy + i * r / 5, cx + 9 - i, cy + i * r / 5 + 1, color);
        }
        Gui.drawRect(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFE02020);
    }

    /** A small flame on the lighter in the player's hand. */
    @SubscribeEvent
    public static void lighterFlame(TickEvent.ClientTickEvent event) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (event.phase != TickEvent.Phase.END || player == null || Minecraft.getMinecraft().isGamePaused()
                || camera != null || player.ticksExisted % 4 != 0
                || player.getHeldItemMainhand().getItem() != CannonMod.lighter) {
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
