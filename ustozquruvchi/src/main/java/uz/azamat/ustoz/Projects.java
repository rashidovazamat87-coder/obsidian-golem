package uz.azamat.ustoz;

import java.util.ArrayList;
import java.util.List;

public final class Projects {
    public record Project(String title, List<Step> steps) {}

    public static final List<Project> ALL = List.of(turret());

    private static Project turret() {
        List<Step> s = new ArrayList<>();
        s.add(Step.info("Tayyorlanish", "Minora kema (kuzov) ustida quriladi: simlar faqat kemada ishlaydi. "
                + "Kuzov tomida joy tanlang, J bilan qotiring, keyin J > Keyingi qadam."));

        String gearbox = "create:gearbox", shaft = "create:shaft", gearshift = "create:gearshift";
        String clutch = "create_connected:inverted_clutch", motor = "create:creative_motor", casing = "create:andesite_casing";

        // Yaw drive, under and behind the mount
        s.add(new Step(0, 0, 0, gearbox, "axis=across", "Vertical Gearbox", "Birinchi blok. Yuqoriga va orqaga aylanish uzatadi."));
        s.add(new Step(0, 0, -1, shaft, "axis=along", "Shaft", "Gearbox orqasiga, oldindan orqaga yotsin."));
        s.add(new Step(0, 0, -2, gearshift, "axis=along", "Gearshift", "Chapga/o'ngga yo'nalishini almashtiradi."));
        s.add(new Step(0, 0, -3, clutch, "axis=along", "Inverted Clutch", "Signal bo'lsagina burilish ishlaydi."));
        s.add(new Step(0, 0, -4, motor, "facing=F", "Creative Motor", "Vali oldinga, clutch tomonga qarasin."));
        s.add(Step.at(0, 0, -4, "Motor tezligi", "Motordagi qiymat katagini bosib turib 16 RPM qiling. Keyin J > Keyingi qadam."));

        // Deck around the mechanism
        for (int z = 1; z >= -4; z--) {
            if (z != 1) {
                s.add(new Step(-1, 0, z, casing, "", "Andesite Casing", "Minora poli, chap tomon."));
                s.add(new Step(1, 0, z, casing, "", "Andesite Casing", "Minora poli, o'ng tomon."));
            }
        }
        s.add(new Step(0, 0, 1, casing, "", "Andesite Casing", "Minora polining old qismi."));

        s.add(new Step(0, 1, 0, "createbigcannons:cannon_mount", "facing=F,vertical_direction=down", "Cannon Mount",
                "Gearbox ustiga. Oldinga qarab va biroz pastga qarab qo'ying: val pastda, og'zi oldinda."));

        // Pitch drive, to the right of the mount
        s.add(new Step(1, 1, 0, shaft, "axis=across", "Shaft", "Mount'ning o'ng yoniga, yonboshlab."));
        s.add(new Step(2, 1, 0, gearshift, "axis=across", "Gearshift", "Tepaga/pastga yo'nalishini almashtiradi."));
        s.add(new Step(3, 1, 0, clutch, "axis=across", "Inverted Clutch", "Signal bo'lsagina ko'tarish ishlaydi."));
        s.add(new Step(4, 1, 0, motor, "facing=L", "Creative Motor", "Vali mount tomonga qarasin."));
        s.add(Step.at(4, 1, 0, "Motor tezligi", "Bu motorni ham 16 RPM qiling. Keyin J > Keyingi qadam."));

        // Temporary support, so the cannon does not break off the ship before it is assembled
        for (int y = 1; y <= 3; y++)
            s.add(new Step(-1, y, 0, "minecraft:cobblestone", "", "Cobblestone (vaqtinchalik)",
                    "Tayanch ustun. To'p yig'ilgach olib tashlanadi."));

        s.add(new Step(0, 3, 0, "createbigcannons:cast_iron_autocannon_recoil_spring", "facing=F",
                "Cast Iron Autocannon Recoil Spring", "Tayanch yoniga. Og'zi oldinga. Qizil bo'lsa Wrench bilan burang."));
        s.add(new Step(0, 3, -1, "createbigcannons:cast_iron_autocannon_breech", "facing=F",
                "Cast Iron Autocannon Breech", "Spring'ning orqa yuzini bosib qo'ying. Og'zi oldinga."));
        for (int z = 1; z <= 3; z++)
            s.add(new Step(0, 3, z, "createbigcannons:cast_iron_autocannon_barrel", "axis=along",
                    "Cast Iron Autocannon Barrel", "Oldingi blokning old yuzini bosib qo'ying."));

        s.add(new Step(0, 1, -1, "minecraft:lever", "face=wall,facing=B", "Lever",
                "Mount'ning orqa yuziga. U to'pni yig'adi."));
        s.add(Step.at(0, 1, -1, "To'pni yig'ish", "Lever'ni yoqing: to'p mount'ga ulanadi. Keyin 3 ta "
                + "Cobblestone tayanchni sindiring. J > Keyingi qadam."));

        s.add(new Step(-1, 1, -2, "drivebywire:controller_hub", "", "Controller Hub", "Chap poldagi Casing ustiga."));
        s.add(Step.at(-1, 1, -2, "Simlar haqida", "Wire (Drive-By-Wire) oling. Hub'ni bosing, kanalni scroll bilan "
                + "tanlang (Zalith'ga Scroll tugmasini qo'shing), keyin nishon blokni bosing. J > Keyingi qadam."));
        s.add(Step.at(0, 0, -3, "Sim 1: keyLeft (A)", "Hub > kanal keyLeft > pastdagi Inverted Clutch. Keyin J > Keyingi."));
        s.add(Step.at(0, 0, -3, "Sim 2: keyRight (D)", "Hub > kanal keyRight > shu Inverted Clutch. Keyin J > Keyingi."));
        s.add(Step.at(0, 0, -2, "Sim 3: keyRight (D)", "Hub > kanal keyRight > pastdagi Gearshift. Keyin J > Keyingi."));
        s.add(Step.at(3, 1, 0, "Sim 4: keyUp (W)", "Hub > kanal keyUp > yondagi Inverted Clutch. Keyin J > Keyingi."));
        s.add(Step.at(3, 1, 0, "Sim 5: keyDown (S)", "Hub > kanal keyDown > shu Inverted Clutch. Keyin J > Keyingi."));
        s.add(Step.at(2, 1, 0, "Sim 6: keyDown (S)", "Hub > kanal keyDown > yondagi Gearshift. Keyin J > Keyingi."));
        s.add(Step.at(0, 1, 0, "Sim 7: keyJump (Space)", "Hub > kanal keyJump > Cannon Mount'ning OLD yuzi (otish). J > Keyingi."));
        s.add(Step.at(-1, 1, -2, "Linked Controller", "Create Linked Controller bilan Controller Hub'ni o'ng tugmada bir marta "
                + "bosing. Keyin qo'lda ushlab ishga tushiring. J > Keyingi qadam."));
        s.add(Step.info("O'q", "Autocannon Ammo Container'ni AP Autocannon Round bilan to'ldirib, Breech'ni bosing. J > Keyingi qadam."));
        s.add(Step.info("Tayyor!", "A/D buradi, W/S ko'taradi, Space otadi. Yo'nalish teskari bo'lsa, o'sha ikki tugmaning "
                + "simlarini almashtiring."));
        return new Project("Tank minorasi (Autocannon)", s);
    }
}
