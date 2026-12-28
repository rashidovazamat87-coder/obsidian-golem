package uz.azamat.realphone;

public enum Model {
    KEYPAD("keypad", "Tugmali telefon", "-", 0, 0, 7000, 0x555B66),
    BLUEMAGIC("bluemagic", "BlueMagic 12 Pro", "16", 16, 512, 7500, 0x1E4FD8),
    NOVA("nova", "Sunsang Nova 26 Ultra", "16", 12, 512, 5000, 0x6E6A75),
    AIKU("aiku", "aiKU 16", "16", 16, 256, 7000, 0xD8501E),
    NOTE("rubin_note", "Rubin Note 15", "15", 8, 128, 5500, 0x2E9E6B),
    K90("rubin_k90", "Rubin K90", "16", 12, 256, 6500, 0x8E2E9E),
    VIVID("vivid", "Vivid X300", "16", 12, 256, 6000, 0xC8A24A);

    public final String id, title, android;
    public final int ram, rom, mah, color;

    Model(String id, String title, String android, int ram, int rom, int mah, int color) {
        this.id = id;
        this.title = title;
        this.android = android;
        this.ram = ram;
        this.rom = rom;
        this.mah = mah;
        this.color = color;
    }

    public boolean smart() { return this != KEYPAD; }
    public int maxRecent() { return ram >= 16 ? 6 : ram >= 12 ? 5 : ram >= 8 ? 3 : 1; }
    public int maxPhotos() { return rom >= 512 ? 40 : rom >= 256 ? 20 : 10; }
}
