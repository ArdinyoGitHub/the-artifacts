package net.theartifacts;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Hand-written registrations, kept outside the MCreator package so "Regenerate code" never touches them.
 * Uses RegisterEvent directly, so the MCreator main class needs no changes.
 */
@EventBusSubscriber(modid = ModContent.MODID)
public final class ModContent {
	public static final String MODID = "the_artifacts";

	public static final AttachmentType<ArtifactData> ARTIFACT = AttachmentType.builder(() -> ArtifactData.NONE)
			.serialize(ArtifactData.MAP_CODEC)
			.sync(ArtifactData.STREAM_CODEC)
			.copyOnDeath()
			.build();
	public static final AttachmentType<CharmData> CHARM = AttachmentType.builder(() -> CharmData.NONE)
			.serialize(CharmData.MAP_CODEC)
			.build();

	public static CrystalBlock GREEN_CRYSTAL;
	public static CrystalBlock PINK_CRYSTAL;
	public static Item GREEN_CRYSTAL_ITEM;
	public static Item PINK_CRYSTAL_ITEM;

	private ModContent() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MODID, path);
	}

	public static CrystalBlock crystalFor(ArtifactType type) {
		return type == ArtifactType.PINK ? PINK_CRYSTAL : GREEN_CRYSTAL;
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, helper -> {
			helper.register(id("artifact"), ARTIFACT);
			helper.register(id("charm"), CHARM);
		});
		event.register(Registries.BLOCK, helper -> {
			GREEN_CRYSTAL = crystal("green_crystal", ArtifactType.GREEN, MapColor.EMERALD);
			PINK_CRYSTAL = crystal("pink_crystal", ArtifactType.PINK, MapColor.COLOR_PINK);
			helper.register(id("green_crystal"), GREEN_CRYSTAL);
			helper.register(id("pink_crystal"), PINK_CRYSTAL);
		});
		event.register(Registries.ITEM, helper -> {
			GREEN_CRYSTAL_ITEM = blockItem("green_crystal", GREEN_CRYSTAL);
			PINK_CRYSTAL_ITEM = blockItem("pink_crystal", PINK_CRYSTAL);
			helper.register(id("green_crystal"), GREEN_CRYSTAL_ITEM);
			helper.register(id("pink_crystal"), PINK_CRYSTAL_ITEM);
		});
		event.register(Registries.CREATIVE_MODE_TAB, helper -> helper.register(id("artifacts"), CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.the_artifacts"))
				.icon(() -> new ItemStack(GREEN_CRYSTAL_ITEM))
				.displayItems((params, output) -> {
					output.accept(GREEN_CRYSTAL_ITEM);
					output.accept(PINK_CRYSTAL_ITEM);
				})
				.build()));
	}

	private static CrystalBlock crystal(String name, ArtifactType type, MapColor color) {
		return new CrystalBlock(type, BlockBehaviour.Properties.of()
				.setId(ResourceKey.create(Registries.BLOCK, id(name)))
				.mapColor(color)
				.forceSolidOn()
				.noOcclusion()
				.sound(SoundType.AMETHYST_CLUSTER)
				.strength(3.0F, 1200.0F)
				.lightLevel(state -> 12)
				.emissiveRendering((state, level, pos) -> true)
				.pushReaction(PushReaction.BLOCK));
	}

	private static Item blockItem(String name, CrystalBlock block) {
		return new BlockItem(block, new Item.Properties()
				.setId(ResourceKey.create(Registries.ITEM, id(name)))
				.useBlockDescriptionPrefix()
				.rarity(Rarity.EPIC)
				.fireResistant());
	}
}
