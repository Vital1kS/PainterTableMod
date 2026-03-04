package me.vital1ks.paintertable.client;

import me.vital1ks.paintertable.client.gui.SketchUrlInputScreen;
import me.vital1ks.paintertable.network.SketchDownloadProgressPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

public final class ClientSketchUi {
    private ClientSketchUi() {
    }

    public static void open(InteractionHand hand) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        minecraft.setScreen(new SketchUrlInputScreen(hand));
    }

    public static void handleDownloadProgress(SketchDownloadProgressPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        if (minecraft.screen instanceof SketchUrlInputScreen screen) {
            screen.handleDownloadProgress(payload);
        }
    }
}
