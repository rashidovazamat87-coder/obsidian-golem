package uz.azamat.cannonmod2;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

public class EntityShell extends EntityThrowable {
    private static final DataParameter<Integer> SIZE =
            EntityDataManager.createKey(EntityShell.class, DataSerializers.VARINT);
    private static final float[] POWER = {3.0F, 4.0F, 7.0F, 3.5F};

    public EntityShell(World world) {
        super(world);
        setSize(0.4F, 0.4F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(SIZE, 0);
    }

    int getShellSize() {
        return MathHelper.clamp(dataManager.get(SIZE), 0, 3);
    }

    void setShellSize(int size) {
        dataManager.set(SIZE, size);
    }

    void setGunner(EntityPlayer player) {
        this.thrower = player;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, posX, posY, posZ, 0.0D, 0.0D, 0.0D);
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
        // heard far away: a heavy thud, rumble and falling debris
        world.playSound(null, posX, posY, posZ, CannonMod.IMPACT, SoundCategory.BLOCKS, 6.0F,
                1.15F - (getShellSize() % 3) * 0.2F);
        world.createExplosion(this, posX, posY, posZ, POWER[getShellSize()], true);
        setDead();
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Size", getShellSize());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setShellSize(tag.getInteger("Size"));
    }
}
