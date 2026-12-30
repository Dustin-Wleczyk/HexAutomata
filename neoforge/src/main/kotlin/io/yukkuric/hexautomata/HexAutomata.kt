package io.yukkuric.hexautomata

import io.yukkuric.hexautomata.items.collector.FocusProgram
import io.yukkuric.hexautomata.items.ItemFocusBundle
import io.yukkuric.hexautomata.items.LegacyFocusImport
import io.yukkuric.hexautomata.interop.modonomicon.RitualGuide
import io.yukkuric.hexautomata.multiblock.BrainsweepRitualIntermediate
import io.yukkuric.hexautomata.multiblock.BrainsweepRitualIntermediate.RitualEntity
import io.yukkuric.hexautomata.multiblock.RitualPreviewPacket
import io.yukkuric.hexautomata.network.SelfExposurePacket
import at.petrak.hexcasting.common.items.magic.ItemCreativeUnlocker
import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedMishapEnv
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.EntityIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadOffhandItem
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.items.storage.ItemFocus
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Rarity
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.ModList
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.neoforge.common.ModConfigSpec
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap
import java.util.function.Supplier
import kotlin.random.Random

@Mod(HexAutomata.MOD_ID)
class HexAutomata(bus: IEventBus, container: ModContainer) {
    init {
        container.registerConfig(ModConfig.Type.SYNCED, config)
        blocks.register(bus)
        blockEntities.register(bus)
        items.register(bus)
        actions.register(bus)
        bus.addListener(RitualPreviewPacket::register)
        bus.addListener(SelfExposurePacket::register)
        if (ModList.get().isLoaded("modonomicon")) {
            bus.addListener { event: FMLCommonSetupEvent -> event.enqueueWork(RitualGuide::register) }
        }
        NeoForge.EVENT_BUS.addListener { event: RegisterCommandsEvent ->
            LegacyFocusImport.register(event) { it.item is ReactiveFocus }
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HexAutomata::onDamage)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HexAutomata::onDeath)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HexAutomata::onImpact)
    }

    private enum class FocusEvent(val path: String) {
        HURT("hurt"), MELEE_HIT("melee_hit"), KILL("kill"), TARGETED("targeted"),
        SHOOT("shoot"), PROJECTILE_HIT("projectile_hit"), TELEPORT("teleport");
        val registryPath get() = "reactive_focus/$path"
        val intermediate get() = focusBlocks.getValue(this)
        val blockEntity get() = focusBlockEntities.getValue(this)
    }

    companion object {
        const val MOD_ID = "hexautomata"
        private fun id(path: String) = Identifier.fromNamespaceAndPath(MOD_ID, path)

        private val blocks = DeferredRegister.createBlocks(MOD_ID)
        private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID)
        private val items = DeferredRegister.createItems(MOD_ID)
        private val actions = DeferredRegister.create(HexRegistries.ACTION, MOD_ID)
        private val ignoreDamage = TagKey.create(Registries.DAMAGE_TYPE, id("ignore_hurt"))
        private val ignoreAttacker = TagKey.create(Registries.ENTITY_TYPE, id("ignore_hurt"))
        private val ignoreTargeting = TagKey.create(Registries.ENTITY_TYPE, id("ignore_targeting"))
        private val trackedTargets = WeakHashMap<Mob, LivingEntity>()
        private val blockImpacts = Collections.newSetFromMap(WeakHashMap<Projectile, Boolean>())
        private val active = HashMap<UUID, Int>()
        private val overflowTicks = WeakHashMap<ServerPlayer, Int>()

        private val builder = ModConfigSpec.Builder()
        private val hands = builder.define("EnablesFocusInHands", true)
        private val inventory = builder.define("EnablesFocusInsideInventory", false)
        private val ender = builder.define("EnablesFocusInsideEnderChest", false)
        private val first = builder.define("FirstFocusOnly", true)
        private val maxDepth = builder.defineInRange("MaxRecursiveEventsPerTick", 10, 1, 114514)
        private val tax = builder.defineInRange("EventTriggerTax", 0, 0, Int.MAX_VALUE)
        private val config = builder.build()

        private val focusItems = FocusEvent.entries.associateWith { event ->
            items.registerItem(event.registryPath) { ReactiveFocus(event.path, it.rarity(Rarity.RARE).stacksTo(1)) }
        }
        private val focusBlocks = FocusEvent.entries.associateWith { event ->
            blocks.registerBlock(event.registryPath, { FocusIntermediate(event, it) },
                Supplier { BlockBehaviour.Properties.of().noCollision().noLootTable() })
        }
        private val focusBlockEntities: Map<FocusEvent, DeferredHolder<BlockEntityType<*>, BlockEntityType<FocusIntermediateEntity>>> = FocusEvent.entries.associateWith { event ->
            blockEntities.register(event.registryPath) { ->
                BlockEntityType(BlockEntityType.BlockEntitySupplier { pos, state ->
                    FocusIntermediateEntity(event.blockEntity.get(), pos, state)
                }, event.intermediate.get())
            }
        }

        private val bundleItem = items.registerItem("focus_bundle") {
            ItemFocusBundle(it.rarity(Rarity.EPIC).stacksTo(1)) { candidate -> candidate.item is ReactiveFocus }
        }
        private val bundleBlock = blocks.registerBlock("focus_bundle",
            { BrainsweepRitualIntermediate(it, Supplier { bundleEntity.get() }, bundleItem) },
            Supplier { BlockBehaviour.Properties.of().noCollision().noLootTable() })
        private val bundleEntity: DeferredHolder<BlockEntityType<*>, BlockEntityType<RitualEntity>> =
            blockEntities.register("focus_bundle") { ->
                BlockEntityType(BlockEntityType.BlockEntitySupplier { pos, state ->
                    RitualEntity(bundleEntity.get(), pos, state)
                }, bundleBlock.get())
            }

        @JvmField val LOGO: Supplier<out Item> = items.registerItem("logo") {
            val food = net.minecraft.world.food.FoodProperties.Builder().nutrition(20).saturationModifier(1f).alwaysEdible().build()
            val consume = net.minecraft.world.item.component.Consumable.builder().consumeSeconds(0.8f).build()
            ItemCreativeUnlocker(it.stacksTo(1).food(food, consume))
        }
        @JvmField val HURT_FOCUS: Supplier<out Item> = focusItems.getValue(FocusEvent.HURT)
        @JvmField val INTERMEDIATE: Supplier<out Block> = FocusEvent.HURT.intermediate

        init {
            actions.register("quantum_swap") { ->
                ActionRegistryEntry(HexPattern.fromAngleString("aqaedwaqded", HexDir.NORTH_WEST), object : SpellAction {
                    override val argc = 0
                    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
                        if (env !is ReactiveFocusEnv) {
                            env.castingEntity?.let { caster ->
                                val (x, y, z) = listOf(caster.x, caster.y, caster.z).shuffled()
                                    .map { if (Random.nextBoolean()) -it else it }
                                caster.teleportTo(x, y, z)
                                TeleportTransition.PLACE_PORTAL_TICKET.onTransition(caster)
                            }
                            throw OutsideEvent()
                        }
                        val spell = object : RenderedSpell {
                            override fun cast(env: CastingEnvironment) {
                                val caster = env.castingEntity ?: return
                                val subject = (env as ReactiveFocusEnv).subject ?: return
                                val origin = caster.position()
                                val destination = env.impact ?: subject.position()
                                caster.teleportTo(destination.x, destination.y, destination.z)
                                TeleportTransition.PLACE_PORTAL_TICKET.onTransition(caster)
                                burst(caster, env)
                                if (subject !== caster) {
                                    subject.teleportTo(origin.x, origin.y, origin.z)
                                    burst(subject, env)
                                }
                            }

                            private fun burst(entity: Entity, env: CastingEnvironment) {
                                val center = entity.position().add(0.0, entity.eyeHeight / 2.0, 0.0)
                                env.produceParticles(ParticleSpray.burst(center, 2.0), env.pigment)
                            }
                        }
                        return SpellAction.Result(spell, MediaConstants.DUST_UNIT / 2, emptyList())
                    }
                })
            }
            actions.register("event/read") { ->
                ActionRegistryEntry(HexPattern.fromAngleString("aqqqqqedwaqded", HexDir.EAST), object : ConstMediaAction {
                    override val argc = 0
                    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
                        if (env !is ReactiveFocusEnv) throw OutsideEvent()
                        val holder = HexAPI.instance().findIotaHolder(env.focus)
                            ?: throw MishapBadOffhandItem.of(env.focus, "iota.read")
                        return listOf(holder.readIota() ?: holder.emptyIota()
                            ?: throw MishapBadOffhandItem.of(env.focus, "iota.read"))
                    }
                })
            }
            actions.register("event/write") { ->
                ActionRegistryEntry(HexPattern.fromAngleString("aqaedwaqeeeeed", HexDir.NORTH_WEST), object : ConstMediaAction {
                    override val argc = 1
                    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
                        if (env !is ReactiveFocusEnv) throw OutsideEvent()
                        val datum = args[0]
                        val holder = HexAPI.instance().findIotaHolder(env.focus)
                            ?: throw MishapBadOffhandItem.of(env.focus, "iota.write")
                        if (!holder.writeIota(datum, true))
                            throw MishapBadOffhandItem.of(env.focus, "iota.readonly", datum.display())
                        MishapOthersName.getTrueNameMishapFromDatum(env.world, datum, env.castingEntity as? ServerPlayer)?.let { throw it }
                        holder.writeIota(datum, false)
                        return emptyList()
                    }
                })
            }
        }

        private fun onDamage(event: LivingDamageEvent.Pre) {
            if (event.newDamage <= 0) return
            val attacker = event.source.entity
            val amount = DoubleIota(event.originalDamage.toDouble())
            val victim = event.entity
            if (victim is ServerPlayer && !event.source.`is`(ignoreDamage) &&
                attacker?.type?.builtInRegistryHolder()?.`is`(ignoreAttacker) != true) {
                trigger(FocusEvent.HURT, victim, attacker, amount)
            }
            if (event.source.`is`(DamageTypes.PLAYER_ATTACK) && attacker is ServerPlayer) {
                trigger(FocusEvent.MELEE_HIT, attacker, victim, amount)
            }
        }

        private fun onDeath(event: LivingDeathEvent) {
            val killer = event.source.entity as? ServerPlayer ?: return
            trigger(FocusEvent.KILL, killer, event.entity)
        }

        @JvmStatic
        fun projectileAdded(entity: Entity) {
            val projectile = entity as? Projectile ?: return
            val owner = projectile.owner as? ServerPlayer ?: return
            trigger(FocusEvent.SHOOT, owner, projectile)
        }

        @JvmStatic
        fun targetingChanged(mob: Mob, target: LivingEntity?) {
            val previous = if (target == null) trackedTargets.remove(mob) else trackedTargets.put(mob, target)
            if (target is ServerPlayer && target !== previous &&
                !mob.type.builtInRegistryHolder().`is`(ignoreTargeting)) {
                trigger(FocusEvent.TARGETED, target, mob)
            }
        }

        @JvmStatic
        fun teleporting(player: ServerPlayer, destination: Vec3) {
            val centers = listOf(player.position(), destination)
            dispatch(FocusEvent.TELEPORT, player, centers.map(::Vec3Iota), centers)
        }

        private fun onImpact(event: ProjectileImpactEvent) {
            val projectile = event.projectile
            val owner = projectile.owner as? ServerPlayer ?: return
            val hit = event.rayTraceResult
            val extra = when (hit) {
                is BlockHitResult -> {
                    if (hit.type == HitResult.Type.MISS || !blockImpacts.add(projectile)) return
                    Vec3Iota(Vec3.atCenterOf(hit.blockPos))
                }
                is EntityHitResult -> EntityIota(hit.entity)
                else -> NullIota()
            }
            dispatch(FocusEvent.PROJECTILE_HIT, owner,
                listOf(EntityIota(projectile), Vec3Iota(hit.location), extra), listOf(projectile.position(), hit.location),
                projectile, hit.location)
        }

        private fun trigger(type: FocusEvent, player: ServerPlayer, subject: Entity?, extra: Iota? = null) {
            val stack = listOfNotNull(subject?.let(::EntityIota) ?: NullIota(), extra)
            dispatch(type, player, stack, listOfNotNull(subject?.position()), subject)
        }

        private fun dispatch(type: FocusEvent, player: ServerPlayer, stack: List<Iota>, centers: List<Vec3>,
                             subject: Entity? = null, impact: Vec3? = null) {
            val tick = player.level().server.tickCount
            if (overflowTicks[player] == tick) return
            val depth = active[player.uuid] ?: 0
            if (depth >= maxDepth.get()) {
                overflowTicks[player] = tick
                player.level().server.advancements.get(id("stack_overflow"))?.let {
                    player.advancements.award(it, "root")
                }
                PlayerBasedMishapEnv(player).drown()
                player.sendSystemMessage(Component.translatable("mishap.hexautomata.out_event").withStyle(net.minecraft.ChatFormatting.DARK_AQUA))
                return
            }
            active[player.uuid] = depth + 1
            try {
                val available = sequence {
                    if (inventory.get()) {
                        yieldAll(player.inventory.nonEquipmentItems)
                        yield(player.offhandItem)
                    } else if (hands.get()) yieldAll(sequenceOf(player.mainHandItem, player.offhandItem))
                    if (ender.get()) {
                        val chest = player.enderChestInventory
                        for (slot in 0 until chest.containerSize) yield(chest.getItem(slot))
                    }
                }
                val focusSlots = available.flatMap { held ->
                    if (held.item is ItemFocusBundle) {
                        ItemFocusBundle.contents(held).asSequence().mapIndexed { index, entry ->
                            val contained = entry.create()
                            contained to { ItemFocusBundle.replace(held, index, entry, contained) }
                        }
                    } else sequenceOf(held to {})
                }
                for ((focus, persist) in focusSlots) {
                    if (overflowTicks[player] == tick) break
                    val stored = FocusProgram.read(focus, focusItems.getValue(type).get()) ?: continue
                    val env = ReactiveFocusEnv(player, focus, centers, subject, impact)
                    val image = CastingImage().copy(stack = TreeList.from(stack))
                    val vm = CastingVM(image, env)
                    val cost = tax.get().toLong()
                    if (cost > 0 && env.extractMedia(cost, true) > 0) {
                        OperatorSideEffect.DoMishap(MishapNotEnoughMedia(cost), Mishap.Context(null, null)).performEffect(vm)
                    } else {
                        if (cost > 0) env.extractMedia(cost, false)
                        vm.queueExecuteAndWrapIotas((stored as? ListIota)?.list ?: listOf(stored), player.level())
                        persist()
                        player.level().server.advancements.get(id("root"))?.let {
                            player.advancements.award(it, "root")
                        }
                    }
                    if (first.get()) break
                }
            } finally {
                if (depth == 0) active.remove(player.uuid) else active[player.uuid] = depth
            }
        }

        private class OutsideEvent : Mishap() {
            override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.GRAY)
            override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = Component.translatable("mishap.hexautomata.out_event")
            override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) = stack
        }
    }

    private class ReactiveFocus(private val event: String, properties: Properties) : ItemFocus(properties) {
        override fun getName(stack: ItemStack): Component = Component.translatable(
            "item.hexautomata.reactive_focus.template", Component.translatable("block.hexautomata.reactive_focus.$event"))
    }

    private class FocusIntermediate(private val event: FocusEvent, properties: Properties) : Block(properties), EntityBlock {
        override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
        override fun newBlockEntity(pos: BlockPos, state: BlockState) =
            FocusIntermediateEntity(event.blockEntity.get(), pos, state)

        override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? {
            if (level.isClientSide || type !== event.blockEntity.get()) return null
            return BlockEntityTicker { world, pos, _, _ ->
                if (world is ServerLevel) {
                    val center = Vec3.atCenterOf(pos)
                    val item = ItemEntity(world, center.x, center.y, center.z,
                        ItemStack(focusItems.getValue(event).get()), 0.0, 0.2, 0.0)
                    if (world.addFreshEntity(item) && !world.removeBlock(pos, false)) item.discard()
                }
            }
        }
    }

    private class FocusIntermediateEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
        BlockEntity(type, pos, state)
}

internal class ReactiveFocusEnv(player: ServerPlayer, val focus: ItemStack, private val centers: List<Vec3>,
                                val subject: Entity?, val impact: Vec3?) :
    PlayerBasedCastEnv(player, InteractionHand.MAIN_HAND) {
    override fun getCastingHand() = castingHand
    override fun getPigment() = HexAPI.instance().getPigment(caster)
    override fun extractMediaEnvironment(cost: Long, simulate: Boolean): Long =
        if (caster.isCreative) 0 else extractMediaFromInventory(cost, canOvercast(), simulate)
    override fun isVecInRangeEnvironment(vec: Vec3): Boolean =
        super.isVecInRangeEnvironment(vec) || FocusProgram.canReach(centers, vec)
}
