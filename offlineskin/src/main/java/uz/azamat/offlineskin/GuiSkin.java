package uz.azamat.offlineskin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.List;

class GuiSkin extends GuiScreen {
    private final GuiScreen parent;
    private final Skins skins;
    private List<String> files;
    private int page;
    private int perPage;
    private String error = "";

    GuiSkin(GuiScreen parent, Skins skins) {
        this.parent = parent;
        this.skins = skins;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        files = skins.list();
        perPage = Math.max(1, (height - 100) / 22);
        if (page * perPage >= files.size()) {
            page = 0;
        }
        for (int i = 0; i < perPage && page * perPage + i < files.size(); i++) {
            String file = files.get(page * perPage + i);
            String label = fontRenderer.trimStringToWidth(file.substring(0, file.length() - 4), 130);
            if (file.equals(skins.selected)) {
                label = "> " + label + " <";
            }
            buttonList.add(new GuiButton(100 + i, 10, 30 + i * 22, 150, 20, label));
        }
        int bottom = height - 26;
        buttonList.add(new GuiButton(1, 10, bottom, 74, 20, "Done"));
        buttonList.add(new GuiButton(2, 88, bottom, 100, 20, skins.slim ? "Arms: Alex" : "Arms: Steve"));
        buttonList.add(new GuiButton(3, 192, bottom, 74, 20, "Refresh"));
        buttonList.add(new GuiButton(4, 270, bottom, 74, 20, "Default"));
        if (files.size() > perPage) {
            buttonList.add(new GuiButton(5, 10, bottom - 22, 150, 20, "Next page"));
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        error = "";
        if (button.id == 1) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == 2) {
            skins.select(skins.selected, !skins.slim);
        } else if (button.id == 4) {
            skins.select("", skins.slim);
        } else if (button.id == 5) {
            page++;
        } else if (button.id >= 100) {
            if (!skins.select(files.get(page * perPage + button.id - 100), skins.slim)) {
                error = "Skin must be a 64x64 or 64x32 PNG";
            }
        }
        initGui();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, "OfflineSkin", width / 2, 10, 0xFFFFFF);
        if (files.isEmpty()) {
            drawString(fontRenderer, "Put .png skins into the", 10, 34, 0xAAAAAA);
            drawString(fontRenderer, "\"skins\" folder of the game", 10, 46, 0xAAAAAA);
        }
        if (!error.isEmpty()) {
            drawCenteredString(fontRenderer, error, width / 2, 20, 0xFF5555);
        }
        int cx = width * 3 / 4;
        float pixels = Math.min((height - 80) / 2.3F, width / 4.0F);
        skins.draw(cx, (int) (height / 2 - pixels / 2), pixels, 180.0F + (cx - mouseX) * 0.6F);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
