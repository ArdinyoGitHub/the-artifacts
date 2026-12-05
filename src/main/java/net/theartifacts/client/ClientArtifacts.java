package net.theartifacts.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.theartifacts.ArtifactData;
import net.theartifacts.ArtifactType;
import net.theartifacts.GreenPowers;
import net.theartifacts.ModContent;
import net.theartifacts.network.ArtifactNetwork.AbilityPayload;
import net.theartifacts.network.ArtifactNetwork.PunchPayload;

/** Key bindings, the charged punch and the artifact HUD. */
@EventBusSubscriber(modid = ModContent.MODID, value = Dist.CLIENT)
public final class ClientArtifacts {
	private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(ModContent.id("main"));
	public static final KeyMapping ABILITY = new KeyMapping("key.the_artifacts.ability", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORY);
	public static final KeyMapping PUNCH = new KeyMapping("key.the_artifacts.punch", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY);

	private static int charge;

	private ClientArtifacts() {
	}

	@SubscribeEvent
	public static void registerKeys(RegisterKeyMappingsEvent event) {
		event.registerCategory(CATEGORY);
		event.register(ABILITY);
		event.register(PUNCH);
	}

	@SubscribeEvent
	public static void registerHud(RegisterGuiLayersEvent event) {
		event.registerAboveAll(ModContent.id("hud"), ClientArtifacts::renderHud);
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null) {
			charge = 0;
			return;
		}
		ArtifactType type = player.getData(ModContent.ARTIFACT).type();
		while (ABILITY.consumeClick()) {
			if (type != ArtifactType.NONE && !ClientTimeStop.isHeld())
				ClientPacketDistributor.sendToServer(AbilityPayload.INSTANCE);
		}

		boolean canCharge = type == ArtifactType.GREEN && !ClientTimeStop.isHeld() && player.getMainHandItem().isEmpty() && mc.gui.screen() == null;
		if (canCharge && PUNCH.isDown()) {
			if (charge < GreenPowers.MAX_CHARGE)
				charge++;
			if (player.tickCount % 2 == 0) {
				Vec3 hand = player.getEyePosition().add(player.getViewVector(1.0F).scale(0.6)).add(0, -0.35, 0);
				float spread = 0.1F + 0.25F * charge / GreenPowers.MAX_CHARGE;
				player.level().addParticle(ParticleTypes.ELECTRIC_SPARK, hand.x + (player.getRandom().nextFloat() - 0.5F) * spread,
						hand.y + (player.getRandom().nextFloat() - 0.5F) * spread, hand.z + (player.getRandom().nextFloat() - 0.5F) * spread, 0, 0, 0);
			}
		} else if (charge > 0) {
			if (canCharge) {
				ClientPacketDistributor.sendToServer(new PunchPayload(charge));
				player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			}
			charge = 0;
		}
	}

	private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.gui.hud.isHidden())
			return;
		Font font = mc.font;

		if (ClientTimeStop.isActive()) {
			Component text = Component.translatable("hud.the_artifacts.time_stopped", String.format("%.1f", ClientTimeStop.ticksLeft() / 20.0F));
			graphics.text(font, text, (graphics.guiWidth() - font.width(text)) / 2, 12, 0xFF000000 | ArtifactType.GREEN.color, true);
		}

		ArtifactData data = player.getData(ModContent.ARTIFACT);
		if (data.has(ArtifactType.NONE))
			return;
		int x = 6;
		int y = graphics.guiHeight() - 30;
		int color = 0xFF000000 | data.type().color;
		ItemStack icon = new ItemStack(data.has(ArtifactType.GREEN) ? ModContent.GREEN_CRYSTAL_ITEM : ModContent.PINK_CRYSTAL_ITEM);
		graphics.fakeItem(icon, x, y);
		long now = player.level().getGameTime();
		long left = data.readyAt() - now;
		Component status;
		if (data.isActive(now))
			status = Component.translatable("hud.the_artifacts.charm_window", String.format("%.1f", (data.activeUntil() - now) / 20.0F));
		else if (left > 0)
			status = Component.translatable("hud.the_artifacts.cooldown", (int) Math.ceil(left / 20.0));
		else
			status = Component.translatable("hud.the_artifacts.ready", ABILITY.getTranslatedKeyMessage());
		graphics.text(font, Component.translatable("artifact.the_artifacts." + data.type().getSerializedName()), x + 20, y, color, true);
		graphics.text(font, status, x + 20, y + 10, data.isActive(now) ? color : left > 0 ? 0xFFAAAAAA : 0xFFFFFFFF, true);

		if (charge > 0) {
			int w = 80;
			int bx = (graphics.guiWidth() - w) / 2;
			int by = graphics.guiHeight() / 2 + 14;
			int filled = w * charge / GreenPowers.MAX_CHARGE;
			graphics.fill(bx - 1, by - 1, bx + w + 1, by + 4, 0xAA000000);
			graphics.fill(bx, by, bx + filled, by + 3, charge >= GreenPowers.MAX_CHARGE ? 0xFFFFFFFF : color);
		}
	}
}
