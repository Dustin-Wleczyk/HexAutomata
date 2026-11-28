package io.yukkuric.hexautomata.mixin;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.yukkuric.hexautomata.multiblock.BrainsweepRitualIntermediate.RitualEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.great.OpBrainsweep$Spell", remap = false)
public abstract class BrainsweepRitualMixin {
    @Shadow @Final private BlockPos pos;
    @Shadow @Final private BlockState state;

    @WrapOperation(method = "cast", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/api/HexAPI;brainsweep(Lnet/minecraft/world/entity/Mob;)V"))
    private void hexautomata$stageSacrifice(HexAPI api, Mob mob, Operation<Void> original,
                                           CastingEnvironment environment) {
        if (environment.getWorld().getBlockEntity(pos) instanceof RitualEntity ritual) {
            // The ritual tick owns the irreversible sacrifice, so failed structures leave the mob intact.
            ritual.stage(mob, state);
        } else {
            original.call(api, mob);
        }
    }
}
