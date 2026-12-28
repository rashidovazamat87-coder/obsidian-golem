package uz.azamat.realphone;

import net.minecraft.nbt.NBTTagCompound;

public class CommonProxy {
    public void init() {}
    public void openPhone(Model m, boolean boot) {}
    public void openPaynet() {}
    public void onSync(NBTTagCompound t) {}
    public void onFrame(Net.Frame f) {}
    public void onVoice(Net.Frame f) {}
}
