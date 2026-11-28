package io.yukkuric.hexautomata.mixin;

import io.yukkuric.hexautomata.HexAutomata;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ProjectileSpawnMixin {
    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void hexautomata$afterSpawn(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) HexAutomata.projectileAdded(entity);
    }
}
