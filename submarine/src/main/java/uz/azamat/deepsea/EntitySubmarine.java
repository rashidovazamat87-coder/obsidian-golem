package uz.azamat.deepsea;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

public class EntitySubmarine extends Entity {
    private static final DataParameter<Integer> PILOT = EntityDataManager.createKey(EntitySubmarine.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> MATE = EntityDataManager.createKey(EntitySubmarine.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> LIGHTS = EntityDataManager.createKey(EntitySubmarine.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> HATCH = EntityDataManager.createKey(EntitySubmarine.class, DataSerializers.VARINT);
    private static final DataParameter<Float> SPEED = EntityDataManager.createKey(EntitySubmarine.class, DataSerializers.FLOAT);

    int slot;
    /** Keys held at each helm: forward, turn (left is positive) and depth. */
    private final float[] forward = new float[2], turn = new float[2], depth = new float[2];
    float propeller, lastPropeller;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYaw;

    public EntitySubmarine(World world) {
        super(world);
        setSize(3.2F, 3.0F);
        preventEntitySpawning = true;
    }

    @Override
    protected void entityInit() {
        dataManager.register(PILOT, -1);
        dataManager.register(MATE, -1);
        dataManager.register(LIGHTS, true);
        dataManager.register(HATCH, 0);
        dataManager.register(SPEED, 0F);
    }

    boolean lights() { return dataManager.get(LIGHTS); }
    void toggleLights() { dataManager.set(LIGHTS, !lights()); }
    int hatch() { return dataManager.get(HATCH); }
    void openHatch() { dataManager.set(HATCH, 40); }
    float speed() { return dataManager.get(SPEED); }

    /** 0 is the steering helm, 1 the depth helm, -1 none. */
    int seatOf(Entity e) {
        return dataManager.get(PILOT) == e.getEntityId() ? 0 : dataManager.get(MATE) == e.getEntityId() ? 1 : -1;
    }

    boolean seatTaken(int seat) {
        int id = dataManager.get(seat == 0 ? PILOT : MATE);
        for (Entity e : getPassengers()) if (e.getEntityId() == id) return true;
        return false;
    }

    void reserve(int seat, Entity e) {
        if (seatOf(e) >= 0) dataManager.set(seatOf(e) == 0 ? PILOT : MATE, -1);
        dataManager.set(seat == 0 ? PILOT : MATE, e.getEntityId());
    }

    void control(Entity from, float f, float t, float d) {
        int s = seatOf(from);
        if (s < 0) return;
        forward[s] = MathHelper.clamp(f, -1, 1);
        turn[s] = MathHelper.clamp(t, -1, 1);
        depth[s] = MathHelper.clamp(d, -1, 1);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        prevRotationYaw = rotationYaw;
        lastPropeller = propeller;
        propeller += speed() * 130F;

        if (world.isRemote) {
            if (lerpSteps > 0) {
                double x = posX + (lerpX - posX) / lerpSteps, y = posY + (lerpY - posY) / lerpSteps,
                        z = posZ + (lerpZ - posZ) / lerpSteps;
                rotationYaw += (float) (MathHelper.wrapDegrees(lerpYaw - rotationYaw) / lerpSteps);
                lerpSteps--;
                setPosition(x, y, z);
            }
            bubbles();
            return;
        }

        if (dataManager.get(HATCH) > 0) dataManager.set(HATCH, dataManager.get(HATCH) - 1);
        // with two people aboard the left helm steers and the right one dives
        boolean pilot = seatTaken(0), mate = seatTaken(1);
        for (int s = 0; s < 2; s++) if (!seatTaken(s)) forward[s] = turn[s] = depth[s] = 0;
        float f = pilot ? forward[0] : forward[1];
        float t = pilot ? turn[0] : turn[1];
        float d = mate ? depth[1] : depth[0];

        boolean wet = water(0.5), deep = water(2.6);
        rotationYaw -= t * 2.5F;
        Vec3d dir = Vec3d.fromPitchYaw(0, rotationYaw);
        double max = 0.45;
        if (wet) {
            motionX += (dir.x * f * max - motionX) * 0.06;
            motionZ += (dir.z * f * max - motionZ) * 0.06;
            double up = d * 0.22;
            if (up > 0 && !deep) up = 0; // floats with the tower above the surface
            motionY += (up - motionY) * 0.12;
        } else {
            motionX *= 0.6;
            motionZ *= 0.6;
            motionY -= 0.06;
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        fallDistance = 0;
        dataManager.set(SPEED, (float) Math.sqrt(motionX * motionX + motionZ * motionZ));

        for (Entity e : getPassengers()) {
            if (e instanceof EntityPlayerMP) {
                EntityPlayerMP p = (EntityPlayerMP) e;
                p.setAir(300);
                if (ticksExisted % 40 == 0) {
                    p.addPotionEffect(new PotionEffect(MobEffects.WATER_BREATHING, 100, 0, false, false));
                    if (lights()) p.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 300, 0, false, false));
                    else p.removePotionEffect(MobEffects.NIGHT_VISION);
                }
            }
        }
        if (ticksExisted % 10 == 0) {
            boolean occupied = isBeingRidden() || Server.anyoneInside(world.getMinecraftServer(), slot);
            Server.hold(this, occupied);
            SubData.get(world).record(this);
        }
    }

    private boolean water(double above) {
        return world.getBlockState(new BlockPos(posX, posY + above, posZ)).getMaterial() == Material.WATER;
    }

    private void bubbles() {
        if (speed() < 0.05F || !water(1)) return;
        Vec3d dir = Vec3d.fromPitchYaw(0, rotationYaw);
        for (int i = 0; i < 3; i++) {
            world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX - dir.x * 6 + rand.nextGaussian() * 0.4,
                    posY + 1.4 + rand.nextGaussian() * 0.4, posZ - dir.z * 6 + rand.nextGaussian() * 0.4,
                    -dir.x * 0.2, 0, -dir.z * 0.2);
        }
    }

    @Override
    public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = 3;
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (world.isRemote) return true;
        if (player.isSneaking()) {
            if (!player.getHeldItem(hand).isEmpty()) return true;
            if (isBeingRidden() || Server.anyoneInside(world.getMinecraftServer(), slot)) {
                player.sendStatusMessage(new TextComponentString("Ichida odam bor."), true);
                return true;
            }
            // picking it up keeps the rooms and everything in the chests
            ItemStack item = new ItemStack(DeepSea.SUB_ITEM);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("slot", slot);
            item.setTagCompound(tag);
            entityDropItem(item, 1);
            Server.hold(this, false);
            setDead();
        } else {
            Server.enter((EntityPlayerMP) player, this);
        }
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) { return false; }

