package me.vital1ks.paintertable.registry;

import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.menu.PainterTableMenu;
import me.vital1ks.paintertable.menu.SketchBookMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, PainterTable.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<PainterTableMenu>> PAINTER_TABLE = MENUS.register(
        "painter_table",
        () -> IMenuTypeExtension.create(PainterTableMenu::new)
    );

    public static final DeferredHolder<MenuType<?>, MenuType<SketchBookMenu>> SKETCH_BOOK = MENUS.register(
        "sketch_book",
        () -> IMenuTypeExtension.create(SketchBookMenu::new)
    );

    private ModMenus() {
    }
}
