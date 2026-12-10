package fr.modpack.islandsetup;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;

abstract class IslandMenuScreen extends Screen {
    protected static final String LANG = "gui.skyblock_island_setup.";
    protected static final int PANEL_TEXT = 0xff404040;
    protected static final int PANEL_DETAILS = 0xff515151;
    protected static final int ERROR_COLOR = 0xff941f1f;
    protected static final int MARGIN = 12;
    protected static final int GAP = 12;
    private static final Map<String, Item> BIOME_ICONS = Map.of(
            "plains", Items.GRASS_BLOCK,
            "forest", Items.OAK_SAPLING,
            "cherry_grove", Items.CHERRY_SAPLING,
            "meadow", Items.CORNFLOWER,
            "desert", Items.CACTUS,
            "snowy_plains", Items.SNOW_BLOCK,
            "swamp", Items.LILY_PAD,
            "jungle", Items.JUNGLE_SAPLING);

    protected int panelX;
    protected int panelY;
    protected int panelWidth;
    protected int panelHeight;

    protected IslandMenuScreen(Component title) {
        super(title);
    }

    protected void layoutPanel(int maxWidth, int maxHeight) {
        panelWidth = Math.min(maxWidth, width - MARGIN);
        panelHeight = Math.min(maxHeight, height - MARGIN);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int right = panelX + panelWidth;
        int bottom = panelY + panelHeight;
        graphics.fill(panelX, panelY, right, bottom, 0xff161616);
        graphics.fill(panelX + 1, panelY + 1, right - 1, bottom - 1, 0xff555555);
        graphics.fill(panelX + 1, panelY + 1, right - 2, bottom - 2, 0xfffafafa);
        graphics.fill(panelX + 3, panelY + 3, right - 2, bottom - 2, 0xffc6c6c6);
        graphics.text(font, title, panelX + (panelWidth - font.width(title)) / 2, panelY + 13, PANEL_TEXT, false);
        graphics.fill(panelX + MARGIN, panelY + 26, right - MARGIN, panelY + 27, 0xffa4a4a4);
    }

    protected void drawLabel(GuiGraphicsExtractor graphics, Component label, int x, int y, int width, int color,
                             boolean hovered, int mouseX, int mouseY) {
        String text = label.getString();
        if (font.width(text) > width) {
            text = font.plainSubstrByWidth(text, width - font.width("…")) + "…";
            if (hovered) {
                graphics.setTooltipForNextFrame(label, mouseX, mouseY);
            }
        }
        graphics.text(font, text, x, y, color, false);
    }

    protected static ItemStack biomeIcon(Identifier id) {
        Item icon = id.getNamespace().equals("minecraft") ? BIOME_ICONS.getOrDefault(id.getPath(), Items.MAP) : Items.MAP;
        return new ItemStack(icon);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    protected abstract class PanelList<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
        protected PanelList(int x, int y, int width, int height, int rowHeight) {
            super(IslandMenuScreen.this.minecraft, width, height, y, rowHeight);
            setX(x);
        }

        @Override
        public int getRowWidth() {
            return getWidth() - 16;
        }

        @Override
        protected int scrollBarX() {
            return getX() + getWidth() - 7;
        }

        @Override
        protected void extractListBackground(GuiGraphicsExtractor graphics) {
            int x = getX();
            int y = getY();
            graphics.fill(x, y, x + getWidth(), y + getHeight(), 0xff8b8b8b);
            graphics.fill(x + 1, y + 1, x + getWidth(), y + getHeight(), 0xffeeeeee);
            graphics.fill(x + 1, y + 1, x + getWidth() - 1, y + getHeight() - 1, 0xff373737);
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        }
    }
}
