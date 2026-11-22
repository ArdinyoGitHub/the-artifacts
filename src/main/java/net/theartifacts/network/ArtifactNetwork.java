package net.theartifacts.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.theartifacts.GreenPowers;
import net.theartifacts.ModContent;
import net.theartifacts.ArtifactPowers;
import net.theartifacts.client.ClientTimeStop;

@EventBusSubscriber(modid = ModContent.MODID)
public final class ArtifactNetwork {
	private ArtifactNetwork() {
	}

	/** Client → server: the main power key (V) was pressed. */
	public record AbilityPayload() implements CustomPacketPayload {
		public static final AbilityPayload INSTANCE = new AbilityPayload();
		public static final Type<AbilityPayload> TYPE = new Type<>(ModContent.id("ability"));
		public static final StreamCodec<ByteBuf, AbilityPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<AbilityPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: the charged punch key was released after {@code chargeTicks} ticks. */
	public record PunchPayload(int chargeTicks) implements CustomPacketPayload {
		public static final Type<PunchPayload> TYPE = new Type<>(ModContent.id("punch"));
		public static final StreamCodec<ByteBuf, PunchPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(PunchPayload::new, PunchPayload::chargeTicks);

		@Override
		public Type<PunchPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: a time stop started ({@code ticks} > 0) or ended ({@code ticks} == 0). */
	public record TimeStopPayload(int userId, int ticks) implements CustomPacketPayload {
		public static final Type<TimeStopPayload> TYPE = new Type<>(ModContent.id("time_stop"));
		public static final StreamCodec<ByteBuf, TimeStopPayload> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, TimeStopPayload::userId,
				ByteBufCodecs.VAR_INT, TimeStopPayload::ticks,
				TimeStopPayload::new);

		@Override
		public Type<TimeStopPayload> type() {
			return TYPE;
		}
	}

	@SubscribeEvent
	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar("1")
				.playToServer(AbilityPayload.TYPE, AbilityPayload.STREAM_CODEC, (payload, ctx) -> ArtifactPowers.useAbility((ServerPlayer) ctx.player()))
				.playToServer(PunchPayload.TYPE, PunchPayload.STREAM_CODEC, (payload, ctx) -> GreenPowers.chargedPunch((ServerPlayer) ctx.player(), payload.chargeTicks()))
				.playToClient(TimeStopPayload.TYPE, TimeStopPayload.STREAM_CODEC, (payload, ctx) -> ClientTimeStop.handle(payload));
	}
}
