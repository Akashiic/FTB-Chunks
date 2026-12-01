package dev.ftb.mods.ftbchunks.client.mapicon;

import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftbchunks.api.client.icon.MapType;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.util.EntityTypeKeys;
import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader.EntityIconSettings;
import dev.ftb.mods.ftblibrary.icon.EntityImageIcon;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.VanillaComponents;
import dev.ftb.mods.ftblibrary.modern.util.Mth;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;
import dev.ftb.mods.ftblibrary.util.TooltipList;

public class EntityMapIcon implements MapIcon {

    private final Entity entity;
    private final Icon<?> icon;
    private final EntityIconLoader.WidthHeight widthHeight;

    public EntityMapIcon(Entity entity, Icon<?> icon) {
        this.entity = entity;
        this.icon = icon;
        this.widthHeight = new EntityIconLoader.WidthHeight(16, 16);
    }

    public EntityMapIcon(Entity entity, Icon<?> icon, EntityIconLoader.WidthHeight widthHeight) {
        this.entity = entity;
        this.icon = icon;
        this.widthHeight = widthHeight;
    }

    @Override
    public Vec3 getPos(float partialTick) {
        return partialTick >= 1F ? Vec3.position(entity) : Vec3.position(entity, partialTick);
    }

    @Override
    public boolean isVisible(MapType mapType, double distanceToPlayer, boolean outsideVisibleArea) {
        return !mapType.isWorldIcon() && (entity instanceof EntityPlayer || !outsideVisibleArea) && isEnabledInConfig();
    }

    private boolean isEnabledInConfig() {
        String key = EntityTypeKeys.key(entity);
        return key == null || FTBChunksClientConfig.ENTITY_ICON.get()
            .getOrDefault(key, true);
    }

    @Override
    public double getIconScale(MapType mapType) {
        boolean largeIcons = entity instanceof EntityPlayer || !mapType.isMinimap()
            || FTBChunksClientConfig.MINIMAP_LARGE_ENTITIES.get();
        double scale = EntityIconLoader.getSettings(entity.getClass())
            .map(EntityIconSettings::scale)
            .orElse(1D);
        return largeIcons ? scale : scale / 1.5D;
    }

    @Override
    public boolean isZoomDependant(MapType mapType) {
        return !(entity instanceof EntityPlayer);
    }

    @Override
    public int getPriority() {
        return entity instanceof EntityClientPlayerMP ? 150 : entity instanceof EntityPlayer ? 100 : 0;
    }

    @Override
    public void addTooltip(TooltipList list) {
        list.add(VanillaComponents.fromVanilla(entity.func_145748_c_())); // getFormattedCommandSenderName
    }

    @Override
    public boolean onMousePressed(BaseScreen screen, MouseButton button) {
        return false;
    }

    @Override
    public boolean onKeyPressed(BaseScreen screen, Key key) {
        return !(entity instanceof EntityClientPlayerMP) && StaticMapIcon.handleKeypress(this, screen, key);
    }

    @Override
    public void draw(MapType mapType, GuiGraphics graphics, int x, int y, int w, int h, boolean outsideVisibleArea,
        int iconAlpha) {
        GuiGraphics.Pose poseStack = graphics.pose();
        poseStack.pushMatrix();
        poseStack.translate(x, y);
        if (entity instanceof EntityClientPlayerMP player) {
            poseStack.translate(w / 2f, h / 2f);
            poseStack.rotate((player.rotationYaw + 180F) * Mth.DEG_TO_RAD);
            poseStack.translate(-w / 2f, -h / 2f);
        }
        poseStack.scale(w / 18F, h / 18F);
        if (icon instanceof EntityImageIcon) {
            // for entity faces, a slightly darkened border greatly improves legibility on the map
            // not necessary for the fallback peaceful/hostile icons; they already have a dark border
            IconHelper.renderIcon(
                icon.withColor(Color4I.BLACK.withAlpha(128)),
                graphics,
                0,
                0,
                widthHeight.width() + 2,
                widthHeight.height() + 2);
        }
        IconHelper.renderIcon(icon, graphics, 1, 1, widthHeight.width(), widthHeight.height());
        poseStack.popMatrix();
    }
}
