package dev.ftb.mods.ftbchunks.client.mapicon;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;

import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.api.client.icon.WaypointIcon;
import dev.ftb.mods.ftbchunks.client.gui.WaypointAddScreen;
import dev.ftb.mods.ftbchunks.client.gui.WaypointShareMenu;
import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.WaypointImpl;
import dev.ftb.mods.ftbchunks.net.TeleportFromMapPacket;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableColor;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableString;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.ColorSelectorPanel;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.client.util.ClientUtils;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ImageIcon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.math.MathUtils;
import dev.ftb.mods.ftblibrary.modern.client.InputConstants;
import dev.ftb.mods.ftblibrary.modern.client.gui.Font;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.core.GlobalPos;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.modern.server.ServerCompat;
import dev.ftb.mods.ftblibrary.modern.server.permissions.Permissions;
import dev.ftb.mods.ftblibrary.modern.util.Mth;
import dev.ftb.mods.ftblibrary.platform.network.Play2ServerNetworking;
import dev.ftb.mods.ftblibrary.util.TooltipList;

public class WaypointMapIcon extends StaticMapIcon implements WaypointIcon {

    private final WaypointImpl waypoint;
    private Icon<?> outsideIcon;
    private int alpha;

    public WaypointMapIcon(WaypointImpl waypoint) {
        super(waypoint.getPos());

        this.waypoint = waypoint;

        outsideIcon = Color4I.empty();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
    }

    @Override
    public Color4I getColor() {
        return Color4I.rgb(waypoint.getColor());
    }

    @Override
    public boolean isVisible(MapType mapType, double distanceToPlayer, boolean outsideVisibleArea) {
        if (outsideVisibleArea || distanceToPlayer > waypoint.getDrawDistance(mapType.isMinimap())) {
            return false;
        }
        return !mapType.isWorldIcon() || distanceToPlayer >= 0.5F;
    }

    @Override
    public boolean isIconOnEdge(MapType mapType, boolean outsideVisibleArea) {
        return !outsideVisibleArea;
    }

    @Override
    public int getPriority() {
        return 1000;
    }

    @Override
    public void addTooltip(TooltipList list) {
        list.add(waypoint.getDisplayName());
        super.addTooltip(list);
    }

    @Override
    public boolean onMousePressed(BaseScreen screen, MouseButton button) {
        if (super.onMousePressed(screen, button)) {
            return true;
        } else if (button.isRight() && screen instanceof LargeMapScreen lms) {
            openWPContextMenu(lms);
            return true;
        }

        return false;
    }

    private void openWPContextMenu(LargeMapScreen screen) {
        List<ContextMenuItem> contextMenu = new ArrayList<>();
        contextMenu.add(makeTitleMenuItem());
        contextMenu.add(ContextMenuItem.SEPARATOR);

        EntityPlayer player = ClientUtils.getClientPlayer();

        WaypointShareMenu.build(player, waypoint)
            .ifPresent(contextMenu::add);

        contextMenu.add(new ContextMenuItem(Component.translatable("gui.rename"), Icons.CHAT, b -> {
            EditableString config = new EditableString();
            config.setValue(waypoint.getName());
            config.onClicked(b, MouseButton.LEFT, accepted -> {
                if (accepted) {
                    waypoint.setName(config.getValue());
                }
                screen.openGui();
            });
        }));

        if (waypoint.getType()
            .canChangeColor()) {
            contextMenu
                .add(new ContextMenuItem(Component.translatable("ftbchunks.gui.change_color"), Icons.COLOR_RGB, btn -> {
                    EditableColor col = new EditableColor();
                    col.setValue(Color4I.rgb(waypoint.getColor()));
                    ColorSelectorPanel.popupAtMouse(btn.getGui(), col, accepted -> {
                        if (accepted) {
                            waypoint.setColor(
                                col.getValue()
                                    .rgba());
                            icon = Color4I.empty();
                            outsideIcon = Color4I.empty();
                            checkIcon();
                        }
                    });
                }));
        }

        contextMenu.add(
            new ContextMenuItem(
                Component.translatable("ftbchunks.label." + (waypoint.isHidden() ? "show" : "hide")),
                Icons.BEACON,
                b -> {
                    waypoint.setHidden(!waypoint.isHidden());
                    screen.refreshWidgets();
                }));

        if (ServerCompat.hasPermission(player, Permissions.COMMANDS_GAMEMASTER)) {
            contextMenu.add(
                new ContextMenuItem(
                    Component.translatable("ftbchunks.gui.teleport"),
                    ItemIcon.ofItem(Items.ender_pearl),
                    b -> {
                        Play2ServerNetworking.send(
                            new TeleportFromMapPacket(
                                waypoint.getPos()
                                    .above(),
                                false,
                                waypoint.getDimension()));
                        screen.closeGui(false);
                    }));
        }

        contextMenu.add(new ContextMenuItem(Component.translatable("ftbchunks.gui.edit"), Icons.SETTINGS, b -> {
            EditableString configName = new EditableString();
            configName.setValue(waypoint.getName());
            new WaypointAddScreen(
                configName,
                GlobalPos.of(waypoint.getDimension(), waypoint.getPos()),
                Color4I.rgb(waypoint.getColor()),
                true).openGui();
        }));

        contextMenu.add(new ContextMenuItem(Component.translatable("gui.remove"), Icons.REMOVE, b -> {
            waypoint.removeFromManager();
            screen.refreshIcons();
        }));

        screen.openContextMenu(contextMenu);
    }

