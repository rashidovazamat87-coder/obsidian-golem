package uz.azamat.realphone;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = RealPhone.ID, name = "RealPhone", version = "2.0", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = RealPhone.ID)
public class RealPhone {
    public static final String ID = "realphone";
    public static SimpleNetworkWrapper NET;

    @SidedProxy(clientSide = "uz.azamat.realphone.ClientProxy", serverSide = "uz.azamat.realphone.CommonProxy")
    public static CommonProxy proxy;

    public static final CreativeTabs TAB = new CreativeTabs(ID) {
        @Override
        public ItemStack getTabIconItem() { return new ItemStack(PHONES[1]); }
    };

    public static final PhoneItem[] PHONES = new PhoneItem[Model.values().length];
    public static final Block PAYNET = new Machine("paynet");
    public static final Block CHARGER = new Machine("charger");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NET = NetworkRegistry.INSTANCE.newSimpleChannel(ID);
        NET.registerMessage(Net.ActionHandler.class, Net.Action.class, 0, Side.SERVER);
        NET.registerMessage(Net.SyncHandler.class, Net.Sync.class, 1, Side.CLIENT);
        NET.registerMessage(Net.FrameUp.class, Net.Frame.class, 2, Side.SERVER);
        NET.registerMessage(Net.FrameDown.class, Net.Frame.class, 2, Side.CLIENT);
        NET.registerMessage(Net.VoiceUp.class, Net.VoicePacket.class, 3, Side.SERVER);
        NET.registerMessage(Net.VoiceDown.class, Net.VoicePacket.class, 3, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(new Server());
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStart(FMLServerStartingEvent e) {
        Server.reset();
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> e) {
        e.getRegistry().registerAll(PAYNET, CHARGER);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> e) {
        for (Model m : Model.values()) {
            PHONES[m.ordinal()] = new PhoneItem(m);
            e.getRegistry().register(PHONES[m.ordinal()]);
        }
        e.getRegistry().register(new ItemBlock(PAYNET).setRegistryName(PAYNET.getRegistryName()));
        e.getRegistry().register(new ItemBlock(CHARGER).setRegistryName(CHARGER.getRegistryName()));
    }

    public static int battery(ItemStack s) {
        return s.hasTagCompound() && s.getTagCompound().hasKey("bat") ? s.getTagCompound().getInteger("bat") : 1000;
    }

    /** battery is stored in tenths of a percent */
    public static void setBattery(ItemStack s, int v) {
        if (!s.hasTagCompound()) s.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        s.getTagCompound().setInteger("bat", Math.max(0, Math.min(1000, v)));
    }

    public static class PhoneItem extends Item {
        public final Model model;

        PhoneItem(Model m) {
            model = m;
            setRegistryName(ID, m.id);
            setUnlocalizedName(ID + "." + m.id);
            setMaxStackSize(1);
            setCreativeTab(TAB);
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
            ItemStack s = p.getHeldItem(hand);
            if (battery(s) <= 0) {
                if (!w.isRemote) p.sendMessage(new TextComponentString("Batareya tugagan. Quvvatlagichga boring."));
            } else if (w.isRemote) {
                proxy.openPhone(model);
            } else {
                Server.sync((EntityPlayerMP) p);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, s);
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) { return battery(s) < 1000; }

        @Override
        public double getDurabilityForDisplay(ItemStack s) { return 1.0 - battery(s) / 1000.0; }

        @Override
        public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) { return slotChanged; }

        @Override
        public void onUpdate(ItemStack s, World w, Entity ent, int slot, boolean selected) {
            if (w.isRemote || !(ent instanceof EntityPlayerMP)) return;
            EntityPlayerMP p = (EntityPlayerMP) ent;
            boolean inHand = selected || p.getHeldItemOffhand() == s;
            if (p.ticksExisted % 40 != 0) return;
            boolean light = inHand && Server.flag(p, "light") && battery(s) > 0;
            if (light) p.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 260, 0, false, false));
            // one step every 2 s: a 5000 mAh phone lasts about 100 minutes idle-in-hand
            if (p.ticksExisted % 240 == 0 || light || (inHand && Server.busy(p))) {
                int cost = model.mah >= 7000 ? 1 : model.mah >= 6000 ? 2 : 3;
                if (Server.flag(p, "saver")) cost = 1;
                setBattery(s, battery(s) - cost);
            }
        }
    }

    public static class Machine extends Block {
        Machine(String name) {
            super(Material.IRON);
            setRegistryName(ID, name);
            setUnlocalizedName(ID + "." + name);
            setHardness(2.0F);
            setCreativeTab(TAB);
        }

        @Override
        public boolean onBlockActivated(World w, BlockPos pos, IBlockState st, EntityPlayer p, EnumHand hand,
                                        EnumFacing side, float x, float y, float z) {
            if (this == PAYNET) {
                if (w.isRemote) proxy.openPaynet();
                return true;
            }
            if (!w.isRemote) {
                ItemStack s = p.getHeldItem(hand);
                String msg;
                if (!(s.getItem() instanceof PhoneItem)) msg = "Telefonni qo'lga ushlab bosing";
                else if (!w.isBlockPowered(pos)) msg = "Quvvatlagichga redstone signali kerak";
                else {
                    setBattery(s, battery(s) + 250);
                    msg = "Quvvatlandi: " + battery(s) / 10 + "%";
                }
                p.sendStatusMessage(new TextComponentString(msg), true);
            }
            return true;
        }
    }
}
