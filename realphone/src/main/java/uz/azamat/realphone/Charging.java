package uz.azamat.realphone;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Adapters, cables, the power socket and a phone lying in the world. */
public class Charging {
    /** Charger power of each phone, in watts. */
    static int watts(Model m) {
        switch (m) {
            case KEYPAD: return 5;
            case BLUEMAGIC: return 80;
            case NOVA: return 60;
            case AIKU: return 100;
            case NOTE: return 45;
            case K90: return 100;
            default: return 90;
        }
    }

    public static class Part extends Item {
        public final Model model;
        public final boolean cable;

        Part(Model m, boolean cable) {
            this.model = m;
            this.cable = cable;
            String id = (cable ? "cable_" : "adapter_") + m.id;
            setRegistryName(RealPhone.ID, id);
            setUnlocalizedName(RealPhone.ID + "." + id);
            setCreativeTab(RealPhone.TAB);
        }
    }

    public static class Station extends TileEntity implements ITickable {
        ItemStack adapter = ItemStack.EMPTY, cable = ItemStack.EMPTY, phone = ItemStack.EMPTY;
        /** world time when each part was put in; drives the animations */
        long adapterAt, cableAt, phoneAt;

        boolean charging() { return !adapter.isEmpty() && !cable.isEmpty() && !phone.isEmpty(); }

        void changed() {
            markDirty();
            IBlockState s = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, s, s, 3);
        }

        @Override
        public void update() {
            if (world.isRemote || world.getTotalWorldTime() % 20 != 0 || !charging()) return;
            if (!(phone.getItem() instanceof RealPhone.PhoneItem)) return;
            int now = RealPhone.battery(phone);
            if (now >= 1000) return;
            RealPhone.setBattery(phone, now + Math.max(1, watts(((RealPhone.PhoneItem) phone.getItem()).model) / 20));
            if (RealPhone.battery(phone) >= 1000) {
                world.playSound(null, pos, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.BLOCKS, 0.6F, 1.2F);
            }
            changed();
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            super.readFromNBT(n);
            adapter = new ItemStack(n.getCompoundTag("adapter"));
            cable = new ItemStack(n.getCompoundTag("cable"));
            phone = new ItemStack(n.getCompoundTag("phone"));
            adapterAt = n.getLong("adapterAt");
            cableAt = n.getLong("cableAt");
            phoneAt = n.getLong("phoneAt");
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound n) {
            super.writeToNBT(n);
            n.setTag("adapter", adapter.writeToNBT(new NBTTagCompound()));
            n.setTag("cable", cable.writeToNBT(new NBTTagCompound()));
            n.setTag("phone", phone.writeToNBT(new NBTTagCompound()));
            n.setLong("adapterAt", adapterAt);
            n.setLong("cableAt", cableAt);
            n.setLong("phoneAt", phoneAt);
            return n;
        }

