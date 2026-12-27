package uz.azamat.cannonmod;

import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class EntityCannon extends Entity {
    private static final DataParameter<Integer> SIZE =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    static final float[] WIDTH = {1.0F, 1.5F, 2.2F};
    static final float[] HEIGHT = {0.8F, 1.2F, 1.7F};
    static final int[] RELOAD = {40, 80, 160};
    static final float[] SPEED = {1.6F, 2.4F, 3.4F};
    static final int RECOIL_TICKS = 30;

    private boolean loaded;
    private int cooldown;
    private int fuse;
    private EntityPlayer gunner;
    /** Client only: counts down while the recoil animation plays. */
    int recoil;

    public EntityCannon(World world) {
        super(world);
        setSize(WIDTH[0], HEIGHT[0]);
        preventEntitySpawning = true;
    }

    int getCannonSize() {
        return MathHelper.clamp(dataManager.get(SIZE), 0, 2);
    }

    void setCannonSize(int size) {
        dataManager.set(SIZE, size);
        resize();
    }

    private void resize() {
        setSize(WIDTH[getCannonSize()], HEIGHT[getCannonSize()]);
        setPosition(posX, posY, posZ);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (SIZE.equals(key)) {
            resize();
        }
    }

    @Override
    protected void entityInit() {
        dataManager.register(SIZE, 0);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (recoil > 0) {
            recoil--;
        }
        if (world.isRemote) {
            return;
        }
        if (!hasNoGravity()) {
            motionY -= 0.04D;
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= 0.5D;
        motionZ *= 0.5D;
        motionY *= 0.98D;
        if (cooldown > 0) {
            cooldown--;
        }
        if (fuse > 0) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                    posX, posY + height, posZ, 2, 0.05D, 0.05D, 0.05D, 0.0D);
            if (--fuse == 0) {
                fire();
            }
        }
    }

    private void fire() {
        int size = getCannonSize();
        Vec3d aim = Vec3d.fromPitchYaw(rotationPitch, rotationYaw);
        double reach = width / 2.0D + 0.8D;
        double x = posX + aim.x * reach;
        double y = posY + height * 0.7D + aim.y * reach;
        double z = posZ + aim.z * reach;

        EntityShell shell = new EntityShell(world);
        shell.setShellSize(size);
        shell.setPosition(x, y, z);
        shell.setGunner(gunner);
        shell.shoot(aim.x, aim.y, aim.z, SPEED[size], 0.5F);
        world.spawnEntity(shell);

        WorldServer server = (WorldServer) world;
        server.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 15 * (size + 1), 0.15D, 0.15D, 0.15D, 0.08D);
        server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, y, z, 20 * (size + 1), 0.3D, 0.3D, 0.3D, 0.05D);
        server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, x, y, z, size + 1, 0.2D, 0.2D, 0.2D, 0.0D);
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS,
                2.0F + size * 2.0F, 1.2F - size * 0.3F);
        world.setEntityState(this, (byte) 61);
        loaded = false;
        cooldown = RELOAD[size];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleStatusUpdate(byte id) {
        if (id == 61) {
            recoil = RECOIL_TICKS;
        } else {
            super.handleStatusUpdate(id);
        }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (world.isRemote) {
            return true;
        }
        ItemStack stack = player.getHeldItem(hand);
        int size = getCannonSize();
        if (fuse > 0) {
            return true;
        }
        if (!loaded) {
            if (stack.getItem() == CannonMod.SHELLS[size]) {
                loaded = true;
                if (!player.capabilities.isCreativeMode) {
                    stack.shrink(1);
                }
                world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.4F, 1.6F);
                tell(player, "O'qlandi. Bo'sh qo'l bilan bosing.");
            } else {
                tell(player, "Shu o'lchamdagi yadro bilan o'qlang.");
            }
        } else if (cooldown > 0) {
            tell(player, "Kuting: " + (cooldown / 20 + 1) + " s");
        } else if (stack.isEmpty()) {
            rotationYaw = player.rotationYaw;
            rotationPitch = MathHelper.clamp(player.rotationPitch, -50.0F, 15.0F);
            gunner = player;
            fuse = 20;
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1.0F, 1.0F);
        } else {
            tell(player, "Otish uchun qo'lingiz bo'sh bo'lsin.");
        }
        return true;
    }

    private static void tell(EntityPlayer player, String text) {
        player.sendStatusMessage(new TextComponentString(text), true);
    }

    /** A punch from a player packs the cannon back into an item. */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity hitter = source.getImmediateSource();
        if (world.isRemote || isDead || !(hitter instanceof EntityPlayer) || source.isExplosion()) {
            return false;
        }
        if (!((EntityPlayer) hitter).capabilities.isCreativeMode) {
            dropItem(CannonMod.CANNONS[getCannonSize()], 1);
            if (loaded) {
                dropItem(CannonMod.SHELLS[getCannonSize()], 1);
            }
        }
        setDead();
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !isDead;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        setCannonSize(tag.getInteger("Size"));
        loaded = tag.getBoolean("Loaded");
        cooldown = tag.getInteger("Cooldown");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Size", getCannonSize());
        tag.setBoolean("Loaded", loaded);
        tag.setInteger("Cooldown", cooldown);
    }
}
