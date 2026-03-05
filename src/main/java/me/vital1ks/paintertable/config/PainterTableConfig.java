package me.vital1ks.paintertable.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class PainterTableConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_PICTURE_SIZE = BUILDER
        .comment("Maximum map-art width/height (in maps).")
        .defineInRange("maxPictureSize", 16, 1, 256);

    public static final ModConfigSpec.IntValue MAX_SKETCH_BOOK_PAGES = BUILDER
        .comment("Maximum number of pages in a sketch book.")
        .defineInRange("maxSketchBookPages", 64, 1, 256);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private PainterTableConfig() {
    }

    public static int getMaxPictureSize() {
        return Math.max(1, MAX_PICTURE_SIZE.get());
    }

    public static int getMaxSketchBookPages() {
        return Math.max(1, MAX_SKETCH_BOOK_PAGES.get());
    }
}
