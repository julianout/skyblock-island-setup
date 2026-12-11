package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.NameGenerator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

final class CreateIslandScreen extends IslandMenuScreen {
    private static final int ROW_HEIGHT = 23;
    private static final int PANEL_WIDTH = 332;
    private static final int PANEL_HEIGHT = 204;
    private static final int LIST_TOP = 44;

    private final UUID menu;
    private final List<BiomeChoice> choices;
    private final Optional<Component> claimUnavailable;
    private final Random random = new Random();
    private BiomeChoice selected;
    private String islandName = "";
    private boolean autoClaim;
    private Component error;
    private boolean submitting;
    private int formX;
    private int formWidth;
    private int claimY;
    private EditBox name;
    private NameDiceButton dice;
    private Checkbox claim;
    private Button create;
    private Button cancel;

    CreateIslandScreen(SetupPayloads.Open payload) {
        super(Component.translatable(LANG + "title"));
        menu = payload.menu();
        claimUnavailable = payload.claimUnavailable();
        selected = new BiomeChoice(Optional.empty(), biomeName(BiomeSettings.NATURAL, Component.translatable(LANG + "natural")),
                biomeIcon(BiomeSettings.NATURAL, Items.COMPASS));
        choices = new ArrayList<>();
        choices.add(selected);
        for (Identifier id : payload.biomes()) {
            choices.add(new BiomeChoice(Optional.of(id), biomeName(id.toString(), IslandSetup.biomeName(id)), biomeIcon(id)));
        }
    }

