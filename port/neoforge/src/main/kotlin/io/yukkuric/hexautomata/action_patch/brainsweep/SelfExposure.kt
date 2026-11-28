package io.yukkuric.hexautomata.action_patch.brainsweep

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.EntityIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import io.yukkuric.hexautomata.network.SelfExposurePacket
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.level.TicketType
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.entity.BeaconBlockEntity
import net.minecraft.world.phys.Vec3

object SelfExposure {
    private val ADVANCEMENT = Identifier.parse("hexautomata:self_exposed")

    @JvmStatic
    fun brainsweep(args: List<Iota>, env: CastingEnvironment): SpellAction.Result? {
        if (args.size != 2) return null
        val player = (args.first() as? EntityIota)?.getEntity(env.world) as? ServerPlayer ?: return null
        env.assertEntityInRange(player)
        if (env.castingEntity !== player) throw MishapOthersName(player)

        val data = args[1]
        if (data is EntityIota && data.getEntity(env.world) === player) {
            return SpellAction.Result(Unlock(player), 10 * MediaConstants.CRYSTAL_UNIT,
                listOf(ParticleSpray.cloud(player.position(), 1.0), ParticleSpray.cloud(player.eyePosition, 1.0)))
        }
        if (!isExposed(player)) throw Refusal("hexcasting.message.cant_great_spell")
        if (data !is Vec3Iota) throw Refusal("mishap.hexautomata.player_brainsweep.not_target")

        val pos = BlockPos.containing(data.vec3)
        env.assertVecInWorld(data.vec3)
        val world = env.world
        if (!world.hasChunkAt(pos)) throw Refusal("mishap.hexautomata.beacon_inactive", ChunkPos.containing(pos))
        val beacon = world.getBlockEntity(pos) as? BeaconBlockEntity
            ?: throw Refusal("mishap.hexautomata.player_brainsweep.not_target")
        if (beacon.beamSections.isEmpty()) throw Refusal("mishap.hexautomata.beacon_inactive")

        val destination = Vec3.atCenterOf(pos).add(0.0, 0.5, 0.0)
        val targetParticles = destination.add(0.0, player.eyeHeight * 0.5, 0.0)
        return SpellAction.Result(Warp(player, beacon, destination), MediaConstants.CRYSTAL_UNIT,
            listOf(ParticleSpray.cloud(player.position().add(0.0, player.eyeHeight * 0.5, 0.0), 2.0),
                ParticleSpray.burst(targetParticles, 2.0)))
    }

    private fun isExposed(player: ServerPlayer): Boolean {
        val advancement = player.level().server.advancements.get(ADVANCEMENT) ?: return false
        return player.advancements.getOrStartProgress(advancement).isDone
    }

    private data class Unlock(val player: ServerPlayer) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (env.castingEntity !== player || !player.isAlive || player.level() !== env.world) return
            val advancement = player.level().server.advancements.get(ADVANCEMENT) ?: return
            player.advancements.award(advancement, "root")
            env.printMessage(Component.translatable("advancement.hexautomata:self_exposed.desc").withStyle(ChatFormatting.LIGHT_PURPLE))
            player.addEffect(MobEffectInstance(MobEffects.LEVITATION, 50))
            player.addEffect(MobEffectInstance(MobEffects.SLOW_FALLING, 100))
            SelfExposurePacket.send(player)
        }
    }

    private data class Warp(val player: ServerPlayer, val beacon: BeaconBlockEntity, val destination: Vec3) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val level: ServerLevel = env.world
            if (env.castingEntity !== player || !player.isAlive || player.level() !== level || !isExposed(player)
                || !level.hasChunkAt(beacon.blockPos) || level.getBlockEntity(beacon.blockPos) !== beacon || beacon.beamSections.isEmpty()
            ) return
            player.teleportTo(destination.x, destination.y, destination.z)
        }
    }

    private class Refusal(private val translation: String, private val load: ChunkPos? = null) : Mishap() {
        override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.PURPLE)
        override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = Component.translatable(translation)
        override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>): TreeList<Iota> {
            if (load != null) env.world.chunkSource.addTicketWithRadius(TicketType.PORTAL, load, 1)
            return stack
        }
    }
}
