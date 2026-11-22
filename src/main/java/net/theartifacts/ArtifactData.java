package net.theartifacts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Player attachment: the embedded crystal and when its active power is ready again (level game time).
 * Game time does not advance while time is stopped, so cooldowns pause during a time stop.
 * {@code activeUntil} is the end of a timed power window (the pink artifact's charm window).
 */
public record ArtifactData(ArtifactType type, long readyAt, long activeUntil) {
	public static final ArtifactData NONE = new ArtifactData(ArtifactType.NONE, 0L, 0L);

	public static final MapCodec<ArtifactData> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ArtifactType.CODEC.fieldOf("type").forGetter(ArtifactData::type),
			Codec.LONG.optionalFieldOf("ready_at", 0L).forGetter(ArtifactData::readyAt),
			Codec.LONG.optionalFieldOf("active_until", 0L).forGetter(ArtifactData::activeUntil)
	).apply(i, ArtifactData::new));

	public static final StreamCodec<ByteBuf, ArtifactData> STREAM_CODEC = StreamCodec.composite(
			ArtifactType.STREAM_CODEC, ArtifactData::type,
			ByteBufCodecs.VAR_LONG, ArtifactData::readyAt,
			ByteBufCodecs.VAR_LONG, ArtifactData::activeUntil,
			ArtifactData::new);

	/** A fresh artifact with its power ready. */
	public ArtifactData(ArtifactType type, long readyAt) {
		this(type, readyAt, 0L);
	}

	public boolean has(ArtifactType t) {
		return type == t;
	}

	public ArtifactData withReadyAt(long time) {
		return new ArtifactData(type, time, activeUntil);
	}

	public ArtifactData withWindow(long readyAt, long activeUntil) {
		return new ArtifactData(type, readyAt, activeUntil);
	}

	public boolean isActive(long gameTime) {
		return gameTime < activeUntil;
	}
}
