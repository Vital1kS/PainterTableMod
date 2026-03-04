package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.menu.PainterTableMenu;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class SketchSelectionPayloadHandler {
    private SketchSelectionPayloadHandler() {
    }

    public static void handleUpdateSketchSelection(UpdateSketchSelectionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null) {
                return;
            }
            if (!(player.containerMenu instanceof PainterTableMenu menu)) {
                return;
            }
            if (menu.containerId != payload.containerId()) {
                return;
            }
            menu.applySketchSelectionCsv(payload.selectionCsv());
        });
    }
}
