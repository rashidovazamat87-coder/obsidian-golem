package uz.azamat.deepsea;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Steering input, the cockpit view and the getting-in animation. */
public class ClientEvents {
    private static final ResourceLocation COCKPIT = new ResourceLocation(DeepSea.ID, "textures/gui/cockpit.png");
    private static final ResourceLocation LID = new ResourceLocation(DeepSea.ID, "textures/gui/lid.png");
    private static final ResourceLocation SHAFT = new ResourceLocation(DeepSea.ID, "textures/gui/shaft.png");
    static long enterAt;

    static EntitySubmarine riding() {
        Minecraft mc = Minecraft.getMinecraft();
        Entity e = mc.player == null ? null : mc.player.getRidingEntity();
        return e instanceof EntitySubmarine ? (EntitySubmarine) e : null;
    }

    @SubscribeEvent
    public void input(InputUpdateEvent e) {
        if (riding() == null) return;
        MovementInput m = e.getMovementInput();
        float f = MathHelper.clamp(m.moveForward * (m.sneak ? 3.4F : 1F), -1, 1);
        float t = MathHelper.clamp(m.moveStrafe * (m.sneak ? 3.4F : 1F), -1, 1);
        float d = (m.jump ? 1 : 0) - (m.sneak ? 1 : 0);
        DeepSea.NET.sendToServer(new Net.Control(Net.KEYS, f, t, d));
        m.sneak = false; // sneak means dive here, not get off
        m.jump = false;
    }

    /** The inventory button opens the helm menu while steering. */
    @SubscribeEvent
    public void gui(GuiOpenEvent e) {
        if (e.getGui() instanceof GuiInventory && riding() != null) e.setGui(new GuiHelm());
    }

    @SubscribeEvent
    public void hand(RenderSpecificHandEvent e) {
        if (riding() != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public void water(RenderBlockOverlayEvent e) {
        if (riding() != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public void fog(EntityViewRenderEvent.FogDensity e) {
        EntitySubmarine sub = riding();
        if (sub == null || !sub.isInWater()) return;
        GlStateManager.setFog(GlStateManager.FogMode.EXP);
        e.setDensity(sub.lights() ? 0.018F : 0.06F);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.HOTBAR) return;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution r = e.getResolution();
        int w = r.getScaledWidth(), h = r.getScaledHeight();
        EntitySubmarine sub = riding();
        if (sub != null) {
            if (mc.gameSettings.thirdPersonView == 0) picture(COCKPIT, 0, 0, w, h, 1F);
            int seat = sub.seatOf(mc.player);
            text(seat == 1 ? "Rul 2: chuqurlik" : "Rul 1: haydash", w / 2, 6, 0xFFE082);
            text(String.format("Chuqurlik %d m   Tezlik %d   X %d  Z %d", Math.max(0, (int) (mc.world.getSeaLevel() - sub.posY)),
                    Math.round(sub.speed() * 44), MathHelper.floor(sub.posX), MathHelper.floor(sub.posZ)), w / 2, 17, 0xB3E5FC);
            text("Sakrash: yuqoriga   Egilish: pastga   E: menyu", w / 2, 28, 0x90A4AE);
        }
        animation(w, h);
    }

    /** The lid swings open, then the ladder rushes past and the screen goes dark. */
    private void animation(int w, int h) {
        long t = System.currentTimeMillis() - enterAt;
        if (t > 2300) return;
        Minecraft mc = Minecraft.getMinecraft();
        float black = t < 1300 ? Math.min(1, t / 300F) : Math.max(0, 1 - (t - 1800) / 500F);
        Gui.drawRect(0, 0, w, h, (int) (Math.min(1, black) * 255) << 24 | 0x05080C);
        int size = h * 3 / 4;
        if (t < 900) {
            float open = Math.max(0, (t - 300) / 600F);
            picture(SHAFT, (w - size) / 2, (h - size) / 2, size, size, 1F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(w / 2F, (h - size) / 2F, 0);
            GlStateManager.scale(1, Math.max(0.04F, 1 - open), 1);
            picture(LID, -size / 2, 0, size, size, 1F);
            GlStateManager.popMatrix();
        } else if (t < 1800) {
            int move = (int) ((t - 900) / 3 % size);
            for (int i = -1; i <= h / size + 1; i++) picture(SHAFT, (w - size) / 2, i * size - move, size, size, black);
        }
        if (t < 1800) text(t < 900 ? "Lyuk ochilmoqda..." : "Pastga tushilmoqda...", w / 2, h - 20, 0xFFFFFF);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(Gui.ICONS);
    }

    private static void picture(ResourceLocation tex, int x, int y, int w, int h, float alpha) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, alpha);
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, w, h, w, h);
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void text(String s, int cx, int y, int color) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.fontRenderer.drawStringWithShadow(s, cx - mc.fontRenderer.getStringWidth(s) / 2, y, color);
    }
}
