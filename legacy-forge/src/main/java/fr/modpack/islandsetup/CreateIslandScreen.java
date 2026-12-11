package fr.modpack.islandsetup;

import com.mojang.blaze3d.matrix.MatrixStack;
import de.melanx.skyblockbuilder.util.NameGenerator;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.button.CheckboxButton;
import net.minecraft.client.gui.widget.list.ExtendedList;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.IReorderingProcessor;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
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
    private static final int CHECKBOX_SIZE = 20;

    private final UUID menu;
    private final List<BiomeChoice> choices;
    private final Optional<ITextComponent> claimUnavailable;
    private final Random random = new Random();
    private BiomeChoice selected;
    private String islandName = "";
    private boolean autoClaim;
    private ITextComponent error;
    private boolean submitting;
    private int formX;
    private int formWidth;
    private int claimY;
    private BiomeList biomeList;
    private TextFieldWidget name;
    private NameDiceButton dice;
    private CheckboxButton claim;
    private Button create;
    private Button cancel;

    CreateIslandScreen(SetupPayloads.Open payload) {
        super(IslandText.translatable(LANG + "title"));
        menu = payload.menu();
        claimUnavailable = payload.claimUnavailable();
        selected = new BiomeChoice(Optional.empty(), biomeName(BiomeSettings.NATURAL, IslandText.translatable(LANG + "natural")),
                biomeIcon(BiomeSettings.NATURAL, Items.COMPASS));
        choices = new ArrayList<>();
        choices.add(selected);
        for (ResourceLocation id : payload.biomes()) {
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

        BiomeList biomes = new BiomeList(listWidth, buttonY - (panelY + LIST_TOP) - 8);
        biomeList = addPanelList(biomes);

        name = new TextFieldWidget(font, formX, panelY + LIST_TOP, formWidth - 24, 20, IslandText.translatable(LANG + "name"));
        name.setMaxLength(IslandSetup.MAX_NAME_LENGTH);
        name.setValue(islandName);
        if (islandName.isEmpty()) {
            name.setSuggestion(IslandText.translatable(LANG + "name_hint").getString());
        }
        name.setResponder(value -> {
            islandName = value;
            error = null;
            name.setSuggestion(value.isEmpty() ? IslandText.translatable(LANG + "name_hint").getString() : null);
        });
        addButton(name);
        dice = addButton(new NameDiceButton(formX + formWidth - 20, panelY + LIST_TOP, button -> {
            name.setValue(NameGenerator.randomName(random));
            setFocused(name);
            name.moveCursorToEnd();
        }));

        // Keep the vanilla control and its narration, while rendering the label without a shadow.
        ITextComponent claimLabel = IslandText.translatable(LANG + "claim");
        claim = addButton(new CheckboxButton(formX, claimY,
                Math.min(formWidth, CHECKBOX_SIZE + 4 + font.width(claimLabel)), CHECKBOX_SIZE, claimLabel, autoClaim, false) {
            @Override
            public void onPress() {
                super.onPress();
                autoClaim = selected();
                error = null;
            }
        });
        int cancelWidth = Math.min(92, listWidth);
        cancel = addButton(new Button(panelX + MARGIN, buttonY, cancelWidth, 20, IslandText.translatable("gui.cancel"),
                button -> onClose()));
        create = addButton(new Button(formX, buttonY, formWidth, 20, IslandText.translatable(LANG + "create"),
                button -> submit()));
        updateButtons();
    }

    @Override
    protected void renderPanel(MatrixStack graphics, int mouseX, int mouseY, float partialTick) {
        super.renderPanel(graphics, mouseX, mouseY, partialTick);
        font.draw(graphics, IslandText.translatable(LANG + "biome"), panelX + MARGIN, panelY + 33, PANEL_TEXT);
        font.draw(graphics, IslandText.translatable(LANG + "name"), formX, panelY + 33, PANEL_TEXT);
        biomeList.render(graphics, mouseX, mouseY, partialTick);
        renderDetails(graphics, mouseX, mouseY);
        int labelX = formX + CHECKBOX_SIZE + 4;
        font.draw(graphics, claim.getMessage(), labelX, claimY + (CHECKBOX_SIZE - font.lineHeight) / 2,
                claim.active ? PANEL_TEXT : 0xff6a6a6a);
        if (mouseX >= formX && mouseX < formX + formWidth && mouseY >= claimY && mouseY < claimY + CHECKBOX_SIZE) {
            queueTooltip(claimUnavailable.orElseGet(() -> IslandText.translatable(LANG + "claim_hint")));
        }
    }

    private void renderDetails(MatrixStack graphics, int mouseX, int mouseY) {
        int previewTop = panelY + 74;
        int previewBottom = previewTop + 29;
        fill(graphics, formX, previewTop, formX + formWidth, previewBottom, 0xff8b8b8b);
        fill(graphics, formX + 1, previewTop + 1, formX + formWidth, previewBottom, 0xffeeeeee);
        fill(graphics, formX + 1, previewTop + 1, formX + formWidth - 1, previewBottom - 1, 0xffafafaf);
        itemRenderer.renderAndDecorateItem(selected.icon(), formX + 7, previewTop + 6);
        int textX = formX + 29;
        boolean hover = mouseX >= formX && mouseX < formX + formWidth && mouseY >= previewTop && mouseY < previewBottom;
        drawLabel(graphics, selected.label(), textX, previewTop + 5, formWidth - 33, PANEL_TEXT, hover);
        font.draw(graphics, IslandText.translatable(LANG + "area"), textX, previewTop + 16, PANEL_DETAILS);
        ITextComponent detail = error;
        if (detail == null) {
            String key = selected.biome().map(Object::toString).orElse(BiomeSettings.NATURAL);
            detail = biomeDescription(key,
                    IslandText.translatable(LANG + (!selected.biome().isPresent() ? "natural_detail" : "biome_detail")));
        }
        int color = error == null ? PANEL_DETAILS : ERROR_COLOR;
        int top = previewBottom + 6;
        int y = top;
        for (IReorderingProcessor line : font.split(detail, formWidth)) {
            if (y + font.lineHeight > claimY - 4) {
                if (hover || (mouseX >= formX && mouseX < formX + formWidth && mouseY >= top && mouseY < claimY)) {
                    queueTooltip(detail);
                }
                break;
            }
            font.draw(graphics, line, formX, y, color);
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
        IslandNetwork.sendToServer(new SetupPayloads.Submit(menu, selected.biome(), islandName, autoClaim));
    }

    void finish(SetupPayloads.Result result) {
        if (!menu.equals(result.menu())) {
            return;
        }
        if (!result.error().isPresent()) {
            onClose();
            return;
        }
        error = result.error().get();
        submitting = false;
        updateButtons();
    }

    private void updateButtons() {
        name.setEditable(!submitting);
        dice.active = !submitting;
        claim.active = !submitting && !claimUnavailable.isPresent();
        cancel.active = !submitting;
        create.active = !submitting;
        create.setMessage(IslandText.translatable(LANG + (submitting ? "creating" : "create")));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (name.isFocused() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static final class BiomeChoice {
        private final Optional<ResourceLocation> biome;
        private final ITextComponent label;
        private final ItemStack icon;

        BiomeChoice(Optional<ResourceLocation> biome, ITextComponent label, ItemStack icon) {
            this.biome = biome;
            this.label = label;
            this.icon = icon;
        }

        Optional<ResourceLocation> biome() {
            return biome;
        }

        ITextComponent label() {
            return label;
        }

        ItemStack icon() {
            return icon;
        }
    }

    private final class NameDiceButton extends Button {
        NameDiceButton(int x, int y, IPressable onPress) {
            super(x, y, 20, 20, IslandText.literal(""), onPress);
        }

        @Override
        public void renderButton(MatrixStack graphics, int mouseX, int mouseY, float partialTick) {
            super.renderButton(graphics, mouseX, mouseY, partialTick);
            if (isMouseOver(mouseX, mouseY)) {
                queueTooltip(IslandText.translatable(LANG + "name_dice"));
            }
            int x = this.x + 5;
            int y = this.y + 5;
            fill(graphics, x - 1, y - 1, x + 11, y + 11, 0xff303030);
            fill(graphics, x, y, x + 10, y + 10, active ? 0xfff3f3f3 : 0xff747474);
            fill(graphics, x + 2, y + 2, x + 4, y + 4, 0xff303030);
            fill(graphics, x + 4, y + 4, x + 6, y + 6, 0xff303030);
            fill(graphics, x + 6, y + 6, x + 8, y + 8, 0xff303030);
        }
    }

    private final class BiomeList extends PanelList<BiomeEntry> {
        BiomeList(int width, int height) {
            super(panelX + MARGIN, panelY + LIST_TOP, width, height, ROW_HEIGHT);
            for (BiomeChoice choice : choices) {
                BiomeEntry entry = new BiomeEntry(this, choice);
                addEntry(entry);
                if (choice == selected) {
                    super.setSelected(entry);
                }
            }
            if (getSelected() != null && getSelected().choice != choices.get(0)) {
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

    private final class BiomeEntry extends ExtendedList.AbstractListEntry<BiomeEntry> {
        private final BiomeList list;
        private final BiomeChoice choice;

        BiomeEntry(BiomeList list, BiomeChoice choice) {
            this.list = list;
            this.choice = choice;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            list.setSelected(this);
            return true;
        }

        @Override
        public void render(MatrixStack graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            if (hovered && list.getSelected() != this) {
                fill(graphics, left, top, left + width, top + height, 0xff484848);
            }
            itemRenderer.renderAndDecorateItem(choice.icon(), left + 3, top + 1);
            drawLabel(graphics, choice.label(), left + 23, top + 6, width - 25, 0xfff0f0f0, hovered);
        }
    }
}
