package net.theartifacts;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Green artifact: time stop, charged critical punch and electricity on contact. */
@EventBusSubscriber(modid = ModContent.MODID)
public final class GreenPowers {
	public static final int MAX_CHARGE = 40;
	private static final float CONTACT_DAMAGE = 3.0F;
	private static final float MELEE_BONUS = 3.0F;
	private static final int PUNCH_COOLDOWN = 10;

	/** Uses the player's own tick counter, which keeps running while time is stopped. */
	private static final Map<UUID, Integer> nextPunch = new HashMap<>();

	private GreenPowers() {
	}

	static void timeStop(ServerPlayer player) {
		if (TimeStop.start(player))
			player.sendSystemMessage(Component.translatable("message.the_artifacts.time_stop").withStyle(ArtifactType.GREEN.chatColor), true);
		else
			player.sendSystemMessage(Component.translatable("message.the_artifacts.time_already_stopped").withStyle(ArtifactType.GREEN.chatColor), true);
	}

	/** Every half second, anything alive touching the player gets shocked. */
	static void tick(ServerPlayer player) {
		if (player.tickCount % 10 != 0 || TimeStop.isHeld(player))
			return;
		ServerLevel level = player.level();
		AABB touch = player.getBoundingBox().inflate(0.35);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, touch, e -> e != player && e.isAlive() && !(e instanceof Player) && !isOwnedBy(e, player))) {
			shock(level, player, target, CONTACT_DAMAGE);
		}
	}

	private static boolean isOwnedBy(Entity entity, Player player) {
		return entity instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerReference() == null ? null : ownable.getOwnerReference().getUUID());
	}

	private static DamageSource electricity(ServerLevel level, Entity cause) {
		return level.damageSources().source(DamageTypes.LIGHTNING_BOLT, cause);
	}

	static void shock(ServerLevel level, Entity cause, LivingEntity target, float damage) {
		target.hurtServer(level, electricity(level, cause), damage);
		Vec3 c = target.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, target.getBbWidth() * 0.5, target.getBbHeight() * 0.4, target.getBbWidth() * 0.5, 0.25);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35F, 1.9F + level.getRandom().nextFloat() * 0.2F);
	}

	/**
	 * Punch with an empty hand after charging. Damage, knockback and the chance of a critical hit grow with the charge;
	 * a critical deals double damage and a full-charge critical also arcs to nearby enemies.
	 */
	public static void chargedPunch(ServerPlayer player, int chargeTicks) {
		if (!player.getData(ModContent.ARTIFACT).has(ArtifactType.GREEN) || TimeStop.isHeld(player) || !player.getMainHandItem().isEmpty() || !player.isAlive())
			return;
		int now = player.tickCount;
		if (now < nextPunch.getOrDefault(player.getUUID(), 0))
			return;
		nextPunch.put(player.getUUID(), now + PUNCH_COOLDOWN);
		player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);

		float charge = Mth.clamp(chargeTicks, 0, MAX_CHARGE) / (float) MAX_CHARGE;
		double range = player.entityInteractionRange() + 0.5;
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(range));
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0),
				e -> e instanceof LivingEntity && e.isPickable() && !e.isSpectator(), range * range);
		if (hit == null || !(hit.getEntity() instanceof LivingEntity target))
			return;

		ServerLevel level = player.level();
		boolean crit = level.getRandom().nextFloat() < 0.15F + 0.6F * charge;
		float damage = 2.0F + 10.0F * charge;
		if (crit)
			damage *= 2.0F;
		DamageSource source = level.damageSources().playerAttack(player);
		target.hurtServer(level, source, damage);
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		target.knockback(0.4 + 1.6 * charge + (crit ? 0.8 : 0.0), Mth.sin(yaw), -Mth.cos(yaw), source, damage);
		player.causeFoodExhaustion(0.3F + charge);

		Vec3 c = target.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 10 + (int) (30 * charge), 0.4, 0.4, 0.4, 0.4);
		if (crit) {
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 25, 0.5, 0.5, 0.5, 0.5);
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 15, 0.5, 0.5, 0.5, 0.4);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.8F);
			player.sendSystemMessage(Component.translatable("message.the_artifacts.critical", Math.round(damage)).withStyle(ArtifactType.GREEN.chatColor), true);
			if (charge >= 1.0F) {
				level.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.6F);
				for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4.0),
						e -> e != player && e != target && e.isAlive() && !(e instanceof Player) && !isOwnedBy(e, player))) {
					shock(level, player, near, 6.0F);
				}
			}
		} else {
			level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.2F - 0.4F * charge);
		}
	}

	@SubscribeEvent
	public static void onIncomingDamage(LivingIncomingDamageEvent event) {
		if (!(event.getEntity().level() instanceof ServerLevel level))
			return;
		DamageSource source = event.getSource();
		// The green player's melee hits carry extra current.
		if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof Player attacker && attacker.getData(ModContent.ARTIFACT).has(ArtifactType.GREEN)) {
			event.setAmount(event.getAmount() + MELEE_BONUS);
			Vec3 c = event.getEntity().getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.3);
		}
		// Anything that hits the green player in melee gets shocked back.
		if (event.getEntity() instanceof Player victim && victim.getData(ModContent.ARTIFACT).has(ArtifactType.GREEN)
				&& source.getDirectEntity() instanceof LivingEntity attacker && attacker != victim && !source.is(DamageTypes.LIGHTNING_BOLT)
				&& attacker.distanceToSqr(victim) < 16.0) {
			shock(level, victim, attacker, CONTACT_DAMAGE);
		}
	}
}
