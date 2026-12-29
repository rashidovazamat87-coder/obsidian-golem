package uz.azamat.realphone;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

public class GuiPaynet extends GuiScreen {
    private GuiTextField number;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        String old = number == null ? ClientProxy.state.getCompoundTag("me").getString("number") : number.getText();
        fontRenderer = HdFont.get();
        number = new GuiTextField(0, fontRenderer, width / 2 - 70, 60, 140, 18);
        number.setMaxStringLength(12);
        number.setText(old);
        number.setFocused(true);
        buttonList.clear();
        buttonList.add(new GuiButton(1, width / 2 - 70, 86, 140, 20, "1 oltin quyma solish"));
        buttonList.add(new GuiButton(2, width / 2 - 70, 110, 140, 20, "Yopish"));
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b.id == 1) Net.send("paynet", number.getText());
        else mc.displayGuiScreen(null);
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (!number.textboxKeyTyped(c, key)) super.keyTyped(c, key);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        super.mouseClicked(x, y, button);
        number.mouseClicked(x, y, button);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        drawRect(width / 2 - 90, 20, width / 2 + 90, 160, 0xFF0B6E3A);
        drawCenteredString(fontRenderer, "PAYNET", width / 2, 28, 0xFFFFFF);
        drawCenteredString(fontRenderer, "Telefon raqami", width / 2, 46, 0xCCFFCC);
        number.drawTextBox();
        drawCenteredString(fontRenderer, "1 quyma = 10 000 so'm", width / 2, 136, 0xFFE082);
        super.drawScreen(mx, my, pt);
        if (System.currentTimeMillis() < ClientProxy.toastUntil) {
            drawCenteredString(fontRenderer, ClientProxy.toast, width / 2, 148, 0xFFFFFF);
        }
    }

    @Override
    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
