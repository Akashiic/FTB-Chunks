package dev.ftb.mods.ftbchunks.client.gui;

import net.minecraft.entity.player.EntityPlayer;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableColor;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableString;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.util.OverlayMessages;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.math.MathUtils;
import dev.ftb.mods.ftblibrary.modern.ChatFormatting;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.core.BlockPos;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.world.level.Level;

public class WaypointAddScreen extends BaseScreen {

    private final EditableString name;
    private final GlobalPos waypointLocation;
    private final EditableColor color;
    private final boolean override;

    public WaypointAddScreen(EditableString name, GlobalPos waypointLocation, Color4I color, boolean override) {
        super();
        this.name = name;
        this.waypointLocation = waypointLocation;
        this.setHeight(35);
        this.color = new EditableColor();
        this.color.setValue(color);
        this.override = override;
    }

    public WaypointAddScreen(EditableString name, GlobalPos waypointLocation) {
        this(name, waypointLocation, Color4I.hsb(MathUtils.RAND.nextFloat(), 1F, 1F), false);
    }

    public WaypointAddScreen(EditableString name, EntityPlayer player) {
        this(
            name,
            new GlobalPos(
                MapDimension.getCurrent()
                    .map(dim -> dim.dimension)
                    .orElseGet(() -> Level.dimension(player.worldObj)),
                BlockPos.of(player)));
    }

    @Override
    public void drawBackground(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {}

    @Override
    public void addWidgets() {
        AddWaypointOverlay.GlobalPosConfig globalPosConfig = new AddWaypointOverlay.GlobalPosConfig();
        globalPosConfig.setValue(waypointLocation);
        Component title = Component.translatable("ftbchunks.gui." + (override ? "edit_waypoint" : "add_waypoint"));
        AddWaypointOverlay overlay = new AddWaypointOverlay(this, title, globalPosConfig, name, color, accepted -> {
            if (accepted && !name.getValue()
                .isEmpty()) {
                if (override) {
                    FTBChunksAPI.clientApi()
                        .getWaypointManager(waypointLocation.dimension())
                        .ifPresent(mgr -> mgr.removeWaypointAt(waypointLocation.pos()));
                }
                FTBChunksClient.addWaypoint(
                    name.getValue(),
                    globalPosConfig.getValue(),
                    color.getValue()
                        .rgba())
                    .ifPresent(
                        wp -> OverlayMessages.show(
                            Component.translatable(
                                "ftbchunks.waypoint_added",
                                wp.getDisplayName()
                                    .copy()
                                    .withStyle(ChatFormatting.YELLOW))));
            }
        }) {

            @Override
            public void onClosed() {
                closeGui();
            }
        };
        overlay.setWidth(this.width);
        pushModalPanel(overlay);
    }
}
