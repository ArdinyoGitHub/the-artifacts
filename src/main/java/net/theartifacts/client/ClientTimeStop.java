package net.theartifacts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.theartifacts.ModContent;
import net.theartifacts.network.ArtifactNetwork.TimeStopPayload;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Client view of a time stop: screen effect, and holding the local player still when they are not the one who stopped time. */
@EventBusSubscriber(modid = ModContent.MODID, value = Dist.CLIENT)
public final class ClientTimeStop {
	private static final Identifier INVERT = Identifier.withDefaultNamespace("invert");
	private static final Identifier GRAY = ModContent.id("time_stop");
	private static final int FLASH_TICKS = 8;

	private static int ticksLeft;
	private static int elapsed;
	private static boolean ownStop;
	private static @Nullable Vec3 heldAt;
	private static @Nullable Identifier applied;

	private ClientTimeStop() {
	}

	public static void handle(TimeStopPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (payload.ticks() <= 0 || player == null) {
			end();
			return;
		}
		ticksLeft = payload.ticks();
		elapsed = 0;
		ownStop = payload.userId() == player.getId();
		heldAt = ownStop || player.isCreative() || player.isSpectator() ? null : player.position();
	}

	public static boolean isActive() {
		return ticksLeft > 0;
	}

	public static int ticksLeft() {
		return ticksLeft;
	}

	public static boolean isHeld() {
		return isActive() && heldAt != null;
	}

	private static void end() {
		ticksLeft = 0;
		heldAt = null;
		Minecraft mc = Minecraft.getInstance();
		if (applied != null && mc.player != null)
			mc.player.getActivePostEffects().remove(applied);
		applied = null;
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (!isActive() || mc.player == null || mc.isPaused())
			return;
		elapsed++;
		if (--ticksLeft <= 0) {
			end();
			return;
		}
		Identifier wanted = elapsed <= FLASH_TICKS ? INVERT : GRAY;
		List<Identifier> effects = mc.player.getActivePostEffects();
		if (applied != null && !applied.equals(wanted))
			effects.remove(applied);
		if (!effects.contains(wanted))
			effects.add(wanted);
		applied = wanted;
		if (heldAt != null) {
			LocalPlayer player = mc.player;
			player.setPos(heldAt);
			player.setDeltaMovement(Vec3.ZERO);
		}
	}

	@SubscribeEvent
	public static void onMovementInput(MovementInputUpdateEvent event) {
		if (isHeld()) {
			ClientInput input = event.getInput();
			input.keyPresses = Input.EMPTY;
		}
	}

	@SubscribeEvent
	public static void onInteractKey(InputEvent.InteractionKeyMappingTriggered event) {
		if (isHeld()) {
			event.setCanceled(true);
			event.setSwingHand(false);
		}
	}

	@SubscribeEvent
	public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		end();
	}
}
