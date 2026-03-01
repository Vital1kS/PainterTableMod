package me.vital1ks.block.entity;

import me.vital1ks.PainterTable;
import me.vital1ks.registry.ModBlocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static final BlockEntityType<PainterTableBlockEntity> PAINTER_TABLE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		Identifier.fromNamespaceAndPath(PainterTable.MOD_ID, "painter_table"),
		FabricBlockEntityTypeBuilder.create(PainterTableBlockEntity::new, ModBlocks.PAINTER_TABLE).build()
	);

	private ModBlockEntities() {
	}

	public static void initialize() {
	}
}