    @Override
    protected void init() {
        layoutPanel(PANEL_WIDTH, PANEL_HEIGHT);
        int listWidth = (panelWidth - MARGIN * 2 - GAP) / 2;
        formX = panelX + MARGIN + listWidth + GAP;
        formWidth = panelX + panelWidth - MARGIN - formX;
        int buttonY = panelY + panelHeight - 31;
        claimY = buttonY - 24;

        var biomes = new BiomeList(listWidth, buttonY - (panelY + LIST_TOP) - 8);
        addRenderableWidget(biomes);

        name = new EditBox(font, formX, panelY + LIST_TOP, formWidth - 24, 20, Component.translatable(LANG + "name"));
        name.setMaxLength(Team.MAX_NAME_LENGTH);
        name.setValue(islandName);
        name.setHint(Component.translatable(LANG + "name_hint"));
        name.setResponder(value -> {
            islandName = value;
            error = null;
        });
        addRenderableWidget(name);
        dice = addRenderableWidget(new NameDiceButton(formX + formWidth - 20, panelY + LIST_TOP, button -> {
            name.setValue(NameGenerator.randomName(random));
            setFocused(name);
            name.moveCursorToEnd(false);
        }));

        // Keep the vanilla control and its narration, while rendering the label without a shadow.
        Component claimLabel = Component.translatable(LANG + "claim");
        claim = addRenderableWidget(Checkbox.builder(CommonComponents.EMPTY, font)
                .pos(formX, claimY).maxWidth(formWidth).selected(autoClaim)
                .tooltip(Tooltip.create(claimUnavailable.orElseGet(() -> Component.translatable(LANG + "claim_hint"))))
                .onValueChange((checkbox, value) -> {
                    autoClaim = value;
                    error = null;
                }).build());
        claim.setMessage(claimLabel);
        claim.setWidth(Math.min(formWidth, Checkbox.getBoxSize(font) + 4 + font.width(claimLabel)));

        int cancelWidth = Math.min(92, listWidth);
        cancel = addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(panelX + MARGIN, buttonY, cancelWidth, 20).build());
        create = addRenderableWidget(Button.builder(Component.translatable(LANG + "create"), button -> submit())
                .bounds(formX, buttonY, formWidth, 20).build());
        updateButtons();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, Component.translatable(LANG + "biome"), panelX + MARGIN, panelY + 33, PANEL_TEXT, false);
        graphics.text(font, Component.translatable(LANG + "name"), formX, panelY + 33, PANEL_TEXT, false);
        renderDetails(graphics, mouseX, mouseY);
        int boxSize = Checkbox.getBoxSize(font);
        int labelX = formX + boxSize + 4;
        graphics.text(font, claim.getMessage(), labelX, claimY + (boxSize - font.lineHeight) / 2,
                claim.active ? PANEL_TEXT : 0xff6a6a6a, false);
    }

    private void renderDetails(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int previewTop = panelY + 74;
        int previewBottom = previewTop + 29;
        graphics.fill(formX, previewTop, formX + formWidth, previewBottom, 0xff8b8b8b);
        graphics.fill(formX + 1, previewTop + 1, formX + formWidth, previewBottom, 0xffeeeeee);
        graphics.fill(formX + 1, previewTop + 1, formX + formWidth - 1, previewBottom - 1, 0xffafafaf);
        graphics.item(selected.icon(), formX + 7, previewTop + 6);
        int textX = formX + 29;
        boolean hover = mouseX >= formX && mouseX < formX + formWidth && mouseY >= previewTop && mouseY < previewBottom;
        drawLabel(graphics, selected.label(), textX, previewTop + 5, formWidth - 33, PANEL_TEXT, hover, mouseX, mouseY);
        graphics.text(font, Component.translatable(LANG + "area"), textX, previewTop + 16, PANEL_DETAILS, false);
        Component detail = error;
        if (detail == null) {
            String key = selected.biome().map(Object::toString).orElse(BiomeSettings.NATURAL);
            detail = biomeDescription(key,
                    Component.translatable(LANG + (selected.biome().isEmpty() ? "natural_detail" : "biome_detail")));
        }
        int color = error == null ? PANEL_DETAILS : ERROR_COLOR;
        int top = previewBottom + 6;
        int y = top;
        for (var line : font.split(detail, formWidth)) {
            if (y + font.lineHeight > claimY - 4) {
                if (hover || (mouseX >= formX && mouseX < formX + formWidth && mouseY >= top && mouseY < claimY)) {
                    graphics.setTooltipForNextFrame(detail, mouseX, mouseY);
                }
                break;
            }
            graphics.text(font, line, formX, y, color, false);
            y += font.lineHeight + 1;
        }
    }

    private void submit() {
        if (submitting) {
            return;
        }
        error = null;
        submitting = true;
        updateButtons();
        ClientPacketDistributor.sendToServer(new SetupPayloads.Submit(menu, selected.biome(), islandName, autoClaim));
    }

    void finish(SetupPayloads.Result result) {
        if (!menu.equals(result.menu())) {
            return;
        }
        if (result.error().isEmpty()) {
            onClose();
            return;
        }
        error = result.error().get();
        submitting = false;
        updateButtons();
        minecraft.getNarrator().saySystemNow(error);
    }

    private void updateButtons() {
        name.setEditable(!submitting);
        dice.active = !submitting;
        claim.active = !submitting && claimUnavailable.isEmpty();
        cancel.active = !submitting;
        create.active = !submitting;
        create.setMessage(Component.translatable(LANG + (submitting ? "creating" : "create")));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (name.isFocused() && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            submit();
            return true;
        }
        return super.keyPressed(event);
    }

    private record BiomeChoice(Optional<Identifier> biome, Component label, ItemStack icon) {
    }

    private static final class NameDiceButton extends Button {
        NameDiceButton(int x, int y, OnPress onPress) {
            super(x, y, 20, 20, Component.translatable(LANG + "name_dice"), onPress, DEFAULT_NARRATION);
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            extractDefaultSprite(graphics);
            int x = getX() + 5;
            int y = getY() + 5;
            graphics.fill(x - 1, y - 1, x + 11, y + 11, 0xff303030);
            graphics.fill(x, y, x + 10, y + 10, active ? 0xfff3f3f3 : 0xff747474);
            graphics.fill(x + 2, y + 2, x + 4, y + 4, 0xff303030);
            graphics.fill(x + 4, y + 4, x + 6, y + 6, 0xff303030);
            graphics.fill(x + 6, y + 6, x + 8, y + 8, 0xff303030);
        }
    }

    private final class BiomeList extends PanelList<BiomeEntry> {
        BiomeList(int width, int height) {
            super(panelX + MARGIN, panelY + LIST_TOP, width, height, ROW_HEIGHT);
            for (BiomeChoice choice : choices) {
                var entry = new BiomeEntry(this, choice);
                addEntry(entry);
                if (choice == selected) {
                    super.setSelected(entry);
                }
            }
            if (getSelected() != null && getSelected().choice != choices.getFirst()) {
                centerScrollOn(getSelected());
            }
        }

        @Override
        public void setSelected(BiomeEntry entry) {
            if (submitting) {
                return;
            }
            super.setSelected(entry);
            if (entry != null && selected != entry.choice) {
                selected = entry.choice;
                error = null;
            }
        }

    }

    private final class BiomeEntry extends ObjectSelectionList.Entry<BiomeEntry> {
        private final BiomeList list;
        private final BiomeChoice choice;

        BiomeEntry(BiomeList list, BiomeChoice choice) {
            this.list = list;
            this.choice = choice;
        }

        @Override
        public Component getNarration() {
            return choice.label();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            list.setSelected(this);
            return true;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            int left = getX();
            int top = getY();
            int width = getWidth();
            if (hovered && list.getSelected() != this) {
                graphics.fill(left, top, left + width, top + getHeight(), 0xff484848);
            }
            graphics.item(choice.icon(), left + 3, top + 1);
            drawLabel(graphics, choice.label(), left + 23, top + 6, width - 25, 0xfff0f0f0, hovered, mouseX, mouseY);
        }
    }
}
