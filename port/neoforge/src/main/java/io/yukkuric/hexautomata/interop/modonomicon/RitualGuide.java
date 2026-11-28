package io.yukkuric.hexautomata.interop.modonomicon;

import at.petrak.hexcasting.common.lib.HexBlocks;
import com.klikli_dev.modonomicon.api.multiblock.StateMatcher;
import com.klikli_dev.modonomicon.api.multiblock.TriPredicate;
import com.klikli_dev.modonomicon.data.StateMatcherType;
import com.klikli_dev.modonomicon.registry.PredicateRegistry;
import com.klikli_dev.modonomicon.registry.StateMatcherTypeRegistry;
import com.mojang.serialization.MapCodec;
import io.yukkuric.hexautomata.multiblock.rituals.RitualFocusBundle;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class RitualGuide {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("hexautomata", "focus_bundle");

    private RitualGuide() {}

    public static void register() {
        PredicateRegistry.register(Identifier.fromNamespaceAndPath("hexautomata", "focus_bundle_non_air"),
            (level, pos, state) -> RitualFocusBundle.Role.CENTER.matches(state));
        StateMatcherTypeRegistry.bootstrap();
        BodyMatcher.TYPE.id();
    }

    private static final class BodyMatcher implements StateMatcher {
        private static final MapCodec<BodyMatcher> CODEC = MapCodec.unit(new BodyMatcher());
        private static final StateMatcherType<BodyMatcher> TYPE = StateMatcherTypeRegistry.register(
            Identifier.fromNamespaceAndPath("hexautomata", "focus_bundle_body"),
            CODEC, ByteBufCodecs.fromCodecWithRegistries(CODEC.codec()));

        @Override public StateMatcherType<?> type() { return TYPE; }

        @Override
        public BlockState getDisplayedState(long ticks) {
            return (((ticks / 20) & 1) == 0
                ? HexBlocks.AKASHIC_LIGATURE.get() : HexBlocks.AKASHIC_BOOKSHELF.get()).defaultBlockState();
        }

        @Override public TriPredicate<BlockGetter, BlockPos, BlockState> getStatePredicate() {
            return (level, pos, state) -> RitualFocusBundle.Role.BODY.matches(state);
        }

        @Override public boolean countsTowardsTotalBlocks() { return true; }
    }
}
