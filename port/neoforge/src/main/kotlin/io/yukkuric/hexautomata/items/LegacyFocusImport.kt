package io.yukkuric.hexautomata.items

import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.common.items.storage.ItemFocus
import at.petrak.hexcasting.common.lib.HexDataComponents
import com.mojang.serialization.Dynamic
import net.minecraft.SharedConstants
import net.minecraft.commands.Commands
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.ByteTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.resources.RegistryOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.component.BundleContents
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.RegisterCommandsEvent

internal object LegacyFocusImport {
    private const val SOURCE_VERSION = 3465
    private const val FOCUS_DATA = "data"
    private const val BUNDLE_ITEMS = "Items"

    fun register(event: RegisterCommandsEvent, reactiveFocus: (ItemStack) -> Boolean) {
        event.dispatcher.register(Commands.literal("hexautomata").then(Commands.literal("import_focus")
            .executes { context ->
                val source = context.source
                val hand = source.playerOrException.mainHandItem
                val changed = try {
                    when {
                        reactiveFocus(hand) -> importFocus(hand)
                        hand.item is ItemFocusBundle -> importBundle(hand, source.level, reactiveFocus)
                        else -> false
                    }
                } catch (_: IllegalArgumentException) {
                    false
                }
                if (changed) {
                    source.sendSuccess({ Component.translatable("commands.hexautomata.import_focus.done") }, false)
                    1
                } else {
                    source.sendFailure(Component.translatable("commands.hexautomata.import_focus.refused"))
                    0
                }
            }))
    }

    private fun importFocus(stack: ItemStack): Boolean {
        val original = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: return false
        val old = original.copy()
        if (stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) return false

        val iota = old.get(FOCUS_DATA)?.let { ProgramReader().read(it, 0) }
        if (iota != null) {
            require(!IotaType.isTooLargeToSerialize(listOf(iota)))
            stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), iota)
            old.remove(FOCUS_DATA)
        }
        val variant = old.getInt("variant").orElse(null)
        if (variant != null && !stack.has(HexDataComponents.ITEM_VARIANT.get())) {
            val item = stack.item as ItemFocus
            stack.set(HexDataComponents.ITEM_VARIANT.get(), item.clampVariant(variant))
            old.remove("variant")
        }
        val sealed = old.getBoolean("sealed").orElse(null)
        if (sealed != null && !ItemFocus.isSealed(stack)) {
            if (sealed) ItemFocus.seal(stack)
            old.remove("sealed")
        }
        if (old == original) return false
        storeCustomData(stack, old)
        return true
    }

    private fun importBundle(stack: ItemStack, world: ServerLevel, reactiveFocus: (ItemStack) -> Boolean): Boolean {
        val old = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: return false
        val entries = old.getList(BUNDLE_ITEMS).orElse(null) ?: return false
        if (stack.componentsPatch.isPatched(DataComponents.BUNDLE_CONTENTS)) return false
        require(entries.size <= ItemFocusBundle.MAX_FOCUS_COUNT)
        val ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess())
        val fixer = DataFixers.getDataFixer()
        val currentVersion = SharedConstants.getCurrentVersion().dataVersion().version()
        val contents = entries.map { raw ->
            require(raw is CompoundTag)
            val fixed = fixer.update(References.ITEM_STACK, Dynamic<Tag>(NbtOps.INSTANCE, raw), SOURCE_VERSION, currentVersion)
            val focus = requireNotNull(ItemStack.CODEC.parse(ops, fixed.value).result().orElse(null))
            require(focus.count == 1 && reactiveFocus(focus))
            importFocus(focus)
            ItemStackTemplate.fromNonEmptyStack(focus)
        }
        stack.set(DataComponents.BUNDLE_CONTENTS, BundleContents(contents))
        old.remove(BUNDLE_ITEMS)
        storeCustomData(stack, old)
        return true
    }

    private fun storeCustomData(stack: ItemStack, old: CompoundTag) {
        if (old.isEmpty) stack.remove(DataComponents.CUSTOM_DATA)
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(old))
    }

    private class ProgramReader {
        private var size = 0

        fun read(raw: Tag, depth: Int): Iota {
            require(depth < IotaType.MAX_SERIALIZATION_DEPTH && ++size < IotaType.MAX_SERIALIZATION_TOTAL)
            require(raw is CompoundTag)
            val data = requireNotNull(raw.get("hexcasting:data"))
            return when (raw.getStringOr("hexcasting:type", "")) {
                "hexcasting:pattern", "hexcasting:double" -> {
                    val singleton = ListTag().apply { add(raw) }
                    val converted = LegacyContinuationNbt.iotas(singleton).first()
                    requireNotNull(IotaType.TYPED_CODEC.parse(NbtOps.INSTANCE, converted).result().orElse(null))
                }
                "hexcasting:list" -> ListIota(LegacyContinuationNbt.requireList(data, "original focus program")
                    .map { read(it, depth + 1) })
                "hexcasting:boolean" -> BooleanIota(requireNotNull((data as? ByteTag)?.asBoolean()?.orElse(null)))
                "hexcasting:null" -> NullIota()
                "hexcasting:vec3" -> {
                    val coordinates = (data as? LongArrayTag)?.asLongArray
                    require(coordinates?.size == 3)
                    val (x, y, z) = coordinates.map(Double::fromBits)
                    require(x.isFinite() && y.isFinite() && z.isFinite())
                    Vec3Iota(Vec3(x, y, z))
                }
                else -> throw IllegalArgumentException("Unsupported original focus iota")
            }
        }
    }
}
