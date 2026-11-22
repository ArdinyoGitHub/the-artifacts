package net.theartifacts;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A player without an artifact who comes within reach of a crystal gets it stabbed into their chest. */
public final class CrystalEmbedding {
	private static final int REACH = 2;

	private CrystalEmbedding() {
	}

	static void scan(ServerPlayer player) {
		if (player.isSpectator() || !player.getData(ModContent.ARTIFACT).has(ArtifactType.NONE))
			return;
		BlockPos origin = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-REACH, -1, -REACH), origin.offset(REACH, 2, REACH))) {
			BlockState state = player.level().getBlockState(pos);
			if (state.getBlock() instanceof CrystalBlock crystal) {
				embed(player, pos.immutable(), state, crystal.getArtifact());
				return;
			}
		}
	}

	public static void embed(ServerPlayer player, BlockPos pos, BlockState state, ArtifactType type) {
		ServerLevel level = player.level();
		level.setBlock(pos, state.getValue(CrystalBlock.WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);

		Vec3 from = Vec3.atCenterOf(pos);
		Vec3 to = player.position().add(0, player.getBbHeight() * 0.65, 0);
		DustParticleOptions dust = new DustParticleOptions(type.color, 1.4F);
		for (int i = 0; i <= 16; i++) {
			Vec3 p = from.lerp(to, i / 16.0);
			level.sendParticles(dust, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0);
		}
		level.sendParticles(type == ArtifactType.GREEN ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.HEART, to.x, to.y, to.z, 20, 0.4, 0.5, 0.4, 0.2);
		level.sendParticles(ParticleTypes.END_ROD,to.x, to.y, to.z, 30, 0.2, 0.2, 0.2, 0.3);
		level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.2F, 0.7F);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.5F, type == ArtifactType.GREEN ? 0.8F : 1.4F);

		player.hurtServer(level, level.damageSources().magic(), 2.0F);
		player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, true));
		player.setData(ModContent.ARTIFACT, new ArtifactData(type, 0L));
		player.sendSystemMessage(Component.translatable("message.the_artifacts.embedded." + type.getSerializedName()).withStyle(type.chatColor), false);
		player.sendSystemMessage(Component.translatable("message.the_artifacts.hint." + type.getSerializedName()).withStyle(type.chatColor), false);
	}
}
