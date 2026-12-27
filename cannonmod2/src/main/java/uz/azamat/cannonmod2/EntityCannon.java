package uz.azamat.cannonmod2;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.init.Items;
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

import java.util.UUID;

public class EntityCannon extends Entity {
    private static final DataParameter<Integer> SIZE =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    static final float[] WIDTH = {1.3F, 1.5F, 2.2F};
    static final float[] HEIGHT = {1.0F, 1.2F, 1.7F};
    static final int[] RELOAD = {60, 80, 160};
    static final float[] SPEED = {2.0F, 2.4F, 3.4F};
    static final int RECOIL_TICKS = 30;

    /** Entity id of the aiming player, or -1. */
    private static final DataParameter<Integer> AIMER =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    /** Entity id of the towing horse, or -1. */
    private static final DataParameter<Integer> HORSE =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    private UUID horseId;
    /** Client only: distance rolled, for turning the wheels. */
    float rolled;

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
        dataManager.register(AIMER, -1);
        dataManager.register(HORSE, -1);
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
            Entity horse = world.getEntityByID(getHorseId());
            if (horse != null) {
                follow(horse);
                double dx = posX - prevPosX;
                double dz = posZ - prevPosZ;
                rolled += (float) Math.sqrt(dx * dx + dz * dz);
            }
            return;
        }
        if (horseId != null) {
            Entity horse = ((WorldServer) world).getEntityFromUuid(horseId);
            if (horse != null && !horse.isDead && getDistance(horse) < 12.0F) {
                dataManager.set(HORSE, horse.getEntityId());
                follow(horse);
            } else if (horse != null) {
                unhitch();
            }
        }
        if (horseId == null) {
            motionY -= 0.04D;
            move(MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.5D;
            motionZ *= 0.5D;
            motionY *= 0.98D;
        }
        updateAim();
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

    int getAimerId() {
        return dataManager.get(AIMER);
    }

    int getHorseId() {
        return dataManager.get(HORSE);
    }

    static float clampPitch(float pitch) {
        return MathHelper.clamp(pitch, -50.0F, 15.0F);
    }

    /** The trail points at the horse, the barrel points backwards. */
    private void follow(Entity horse) {
        float facing = horse instanceof EntityLivingBase
                ? ((EntityLivingBase) horse).renderYawOffset : horse.rotationYaw;
        Vec3d forward = Vec3d.fromPitchYaw(0.0F, facing);
        setPosition(horse.posX - forward.x * 2.4D, horse.posY, horse.posZ - forward.z * 2.4D);
        rotationYaw = (float) Math.toDegrees(Math.atan2(-(posX - horse.posX), posZ - horse.posZ));
        rotationPitch = 0.0F;
        motionX = motionY = motionZ = 0.0D;
    }

    private void unhitch() {
        horseId = null;
        dataManager.set(HORSE, -1);
    }

    private void updateAim() {
        if (getAimerId() == -1) {
            return;
        }
        Entity aimer = world.getEntityByID(getAimerId());
        if (!(aimer instanceof EntityPlayer) || aimer.isDead || getDistance(aimer) > 8.0F) {
            dataManager.set(AIMER, -1);
            return;
        }
        rotationYaw = aimer.rotationYaw;
        rotationPitch = clampPitch(aimer.rotationPitch);
    }

    /** Called when the aiming player presses jump. */
    void fireFromAim(EntityPlayer player) {
        if (getAimerId() != player.getEntityId() || fuse > 0) {
            return;
        }
        if (!loaded) {
            tell(player, "Avval yadro bilan o'qlang.");
        } else if (cooldown > 0) {
            tell(player, "Kuting: " + (cooldown / 20 + 1) + " s");
        } else {
            updateAim();
            light(player);
        }
    }

    private void light(EntityPlayer player) {
        gunner = player;
        fuse = 20;
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch,
                                             int increments, boolean teleport) {
        if (getHorseId() == -1) {
            super.setPositionAndRotationDirect(x, y, z, yaw, pitch, increments, teleport);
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
        if (stack.getItem() == Items.LEAD) {
            hitch(player, size);
        } else if (horseId != null) {
            tell(player, "Avval arqon bilan otdan ajrating.");
        } else if (player.isSneaking() && stack.isEmpty()) {
            if (getAimerId() == player.getEntityId()) {
                dataManager.set(AIMER, -1);
                tell(player, "Nishon rejimi o'chdi.");
            } else {
                dataManager.set(AIMER, player.getEntityId());
                tell(player, "Nishon rejimi: mo'ljal oling, probel bilan oting.");
            }
        } else if (!loaded) {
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
            light(player);
        } else {
            tell(player, "Otish uchun qo'lingiz bo'sh bo'lsin.");
        }
        return true;
    }

    private void hitch(EntityPlayer player, int size) {
        if (size != 0) {
            tell(player, "Faqat dala zanbaragini otga bog'lash mumkin.");
        } else if (horseId != null) {
            unhitch();
            tell(player, "Otdan ajratildi.");
        } else {
            AbstractHorse best = null;
            for (AbstractHorse horse : world.getEntitiesWithinAABB(AbstractHorse.class,
                    getEntityBoundingBox().grow(8.0D))) {
                if (horse.isHorseSaddled() && (best == null || getDistance(horse) < getDistance(best))) {
                    best = horse;
                }
            }
            if (best == null) {
                tell(player, "Yaqinda egarlangan ot yo'q.");
            } else {
                horseId = best.getUniqueID();
                dataManager.set(AIMER, -1);
                tell(player, "Otga bog'landi.");
            }
        }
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
        horseId = tag.hasUniqueId("Horse") ? tag.getUniqueId("Horse") : null;
        cooldown = tag.getInteger("Cooldown");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Size", getCannonSize());
        tag.setBoolean("Loaded", loaded);
        if (horseId != null) {
            tag.setUniqueId("Horse", horseId);
        }
        tag.setInteger("Cooldown", cooldown);
    }
}
