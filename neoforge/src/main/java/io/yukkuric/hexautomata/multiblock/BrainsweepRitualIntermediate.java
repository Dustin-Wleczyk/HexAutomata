package io.yukkuric.hexautomata.multiblock;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.common.lib.HexBlocks;
import io.yukkuric.hexautomata.multiblock.rituals.RitualFocusBundle;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class BrainsweepRitualIntermediate extends Block implements EntityBlock {
    private final Supplier<BlockEntityType<RitualEntity>> entityType;
    private final Supplier<? extends Item> reward;

    public BrainsweepRitualIntermediate(Properties properties, Supplier<BlockEntityType<RitualEntity>> entityType,
                                       Supplier<? extends Item> reward) {
        super(properties);
        this.entityType = entityType;
        this.reward = reward;
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new RitualEntity(entityType.get(), pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != entityType.get()) return null;
        return (world, pos, current, entity) -> {
            if (world instanceof ServerLevel server && entity instanceof RitualEntity ritual) {
                complete(server, pos, ritual);
            }
        };
    }

    private void complete(ServerLevel level, BlockPos pos, RitualEntity ritual) {
        var rotation = RitualFocusBundle.validate(level, pos);
        var sacrifice = ritual.sacrifice == null ? null : level.getEntity(ritual.sacrifice);
        if (rotation == null || !(sacrifice instanceof Mob mob) || !mob.isAlive() || HexAPI.instance().isBrainswept(mob)) {
            if (!level.setBlockAndUpdate(pos, ritual.fallback)) return;
            if (rotation == null) {
                var center = Vec3.atCenterOf(pos);
                for (var player : level.getPlayers(candidate -> candidate.position().distanceToSqr(center) < 32*32)) {
                    RitualPreviewPacket.send(player, pos.below());
                }
            }
            return;
        }

        var center = Vec3.atCenterOf(pos);
        var output = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(reward.get()), 0, .2, 0);
        if (!level.addFreshEntity(output)) return;
        if (!level.removeBlock(pos, false)) {
            output.discard();
            return;
        }
        HexAPI.instance().brainsweep(mob);
        decay(level, pos, rotation);
    }

    private static void decay(ServerLevel level, BlockPos pos, Rotation rotation) {
        var random = level.getRandom();
        Block[] common = {HexBlocks.AMETHYST_BRICKS.get(), HexBlocks.QUENCHED_ALLAY_BRICKS.get(),
            HexBlocks.QUENCHED_ALLAY_BRICKS_SMALL.get(), HexBlocks.EDIFIED_PLANKS.get(), Blocks.AMETHYST_BLOCK,
            HexBlocks.AKASHIC_BOOKSHELF.get(), HexBlocks.AKASHIC_LIGATURE.get()};
        Block[] rare = {HexBlocks.AKASHIC_RECORD.get(), Blocks.SHULKER_BOX, HexBlocks.QUENCHED_ALLAY.get(),
            Blocks.BUDDING_AMETHYST, Blocks.DIAMOND_BLOCK};

        for (var cell : RitualFocusBundle.cells()) {
            var position = cell.at(pos, rotation);
            if (cell.role() != RitualFocusBundle.Role.BODY) {
                level.removeBlock(position, false);
                continue;
            }
            if (!random.nextBoolean()) continue;
            var destination = position;
            for (int step = 1, limit = 4 + random.nextInt(4); step < limit; step++) {
                var next = destination.relative(Direction.getRandom(random));
                if (!level.getBlockState(next).isAir()) break;
                destination = next;
            }
            var palette = !destination.equals(position) && random.nextFloat() < .05f ? rare : common;
            var decay = palette[random.nextInt(palette.length)].defaultBlockState().rotate(Rotation.getRandom(random));
            if (level.setBlockAndUpdate(destination, decay) && !destination.equals(position)) {
                level.removeBlock(position, false);
            }
        }
    }

    public static final class RitualEntity extends BlockEntity {
        private UUID sacrifice;
        private BlockState fallback = Blocks.DIRT.defaultBlockState();

        public RitualEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        public void stage(Mob mob, BlockState source) {
            sacrifice = mob.getUUID();
            fallback = source;
            setChanged();
        }

        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            if (sacrifice != null) output.store("sacrifice", UUIDUtil.CODEC, sacrifice);
            output.store("fallback", BlockState.CODEC, fallback);
        }

        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            sacrifice = input.read("sacrifice", UUIDUtil.CODEC).orElse(null);
            fallback = input.read("fallback", BlockState.CODEC).orElse(Blocks.DIRT.defaultBlockState());
        }
    }
}
