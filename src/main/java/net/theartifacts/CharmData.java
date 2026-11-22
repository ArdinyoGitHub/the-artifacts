package net.theartifacts;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/** Mob attachment: the pink-artifact player this mob has sided with. */
public record CharmData(UUID owner) {
	public static final CharmData NONE = new CharmData(new UUID(0L, 0L));
	public static final MapCodec<CharmData> MAP_CODEC = UUIDUtil.CODEC.fieldOf("owner").xmap(CharmData::new, CharmData::owner);

	public boolean isCharmed() {
		return owner.getMostSignificantBits() != 0L || owner.getLeastSignificantBits() != 0L;
	}
}
