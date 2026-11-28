package io.yukkuric.hexautomata.items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class ItemFocusBundle extends BundleItem {
    public static final int MAX_FOCUS_COUNT = 8;
    private final Predicate<ItemStack> accepts;

    public ItemFocusBundle(Properties properties, Predicate<ItemStack> accepts) {
        super(properties.component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));
        this.accepts = accepts;
    }

    public static List<ItemStackTemplate> contents(ItemStack bundle) {
        return bundle.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).items();
    }

    public static void replace(ItemStack bundle, int index, ItemStackTemplate original, ItemStack updated) {
        var contents = new ArrayList<>(contents(bundle));
        if (index >= contents.size() || !contents.get(index).equals(original)) return;
        var replacement = ItemStackTemplate.fromNonEmptyStack(updated);
        if (!replacement.equals(original)) {
            contents.set(index, replacement);
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
        }
    }

    private void move(ItemStack bundle, ItemStack other, Predicate<ItemStack> output) {
        var contents = new ArrayList<>(contents(bundle));
        if (other.isEmpty()) {
            if (contents.isEmpty() || !output.test(contents.getFirst().create())) return;
            contents.removeFirst();
        } else {
            if (!accepts.test(other) || contents.size() >= MAX_FOCUS_COUNT) return;
            contents.add(ItemStackTemplate.fromNonEmptyStack(other, 1));
            other.shrink(1);
        }
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY) return false;
        if (slot.mayPickup(player)) move(stack, slot.getItem(), item -> {
            if (!slot.mayPlace(item)) return false;
            slot.set(item);
            return true;
        });
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action,
                                           Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        move(stack, other, cursor::set);
        return true;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        var contents = contents(stack);
        tooltip.accept(Component.translatable("item.minecraft.bundle.fullness", contents.size(), MAX_FOCUS_COUNT)
            .withStyle(ChatFormatting.GRAY));
        for (var item : contents) tooltip.accept(item.create().getHoverName());
    }

    @Override
    public java.util.Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return java.util.Optional.empty();
    }

    @Override public boolean isBarVisible(ItemStack stack) { return !contents(stack).isEmpty(); }
    @Override public int getBarWidth(ItemStack stack) { return 1 + 12 * contents(stack).size() / MAX_FOCUS_COUNT; }
    @Override public int getBarColor(ItemStack stack) { return 0xff00ffee; }
}
