package net.theartifacts;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.theartifacts.network.ArtifactNetwork.TimeStopPayload;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The green artifact's time stop.
 * <p>
 * The environment is frozen with vanilla's tick freeze (the same thing as {@code /tick freeze}): mobs, projectiles,
 * items, block entities, scheduled block and fluid ticks, weather and the day cycle all stop, while players keep
 * ticking. Every player except the user is then held in place here and their interactions are cancelled.
 * Hits on frozen entities still change their velocity, so knockback builds up and is released when time resumes.
 */
@EventBusSubscriber(modid = ModContent.MODID)
public final class TimeStop {
	public static final int DURATION = 300;
	public static final int COOLDOWN = 600;

	private static @Nullable UUID user;
	private static int ticksLeft;
	/** False when time was already frozen (e.g. by /tick freeze) and must stay frozen afterwards. */
	private static boolean frozeByUs;
	private static final Map<UUID, Vec3> heldPlayers = new HashMap<>();

	private TimeStop() {
	}

	public static boolean isActive() {
		return user != null;
	}

	public static boolean isUser(Entity entity) {
		return entity.getUUID().equals(user);
	}

	/** True for players that are stuck in stopped time (everyone but the user, creative and spectators). */
	public static boolean isHeld(Player player) {
		return isActive() && heldPlayers.containsKey(player.getUUID());
	}

	private static boolean canBeHeld(ServerPlayer player) {
		return !isUser(player) && !player.isCreative() && !player.isSpectator();
	}

	public static boolean start(ServerPlayer player) {
		if (isActive())
			return false;
		MinecraftServer server = player.level().getServer();
		ServerTickRateManager rates = server.tickRateManager();
		frozeByUs = !rates.isFrozen();
		if (frozeByUs)
			rates.setFrozen(true);
		user = player.getUUID();
		ticksLeft = DURATION;
		heldPlayers.clear();
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			if (canBeHeld(other))
				heldPlayers.put(other.getUUID(), other.position());
		}
		PacketDistributor.sendToAllPlayers(new TimeStopPayload(player.getId(), DURATION));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3.0F, 0.5F);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
		return true;
	}

	public static void stop(MinecraftServer server) {
		if (!isActive())
			return;
		ServerPlayer player = server.getPlayerList().getPlayer(user);
		user = null;
		heldPlayers.clear();
		if (frozeByUs)
			server.tickRateManager().setFrozen(false);
		PacketDistributor.sendToAllPlayers(new TimeStopPayload(-1, 0));
		if (player != null) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 3.0F, 0.6F);
			player.setData(ModContent.ARTIFACT, player.getData(ModContent.ARTIFACT).withReadyAt(player.level().getGameTime() + COOLDOWN));
		}
	}

	@SubscribeEvent
	public static void onServerTick(ServerTickEvent.Post event) {
		if (!isActive())
			return;
		MinecraftServer server = event.getServer();
		ServerPlayer player = server.getPlayerList().getPlayer(user);
		if (player == null || !player.isAlive() || --ticksLeft <= 0) {
			stop(server);
			return;
		}
		if (ticksLeft % 20 == 0)
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1.0F, 0.5F);
		// Falls made in stopped time don't count, even if the landing comes after time resumes.
		for (ServerPlayer online : server.getPlayerList().getPlayers())
			online.resetFallDistance();
		for (Map.Entry<UUID, Vec3> held : heldPlayers.entrySet()) {
			ServerPlayer other = server.getPlayerList().getPlayer(held.getKey());
			if (other == null)
				continue;
			Vec3 at = held.getValue();
			if (other.position().distanceToSqr(at) > 0.04)
				other.teleportTo(at.x, at.y, at.z);
			other.setDeltaMovement(Vec3.ZERO);
		}
	}

	/** Lets hits stack on a frozen target: its invulnerability timer cannot count down while it is frozen. */
	@SubscribeEvent
	public static void onDamaged(LivingDamageEvent.Post event) {
		LivingEntity entity = event.getEntity();
		if (isActive() && !isUser(entity) && !entity.level().isClientSide())
			entity.setInvulnerableTime(0);
	}

	/** Players take no fall damage while time is stopped. */
	@SubscribeEvent
	public static void onFall(LivingFallEvent event) {
		if (isActive() && event.getEntity() instanceof Player)
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		if (isActive() && event.getEntity() instanceof ServerPlayer player) {
			if (canBeHeld(player))
				heldPlayers.put(player.getUUID(), player.position());
			ServerPlayer timeStopper = player.level().getServer().getPlayerList().getPlayer(user);
			PacketDistributor.sendToPlayer(player, new TimeStopPayload(timeStopper != null ? timeStopper.getId() : -1, ticksLeft));
		}
	}

	@SubscribeEvent
	public static void onServerStopping(ServerStoppingEvent event) {
		stop(event.getServer());
	}

	@SubscribeEvent
	public static void onAttack(AttackEntityEvent event) {
		if (isHeld(event.getEntity()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
		if (isHeld(event.getEntity()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
		if (isHeld(event.getEntity()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
		if (isHeld(event.getEntity()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
		if (isHeld(event.getEntity()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onBreak(BreakBlockEvent event) {
		if (isHeld(event.getPlayer()))
			event.setCanceled(true);
	}
}
