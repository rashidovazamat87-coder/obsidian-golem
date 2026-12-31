package uz.azamat.lagdetektor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

public class LagDetektor implements ClientModInitializer {
    private static Recorder recorder;
    private static boolean ask;

    static void start() {
        recorder = new Recorder();
        Stats.recording = true;
    }

    private static void stop() {
        if (recorder != null) {
            recorder.save();
        }
        recorder = null;
        Stats.recording = false;
        Stats.shipState = Stats.State.NONE;
        Stats.shipInfo = "";
    }

    @Override
    public void onInitializeClient() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> Stats.server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> Stats.server = null);
        ServerTickEvents.START_SERVER_TICK.register(s -> Stats.tickStart());
        ServerTickEvents.END_SERVER_TICK.register(Stats::tickEnd);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ask = true);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ask = false;
            client.execute(LagDetektor::stop);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (ask && mc.player != null && mc.screen == null) {
                ask = false;
                mc.setScreen(new ConsentScreen());
            }
        });

        HudRenderCallback.EVENT.register((graphics, delta) -> {
            Recorder r = recorder;
            Minecraft mc = Minecraft.getInstance();
            if (r == null) {
                return;
            }
            if (mc.screen != null || mc.isPaused() || !mc.isWindowActive()) {
                r.skip();
                return;
            }
            r.frame();
            if (!mc.options.renderDebug) {
                graphics.drawString(mc.font, "O'yin tekshirilmoqda...", 4, 4, 0xFFFF55);
                graphics.drawString(mc.font, "FPS " + r.fps + " | tick " + Math.round(r.mspt) + " ms | " + r.verdict,
                        4, 15, 0xFFFFFF);
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof PauseScreen && recorder != null) {
                recorder.save();
                Screens.getButtons(screen).add(Button.builder(Component.literal("Hisobotni nusxalash"), b -> {
                    if (recorder != null) {
                        client.keyboardHandler.setClipboard(recorder.report());
                        b.setMessage(Component.literal("Nusxalandi!"));
                    }
                }).bounds(4, 4, 130, 20).build());
            }
        });
    }
}
