package uz.azamat.deepsea;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/** Where every submarine is, and which rooms are already built. */
public class SubData extends WorldSavedData {
    private NBTTagCompound tag = new NBTTagCompound();

    public SubData(String name) { super(name); }

    static SubData get(World world) {
        World main = world.getMinecraftServer().getWorld(0);
        SubData d = (SubData) main.getMapStorage().getOrLoadData(SubData.class, "deepsea_subs");
        if (d == null) {
            d = new SubData("deepsea_subs");
            main.getMapStorage().setData("deepsea_subs", d);
        }
        return d;
    }

    int newSlot() {
        int n = tag.getInteger("next");
        tag.setInteger("next", n + 1);
        markDirty();
        return n;
    }

    NBTTagCompound sub(int slot) {
        String k = "s" + slot;
        if (!tag.hasKey(k)) tag.setTag(k, new NBTTagCompound());
        return tag.getCompoundTag(k);
    }

    void record(EntitySubmarine s) {
        NBTTagCompound c = sub(s.slot);
        c.setInteger("dim", s.world.provider.getDimension());
        c.setDouble("x", s.posX);
        c.setDouble("y", s.posY);
        c.setDouble("z", s.posZ);
        c.setUniqueId("id", s.getUniqueID());
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) { tag = nbt.getCompoundTag("subs"); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setTag("subs", tag);
        return nbt;
    }
}
