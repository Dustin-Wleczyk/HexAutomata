package io.yukkuric.hexautomata.interop.modonomicon;

import com.klikli_dev.modonomicon.api.ModonomiconAPI;
import com.klikli_dev.modonomicon.client.render.MultiblockPreviewRenderer;
import io.yukkuric.hexautomata.multiblock.RitualPreviewPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

public final class RitualGuideClient {
    private RitualGuideClient() {}

    public static void show(BlockPos position) {
        var api = ModonomiconAPI.get();
        if (api.isStub()) return;
        var preview = api.getMultiblock(RitualGuide.ID);
        if (preview == null) return;
        MultiblockPreviewRenderer.setMultiblock(preview, RitualPreviewPacket.MISSING, false);
        MultiblockPreviewRenderer.anchorTo(position, Rotation.NONE);
    }
}
