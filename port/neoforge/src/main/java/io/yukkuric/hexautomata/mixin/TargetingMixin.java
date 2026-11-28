package io.yukkuric.hexautomata.mixin;

import io.yukkuric.hexautomata.HexAutomata;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class TargetingMixin {
    @Shadow public abstract LivingEntity getTarget();

    @Inject(method = "serverAiStep", at = @At("RETURN"))
    private void hexautomata$afterTargetSelection(CallbackInfo callback) {
        HexAutomata.targetingChanged((Mob) (Object) this, getTarget());
    }
}
