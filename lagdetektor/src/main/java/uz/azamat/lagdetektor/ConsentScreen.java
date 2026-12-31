package uz.azamat.lagdetektor;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

class ConsentScreen extends Screen {
    ConsentScreen() {
        super(Component.literal("O'yin tekshirilsinmi?"));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Ha, boshlash"), b -> {
            LagDetektor.start();
            onClose();
        }).bounds(width / 2 - 105, height / 2 + 10, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Yo'q"), b -> onClose())
                .bounds(width / 2 + 5, height / 2 + 10, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 30, 0xFFFFFF);
        graphics.drawCenteredString(font, "O'yinni tekshirib boramiz va hisobot yozamiz.",
                width / 2, height / 2 - 14, 0xAAAAAA);
        super.render(graphics, mouseX, mouseY, delta);
    }
}
