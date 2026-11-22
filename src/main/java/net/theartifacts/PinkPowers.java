package net.theartifacts;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Pink artifact: win creatures over to your side, and super regeneration. */
@EventBusSubscriber(modid = ModContent.MODID)
public final class PinkPowers {
	/** How long the charm window stays open after pressing the power key. */
	public static final int CHARM_WINDOW = 100;
	/** Cooldown counted from the end of the window. */
	public static final int CHARM_COOLDOWN = 300;

	private PinkPowers() {
	}

	/** Heals fast, faster when badly hurt, and cleanses poison and wither. Nearby allies heal too. */
	static void tick(ServerPlayer player) {
		if (player.tickCount % 2 == 0 && player.getData(ModContent.ARTIFACT).isActive(player.level().getGameTime()))
			player.level().sendParticles(new DustParticleOptions(ArtifactType.PINK.color, 1.2F), player.getX(), player.getY() + 1.0, player.getZ(), 3, 0.5, 0.6, 0.5, 0);
		if (player.tickCount % 10 == 0 && player.getHealth() < player.getMaxHealth())
			player.heal(player.getHealth() < player.getMaxHealth() * 0.3F ? 2.0F : 1.0F);
		if (player.tickCount % 40 == 0) {
			player.removeEffect(MobEffects.POISON);
			player.removeEffect(MobEffects.WITHER);
			ServerLevel level = player.level();
			DustParticleOptions pink = new DustParticleOptions(ArtifactType.PINK.color, 1.0F);
			for (Mob ally : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), m -> isAllyOf(m, player.getUUID()))) {
				if (ally.distanceToSqr(player) < 256.0 && ally.getHealth() < ally.getMaxHealth())
					ally.heal(2.0F);
				level.sendParticles(pink, ally.getX(), ally.getY() + ally.getBbHeight() + 0.3, ally.getZ(), 3, 0.2, 0.1, 0.2, 0);
			}
		}
	}

	/** Opens the charm window: for a few seconds, every creature the player punches switches sides. */
	static void openCharmWindow(ServerPlayer player, ArtifactData data) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		player.setData(ModContent.ARTIFACT, data.withWindow(now + CHARM_WINDOW + CHARM_COOLDOWN, now + CHARM_WINDOW));
		level.sendParticles(new DustParticleOptions(ArtifactType.PINK.color, 1.5F), player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.6, 0.8, 0.6, 0);
		level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2, player.getZ(), 6, 0.5, 0.5, 0.5, 0.1);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.8F);
		player.sendSystemMessage(Component.translatable("message.the_artifacts.charm_window", CHARM_WINDOW / 20).withStyle(ArtifactType.PINK.chatColor), true);
	}

	private static void charm(ServerPlayer player, Mob mob) {
		ServerLevel level = player.level();
		if (mob.is(Tags.EntityTypes.BOSSES)) {
			player.sendSystemMessage(Component.translatable("message.the_artifacts.charm_resisted", mob.getDisplayName()).withStyle(ArtifactType.PINK.chatColor), true);
			return;
		}
		mob.setData(ModContent.CHARM, new CharmData(player.getUUID()));
		mob.setPersistenceRequired();
		mob.setTarget(null);
		mob.setLastHurtByMob(null);
		// Tameable creatures (wolves, cats, parrots, horses, llamas...) become real pets of the player.
		if (mob instanceof TamableAnimal tamable)
			tamable.tame(player);
		else if (mob instanceof AbstractHorse horse)
			horse.tameWithName(player);
		CharmGoals.addTo(mob);

		Vec3 c = mob.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.HEART, c.x, c.y + 0.4, c.z, 10, 0.4, 0.4, 0.4, 0.1);
		level.sendParticles(new DustParticleOptions(ArtifactType.PINK.color, 1.5F), c.x, c.y, c.z, 30, 0.5, 0.6, 0.5, 0);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 1.2F);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.sendSystemMessage(Component.translatable("message.the_artifacts.charmed", mob.getDisplayName()).withStyle(ArtifactType.PINK.chatColor), true);
	}

	public static @Nullable UUID ownerOf(Entity entity) {
		return entity.getExistingData(ModContent.CHARM).filter(CharmData::isCharmed).map(CharmData::owner).orElse(null);
	}

	public static boolean isAllyOf(Entity entity, UUID owner) {
		return owner.equals(ownerOf(entity));
	}

	/** True if {@code target} is the owner of {@code mob} or one of the owner's other allies. */
	static boolean isFriendly(Entity mob, @Nullable Entity target) {
		UUID owner = ownerOf(mob);
		return owner != null && target != null && (owner.equals(target.getUUID()) || isAllyOf(target, owner));
	}

	/** Goals are not saved with the mob, so re-add them whenever a charmed mob is loaded. */
	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && ownerOf(mob) != null)
			CharmGoals.addTo(mob);
	}

	@SubscribeEvent
	public static void onChangeTarget(LivingChangeTargetEvent event) {
		if (isFriendly(event.getEntity(), event.getNewAboutToBeSetTarget()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onIncomingDamage(LivingIncomingDamageEvent event) {
		LivingEntity victim = event.getEntity();
		Entity attacker = event.getSource().getEntity();
		// Allies never hurt their owner or each other (stray arrows, explosions...).
		if (attacker != null && attacker != victim && isFriendly(attacker, victim)) {
			event.setCanceled(true);
			return;
		}
		// A punch during the charm window wins the creature over instead of hurting it.
		if (event.getSource().is(DamageTypes.PLAYER_ATTACK) && event.getSource().getDirectEntity() instanceof ServerPlayer player && victim instanceof Mob mob) {
			ArtifactData data = player.getData(ModContent.ARTIFACT);
			if (data.has(ArtifactType.PINK) && data.isActive(player.level().getGameTime())) {
				event.setCanceled(true);
				if (!isAllyOf(mob, player.getUUID()))
					charm(player, mob);
			}
		}
	}

	static @Nullable Player owner(Mob mob) {
		UUID owner = ownerOf(mob);
		return owner == null ? null : mob.level().getPlayerByUUID(owner);
	}
}
