package me.vital1ks.registry;

import me.vital1ks.PainterTable;
import me.vital1ks.block.PainterTableBlock;
import me.vital1ks.item.PainterTableBlockItem;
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
	public static final Identifier PAINTER_TABLE_ID = Identifier.fromNamespaceAndPath(PainterTable.MOD_ID, "painter_table");
	private static final ResourceKey<Block> PAINTER_TABLE_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, PAINTER_TABLE_ID);
	private static final ResourceKey<Item> PAINTER_TABLE_ITEM_KEY = ResourceKey.create(Registries.ITEM, PAINTER_TABLE_ID);

	public static final Block PAINTER_TABLE = Registry.register(
		BuiltInRegistries.BLOCK,
		PAINTER_TABLE_ID,
		new PainterTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE).setId(PAINTER_TABLE_BLOCK_KEY))
	);

	public static final Item PAINTER_TABLE_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		PAINTER_TABLE_ID,
		new PainterTableBlockItem(
			PAINTER_TABLE,
			new Item.Properties().setId(PAINTER_TABLE_ITEM_KEY).useBlockDescriptionPrefix(),
			Items.CRAFTING_TABLE
		)
	);

	private ModBlocks() {
	}

	public static void initialize() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(PAINTER_TABLE_ITEM));
	}
}
