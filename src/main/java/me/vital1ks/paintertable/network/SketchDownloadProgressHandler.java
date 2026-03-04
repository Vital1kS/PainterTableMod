package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.client.ClientSketchUi;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class SketchDownloadProgressHandler {
    private SketchDownloadProgressHandler() {
    }

    public static void handleSketchDownloadProgress(SketchDownloadProgressPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientSketchUi.handleDownloadProgress(payload));
    }
}
