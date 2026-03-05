package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.menu.SketchBookMenu;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class SketchBookPayloadHandler {
    private SketchBookPayloadHandler() {
    }

    public static void handleRenameSketchBook(RenameSketchBookPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null) {
                return;
            }
            if (!(player.containerMenu instanceof SketchBookMenu menu)) {
                return;
            }
            if (menu.containerId != payload.containerId()) {
                return;
            }
            menu.renameBook(payload.title());
        });
    }

    public static void handleRenameSketchInBook(RenameSketchInBookPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null) {
                return;
            }
            if (!(player.containerMenu instanceof SketchBookMenu menu)) {
                return;
            }
            if (menu.containerId != payload.containerId()) {
                return;
            }
            menu.renameCurrentSketch(payload.title());
        });
    }
}
