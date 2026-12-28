package uz.azamat.realphone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** F4, the 3D phone in the hand, walking while the screen is open, and the microphone tick. */
public class Hand {
    static final KeyBinding KEY = new KeyBinding("Telefonni qo'lga olish", Keyboard.KEY_F4, "RealPhone");
    private int previousSlot = -1;
    private static long pulled;
    private boolean wasHolding;

    static void register() { ClientRegistry.registerKeyBinding(KEY); }

    static RealPhone.PhoneItem held() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return null;
        ItemStack s = mc.player.getHeldItemMainhand();
        return s.getItem() instanceof RealPhone.PhoneItem ? (RealPhone.PhoneItem) s.getItem() : null;
    }

    void toggle() {
        Minecraft mc = Minecraft.getMinecraft();
        if (held() != null) {
            if (previousSlot >= 0) mc.player.inventory.currentItem = previousSlot;
            else mc.player.inventory.currentItem = (mc.player.inventory.currentItem + 1) % 9;
            previousSlot = -1;
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (mc.player.inventory.getStackInSlot(i).getItem() instanceof RealPhone.PhoneItem) {
                previousSlot = mc.player.inventory.currentItem;
                mc.player.inventory.currentItem = i;
                return;
            }
        }
        Net.send("equip"); // the server moves a phone from the backpack into the hand
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        while (KEY.isPressed()) toggle();
        boolean holding = held() != null;
        if (holding && !wasHolding) {
            pulled = System.currentTimeMillis();
            ClientProxy.beep(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1.3F);
        }
        wasHolding = holding;
        NBTTagCompound st = ClientProxy.state;
        boolean call = st.hasKey("call") && st.getCompoundTag("call").getBoolean("active");
        Voice.tick(call || st.getBoolean("streaming"));
    }

    /** Lets the player keep walking while the phone screen is open. */
    @SubscribeEvent
    public void input(InputUpdateEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiPhone) || ((GuiPhone) mc.currentScreen).typing()) return;
        GameSettings g = mc.gameSettings;
        MovementInput m = e.getMovementInput();
        m.forwardKeyDown = down(g.keyBindForward);
        m.backKeyDown = down(g.keyBindBack);
        m.leftKeyDown = down(g.keyBindLeft);
        m.rightKeyDown = down(g.keyBindRight);
        m.jump = down(g.keyBindJump);
        m.sneak = down(g.keyBindSneak);
        m.moveForward = (m.forwardKeyDown ? 1 : 0) - (m.backKeyDown ? 1 : 0);
        m.moveStrafe = (m.leftKeyDown ? 1 : 0) - (m.rightKeyDown ? 1 : 0);
        if (m.sneak) {
            m.moveForward *= 0.3F;
            m.moveStrafe *= 0.3F;
        }
    }

    private static boolean down(KeyBinding k) {
        int c = k.getKeyCode();
        return c > 0 && c < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(c);
    }

    // ---------- 3D phone ----------

    @SubscribeEvent
    public void render(RenderSpecificHandEvent e) {
        RealPhone.PhoneItem phone = held();
        if (phone == null) return;
        if (e.getHand() != EnumHand.MAIN_HAND) return;
        e.setCanceled(true);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.thirdPersonView != 0) return;

        float t = Math.min(1F, (System.currentTimeMillis() - pulled) / 700F);
        float ease = 1F - (1F - t) * (1F - t) * (1F - t);
        float bob = (float) Math.sin(mc.player.distanceWalkedModified * 3.0F) * 0.008F;

        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.translate(0.30F + bob, -0.19F - (1F - ease) * 0.55F + Math.abs(bob), -0.62F);
        GlStateManager.rotate(-14F - (1F - ease) * 70F, 0, 1, 0);
        GlStateManager.rotate((1F - ease) * -50F + 4F, 1, 0, 0);
        GlStateManager.rotate((1F - ease) * 35F - 3F, 0, 0, 1);

        boolean smart = phone.model.smart();
        float w = smart ? 0.19F : 0.15F, h = smart ? 0.40F : 0.32F, d = 0.022F;
        int body = phone.model.color;
        // hand: palm behind, thumb and fingers wrapped around the edges
        box(w / 2 - 0.04F, -h / 2 - 0.16F, -0.09F, w / 2 + 0.07F, -h / 2 + 0.10F, -d / 2 - 0.004F, 0xC68E6A);
        box(w / 2 + 0.01F, -h / 2 - 0.45F, -0.11F, w / 2 + 0.13F, -h / 2 - 0.13F, -0.01F, 0x2F6FA8);
        box(w / 2 - 0.012F, -h / 2 + 0.05F, -d, w / 2 + 0.035F, -h / 2 + 0.17F, d, 0xD29B76);
        for (int i = 0; i < 3; i++) {
            float fy = -h / 2 - 0.01F + i * 0.048F;
            box(-w / 2 - 0.028F, fy, -0.05F, -w / 2 + 0.004F, fy + 0.04F, d * 0.9F, 0xC68E6A);
        }
        // body, side buttons, camera block on the back
        box(-w / 2, -h / 2, -d / 2, w / 2, h / 2, d / 2, body);
        box(w / 2, 0.04F, -0.005F, w / 2 + 0.005F, 0.11F, 0.005F, 0x222222);
        box(-w / 2 + 0.015F, h / 2 - 0.09F, -d / 2 - 0.008F, -w / 2 + 0.08F, h / 2 - 0.015F, -d / 2, 0x111111);

        // screen, drawn in pixels: 100 wide
        float px = (w - 0.012F) / 100F;
        int sh = Math.round((h - 0.012F) / px);
        GlStateManager.translate(-(w - 0.012F) / 2, (h - 0.012F) / 2, d / 2 + 0.001F);
        GlStateManager.scale(px, -px, px);
        screen(phone.model, sh, t);

        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
        GlStateManager.popMatrix();
    }

    private void screen(Model model, int sh, float t) {
        Minecraft mc = Minecraft.getMinecraft();
        NBTTagCompound st = ClientProxy.state, me = st.getCompoundTag("me");
        ItemStack held = mc.player.getHeldItemMainhand();
        if (t < 0.55F || RealPhone.isOff(held) || RealPhone.battery(held) <= 0) { // screen off
            rect(0, 0, 100, sh, 0x050505, 0);
            return;
        }
        if (t < 1F) { // boot logo
            rect(0, 0, 100, sh, 0x050505, 0);
            label(model.smart() ? model.title.split(" ")[0] : "RealPhone", sh / 2 - 4, 0xFFFFFF);
            return;
        }
        int[] wall = GuiPhone.WALLPAPERS[Math.floorMod(me.getInteger("wall"), GuiPhone.WALLPAPERS.length)];
        rect(0, 0, 100, sh / 2, model.smart() ? wall[0] : 0x8FB58F, 0);
        rect(0, sh / 2, 100, sh, model.smart() ? wall[1] : 0x7EA37E, 0);
        long time = (mc.world.getWorldTime() + 6000) % 24000;
        label(String.format("%02d:%02d", time / 1000, time % 1000 * 60 / 1000), 8, 0xFFFFFF);
        if (st.hasKey("call")) {
            icon("phone", 34, 40, 32);
            label(st.getCompoundTag("call").getString("peer"), 80, 0xFFFFFF);
            label(st.getCompoundTag("call").getBoolean("active") ? "suhbat" : "qo'ng'iroq...", 92, 0xFFE082);
        } else if (!ClientProxy.watching().isEmpty() && ClientProxy.video != null) {
            GlStateManager.translate(0, 0, 0.4F);
            ClientProxy.video.draw(2, 60, 96, 96 * ClientProxy.VH / ClientProxy.VW);
            label(ClientProxy.watching(), 120, 0xFFFFFF);
        } else {
            String[] apps = model.smart() ? new String[]{"phone", "sms", "gram", "tube", "camera", "gallery", "maps", "store", "bank", "music", "clock", "settings"}
                    : new String[]{"phone", "sms", "contacts", "clock", "snake", "settings"};
            for (int i = 0; i < apps.length; i++) icon(apps[i], 7 + (i % 3) * 31, 26 + (i / 3) * 31, 24);
        }
        if (System.currentTimeMillis() < ClientProxy.toastUntil) {
            GlStateManager.translate(0, 0, 0.8F);
            rect(3, 20, 97, 36, 0x1565C0, 0);
            label(mc.fontRenderer.trimStringToWidth(ClientProxy.toast, 90), 24, 0xFFFFFF);
        }
    }

    private static int layer;

    static void rect(int x1, int y1, int x2, int y2, int rgb, int z) {
        GlStateManager.disableTexture2D();
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, bl = rgb & 255;
        b.pos(x1, y2, z).color(r, g, bl, 255).endVertex();
        b.pos(x2, y2, z).color(r, g, bl, 255).endVertex();
        b.pos(x2, y1, z).color(r, g, bl, 255).endVertex();
        b.pos(x1, y1, z).color(r, g, bl, 255).endVertex();
        t.draw();
        GlStateManager.enableTexture2D();
    }

    static void icon(String name, int x, int y, int size) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, 0.3F);
        GlStateManager.color(1, 1, 1, 1);
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(RealPhone.ID, "textures/gui/" + name + ".png"));
        ClientProxy.quad(x, y, size, size, 0, 1, 1, 0);
        GlStateManager.popMatrix();
    }

    static void label(String s, int y, int color) {
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, 0.6F);
        mc.fontRenderer.drawString(s, 50 - mc.fontRenderer.getStringWidth(s) / 2, y, color);
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** A solid box; each face gets its own shade so the shape reads without lighting. */
    static void box(float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
        GlStateManager.disableTexture2D();
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        face(b, rgb, 1.00F, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2);
        face(b, rgb, 0.75F, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1);
        face(b, rgb, 0.60F, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1);
        face(b, rgb, 0.85F, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1);
        face(b, rgb, 1.20F, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
        face(b, rgb, 0.50F, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2);
        t.draw();
        GlStateManager.enableTexture2D();
    }

    private static void face(BufferBuilder b, int rgb, float shade, float... v) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * shade)), g = Math.min(255, (int) ((rgb >> 8 & 255) * shade)),
                bl = Math.min(255, (int) ((rgb & 255) * shade));
        for (int i = 0; i < 12; i += 3) b.pos(v[i], v[i + 1], v[i + 2]).color(r, g, bl, 255).endVertex();
    }
}