    private ContextMenuItem makeTitleMenuItem() {
        return new ContextMenuItem(waypoint.getDisplayName(), icon, null) {

            @Override
            public Icon<?> getIcon() {
                return icon;
            }
        };
    }

    @Override
    public boolean onKeyPressed(BaseScreen screen, Key key) {
        if (super.onKeyPressed(screen, key)) {
            return true;
        } else if (key.is(InputConstants.KEY_DELETE) && screen instanceof LargeMapScreen lms) {
            waypoint.removeFromManager();
            lms.refreshIcons();
            return true;
        }

        return false;
    }

    public void checkIcon() {
        if (icon.isEmpty() || outsideIcon.isEmpty()) {
            Color4I tint = Color4I.rgb(waypoint.getColor())
                .withAlpha(waypoint.isHidden() ? 130 : 255);
            icon = waypoint.getType()
                .getIcon()
                .withTint(tint);
            outsideIcon = waypoint.getType()
                .getOutsideIcon()
                .withTint(tint);
        }
    }

    @Override
    public void draw(MapType mapType, GuiGraphics graphics, int x, int y, int w, int h, boolean outsideVisibleArea,
        int iconAlpha) {
        checkIcon();

        Icon<?> toDraw = outsideVisibleArea || mapType.isWorldIcon() ? outsideIcon : icon;
        if (iconAlpha < 255 && toDraw instanceof ImageIcon img) {
            IconHelper.renderIcon(img.withColor(img.color.withAlpha(iconAlpha)), graphics, x, y, w, h);
        } else {
            IconHelper.renderIcon(toDraw, graphics, x, y, w, h);
        }

        if (!outsideVisibleArea && mapType.isWorldIcon()) {
            EntityPlayer player = ClientUtils.getClientPlayer();
            Minecraft mc = Minecraft.getMinecraft();
            String ds = Mth.ceil(MathUtils.dist(pos.x, pos.y, pos.z, player.posX, player.posY, player.posZ)) + " m";
            int nw = Font.get()
                .width(waypoint.getDisplayName());
            int dw = Font.get()
                .width(ds);
            IconHelper.renderIcon(Color4I.DARK_GRAY.withAlpha(200), graphics, x + (w - nw) / 2 - 2, y - 14, nw + 4, 12);
            IconHelper.renderIcon(Color4I.DARK_GRAY.withAlpha(200), graphics, x + (w - dw) / 2 - 2, y + 18, dw + 4, 12);
            graphics.text(Font.get(), waypoint.getDisplayName(), x + (w - nw) / 2, y - 12, 0xFFFFFFFF, true);
            graphics.text(Font.get(), ds, x + (w - dw) / 2, y + 20, 0xFFFFFFFF, true);
        }
    }
}
