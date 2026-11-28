package io.yukkuric.hexautomata.mixin;

import io.yukkuric.hexautomata.HexAutomata;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class PlayerTeleportMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
    private void hexautomata$beforeAbsoluteTeleport(double x, double y, double z, CallbackInfo callback) {
        HexAutomata.teleporting((ServerPlayer) (Object) this, new Vec3(x, y, z));
    }

    @Inject(method = "teleportRelative", at = @At("HEAD"))
    private void hexautomata$beforeRelativeTeleport(double x, double y, double z, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        HexAutomata.teleporting(player, player.position().add(x, y, z));
    }
}
