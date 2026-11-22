package net.theartifacts;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** AI added to charmed mobs: follow the owner and fight whoever the owner fights. */
final class CharmGoals {
	private CharmGoals() {
	}

	static void addTo(Mob mob) {
		// Pets already have vanilla follow/sit/defend behaviour, which these goals would fight with.
		if (mob instanceof TamableAnimal || mob instanceof AbstractHorse)
			return;
		boolean present = mob.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof FollowOwner);
		if (present)
			return;
		mob.goalSelector.addGoal(2, new FollowOwner(mob));
		mob.targetSelector.addGoal(0, new DefendOwner(mob));
	}

	static final class FollowOwner extends Goal {
		private final Mob mob;
		private @Nullable Player owner;
		private int recalc;

		FollowOwner(Mob mob) {
			this.mob = mob;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			owner = PinkPowers.owner(mob);
			return owner != null && !owner.isSpectator() && mob.getTarget() == null && mob.distanceToSqr(owner) > 64.0;
		}

		@Override
		public boolean canContinueToUse() {
			return owner != null && owner.isAlive() && mob.getTarget() == null && mob.distanceToSqr(owner) > 9.0;
		}

		@Override
		public void start() {
			recalc = 0;
		}

		@Override
		public void stop() {
			owner = null;
			mob.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (owner == null)
				return;
			mob.getLookControl().setLookAt(owner, 10.0F, mob.getMaxHeadXRot());
			if (--recalc > 0)
				return;
			recalc = 10;
			if (mob.distanceToSqr(owner) > 576.0 && owner.onGround())
				mob.teleportTo(owner.getX(), owner.getY(), owner.getZ());
			else
				mob.getNavigation().moveTo(owner, 1.25);
		}
	}

	static final class DefendOwner extends TargetGoal {
		private @Nullable LivingEntity candidate;
		private int lastHurtBy;
		private int lastHurt;

		DefendOwner(Mob mob) {
			super(mob, false);
			setFlags(EnumSet.of(Flag.TARGET));
		}

		@Override
		public boolean canUse() {
			Player owner = PinkPowers.owner(mob);
			if (owner == null)
				return false;
			candidate = null;
			if (owner.getLastHurtByMobTimestamp() != lastHurtBy && valid(owner.getLastHurtByMob())) {
				candidate = owner.getLastHurtByMob();
				lastHurtBy = owner.getLastHurtByMobTimestamp();
			} else if (owner.getLastHurtMobTimestamp() != lastHurt && valid(owner.getLastHurtMob())) {
				candidate = owner.getLastHurtMob();
				lastHurt = owner.getLastHurtMobTimestamp();
			}
			return candidate != null;
		}

		private boolean valid(@Nullable LivingEntity target) {
			return target != null && target.isAlive() && target != mob && !PinkPowers.isFriendly(mob, target);
		}

		@Override
		public void start() {
			mob.setTarget(candidate);
			super.start();
		}
	}
}
