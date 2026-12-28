package uz.azamat.realphone;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.WorldSavedData;

/** Everything that must survive a restart: players, operators, groups. */
public class Data extends WorldSavedData {
    private static final String KEY = "realphone";
    NBTTagCompound root = new NBTTagCompound();

    public Data() { super(KEY); }
    public Data(String name) { super(name); }

    static Data get(MinecraftServer s) {
        Data d = (Data) s.getWorld(0).getMapStorage().getOrLoadData(Data.class, KEY);
        if (d == null) {
            d = new Data();
            s.getWorld(0).getMapStorage().setData(KEY, d);
        }
        if (!d.root.hasKey("ops")) {
            NBTTagCompound op = new NBTTagCompound();
            op.setString("name", "MineCell");
            op.setString("owner", "");
            op.setInteger("color", 0xE0A800);
            NBTTagList t = new NBTTagList();
            t.appendTag(tariff("Start", 10000, 1));
            t.appendTag(tariff("Oddiy", 20000, 3));
            t.appendTag(tariff("Yoshlar", 30000, 8));
            t.appendTag(tariff("Katta", 50000, 20));
            t.appendTag(tariff("Cheksiz", 80000, -1));
            op.setTag("tariffs", t);
            NBTTagList ops = new NBTTagList();
            ops.appendTag(op);
            d.root.setTag("ops", ops);
        }
        return d;
    }

    static NBTTagCompound tariff(String name, int price, int gb) {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("name", name);
        t.setInteger("price", price);
        t.setInteger("gb", gb);
        return t;
    }

    NBTTagCompound player(String name) {
        NBTTagCompound all = root.getCompoundTag("players");
        root.setTag("players", all);
        if (!all.hasKey(name)) {
            NBTTagCompound p = new NBTTagCompound();
            p.setBoolean("internet", true);
            p.setInteger("alarm", -1);
            all.setTag(name, p);
        }
        return all.getCompoundTag(name);
    }

    String byNumber(String number) {
        if (number.isEmpty()) return null;
        NBTTagCompound all = root.getCompoundTag("players");
        for (String n : all.getKeySet()) {
            if (all.getCompoundTag(n).getString("number").equals(number)) return n;
        }
        return null;
    }

    static NBTTagList list(NBTTagCompound c, String key) {
        if (!c.hasKey(key)) c.setTag(key, new NBTTagList());
        return (NBTTagList) c.getTag(key);
    }

    static void push(NBTTagCompound c, String key, NBTTagCompound item, int max) {
        NBTTagList l = list(c, key);
        l.appendTag(item);
        while (l.tagCount() > max) l.removeTag(0);
    }

    static NBTTagCompound find(NBTTagList l, String name) {
        for (int i = 0; i < l.tagCount(); i++) {
            if (l.getCompoundTagAt(i).getString("name").equalsIgnoreCase(name)) return l.getCompoundTagAt(i);
        }
        return null;
    }

    @Override
    public void readFromNBT(NBTTagCompound n) { root = n.getCompoundTag("root"); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound n) {
        n.setTag("root", root);
        return n;
    }
}