    @Override
    public boolean canBeCollidedWith() { return !isDead; }

    @Override
    public AxisAlignedBB getCollisionBoundingBox() { return getEntityBoundingBox(); }

    @Override
    public boolean canBePushed() { return false; }

    @Override
    protected boolean canFitPassenger(Entity e) { return getPassengers().size() < 2; }

    @Override
    public boolean shouldDismountInWater(Entity rider) { return false; }

    @Override
    public void updatePassenger(Entity e) {
        if (!isPassenger(e)) return;
        Vec3d dir = Vec3d.fromPitchYaw(0, rotationYaw);
        double side = seatOf(e) == 1 ? -0.5 : 0.5;
        e.setPosition(posX + dir.x * 1.0 + dir.z * side, posY + 0.7, posZ + dir.z * 1.0 - dir.x * side);
        e.rotationYaw += MathHelper.wrapDegrees(rotationYaw - prevRotationYaw);
        e.setRotationYawHead(e.rotationYaw);
    }

    @Override
    public boolean isInRangeToRenderDist(double distance) { return distance < 128 * 128; }

    @Override
    public AxisAlignedBB getRenderBoundingBox() { return getEntityBoundingBox().grow(7); }

    @Override
    protected void readEntityFromNBT(NBTTagCompound c) {
        slot = c.getInteger("slot");
        dataManager.set(LIGHTS, !c.getBoolean("dark"));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound c) {
        c.setInteger("slot", slot);
        c.setBoolean("dark", !lights());
    }
}
