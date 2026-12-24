package dev.chaevsfe.createreiviewer.client;

import com.zurrtum.create.client.foundation.gui.render.BasinBlazeBurnerRenderer;
import com.zurrtum.create.client.foundation.gui.render.FanRenderer;
import com.zurrtum.create.client.foundation.gui.render.SandPaperRenderer;
import dev.chaevsfe.createreiviewer.client.render.PressDepotRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;

public final class PipRenderers {
    private PipRenderers() {
    }

    public static void register() {
        PictureInPictureRendererRegistry.register(context -> new BasinBlazeBurnerRenderer());
        PictureInPictureRendererRegistry.register(context -> new SandPaperRenderer());
        PictureInPictureRendererRegistry.register(context -> new PressDepotRenderer());
        PictureInPictureRendererRegistry.register(context -> new FanRenderer());
    }
}
