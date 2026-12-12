package dev.ftb.mods.ftbchunks.client.minimap.components;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.ResourceLocation;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.client.ClientTaskQueue;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.ChunkUpdateTask;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.util.StringUtils;

public class DebugComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("debug");

    public DebugComponent() {
        super();
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        List<Component> components = new ArrayList<>();

        long memory = MapManager.getInstance()
            .map(MapManager::estimateMemoryUsage)
            .orElse(0L);
        XZ chunkXZ = XZ.of(
            context.mapChunksPos()
                .x(),
            context.mapChunksPos()
                .z());

        addLine(components, "TaskQ", ClientTaskQueue.queueSize());
        addLine(components, "Chunk", "[" + chunkXZ.x() + ", " + chunkXZ.z() + "]");
        addLine(components, "Mem", "~" + StringUtils.formatDouble00(memory / 1024D / 1024D) + " MB");
        addLine(
            components,
            "Updates",
            FTBChunksClient.INSTANCE.getRerenderTracker()
                .getRerenderCount());
        if (ChunkUpdateTask.getDebugLastTime() > 0L) {
            addLine(components, "Last", String.format("%,d ns", ChunkUpdateTask.getDebugLastTime()));
        }

        int y = 0;
        for (Component component : components) {
            drawCenteredText(Font.get(), graphics, component, y);
            y += font.lineHeight + 1;
        }
    }

    private void addLine(List<Component> components, String title, Object text) {
        components.add(
            Component.literal(title)
                .append(": ")
                .append(text.toString())
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public int height(MinimapComponentContext context) {
        return computeLineHeight(context.minecraft(), ChunkUpdateTask.getDebugLastTime() > 0L ? 5 : 4);
    }
}
