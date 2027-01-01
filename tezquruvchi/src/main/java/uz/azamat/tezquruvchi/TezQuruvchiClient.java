package uz.azamat.tezquruvchi;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class TezQuruvchiClient implements ClientModInitializer {
    private static int sent = 0;

    @Override
    public void onInitializeClient() {
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.tezquruvchi.menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.tezquruvchi"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) client.setScreen(new Menu(false));
            if (client.player == null) {
                sent = 0;
                return;
            }
            int keys = 0;
            if (client.player.isPassenger() && client.screen == null) {
                if (client.options.keyUp.isDown()) keys |= Driving.W;
                if (client.options.keyLeft.isDown()) keys |= Driving.A;
                if (client.options.keyDown.isDown()) keys |= Driving.S;
                if (client.options.keyRight.isDown()) keys |= Driving.D;
            }
            if (keys != sent) {
                sent = keys;
                FriendlyByteBuf buf = PacketByteBufs.create();
                buf.writeByte(keys);
                ClientPlayNetworking.send(TezQuruvchi.KEYS, buf);
            }
        });
    }

    private static final class Menu extends Screen {
        private final boolean confirm;

        Menu(boolean confirm) {
            super(Component.literal(confirm ? "Kichik mashina qurilsinmi?" : "Nima quramiz?"));
            this.confirm = confirm;
        }

        @Override
        protected void init() {
            int x = width / 2 - 100, y = height / 2 - 20;
            addRenderableWidget(Button.builder(Component.literal(confirm ? "Ha, qur!" : "Kichik mashina"), b -> {
                Minecraft client = Minecraft.getInstance();
                if (confirm) {
                    ClientPlayNetworking.send(TezQuruvchi.BUILD, PacketByteBufs.create());
                    client.setScreen(null);
                } else {
                    client.setScreen(new Menu(true));
                }
            }).bounds(x, y, 200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Bekor qilish"), b -> onClose())
                    .bounds(x, y + 24, 200, 20).build());
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            renderBackground(graphics);
            graphics.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
            super.render(graphics, mouseX, mouseY, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
