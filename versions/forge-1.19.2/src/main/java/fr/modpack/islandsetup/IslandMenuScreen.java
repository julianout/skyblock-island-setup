package fr.modpack.islandsetup;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
            "meadow", Items.CORNFLOWER,
            "desert", Items.CACTUS,
            "snowy_plains", Items.SNOW_BLOCK,
            "swamp", Items.LILY_PAD,
            "jungle", Items.JUNGLE_SAPLING);

    private final Map<String, BiomeSettings.Appearance> appearances = IslandSetup.biomeAppearance();

    protected int panelX;
    protected int panelY;
    protected int panelWidth;
    protected int panelHeight;
    private Component nextTooltip;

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
    public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        nextTooltip = null;
        renderBackground(graphics);
        renderPanel(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (nextTooltip != null) {
            renderTooltip(graphics, nextTooltip, mouseX, mouseY);
        }
    }

    protected void renderPanel(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
        int right = panelX + panelWidth;
        int bottom = panelY + panelHeight;
        fill(graphics, panelX, panelY, right, bottom, 0xff161616);
        fill(graphics, panelX + 1, panelY + 1, right - 1, bottom - 1, 0xff555555);
        fill(graphics, panelX + 1, panelY + 1, right - 2, bottom - 2, 0xfffafafa);
        fill(graphics, panelX + 3, panelY + 3, right - 2, bottom - 2, 0xffc6c6c6);
        font.draw(graphics, title, panelX + (panelWidth - font.width(title)) / 2, panelY + 13, PANEL_TEXT);
        fill(graphics, panelX + MARGIN, panelY + 26, right - MARGIN, panelY + 27, 0xffa4a4a4);
    }

    protected void drawLabel(PoseStack graphics, Component label, int x, int y, int width, int color, boolean hovered) {
        String text = label.getString();
        if (font.width(text) > width) {
            text = font.plainSubstrByWidth(text, width - font.width("…")) + "…";
            if (hovered) {
                queueTooltip(label);
            }
        }
        font.draw(graphics, text, x, y, color);
    }

    protected void queueTooltip(Component tooltip) {
        nextTooltip = tooltip;
    }

    protected void drawWrapped(PoseStack pose, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, width)) {
            font.draw(pose, line, x, y, color);
            y += font.lineHeight;
        }
    }

    protected ItemStack biomeIcon(ResourceLocation id) {
        Item fallback = id.getNamespace().equals("minecraft") ? BIOME_ICONS.getOrDefault(id.getPath(), Items.MAP) : Items.MAP;
        return biomeIcon(id.toString(), fallback);
    }

    protected ItemStack biomeIcon(String biome, Item fallback) {
        BiomeSettings.Appearance appearance = appearances.get(biome);
        if (appearance == null || appearance.itemId.isEmpty()) {
            return new ItemStack(fallback);
        }
        String itemId = appearance.itemId;
        Item icon = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        return new ItemStack(icon == null || icon == Items.AIR ? fallback : icon);
    }

    protected Component biomeName(String biome, Component fallback) {
        BiomeSettings.Appearance appearance = appearances.get(biome);
        return appearance == null ? fallback : configuredText(appearance.name, fallback);
    }

    protected Component biomeDescription(String biome, Component fallback) {
        BiomeSettings.Appearance appearance = appearances.get(biome);
        return appearance == null ? fallback : configuredText(appearance.description, fallback);
    }

    private static Component configuredText(String text, Component fallback) {
        if (text.isEmpty()) {
            return fallback;
        }
        return text.length() > 1 && text.startsWith("@")
                ? IslandText.translatable(text.substring(1))
                : IslandText.literal(text);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    protected abstract class PanelList<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
        protected boolean active = true;

        protected PanelList(int x, int y, int width, int height, int rowHeight) {
            super(IslandMenuScreen.this.minecraft, width, height, y, y + height, rowHeight);
            setLeftPos(x);
            setRenderBackground(false);
            setRenderTopAndBottom(false);
        }

        @Override
        public int getRowWidth() {
            return getWidth() - 16;
        }

        @Override
        protected int getScrollbarPosition() {
            return x1 - 7;
        }

        @Override
        protected void renderBackground(PoseStack graphics) {
            fill(graphics, x0, y0, x1, y1, 0xff8b8b8b);
            fill(graphics, x0 + 1, y0 + 1, x1, y1, 0xffeeeeee);
            fill(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xff373737);
        }
    }
}
