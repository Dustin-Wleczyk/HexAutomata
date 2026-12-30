package io.yukkuric.hexautomata.multiblock.rituals;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.resources.Identifier;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class RitualFocusBundle {
    private static final Identifier LIGATURE = Identifier.fromNamespaceAndPath("hexcasting", "akashic_ligature");
    private static final Identifier BOOKSHELF = Identifier.fromNamespaceAndPath("hexcasting", "akashic_bookshelf");
    private static final Identifier RECORD_BLOCK = Identifier.fromNamespaceAndPath("hexcasting", "akashic_record");

    public enum Role {
        BODY("B"), RECORD("R"), BASE("T"), CENTER("C");

        private final String key;

        Role(String key) {
            this.key = key;
        }

        public boolean matches(BlockState state) {
            return switch (this) {
                case BODY -> LIGATURE.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())) || BOOKSHELF.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
                case RECORD -> RECORD_BLOCK.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
                case BASE -> state.is(BlockTags.BEACON_BASE_BLOCKS);
                case CENTER -> !state.isAir();
            };
        }
    }

    public record Cell(BlockPos offset, Role role) {
        public BlockPos at(BlockPos anchor, Rotation rotation) {
            return anchor.offset(offset.rotate(rotation));
        }
    }

    private static final List<Cell> CELLS = readCells();

    private RitualFocusBundle() {}

    public static List<Cell> cells() {
        return CELLS;
    }

    public static @Nullable Rotation validate(BlockGetter world, BlockPos anchor) {
        for (Rotation rotation : Rotation.values()) {
            if (validate(world, anchor, rotation)) return rotation;
        }
        return null;
    }

    public static boolean validate(BlockGetter world, BlockPos anchor, Rotation rotation) {
        for (Cell cell : CELLS) {
            if (!cell.role().matches(world.getBlockState(cell.at(anchor, rotation)))) return false;
        }
        return true;
    }

    private static List<Cell> readCells() {
        var stream = RitualFocusBundle.class.getResourceAsStream("/hexautomata/focus_bundle_roles.json");
        if (stream == null) throw new IllegalStateException("Missing HexAutomata focus bundle role map");
        var cells = new ArrayList<Cell>();
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var mapping = JsonParser.parseReader(reader).getAsJsonObject();
            for (Role role : Role.values()) {
                for (var entry : mapping.getAsJsonArray(role.key)) {
                    var position = entry.getAsJsonArray();
                    var offset = new BlockPos(position.get(0).getAsInt(), position.get(1).getAsInt(), position.get(2).getAsInt());
                    cells.add(new Cell(offset, role));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(cells);
    }
}
