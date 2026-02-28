package me.vital1ks.registry;

import me.vital1ks.MapArtTable;
import me.vital1ks.block.MapArtTableBlock;
import me.vital1ks.item.MapArtTableBlockItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
	public static final Identifier MAPART_TABLE_ID = Identifier.fromNamespaceAndPath(MapArtTable.MOD_ID, "mapart_table");
	private static final ResourceKey<Block> MAPART_TABLE_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, MAPART_TABLE_ID);
	private static final ResourceKey<Item> MAPART_TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, MAPART_TABLE_ID);

	public static final Block MAPART_TABLE = Registry.register(
		BuiltInRegistries.BLOCK,
		MAPART_TABLE_ID,
		new MapArtTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE).setId(MAPART_TABLE_BLOCK_KEY))
	);

	public static final Item MAPART_TABLE_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		MAPART_TABLE_ID,
		new MapArtTableBlockItem(
			MAPART_TABLE,
			new Item.Properties().setId(MAPART_TABLE_ITEM_KEY).useBlockDescriptionPrefix(),
			Items.CRAFTING_TABLE
		)
	);

	private ModBlocks() {
	}

	public static void initialize() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(MAPART_TABLE_ITEM));
	}
}
