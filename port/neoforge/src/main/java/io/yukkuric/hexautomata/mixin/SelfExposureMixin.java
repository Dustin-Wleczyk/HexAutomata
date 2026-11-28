package io.yukkuric.hexautomata.mixin;

import at.petrak.hexcasting.api.casting.castables.SpellAction;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.common.casting.actions.spells.great.OpBrainsweep;
import io.yukkuric.hexautomata.action_patch.brainsweep.SelfExposure;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OpBrainsweep.class, remap = false)
abstract class SelfExposureMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void hexautomata$trySelfExposure(List<Iota> args, CastingEnvironment env,
                                             CallbackInfoReturnable<SpellAction.Result> callback) {
        var result = SelfExposure.brainsweep(args, env);
        if (result != null) callback.setReturnValue(result);
    }
}
