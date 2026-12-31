package uz.azamat.lagdetektor.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.azamat.lagdetektor.Stats;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Unique
    private long lagdetektor$start;

    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    private void lagdetektor$before(Entity entity, CallbackInfo ci) {
        lagdetektor$start = System.nanoTime();
    }

    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    private void lagdetektor$after(Entity entity, CallbackInfo ci) {
        Stats.entity(entity.getType().getDescriptionId(), System.nanoTime() - lagdetektor$start);
    }
}
