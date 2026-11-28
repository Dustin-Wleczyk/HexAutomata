package io.yukkuric.hexautomata.items.collector

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.iota.Iota
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3

internal object FocusProgram {
    fun read(focus: ItemStack, expected: Item): Iota? =
        if (focus.`is`(expected)) HexAPI.instance().findIotaHolder(focus)?.readIota() else null

    fun canReach(centers: List<Vec3>, target: Vec3): Boolean =
        centers.any { it.distanceToSqr(target) <= 1.0 }
}
