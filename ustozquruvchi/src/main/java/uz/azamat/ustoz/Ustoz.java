package uz.azamat.ustoz;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

public class Ustoz implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping pick = KeyBindingHelper.registerKeyBinding(new KeyMapping("Ustoz Quruvchi: loyihalar",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "Ustoz Quruvchi"));
        KeyMapping place = KeyBindingHelper.registerKeyBinding(new KeyMapping("Ustoz Quruvchi: joylashtirish",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "Ustoz Quruvchi"));
        Build.load();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (pick.consumeClick()) client.setScreen(new Screens.Pick());
            while (place.consumeClick()) {
                if (Build.project == null) client.setScreen(new Screens.Pick());
                else client.setScreen(new Screens.Place(Screens.looking(client)));
            }
            // Before it is locked the design follows the crosshair
            if (!Build.locked && Build.project != null && client.screen == null) {
                BlockPos looked = Screens.looking(client);
                if (looked != null) Build.anchor = looked;
            }
            Build.tick(client);
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(Ghost::render);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
    }

    private static void hud(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        Step s = Build.current();
        if (s == null || client.level == null || client.screen != null || client.options.renderDebug) return;
        if (!Build.locked) {
            g.drawString(client.font, "Joyni tanlang, keyin J bosib qotiring", 4, 4, 0xFFFF55);
            return;
        }
        int width = Math.min(200, client.getWindow().getGuiScaledWidth() / 2);
        int y = 4;
        g.drawString(client.font, "Qadam " + (Build.step + 1) + "/" + Build.project.steps().size(), 4, y, 0xAAAAAA);
        y = lines(g, client, s.name(), width, y + 11, 0xFFFF55);
        y = lines(g, client, s.hint(), width, y, 0xFFFFFF);
        if (s.isBlock()) {
            if (Build.wanted(s) == null) {
                lines(g, client, "Bu blok o'yinda topilmadi: " + s.block(), width, y, 0xFF5555);
                return;
            }
            BlockState actual = client.level.getBlockState(Build.pos(s));
            if (!actual.isAir() && !Build.matches(s, actual))
                lines(g, client, "XATO: blok yoki yo'nalish noto'g'ri. Wrench bilan burang yoki qayta qo'ying.",
                        width, y, 0xFF5555);
        }
    }

    private static int lines(GuiGraphics g, Minecraft client, String text, int width, int y, int color) {
        for (FormattedCharSequence line : client.font.split(Component.literal(text), width)) {
            g.drawString(client.font, line, 4, y, color);
            y += 10;
        }
        return y;
    }
}
