package io.yukkuric.hexautomata.client;

import com.mojang.serialization.MapCodec;
import io.yukkuric.hexautomata.items.ItemFocusBundle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;

@EventBusSubscriber(modid = "hexautomata", value = Dist.CLIENT)
public final class FocusBundleModelProperty implements RangeSelectItemModelProperty {
    private static final MapCodec<FocusBundleModelProperty> CODEC = MapCodec.unit(new FocusBundleModelProperty());

    @SubscribeEvent
    public static void register(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath("hexautomata", "focus_count"), CODEC);
    }

    @Override public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
        return ItemFocusBundle.contents(stack).size();
    }

    @Override public MapCodec<FocusBundleModelProperty> type() { return CODEC; }
}
