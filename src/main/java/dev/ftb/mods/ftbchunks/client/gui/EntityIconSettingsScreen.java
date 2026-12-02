package dev.ftb.mods.ftbchunks.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;

import dev.ftb.mods.ftbchunks.client.mapicon.EntityIconUtils;
import dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.util.EntityTypeKeys;
import dev.ftb.mods.ftblibrary.client.gui.screens.AbstractGroupedButtonListScreen;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.SimpleButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.TextField;
import dev.ftb.mods.ftblibrary.client.gui.widget.ToggleableButton;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.icon.EntityIconLoader;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.modern.client.gui.GuiGraphics;
import dev.ftb.mods.ftblibrary.modern.network.chat.Component;
import dev.ftb.mods.ftblibrary.util.TooltipList;

public class EntityIconSettingsScreen
    extends AbstractGroupedButtonListScreen<EntityTypeKeys.Category, Class<? extends Entity>> {

    private final boolean showCreationButton;

    public EntityIconSettingsScreen(boolean showCreationButton) {
        super(Component.translatable("ftbchunks.gui.entity_icon_settings"));
        this.showCreationButton = showCreationButton;
    }

    @Override
    protected List<GroupData<EntityTypeKeys.Category, Class<? extends Entity>>> buildGroupData() {
        List<GroupData<EntityTypeKeys.Category, Class<? extends Entity>>> groups = new ArrayList<>();
        for (EntityTypeKeys.Category mobCategory : EntityTypeKeys.Category.values()) {
            List<Class<? extends Entity>> entityTypes = new ArrayList<>();
            for (Object o : EntityList.classToStringMapping.keySet()) {
                @SuppressWarnings("unchecked")
                Class<? extends Entity> entityType = (Class<? extends Entity>) o;
                if (EntityTypeKeys.Category.of(entityType) == mobCategory && EntityIconUtils.canTypeRender(entityType)
                    && EntityTypeKeys.key(entityType) != null) {
                    entityTypes.add(entityType);
                }
            }
            entityTypes.sort(Comparator.comparing(t -> String.valueOf(EntityTypeKeys.key(t))));
            groups.add(
                new GroupData<>(
                    mobCategory,
                    false,
                    Component.translatable("mob_category." + mobCategory.getName()),
                    entityTypes));
        }
        return groups;
    }

    @Override
    protected AbstractGroupedButtonListScreen<EntityTypeKeys.Category, Class<? extends Entity>>.RowPanel createRowPanel(
        Panel panel, Class<? extends Entity> value) {
        return new RowPanel(panel, value);
    }

    private class RowPanel
        extends AbstractGroupedButtonListScreen<EntityTypeKeys.Category, Class<? extends Entity>>.RowPanel {

        private final TextField nameField;
        private final SimpleButton hideButton;
        private final SimpleButton createButton;
        private final Icon<?> icon;
        private final String resourceKey;

        public RowPanel(Panel panel, Class<? extends Entity> entityType) {
            super(panel, entityType);
            this.icon = EntityIconLoader.getIcon(entityType);
            this.resourceKey = Objects.requireNonNull(EntityTypeKeys.key(entityType));
            setHeight(18);

            boolean hiddenState = FTBChunksClientConfig.ENTITY_ICON.get()
                .getOrDefault(resourceKey, true);
            hideButton = new ToggleableButton(
                this,
                hiddenState,
                Icons.ACCEPT,
                Icons.ACCEPT_GRAY,
                (hideButton, hidden) -> {
                    FTBChunksClientConfig.ENTITY_ICON.get()
                        .put(resourceKey, hidden);
                    FTBChunksClientConfig.saveNeeded();
                });

            Icon<?> btnIcon = EntityIconLoader.isDynamicTexture(value) ? Icons.BOOK_RED : Icons.BOOK;
            // upstream opens the icon slice editor here (a dev tool, not ported: it needs modern entity rendering)
            createButton = new SimpleButton(this, Component.empty(), btnIcon, (widget, button) -> {});
            var entityIconSettings = EntityIconLoader.getSettings(value)
                .orElseThrow();

            nameField = new TextField(this) {

                @Override
                public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                    graphics.pose()
                        .pushMatrix();
                    graphics.pose()
                        .translate(x - 16, y - 2);
                    graphics.pose()
                        .scale(0.75F, 0.75F);
                    IconHelper.renderIcon(
                        icon,
                        graphics,
                        0,
                        0,
                        entityIconSettings.widthHeight()
                            .width(),
                        entityIconSettings.widthHeight()
                            .height());
                    graphics.pose()
                        .popMatrix();
                    super.draw(graphics, theme, x, y, w, h);
                }

                @Override
                public void addMouseOverText(TooltipList list) {
                    list.add(Component.literal(resourceKey));
                }
            }.setTrim()
                .addFlags(Theme.SHADOW);
        }

        @Override
        public void addWidgets() {
            add(hideButton);
            if (showCreationButton) {
                add(createButton);
            }
            add(nameField);
        }

        @Override
        public void alignWidgets() {

        }

        @Override
        public void setWidth(int newWidth) {
            super.setWidth(newWidth);

            if (newWidth <= 0) {
                return;
            }
            int farRight = newWidth - 8;

            int yOff = (this.height - getTheme().getFontHeight()) / 2 + 1;

            double size = 16;
            hideButton.setForceButtonSize(false);
            hideButton.setPosAndSize(farRight - 8, 1, (int) size, (int) size);

            if (showCreationButton) {
                createButton.setPosAndSize(farRight - 8 - (int) size, 1, (int) size, (int) size);
            }

            nameField.setPos(5 + 12, yOff);
            nameField.setText(Component.translatable(EntityTypeKeys.descriptionId(value)));
            nameField.setHeight(getTheme().getFontHeight() + 2);
        }
    }
}
