package net.theartifacts;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

/** {@code /artifact set <none|green|pink> [players]} for testing and admins. */
@EventBusSubscriber(modid = ModContent.MODID)
public final class ArtifactCommand {
	private ArtifactCommand() {
	}

	@SubscribeEvent
	public static void register(RegisterCommandsEvent event) {
		LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set");
		for (ArtifactType type : ArtifactType.values()) {
			set.then(Commands.literal(type.getSerializedName())
					.executes(ctx -> apply(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException()), type))
					.then(Commands.argument("targets", EntityArgument.players())
							.executes(ctx -> apply(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), type))));
		}
		event.getDispatcher().register(Commands.literal("artifact").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(set));
	}

	private static int apply(CommandSourceStack source, Collection<ServerPlayer> players, ArtifactType type) throws CommandSyntaxException {
		for (ServerPlayer player : players)
			player.setData(ModContent.ARTIFACT, new ArtifactData(type, 0L));
		source.sendSuccess(() -> Component.translatable("commands.the_artifacts.set", players.size(), Component.translatable("artifact.the_artifacts." + type.getSerializedName())), true);
		return players.size();
	}
}
