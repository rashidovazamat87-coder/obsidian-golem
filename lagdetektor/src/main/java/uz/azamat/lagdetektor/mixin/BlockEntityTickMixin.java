package uz.azamat.lagdetektor.mixin;

import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.azamat.lagdetektor.Stats;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BlockEntityTickMixin {
    @Unique
    private long lagdetektor$start;

    @Inject(method = "tick", at = @At("HEAD"))
    private void lagdetektor$before(CallbackInfo ci) {
        lagdetektor$start = Stats.onServerThread() ? System.nanoTime() : 0;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void lagdetektor$after(CallbackInfo ci) {
        if (lagdetektor$start != 0) {
            Stats.blockEntity(((TickingBlockEntity) (Object) this).getType(), System.nanoTime() - lagdetektor$start);
        }
    }
}
