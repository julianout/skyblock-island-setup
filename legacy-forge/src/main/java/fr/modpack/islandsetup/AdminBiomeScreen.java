package fr.modpack.islandsetup;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.list.ExtendedList;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.ITextComponent;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class AdminBiomeScreen extends IslandMenuScreen {
    private static final String ADMIN = LANG + "admin.";
    private static final int LIST_TOP = 68;
    private static final int ROW_HEIGHT = 28;

    private final UUID menu;
    private final List<Choice<UUID>> islands;
    private final List<Choice<ResourceLocation>> biomes;
    private Choice<UUID> island;
    private Choice<ResourceLocation> biome;
    private String islandQuery = "";
    private String biomeQuery = "";
    private ITextComponent error;
    private boolean submitting;
    private int leftX;
    private int rightX;
    private int columnWidth;
    private int buttonY;
    private FilterList<UUID> islandList;
    private FilterList<ResourceLocation> biomeList;
    private TextFieldWidget islandSearch;
    private TextFieldWidget biomeSearch;
    private Button apply;

    AdminBiomeScreen(AdminBiomePayloads.Open payload) {
        super(IslandText.translatable(ADMIN + "title"));
        menu = payload.menu();
        islands = payload.islands().stream().map(entry -> new Choice<>(entry.id(), IslandText.literal(entry.name()),
                String.join(", ", entry.members()), new ItemStack(Items.GRASS_BLOCK))).collect(Collectors.toList());
        biomes = payload.biomes().stream().map(id -> new Choice<>(id, biomeName(id.toString(), IslandSetup.biomeName(id)), id.toString(), biomeIcon(id)))
                .sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER)).collect(Collectors.toList());
    }

    @Override
    protected void init() {
        layoutPanel(360, 226);
        columnWidth = (panelWidth - MARGIN * 2 - GAP) / 2;
        leftX = panelX + MARGIN;
        rightX = leftX + columnWidth + GAP;
        buttonY = panelY + panelHeight - 31;
        int listY = panelY + LIST_TOP;
        int listHeight = buttonY - listY - 19;

        islandSearch = addButton(searchBox(leftX, "find_island", islandQuery, value -> {
            islandQuery = value;
            filterIslands();
        }));
        biomeSearch = addButton(searchBox(rightX, "find_biome", biomeQuery, value -> {
            biomeQuery = value;
            filterBiomes();
        }));
        islandList = addPanelList(new FilterList<>(leftX, listY, listHeight, "no_islands", selected -> {
            island = selected;
            selectionChanged();
        }));
        biomeList = addPanelList(new FilterList<>(rightX, listY, listHeight, "no_biomes", selected -> {
            biome = selected;
            selectionChanged();
        }));

        addButton(new Button(leftX, buttonY, Math.min(92, columnWidth), 20,
                IslandText.translatable("gui.cancel"), button -> onClose()));
        apply = addButton(new Button(rightX, buttonY, columnWidth, 20,
                IslandText.translatable(ADMIN + "apply"), button -> submit()));
        filterIslands();
        filterBiomes();
        updateControls();
    }

    private TextFieldWidget searchBox(int x, String key, String value, Consumer<String> responder) {
        ITextComponent label = IslandText.translatable(ADMIN + key);
        TextFieldWidget field = new TextFieldWidget(font, x, panelY + 43, columnWidth, 20, label);
        field.setMaxLength(128);
        field.setValue(value);
        if (value.isEmpty()) {
            field.setSuggestion(label.getString());
        }
        field.setResponder(text -> {
            field.setSuggestion(text.isEmpty() ? label.getString() : null);
            responder.accept(text);
        });
        return field;
    }

    private void filterIslands() {
        islandList.setChoices(filter(islands, islandQuery), island);
    }

    private void filterBiomes() {
        biomeList.setChoices(filter(biomes, biomeQuery), biome);
    }

    private ITextComponent choiceTooltip(Choice<?> choice) {
        IFormattableTextComponent tooltip = choice.name().copy().append("\n").append(choice.detail());
        if (choice.value() instanceof ResourceLocation) {
            ITextComponent description = biomeDescription(choice.value().toString(), IslandText.literal(""));
            if (!description.getString().isEmpty()) {
                tooltip.append("\n").append(description);
            }
        }
        return tooltip;
    }

    private static <T> List<Choice<T>> filter(List<Choice<T>> choices, String query) {
        String text = query.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            return choices;
        }
        return choices.stream().filter(choice -> choice.name().getString().toLowerCase(Locale.ROOT).contains(text)
                || choice.detail().toLowerCase(Locale.ROOT).contains(text)).collect(Collectors.toList());
    }

    @Override
    protected void renderPanel(MatrixStack graphics, int mouseX, int mouseY, float partialTick) {
        super.renderPanel(graphics, mouseX, mouseY, partialTick);
        islandList.render(graphics, mouseX, mouseY, partialTick);
        biomeList.render(graphics, mouseX, mouseY, partialTick);
        font.draw(graphics, IslandText.translatable(ADMIN + "island"), leftX, panelY + 32, PANEL_TEXT);
        font.draw(graphics, IslandText.translatable(ADMIN + "biome"), rightX, panelY + 32, PANEL_TEXT);
        ITextComponent status = error;
        if (status == null) {
            status = island == null || biome == null ? IslandText.translatable(ADMIN + "select")
                    : IslandText.translatable(ADMIN + "selection", island.name(), biome.name());
        }
        int statusY = buttonY - 13;
        boolean hovered = mouseX >= leftX && mouseX < panelX + panelWidth - MARGIN && mouseY >= statusY && mouseY < buttonY;
        drawLabel(graphics, status, leftX, statusY, panelWidth - MARGIN * 2, error == null ? PANEL_DETAILS : ERROR_COLOR, hovered);
    }

    private void selectionChanged() {
        error = null;
        updateControls();
    }

    private void submit() {
        if (submitting || island == null || biome == null) {
            return;
        }
        error = null;
        submitting = true;
        updateControls();
        IslandNetwork.sendToServer(new AdminBiomePayloads.Apply(menu, island.value(), biome.value()));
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
        updateControls();

    }

    private void updateControls() {
        apply.active = !submitting && island != null && biome != null;
        apply.setMessage(IslandText.translatable(ADMIN + (submitting ? "applying" : "apply")));
        islandSearch.setEditable(!submitting);
        biomeSearch.setEditable(!submitting);
        islandList.active = !submitting;
        biomeList.active = !submitting;
    }

    private static final class Choice<T> {
        private final T value;
        private final ITextComponent name;
        private final String detail;
        private final ItemStack icon;

        Choice(T value, ITextComponent name, String detail, ItemStack icon) {
            this.value = value;
            this.name = name;
            this.detail = detail;
            this.icon = icon;
        }

        T value() {
            return value;
        }

        ITextComponent name() {
            return name;
        }

        String detail() {
            return detail;
        }

        ItemStack icon() {
            return icon;
        }
    }

    private final class FilterList<T> extends PanelList<Row<T>> {
        private final ITextComponent empty;
        private final Consumer<Choice<T>> onSelect;

        FilterList(int x, int y, int height, String empty, Consumer<Choice<T>> onSelect) {
            super(x, y, columnWidth, height, ROW_HEIGHT);
            this.empty = IslandText.translatable(ADMIN + empty);
            this.onSelect = onSelect;
        }

        void setChoices(List<Choice<T>> choices, Choice<T> selected) {
            clearEntries();
            Row<T> selectedRow = null;
            for (Choice<T> choice : choices) {
                Row<T> row = new Row<>(this, choice);
                addEntry(row);
                if (choice == selected) {
                    selectedRow = row;
                }
            }
            super.setSelected(selectedRow);
            if (selectedRow == null) {
                setScrollAmount(0);
                if (selected != null) {
                    onSelect.accept(null);
                }
            } else {
                ensureVisible(selectedRow);
            }
        }

        @Override
        public void setSelected(Row<T> row) {
            if (active) {
                super.setSelected(row);
                onSelect.accept(row == null ? null : row.choice);
            }
        }

        @Override
        public void render(MatrixStack graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            if (children().isEmpty()) {
                drawCenteredString(graphics, font, empty, x0 + getWidth() / 2, y0 + 10, 0xffd0d0d0);
            }
        }
    }

    private final class Row<T> extends ExtendedList.AbstractListEntry<Row<T>> {
        private final FilterList<T> list;
        private final Choice<T> choice;

        Row(FilterList<T> list, Choice<T> choice) {
            this.list = list;
            this.choice = choice;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!list.active) {
                return false;
            }
            list.setSelected(this);
            return true;
        }

        @Override
        public void render(MatrixStack graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            if (hovered && list.getSelected() != this) {
                fill(graphics, left, top, left + width, top + height, 0xff484848);
            }
            itemRenderer.renderAndDecorateItem(choice.icon(), left + 3, top + 4);
            drawLabel(graphics, choice.name(), left + 23, top + 3, width - 25, 0xfff0f0f0, false);
            drawLabel(graphics, IslandText.literal(choice.detail()), left + 23, top + 14, width - 25, 0xffbbbbbb, false);
            if (hovered) {
                queueTooltip(choiceTooltip(choice));
            }
        }
    }
}
