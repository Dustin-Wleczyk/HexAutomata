package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.api.utils.MediaHelper;
import at.petrak.hexcasting.common.casting.PatternRegistryManifest;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import at.petrak.hexcasting.forge.casting.BrainsweepData;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import io.yukkuric.hexautomata.HexAutomata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod("hexautomata_acceptance")
public final class HexAutomataAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(HexAutomataAcceptance.class);
    private static final BlockPos RECORD = new BlockPos(6, 82, 6);
    private static final BlockPos STORAGE = RECORD.south(2);
    private static final BlockPos OUTPUT = RECORD.north(2);
    private static final BlockPos SECOND = OUTPUT.east(2);
    private static final BlockPos MELEE_RECORD = RECORD.east(3);
    private static final BlockPos KILL_RECORD = RECORD.west(3);
    private static final BlockPos MELEE_OUTPUT = OUTPUT.east(4);
    private static final BlockPos KILL_OUTPUT = OUTPUT.west(3);
    private static final BlockPos TARGET_RECORD = RECORD.south(4);
    private static final BlockPos SHOOT_RECORD = RECORD.south(5);
    private static final BlockPos IMPACT_RECORD = RECORD.south(6);
    private static final BlockPos TELEPORT_RECORD = RECORD.south(7);
    private static final BlockPos TARGET_OUTPUT = OUTPUT.south(2);
    private static final BlockPos IMPACT_SURFACE = new BlockPos(13, 85, 2);
    private static final BlockPos TELEPORT_OUTPUT = new BlockPos(104, 82, 6);
    private static final long FUND = 12_000_000;
    private ServerPlayer player;
    private boolean restoring;
    private Arrow arrow;
    private ItemStack impact;
    private ItemStack targeted;
    private ItemStack teleport;
    private Mob tracker;
    private long beforeTarget;

    public HexAutomataAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var level = event.getServer().overworld();
            level.setChunkForced(0, 0, true);
            level.getChunk(0, 0);
            level.setChunkForced(6, 0, true);
            level.getChunk(6, 0);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            var server = event.getServer();
            int tick = server.getTickCount();
            if (tick != 25 && tick != 45 && tick != 65 && tick != 75) return;
            try {
                if (tick == 25) start(server.overworld());
                else if (tick == 45) exercise(server.overworld());
                else if (tick == 65) checkImpactAndStartTargeting(server.overworld());
                else finish(server.overworld());
            } catch (Throwable failure) {
                LOG.error("HEXAUTOMATA ACCEPTANCE FAIL", failure);
                server.halt(false);
            }
        });
    }

    private static void check(boolean success, String reason) {
        if (!success) throw new AssertionError(reason);
    }

    @SuppressWarnings("unchecked")
    private static ActionRegistryEntry action(String id) {
        var registry = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        return registry.getValue(Identifier.parse(id));
    }

    private boolean cast(PatternIota pattern, Iota... args) {
        var image = new CastingImage(TreeList.from(List.of(args)), 0, TreeList.empty(), false, false, 0, Map.of());
        var vm = new CastingVM(image, new StaffCastEnv(player, InteractionHand.MAIN_HAND));
        return vm.queueExecuteAndWrapIota(pattern, player.level()).getResolutionType().getSuccess();
    }

    private long media() {
        return MediaHelper.scanPlayerForMediaStuff(player).stream()
                .mapToLong(source -> source.withdrawMedia(-1, true)).sum();
    }

    private void start(ServerLevel world) {
        restoring = Files.exists(FMLPaths.GAMEDIR.get().resolve("captured.txt"));
        player = new ServerPlayer(world.getServer(), world, new GameProfile(new UUID(234, 617), "AutomataProbe"),
                ClientInformation.createDefault());
        var transport = new Connection(PacketFlow.SERVERBOUND) {
            @Override public void setListenerForServerboundHandshake(PacketListener listener) {}
        };
        new EmbeddedChannel(transport);
        player.connection = new ServerGamePacketListenerImpl(world.getServer(), transport, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet, ChannelFutureListener listener) {}
        };
        player.connection.markClientLoaded();
        player.setNoGravity(true);
        player.setPos(5.5, 82, 6.5);
        world.addNewPlayer(player);
        var adv = world.getServer().getAdvancements().get(Identifier.parse("hexcasting:enlightenment"));
        for (var criteria : adv.value().criteria().keySet()) player.getAdvancements().award(adv, criteria);
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));

        check(!cast(eventPattern("read")), "registered event read rejects ordinary staff context");
        check(!cast(eventPattern("write"), code(OUTPUT)), "registered event write rejects ordinary staff context");

        if (!restoring) {
            makeFocus(world, RECORD, EntityTypes.EVOKER, "hurt");
            makeFocus(world, MELEE_RECORD, EntityTypes.VINDICATOR, "melee_hit");
            makeFocus(world, KILL_RECORD, EntityTypes.ZOMBIE_VILLAGER, "kill");
            makeFocus(world, TARGET_RECORD, EntityTypes.ENDERMAN, "targeted");
            makeFocus(world, SHOOT_RECORD, EntityTypes.ELDER_GUARDIAN, "shoot");
            makeFocus(world, IMPACT_RECORD, EntityTypes.SHULKER, "projectile_hit");
            makeFocus(world, TELEPORT_RECORD, EntityTypes.ENDERMITE, "teleport");
        }
    }

    private static PatternIota eventPattern(String name) {
        return new PatternIota(action("hexautomata:event/" + name).prototype());
    }

    private Mob spawn(ServerLevel world, EntityType<? extends Mob> type, BlockPos pos) {
        var mob = type.create(world, EntitySpawnReason.COMMAND);
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(pos));
        check(world.addFreshEntity(mob), "spawn " + type);
        return mob;
    }

    private void makeFocus(ServerLevel world, BlockPos pos, EntityType<? extends Mob> type, String event) {
        world.setBlockAndUpdate(pos, HexBlocks.AKASHIC_RECORD.get().defaultBlockState());
        var donor = spawn(world, type, pos.east());
        long before = media();
        var brainsweep = new PatternIota(PatternRegistryManifest.getCanonicalStrokesPerWorld(
                ResourceKey.create(HexRegistries.ACTION, Identifier.parse("hexcasting:brainsweep")), world));
        var intermediate = BuiltInRegistries.BLOCK.getValue(Identifier.parse("hexautomata:reactive_focus/" + event));
        check(cast(brainsweep, new EntityIota(donor), new Vec3Iota(Vec3.atCenterOf(pos)))
                && world.getBlockState(pos).is(intermediate) && BrainsweepData.isBrainswept(donor)
                && media() == before - 1_000_000, "actual per-world recipe produced " + event + " at the original price");
    }

    private ItemStack collect(ServerLevel world, BlockPos pos, Item focusItem) {
        var items = world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6),
                item -> item.getItem().is(focusItem));
        check(world.getBlockState(pos).isAir() && items.size() == 1 && items.getFirst().getItem().getCount() == 1,
                "native intermediate produces exactly one " + focusItem);
        var item = items.getFirst();
        item.setNoPickUpDelay();
        item.playerTouch(player);
        int slot = player.getInventory().findSlotMatchingItem(new ItemStack(focusItem));
        check(slot >= 0, "player picked up " + focusItem);
        return player.getInventory().removeItem(slot, 1);
    }

    private static ListIota code(BlockPos output) {
        return new ListIota(List.of(new PatternIota(action("hexautomata:event/read").prototype()),
                new PatternIota(HexActions.ESCAPE.value().prototype()), new Vec3Iota(Vec3.atCenterOf(output)),
                new PatternIota(HexActions.CONJURE_BLOCK.value().prototype())));
    }

    private void exercise(ServerLevel world) {
        for (var output : List.of(OUTPUT, SECOND, MELEE_OUTPUT, KILL_OUTPUT, TARGET_OUTPUT, TELEPORT_OUTPUT)) {
            world.removeBlock(output, false);
        }
        ItemStack focus;
        if (restoring) {
            var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
            focus = chest.getItem(0).copy();
            check(focus.is(HexAutomata.HURT_FOCUS.get()), "actual recipe-created focus persists in the world");
        } else {
            focus = collect(world, RECORD, HexAutomata.HURT_FOCUS.get());
            check(HexAPI.instance().findIotaHolder(focus).writeIota(code(OUTPUT), false), "original focus accepts the native spell list");
            world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) world.getBlockEntity(STORAGE)).setItem(0, focus.copy());
        }
        var bytes = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(bytes, focus);
            var decoded = ItemStack.STREAM_CODEC.decode(bytes);
            check(HexAPI.instance().findIotaHolder(decoded).readIota() instanceof ListIota list
                    && list.getList().sameElements(code(OUTPUT).getList()), "native focus wire keeps the installed program");
        } finally {
            bytes.release();
        }

        player.getInventory().clearContent();
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
        player.setItemInHand(InteractionHand.MAIN_HAND, focus);
        var second = new ItemStack(HexAutomata.HURT_FOCUS.get());
        check(HexAPI.instance().findIotaHolder(second).writeIota(code(SECOND), false), "seed a distinct offhand program");
        player.setItemInHand(InteractionHand.OFF_HAND, second);
        var before = media();
        player.setInvulnerableTime(0);
        check(player.hurtServer(world, player.damageSources().generic(), 2), "actual world damage reaches the player");
        check(world.getBlockState(OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && world.getBlockState(SECOND).isAir() && media() == before - MediaConstants.DUST_UNIT,
                "first native focus ran its event-only pattern and paid Conjure Block once (output "
                        + world.getBlockState(OUTPUT) + ", second " + world.getBlockState(SECOND)
                        + ", debit " + (before - media()) + ", sources " + MediaHelper.scanPlayerForMediaStuff(player).size() + ")");

        checkAttackEvents(world);
        startProjectile(world);
    }

    private ItemStack eventFocus(ServerLevel world, String event, BlockPos record, int slot, ListIota program) {
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        var type = BuiltInRegistries.ITEM.getValue(Identifier.parse("hexautomata:reactive_focus/" + event));
        var focus = restoring ? chest.getItem(slot).copy() : collect(world, record, type);
        var holder = HexAPI.instance().findIotaHolder(focus);
        if (!restoring) {
            check(holder.writeIota(program, false), "program the " + event + " focus");
            chest.setItem(slot, focus.copy());
        }
        check(focus.is(type) && holder.readIota() instanceof ListIota data && data.getList().sameElements(program.getList()),
                "exact program and native " + event + " focus loads from its world carrier");
        return focus;
    }

    private void startProjectile(ServerLevel world) {
        var record = new ListIota(List.of(eventPattern("write")));
        var shoot = eventFocus(world, "shoot", SHOOT_RECORD, 3, record);
        impact = eventFocus(world, "projectile_hit", IMPACT_RECORD, 4, record);
        targeted = eventFocus(world, "targeted", TARGET_RECORD, 5, code(TARGET_OUTPUT));
        teleport = eventFocus(world, "teleport", TELEPORT_RECORD, 6, code(TELEPORT_OUTPUT));
        player.setItemInHand(InteractionHand.MAIN_HAND, shoot);
        player.setItemInHand(InteractionHand.OFF_HAND, impact);
        world.setBlockAndUpdate(IMPACT_SURFACE, Blocks.STONE.defaultBlockState());
        arrow = new Arrow(world, player, new ItemStack(Items.ARROW), null);
        arrow.setPos(9.5, 85.7, 2.5);
        arrow.setDeltaMovement(1.5, 0, 0);
        check(world.addFreshEntity(arrow), "spawn actual player-owned projectile");
        var tag = HexAPI.instance().findIotaHolder(shoot).readIota();
        check(tag instanceof EntityIota entity && entity.getEntity(world) == arrow,
                "shoot callback receives the exact freshly spawned projectile");
        check(HexAPI.instance().findIotaHolder(impact).readIota() instanceof ListIota,
                "projectile impact has not fired merely because the arrow spawned");
    }

    private void checkImpactAndStartTargeting(ServerLevel world) {
        var datum = HexAPI.instance().findIotaHolder(impact).readIota();
        check(datum instanceof Vec3Iota hit && hit.getVec3().equals(Vec3.atCenterOf(IMPACT_SURFACE)),
                "actual projectile leads to registered impact focus with original block-center payload");
        world.removeBlock(TARGET_OUTPUT, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, targeted);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        tracker = spawn(world, EntityTypes.VINDICATOR, RECORD.north(3));
        tracker.setNoAi(false);
        tracker.setTarget(player);
        beforeTarget = media();
    }

    private void finish(ServerLevel world) throws Exception {
        check(tracker.getTarget() == player && world.getBlockState(TARGET_OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && media() == beforeTarget - MediaConstants.DUST_UNIT,
                "ten real AI ticks with one unchanged target cause exactly one paid callback");

        tracker.discard();
        world.removeBlock(TELEPORT_OUTPUT, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, teleport);
        var destination = Vec3.atBottomCenterOf(TELEPORT_OUTPUT);
        long before = media();
        player.teleportTo(destination.x, destination.y, destination.z);
        check(player.position().equals(destination) && world.getBlockState(TELEPORT_OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && media() == before - MediaConstants.DUST_UNIT,
                "absolute teleport moved the server player and its destination extends the original pre-teleport ambit");
        world.removeBlock(TELEPORT_OUTPUT, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.teleportTo(5.5, 82, 6.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, teleport);
        Vec3 offset = destination.subtract(player.position());
        player.teleportRelative(offset.x, offset.y, offset.z);
        check(player.position().equals(destination) && world.getBlockState(TELEPORT_OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && media() == before - 2 * MediaConstants.DUST_UNIT,
                "relative teleport invokes the same original script exactly once");
        var dir = FMLPaths.GAMEDIR.get();
        if (!restoring) Files.writeString(dir.resolve("captured.txt"), "real recipe and event captured");
        LOG.info(restoring ? "HEXAUTOMATA RESTART PASS" : "HEXAUTOMATA CAPTURE PASS");
        Files.writeString(dir.resolve("acceptance-result.txt"), "PASS " + Files.readString(dir.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }

    private void checkAttackEvents(ServerLevel world) {
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        var meleeType = BuiltInRegistries.ITEM.getValue(Identifier.parse("hexautomata:reactive_focus/melee_hit"));
        var killType = BuiltInRegistries.ITEM.getValue(Identifier.parse("hexautomata:reactive_focus/kill"));
        var replacement = code(MELEE_OUTPUT);
        var melee = restoring ? chest.getItem(1).copy() : collect(world, MELEE_RECORD, meleeType);
        var kill = restoring ? chest.getItem(2).copy() : collect(world, KILL_RECORD, killType);
        var meleeHolder = HexAPI.instance().findIotaHolder(melee);
        var killHolder = HexAPI.instance().findIotaHolder(kill);
        check(melee.is(meleeType) && kill.is(killType), "native original focus types survive their carrier");
        if (restoring) {
            world.removeBlock(MELEE_OUTPUT, false);
            world.removeBlock(KILL_OUTPUT, false);
            check(meleeHolder.readIota() instanceof ListIota prior && prior.getList().sameElements(replacement.getList()),
                    "exact program installed by event/write survived disk reload");
        } else {
            check(meleeHolder.writeIota(new ListIota(List.of(
                            new PatternIota(HexActions.ESCAPE.value().prototype()), replacement, eventPattern("write"))), false),
                    "install event/write program");
            check(killHolder.writeIota(code(KILL_OUTPUT), false), "install killing program");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, melee);
        player.setItemInHand(InteractionHand.OFF_HAND, kill);
        var pig = spawn(world, EntityTypes.PIG, RECORD.south(4));
        long before = media();
        check(pig.hurtServer(world, player.damageSources().playerAttack(player), 1), "actual player melee damage");
        check(world.getBlockState(KILL_OUTPUT).isAir(), "nonlethal player damage does not dispatch killing focus");
        check(meleeHolder.readIota() instanceof ListIota now && now.getList().sameElements(replacement.getList()),
                "Klein's Gambit writes into exactly the triggering focus");
        check(killHolder.readIota() instanceof ListIota unchanged && unchanged.getList().sameElements(code(KILL_OUTPUT).getList()),
                "Klein's Gambit leaves the distinct offhand unchanged");
        if (!restoring) {
            check(world.getBlockState(MELEE_OUTPUT).isAir() && media() == before,
                    "rewrite costs zero and takes effect from the next event");
            var secondPig = spawn(world, EntityTypes.PIG, RECORD.south(5));
            check(secondPig.hurtServer(world, player.damageSources().playerAttack(player), 1), "second actual melee damage");
        }
        check(world.getBlockState(MELEE_OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && media() == before - MediaConstants.DUST_UNIT, "rewritten melee program casts and charges exactly once");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var killTarget = spawn(world, EntityTypes.PIG, RECORD.south(6));
        check(killTarget.hurtServer(world, player.damageSources().playerAttack(player), 100) && killTarget.isDeadOrDying(),
                "actual player kills the pig");
        check(world.getBlockState(KILL_OUTPUT).is(HexBlocks.CONJURED_BLOCK.get())
                && media() == before - 2 * MediaConstants.DUST_UNIT, "killing program casts and charges exactly once");
        if (!restoring) {
            chest.setItem(1, melee.copy());
            chest.setItem(2, kill.copy());
        }
    }

}
