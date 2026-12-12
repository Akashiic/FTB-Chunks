package dev.ftb.mods.ftbchunks.client.minimap.components;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapComponentContext;
import dev.ftb.mods.ftbchunks.api.client.minimap.MinimapInfoComponent;
import dev.ftb.mods.ftbchunks.api.client.minimap.TranslatedOption;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.icon.LazyIcon;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.util.Lazy;
import dev.ftb.mods.ftblibrary.util.NameMap;

public class GameTimeComponent implements MinimapInfoComponent {

    public static final ResourceLocation ID = FTBChunksAPI.id("game_time");
    private static final Icon<?> CLOCK_ICON = new LazyIcon(Lazy.of(() -> ItemIcon.ofItem(Items.clock)));

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void render(MinimapComponentContext context, GuiGraphics graphics, Font font) {
        String setting = context.getSetting(this);
        if (setting.equals(ClockedTimeMode.CLOCK.name())) {
            IconHelper.renderIcon(CLOCK_ICON, graphics, -8, 0, 16, 16);
            return;
        }

        long time = ClientUtils.getClientLevel()
            .getWorldTime() % 24000L;
        int hours = (int) (time / 1000L);
        int minutes = (int) ((time % 1000L) * 60L / 1000L);
        int hourTime = hours + 6;
        if (hourTime >= 24) {
            hourTime -= 24;
        }
        drawCenteredText(
            font,
            graphics,
            "ftbchunks.game_time",
            RealTimeComponent.createTimeString(hourTime, minutes, setting.equals(ClockedTimeMode.TWENTY_FOUR.name())),
            0);
    }

    @Override
    public int height(MinimapComponentContext context) {
        String setting = context.getSetting(this);
        return setting.equals(ClockedTimeMode.CLOCK.name()) ? 10 : MinimapInfoComponent.super.height(context);
    }

    @Override
    public Set<TranslatedOption> getConfigComponents() {
        return Arrays.stream(ClockedTimeMode.values())
            .map(
                value -> new TranslatedOption(
                    value.name(),
                    "ftbchunks.time_mode." + ClockedTimeMode.NAME_MAP.getName(value)))
            .collect(Collectors.toSet());
    }

    public enum ClockedTimeMode {

        TWENTY_FOUR,
        TWELVE,
        CLOCK;

        public static final NameMap<ClockedTimeMode> NAME_MAP = NameMap.of(TWENTY_FOUR, values())
            .baseNameKey("ftbchunks.time_mode")
            .create();
    }

}
