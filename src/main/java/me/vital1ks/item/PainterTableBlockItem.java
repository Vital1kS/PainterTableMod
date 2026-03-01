package me.vital1ks.item;

import eu.pb4.polymer.core.api.item.PolymerBlockItem;
import eu.pb4.polymer.core.api.utils.PolymerClientDecoded;
import eu.pb4.polymer.core.api.utils.PolymerKeepModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class PainterTableBlockItem extends PolymerBlockItem implements PolymerKeepModel, PolymerClientDecoded {
	public PainterTableBlockItem(Block block, Item.Properties settings, Item polymerItem) {
		super(block, settings, polymerItem, true);
	}
}
