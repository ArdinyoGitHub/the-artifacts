package net.theartifacts;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Per-player ticking shared by both artifacts, plus dispatch of the main power key. */
@EventBusSubscriber(modid = ModContent.MODID)
public final class ArtifactPowers {
	private ArtifactPowers() {
	}

	public static void useAbility(ServerPlayer player) {
		ArtifactData data = player.getData(ModContent.ARTIFACT);
		if (data.has(ArtifactType.NONE) || TimeStop.isHeld(player))
			return;
		long now = player.level().getGameTime();
		if (now < data.readyAt()) {
			int seconds = (int) Math.ceil((data.readyAt() - now) / 20.0);
			player.sendSystemMessage(Component.translatable("message.the_artifacts.cooldown", seconds).withStyle(data.type().chatColor), true);
			return;
		}
		switch (data.type()) {
			case GREEN -> GreenPowers.timeStop(player);
			case PINK -> PinkPowers.openCharmWindow(player, data);
			default -> {
			}
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive())
			return;
		if (player.tickCount % 5 == 0)
			CrystalEmbedding.scan(player);
		ArtifactType type = player.getData(ModContent.ARTIFACT).type();
		switch (type) {
			case GREEN -> GreenPowers.tick(player);
			case PINK -> PinkPowers.tick(player);
			default -> {
				return;
			}
		}
		if (player.tickCount % 4 == 0 && !player.isInvisible())
			glow(player, type);
	}

	/** The embedded crystal shines through the player's chest. */
	private static void glow(Player player, ArtifactType type) {
		ServerLevel level = (ServerLevel) player.level();
		double y = player.getY() + player.getBbHeight() * 0.62;
		level.sendParticles(new DustParticleOptions(type.color, 0.7F), player.getX(), y, player.getZ(), 1, 0.18, 0.12, 0.18, 0);
		if (player.getRandom().nextInt(3) == 0)
			level.sendParticles(type == ArtifactType.GREEN ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD, player.getX(), y, player.getZ(), 1, 0.3, 0.3, 0.3, 0.02);
	}
}
