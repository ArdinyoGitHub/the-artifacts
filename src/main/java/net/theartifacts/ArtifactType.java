package net.theartifacts;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Which crystal is embedded in a player. A player can carry at most one. */
public enum ArtifactType implements StringRepresentable {
	NONE("none", 0xFFFFFF, ChatFormatting.GRAY),
	GREEN("green", 0x3DFF6E, ChatFormatting.GREEN),
	PINK("pink", 0xFF6FD2, ChatFormatting.LIGHT_PURPLE);

	public static final Codec<ArtifactType> CODEC = StringRepresentable.fromEnum(ArtifactType::values);
	public static final StreamCodec<ByteBuf, ArtifactType> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], ArtifactType::ordinal);

	private final String name;
	/** RGB colour used for particles and the HUD. */
	public final int color;
	public final ChatFormatting chatColor;

	ArtifactType(String name, int color, ChatFormatting chatColor) {
		this.name = name;
		this.color = color;
		this.chatColor = chatColor;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
