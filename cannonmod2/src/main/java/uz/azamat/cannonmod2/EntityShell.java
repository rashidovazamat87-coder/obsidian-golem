package uz.azamat.cannonmod2;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

public class EntityShell extends EntityThrowable {
    private static final DataParameter<Integer> SIZE =
            EntityDataManager.createKey(EntityShell.class, DataSerializers.VARINT);
    private static final float[] POWER = {3.0F, 4.0F, 7.0F, 3.5F};

    private static final DataParameter<Boolean> FIERY =
            EntityDataManager.createKey(EntityShell.class, DataSerializers.BOOLEAN);
    private static final int FIRE_RADIUS = 6;

    public EntityShell(World world) {
        super(world);
        setSize(0.4F, 0.4F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(SIZE, 0);
        dataManager.register(FIERY, false);
    }

    int getShellSize() {
        return MathHelper.clamp(dataManager.get(SIZE), 0, 3);
    }

    void setShellSize(int size) {
        dataManager.set(SIZE, size);
    }

    boolean isFiery() {
        return dataManager.get(FIERY);
    }

    void setFiery(boolean fiery) {
        dataManager.set(FIERY, fiery);
    }

    void setGunner(EntityPlayer player) {
        this.thrower = player;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (isFiery()) {
                for (int i = 0; i < 6; i++) {
                    world.spawnParticle(EnumParticleTypes.FLAME, posX + (rand.nextDouble() - 0.5D) * 0.9D,
                            posY + 0.2D + (rand.nextDouble() - 0.5D) * 0.9D,
                            posZ + (rand.nextDouble() - 0.5D) * 0.9D, 0.0D, 0.0D, 0.0D);
                }
                world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, posX, posY + 0.3D, posZ, 0.0D, 0.02D, 0.0D);
            } else {
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY, posZ, 0.0D, 0.0D, 0.0D);
            }
        } else if (ticksExisted > 600) {
            setDead();
        }
    }

    @Override
    protected float getGravityVelocity() {
        return 0.05F;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (world.isRemote || (result.entityHit instanceof EntityCannon && ticksExisted < 5)) {
            return;
        }
        if (isFiery()) {
            world.createExplosion(this, posX, posY, posZ, 2.0F, true);
            spreadFire(new BlockPos(result.hitVec));
        } else {
            world.createExplosion(this, posX, posY, posZ, POWER[getShellSize()], true);
        }
        setDead();
    }

    /** Sets the ground on fire in a ragged circle, and anyone standing in it. */
    private void spreadFire(BlockPos center) {
        for (int dx = -FIRE_RADIUS; dx <= FIRE_RADIUS; dx++) {
            for (int dz = -FIRE_RADIUS; dz <= FIRE_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > FIRE_RADIUS || rand.nextDouble() > (distance < 4 ? 0.8D : 0.55D)) {
                    continue;
                }
                for (int dy = 4; dy >= -4; dy--) {
                    BlockPos pos = center.add(dx, dy, dz);
                    if (world.isAirBlock(pos) && Blocks.FIRE.canPlaceBlockAt(world, pos)) {
                        world.setBlockState(pos, Blocks.FIRE.getDefaultState(), 11);
                        break;
                    }
                }
            }
        }
        for (EntityLivingBase living : world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(center).grow(FIRE_RADIUS, 3.0D, FIRE_RADIUS))) {
            living.setFire(5);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Size", getShellSize());
        tag.setBoolean("Fiery", isFiery());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setShellSize(tag.getInteger("Size"));
        setFiery(tag.getBoolean("Fiery"));
    }
}
