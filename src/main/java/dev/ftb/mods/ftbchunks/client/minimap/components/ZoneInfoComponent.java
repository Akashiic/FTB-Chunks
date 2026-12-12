package dev.ftb.mods.ftbchunks.client.minimap.components;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.api.client.minimap.TranslatedOption;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.util.Util;
import dev.ftb.mods.ftblibrary.modern.world.level.ChunkPos;
import dev.ftb.mods.ftblibrary.util.NameMap;
import dev.ftb.mods.ftbteams.api.Team;

public class ZoneInfoComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("zone");
    public static final Component WILDERNESS = Component.translatable("wilderness")
        .withStyle(
            s -> s.withColor(ChatFormatting.DARK_GREEN)
                .withItalic(true));

    @Nullable
    private Team team;
    private boolean shouldRender;
    private long lastCheck = 0L;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        String setting = context.getSetting(this);

        if (team != null) {
            drawCenteredText(Font.get(), graphics, team.getColoredName(), 0);
        } else if (setting.equals(ShowWilderness.SHOW_WILDERNESS.name())) {
            drawCenteredText(Font.get(), graphics, WILDERNESS, 0);
        }
    }

    @Override
    public boolean shouldRender(MinimapComponentContext context) {
        // we don't want to be checking the chunk ownership every frame... every 500ms should be good enough
        long now = Util.getEpochMillis();
        if (now - lastCheck > 500L) {
            lastCheck = now;
            team = context.mapDimension()
                .getOwningTeam(
                    new ChunkPos(
                        context.mapChunksPos()
                            .x(),
                        context.mapChunksPos()
                            .z()));
            if (team != null) {
                shouldRender = true;
            } else {
                String setting = context.getSetting(this);
                shouldRender = !setting.isEmpty() && !setting.equals(ShowWilderness.JUST_CLAIMED.name());
            }
        }

        return shouldRender;
    }

    @Override
    public Set<TranslatedOption> getConfigComponents() {
        return Arrays.stream(ShowWilderness.values())
            .map(
                value -> new TranslatedOption(
                    value.name(),
                    "ftbchunks.show_wilderness." + ShowWilderness.NAME_MAP.getName(value)))
            .collect(Collectors.toSet());
    }

    public enum ShowWilderness {

        JUST_CLAIMED,
        SHOW_WILDERNESS;

        public static final NameMap<ShowWilderness> NAME_MAP = NameMap.of(SHOW_WILDERNESS, values())
            .baseNameKey("ftbchunks.show_wilderness")
            .create();
    }

}
