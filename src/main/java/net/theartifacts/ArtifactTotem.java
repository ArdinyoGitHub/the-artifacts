package net.theartifacts;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DeathProtection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Both artifacts work like a Totem of Undying: a lethal hit leaves the player on half a heart, clears all effects and
 * grants Regeneration II, Absorption II and Fire Resistance, with the vanilla totem animation. It uses vanilla's own
 * {@link DeathProtection#TOTEM_OF_UNDYING} effects. Like the item, it is used up: the crystal shatters and the
 * artifact's powers are lost (a new crystal can be embedded afterwards).
 */
@EventBusSubscriber(modid = ModContent.MODID)
public final class ArtifactTotem {
	private ArtifactTotem() {
	}

	@SubscribeEvent
	public static void onDeath(LivingDeathEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))
			return;
		ArtifactData data = player.getData(ModContent.ARTIFACT);
		if (data.has(ArtifactType.NONE))
			return;
		ServerLevel level = player.level();

		event.setCanceled(true);
		// End a running time stop first, so its cooldown is not written onto the next artifact.
		if (TimeStop.isUser(player))
			TimeStop.stop(level.getServer());
		player.setData(ModContent.ARTIFACT, ArtifactData.NONE);

		ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
		CriteriaTriggers.USED_TOTEM.trigger(player, totem);
		player.setHealth(1.0F);
		DeathProtection.TOTEM_OF_UNDYING.applyEffects(totem, player);
		level.broadcastEntityEvent(player, (byte) 35);

		double y = player.getY() + player.getBbHeight() * 0.62;
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.4, 0.6, 0.4, 0.4);
		level.sendParticles(new DustParticleOptions(data.type().color, 1.6F), player.getX(), y, player.getZ(), 40, 0.4, 0.4, 0.4, 0.2);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 2.0F, 0.7F);
		player.sendSystemMessage(Component.translatable("message.the_artifacts.totem").withStyle(data.type().chatColor), true);
	}
}
