package me.vital1ks;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import me.vital1ks.block.entity.ModBlockEntities;
import me.vital1ks.image.MapArtImageService;
import me.vital1ks.registry.ModBlocks;
import net.fabricmc.api.ModInitializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PainterTable implements ModInitializer {
	public static final String MOD_ID = "paintertable";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		PolymerResourcePackUtils.markAsRequired();
		PolymerResourcePackUtils.addModAssets(MOD_ID);
		ModBlocks.initialize();
		ModBlockEntities.initialize();
		MapArtImageService.initialize();
		LOGGER.info("PainterTable initialized");
	}
}
