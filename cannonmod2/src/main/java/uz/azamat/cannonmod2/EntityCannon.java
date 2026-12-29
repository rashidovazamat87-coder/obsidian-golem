package uz.azamat.cannonmod2;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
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
    static final float[] WIDTH = {1.3F, 1.8F, 2.2F, 3.4F};
    static final float[] HEIGHT = {1.0F, 1.45F, 1.7F, 3.2F};
    static final int[] RELOAD = {60, 80, 160, 100};
    static final float[] SPEED = {2.0F, 2.4F, 3.4F, 1.8F};
    static final int RECOIL_TICKS = 30;

    /** Entity id of the aiming player, or -1. */
    private static final DataParameter<Integer> AIMER =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    /** Entity id of the towing horse, or -1. */
    private static final DataParameter<Integer> HORSE =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> FUSE =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.VARINT);
    /** Exact barrel direction, so the shown target matches the shot. */
    private static final DataParameter<Float> AIM_YAW =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> AIM_PITCH =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.FLOAT);
    static final int FUSE_TICKS = 40;
    static final int LEVER_TICKS = 8;
    /** The catapult is loaded with a burning shot. */
    private static final DataParameter<Boolean> FIERY =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.BOOLEAN);
    static final float[] SCALE = {0.85F, 1.2F, 1.45F, 2.2F};
    static final int CATAPULT = 3;
    private static final DataParameter<Boolean> LOADED =
            EntityDataManager.createKey(EntityCannon.class, DataSerializers.BOOLEAN);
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
        return MathHelper.clamp(dataManager.get(SIZE), 0, 3);
    }

    void setCannonSize(int size) {
        dataManager.set(SIZE, size);
        if (size == CATAPULT) {
            rotationPitch = -40.0F;
        }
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
        dataManager.register(FUSE, 0);
        dataManager.register(LOADED, false);
        dataManager.register(FIERY, false);
        dataManager.register(AIM_YAW, 0.0F);
        dataManager.register(AIM_PITCH, 0.0F);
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
            if (getCannonSize() == CATAPULT && isLoaded() && isFiery() && recoil == 0) {
                burningShot();
            }
            if (getFuse() > 0 && getCannonSize() != CATAPULT) {
                burn();
            }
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
        dataManager.set(LOADED, loaded);
        dataManager.set(AIM_YAW, rotationYaw);
        dataManager.set(AIM_PITCH, rotationPitch);
        if (cooldown > 0) {
            cooldown--;
        }
        if (fuse > 0) {
            dataManager.set(FUSE, --fuse);
            if (fuse == 0) {
                fire();
            }
        }
    }

    int getFuse() {
        return dataManager.get(FUSE);
    }

    float getAimYaw() {
        return dataManager.get(AIM_YAW);
    }

    float getAimPitch() {
        return dataManager.get(AIM_PITCH);
    }

    /** Flames over the burning shot waiting in the spoon. Client only. */
    private void burningShot() {
        double yaw = Math.toRadians(rotationYaw);
        double back = 3.1D;
        double x = posX + Math.sin(yaw) * back;
        double z = posZ - Math.cos(yaw) * back;
        for (int i = 0; i < 2; i++) {
            world.spawnParticle(EnumParticleTypes.FLAME, x + (rand.nextDouble() - 0.5D) * 0.8D,
                    posY + 1.3D + rand.nextDouble() * 0.5D, z + (rand.nextDouble() - 0.5D) * 0.8D, 0.0D, 0.02D, 0.0D);
        }
        world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, posY + 1.9D, z, 0.0D, 0.03D, 0.0D);
    }

    /** World position of the touch hole on top of the breech. */
    private Vec3d ventPosition() {
        float scale = SCALE[getCannonSize()];
        if (getCannonSize() == CATAPULT) {
            double back = Math.toRadians(rotationYaw);
            return new Vec3d(posX + Math.sin(back) * 0.75D, posY + 0.7D, posZ - Math.cos(back) * 0.75D);
        }
        double pitch = Math.toRadians(rotationPitch);
        double up = 0.3D * Math.cos(pitch) + 0.34D * Math.sin(pitch);
        double along = 0.3D * Math.sin(pitch) - 0.34D * Math.cos(pitch);
        double yaw = Math.toRadians(rotationYaw);
        return new Vec3d(posX - Math.sin(yaw) * along * scale, posY + (0.66D + up) * scale,
                posZ + Math.cos(yaw) * along * scale);
    }

    /** Sparks, flame and a jet of smoke while the fuse burns. Client only. */
    private void burn() {
        Vec3d vent = ventPosition();
        double left = getFuse() / (double) FUSE_TICKS;
        double y = vent.y + 0.18D * left;
        world.spawnParticle(EnumParticleTypes.FLAME, vent.x, y, vent.z, 0.0D, 0.01D, 0.0D);
        for (int i = 0; i < 3; i++) {
            world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, vent.x, y, vent.z,
                    (rand.nextDouble() - 0.5D) * 0.12D, rand.nextDouble() * 0.1D, (rand.nextDouble() - 0.5D) * 0.12D);
        }
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, vent.x, y, vent.z, 0.0D, 0.08D, 0.0D);
    }

    int getAimerId() {
        return dataManager.get(AIMER);
    }

    int getHorseId() {
        return dataManager.get(HORSE);
    }

    /** The catapult throws in a high arc, so its angle sits above the view. */
    static float clampPitch(int size, float pitch) {
        return size == CATAPULT ? MathHelper.clamp(pitch - 40.0F, -70.0F, -15.0F)
                : MathHelper.clamp(pitch, -50.0F, 15.0F);
    }

    boolean isFiery() {
        return dataManager.get(FIERY);
    }

    private Item ammo() {
        return isFiery() ? CannonMod.fireShot : CannonMod.SHELLS[getCannonSize()];
    }

    boolean isLoaded() {
        return dataManager.get(LOADED);
    }

    /** Where the shot appears. Also used to predict the flight. */
    Vec3d muzzle(Vec3d aim) {
        if (getCannonSize() == CATAPULT) {
            return new Vec3d(posX + aim.x * 1.6D, posY + 4.8D, posZ + aim.z * 1.6D);
        }
        double reach = width / 2.0D + 0.8D;
        return new Vec3d(posX + aim.x * reach, posY + height * 0.7D + aim.y * reach, posZ + aim.z * reach);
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
        if (!(aimer instanceof EntityPlayer) || aimer.isDead || getDistance(aimer) > 12.0F) {
            dataManager.set(AIMER, -1);
            return;
        }
    }

    /** Angles worked out by the aiming player's game from the target on the ground. */
    void aim(EntityPlayer player, float yaw, float pitch, boolean lock, boolean fire) {
        if (getAimerId() != player.getEntityId()) {
            return;
        }
        if (fuse > 0 || Float.isNaN(yaw) || Float.isNaN(pitch)) {
            // the barrel stays still while the fuse burns, but leaving must still work
            if (lock) {
                dataManager.set(AIMER, -1);
            }
            return;
        }
        rotationYaw = MathHelper.wrapDegrees(yaw);
        rotationPitch = getCannonSize() == CATAPULT ? MathHelper.clamp(pitch, -70.0F, -15.0F)
                : MathHelper.clamp(pitch, -50.0F, 15.0F);
        if (fire) {
            if (getCannonSize() != CATAPULT && player.getHeldItemMainhand().getItem() != CannonMod.lighter) {
                tell(player, "Qo'lga yoqgich oling.");
            } else if (!loaded) {
                tell(player, "Avval o'qlang (J bilan chiqing).");
            } else if (cooldown > 0) {
                tell(player, "Kuting: " + (cooldown / 20 + 1) + " s");
            } else {
                light(player);
            }
        }
        if (lock) {
            dataManager.set(AIMER, -1);
            tell(player, "Nishon qotirildi.");
        }
    }

    private void light(EntityPlayer player) {
        gunner = player;
        boolean catapult = getCannonSize() == CATAPULT;
        fuse = catapult ? LEVER_TICKS : FUSE_TICKS;
        dataManager.set(FUSE, fuse);
        player.swingArm(EnumHand.MAIN_HAND);
        if (catapult) {
            world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 1.5F, 0.6F);
        } else {
            world.playSound(null, posX, posY, posZ, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F, 1.0F);
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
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
        Vec3d from = muzzle(aim);
        double x = from.x;
        double y = from.y;
        double z = from.z;

        EntityShell shell = new EntityShell(world);
        shell.setShellSize(size);
        shell.setFiery(isFiery());
        shell.setPosition(x, y, z);
        shell.setGunner(gunner);
        shell.shoot(aim.x, aim.y, aim.z, SPEED[size], 0.0F);
        world.spawnEntity(shell);

        WorldServer server = (WorldServer) world;
        if (size == CATAPULT) {
            world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 2.0F, 0.6F);
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.BLOCKS, 2.0F, 0.5F);
        } else {
        server.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 15 * (size + 1), 0.15D, 0.15D, 0.15D, 0.08D);
        server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, x, y, z, 20 * (size + 1), 0.3D, 0.3D, 0.3D, 0.05D);
        server.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, x, y, z, size + 1, 0.2D, 0.2D, 0.2D, 0.0D);
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS,
                2.0F + size * 2.0F, 1.2F - size * 0.3F);
        }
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
                // one cannon at a time, or the game keeps aiming the old one
                for (EntityCannon other : world.getEntitiesWithinAABB(EntityCannon.class,
                        player.getEntityBoundingBox().grow(32.0D))) {
                    if (other.getAimerId() == player.getEntityId()) {
                        other.dataManager.set(AIMER, -1);
                    }
                }
                dataManager.set(AIMER, player.getEntityId());
                tell(player, "Nishon rejimi yoqildi. B: rejimni almashtirish.");
            }
        } else if (size == CATAPULT && stack.isEmpty()) {
            if (!loaded) {
                tell(player, "Avval tosh bilan o'qlang.");
            } else if (cooldown > 0) {
                tell(player, "Kuting: " + (cooldown / 20 + 1) + " s");
            } else {
                light(player);
            }
        } else if (size != CATAPULT && stack.getItem() == CannonMod.lighter) {
            if (!loaded) {
                tell(player, "Avval yadro bilan o'qlang.");
            } else if (cooldown > 0) {
                tell(player, "Kuting: " + (cooldown / 20 + 1) + " s");
            } else {
                updateAim();
                light(player);
            }
        } else if (stack.getItem() == CannonMod.SHELLS[size]
                || (size == CATAPULT && stack.getItem() == CannonMod.fireShot)) {
            if (loaded) {
                tell(player, "Allaqachon o'qlangan.");
            } else {
                loaded = true;
                dataManager.set(FIERY, stack.getItem() == CannonMod.fireShot);
                dataManager.set(LOADED, true);
                if (!player.capabilities.isCreativeMode) {
                    stack.shrink(1);
                }
                world.playSound(null, posX, posY, posZ, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.4F, 1.6F);
                tell(player, size == CATAPULT ? "O'qlandi. Bo'sh qo'l bilan richagni torting." : "O'qlandi. Yoqgich bilan yoqing.");
            }
        } else {
            tell(player, size == CATAPULT ? "O'qlash: tosh. Otish: bo'sh qo'l." : "O'qlash: mos yadro. Otish: yoqgich.");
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
        dropItem(CannonMod.CANNONS[getCannonSize()], 1);
        if (loaded) {
            dropItem(ammo(), 1);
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
        dataManager.set(FIERY, tag.getBoolean("Fiery"));
        horseId = tag.hasUniqueId("Horse") ? tag.getUniqueId("Horse") : null;
        cooldown = tag.getInteger("Cooldown");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Size", getCannonSize());
        tag.setBoolean("Loaded", loaded);
        tag.setBoolean("Fiery", isFiery());
        if (horseId != null) {
            tag.setUniqueId("Horse", horseId);
        }
        tag.setInteger("Cooldown", cooldown);
    }
}