        @Override
        public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }

        @Override
        public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }

        @Override
        public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity p) { readFromNBT(p.getNbtCompound()); }
    }

    public static class Lying extends TileEntity {
        ItemStack phone = ItemStack.EMPTY;
        float yaw;

        @Override
        public void readFromNBT(NBTTagCompound n) {
            super.readFromNBT(n);
            phone = new ItemStack(n.getCompoundTag("phone"));
            yaw = n.getFloat("yaw");
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound n) {
            super.writeToNBT(n);
            n.setTag("phone", phone.writeToNBT(new NBTTagCompound()));
            n.setFloat("yaw", yaw);
            return n;
        }

        @Override
        public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }

        @Override
        public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }

        @Override
        public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity p) { readFromNBT(p.getNbtCompound()); }
    }

    /** A thin block drawn entirely by its tile entity renderer. */
    public abstract static class Flat extends Block {
        private final AxisAlignedBB box;

        Flat(String name, double height) {
            super(Material.CIRCUITS);
            box = new AxisAlignedBB(0.05, 0, 0.05, 0.95, height, 0.95);
            setRegistryName(RealPhone.ID, name);
            setUnlocalizedName(RealPhone.ID + "." + name);
            setHardness(0.4F);
        }

        @Override
        public boolean isOpaqueCube(IBlockState s) { return false; }
        @Override
        public boolean isFullCube(IBlockState s) { return false; }
        @Override
        public EnumBlockRenderType getRenderType(IBlockState s) { return EnumBlockRenderType.INVISIBLE; }
        @Override
        public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return box; }
        @Override
        public AxisAlignedBB getCollisionBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) { return NULL_AABB; }
        @Override
        public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) { return BlockFaceShape.UNDEFINED; }
        @Override
        public boolean hasTileEntity(IBlockState s) { return true; }
    }

    private static void say(EntityPlayer p, String s) { p.sendStatusMessage(new TextComponentString(s), true); }

    private static void give(EntityPlayer p, ItemStack s) {
        if (p.getHeldItemMainhand().isEmpty()) p.setHeldItem(EnumHand.MAIN_HAND, s);
        else if (!p.inventory.addItemStackToInventory(s)) p.dropItem(s, false);
    }

    public static class Socket extends Flat {
        Socket() {
            super("socket", 0.3);
            setCreativeTab(RealPhone.TAB);
        }

        @Override
        public TileEntity createTileEntity(World w, IBlockState s) { return new Station(); }

        @Override
        public boolean onBlockActivated(World w, BlockPos pos, IBlockState st, EntityPlayer p, EnumHand hand,
                                        EnumFacing side, float x, float y, float z) {
            if (hand != EnumHand.MAIN_HAND) return true;
            if (w.isRemote) return true;
            TileEntity te = w.getTileEntity(pos);
            if (!(te instanceof Station)) return true;
            Station t = (Station) te;
            ItemStack held = p.getHeldItem(hand);
            Item item = held.getItem();
            if (item instanceof Part && !((Part) item).cable) {
                if (!t.adapter.isEmpty()) say(p, "Adapter allaqachon tiqilgan");
                else {
                    t.adapter = held.splitStack(1);
                    t.adapterAt = w.getTotalWorldTime();
                    sound(w, pos, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, 0.8F);
                    say(p, "Adapter tiqildi. Endi Type-C simni ulang");
                }
            } else if (item instanceof Part) {
                if (t.adapter.isEmpty()) say(p, "Avval adapterni tiqing");
                else if (!t.cable.isEmpty()) say(p, "Sim ulangan");
                else if (((Part) item).model != ((Part) t.adapter.getItem()).model) say(p, "Bu sim boshqa adapterniki");
                else {
                    t.cable = held.splitStack(1);
                    t.cableAt = w.getTotalWorldTime();
                    sound(w, pos, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, 1.4F);
                    say(p, "Sim ulandi. Endi telefonni ulang");
                }
            } else if (item instanceof RealPhone.PhoneItem) {
                if (t.cable.isEmpty()) say(p, "Avval adapter va simni ulang");
                else if (!t.phone.isEmpty()) say(p, "Telefon ulangan");
                else if (((RealPhone.PhoneItem) item).model != ((Part) t.cable.getItem()).model) say(p, "Bu zaryadlagich boshqa telefonniki");
                else {
                    t.phone = held.splitStack(1);
                    t.phoneAt = w.getTotalWorldTime();
                    sound(w, pos, SoundEvents.BLOCK_NOTE_PLING, 1.8F);
                    say(p, "Quvvat olmoqda: " + RealPhone.battery(t.phone) / 10 + "%  (" + watts(((Part) t.cable.getItem()).model) + "W)");
                }
            } else if (!t.phone.isEmpty()) {
                say(p, "Uzildi: " + RealPhone.battery(t.phone) / 10 + "%");
                give(p, t.phone);
                t.phone = ItemStack.EMPTY;
                sound(w, pos, SoundEvents.BLOCK_TRIPWIRE_CLICK_OFF, 1.4F);
            } else if (!t.cable.isEmpty()) {
                give(p, t.cable);
                t.cable = ItemStack.EMPTY;
            } else if (!t.adapter.isEmpty()) {
                give(p, t.adapter);
                t.adapter = ItemStack.EMPTY;
            } else {
                say(p, "Adapterni tiqing");
            }
            t.changed();
            return true;
        }

        @Override
        public void breakBlock(World w, BlockPos pos, IBlockState st) {
            TileEntity te = w.getTileEntity(pos);
            if (te instanceof Station) {
                Station t = (Station) te;
                for (ItemStack s : new ItemStack[]{t.adapter, t.cable, t.phone}) {
                    if (!s.isEmpty()) InventoryHelper.spawnItemStack(w, pos.getX(), pos.getY(), pos.getZ(), s);
                }
            }
            super.breakBlock(w, pos, st);
        }
    }

    private static void sound(World w, BlockPos p, net.minecraft.util.SoundEvent s, float pitch) {
        w.playSound(null, p, s, SoundCategory.BLOCKS, 0.7F, pitch);
    }

    public static class PhoneBlock extends Flat {
        PhoneBlock() { super("phone_block", 0.08); }

        @Override
        public TileEntity createTileEntity(World w, IBlockState s) { return new Lying(); }

        @Override
        public Item getItemDropped(IBlockState s, java.util.Random r, int fortune) { return Items.AIR; }

        @Override
        public ItemStack getPickBlock(IBlockState s, RayTraceResult hit, World w, BlockPos pos, EntityPlayer p) {
            TileEntity te = w.getTileEntity(pos);
            return te instanceof Lying ? ((Lying) te).phone.copy() : ItemStack.EMPTY;
        }

        @Override
        public boolean onBlockActivated(World w, BlockPos pos, IBlockState st, EntityPlayer p, EnumHand hand,
                                        EnumFacing side, float x, float y, float z) {
            if (hand == EnumHand.MAIN_HAND && !w.isRemote) {
                TileEntity te = w.getTileEntity(pos);
                if (te instanceof Lying) {
                    Lying t = (Lying) te;
                    give(p, t.phone);
                    t.phone = ItemStack.EMPTY;
                    w.setBlockToAir(pos);
                }
            }
            return true;
        }

        @Override
        public void breakBlock(World w, BlockPos pos, IBlockState st) {
            TileEntity te = w.getTileEntity(pos);
            if (te instanceof Lying && !((Lying) te).phone.isEmpty()) {
                InventoryHelper.spawnItemStack(w, pos.getX(), pos.getY(), pos.getZ(), ((Lying) te).phone);
                ((Lying) te).phone = ItemStack.EMPTY;
            }
            super.breakBlock(w, pos, st);
        }
    }
}
