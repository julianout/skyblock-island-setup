package fr.modpack.islandsetup;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;

final class AdminBiomeScreen extends IslandMenuScreen {
    private static final String ADMIN = LANG + "admin.";
    private static final int LIST_TOP = 68;
    private static final int ROW_HEIGHT = 28;

    private final UUID menu;
    private final List<Choice<UUID>> islands;
    private final List<Choice<Identifier>> biomes;
    private Choice<UUID> island;
    private Choice<Identifier> biome;
    private String islandQuery = "";
    private String biomeQuery = "";
    private Component error;
    private boolean submitting;
    private int leftX;
    private int rightX;
    private int columnWidth;
    private int buttonY;
    private FilterList<UUID> islandList;
    private FilterList<Identifier> biomeList;
    private EditBox islandSearch;
    private EditBox biomeSearch;
    private Button apply;

    AdminBiomeScreen(AdminBiomePayloads.Open payload) {
        super(Component.translatable(ADMIN + "title"));
        menu = payload.menu();
        islands = payload.islands().stream().map(entry -> new Choice<>(entry.id(), Component.literal(entry.name()),
                String.join(", ", entry.members()), new ItemStack(Items.GRASS_BLOCK))).toList();
        biomes = payload.biomes().stream().map(id -> new Choice<>(id, biomeName(id.toString(), IslandSetup.biomeName(id)), id.toString(), biomeIcon(id)))
                .sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER)).toList();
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

        islandSearch = addRenderableWidget(searchBox(leftX, "find_island", islandQuery, value -> {
            islandQuery = value;
            filterIslands();
        }));
        biomeSearch = addRenderableWidget(searchBox(rightX, "find_biome", biomeQuery, value -> {
            biomeQuery = value;
            filterBiomes();
        }));
        islandList = addRenderableWidget(new FilterList<>(leftX, listY, listHeight, "no_islands", selected -> {
            island = selected;
            selectionChanged();
        }));
        biomeList = addRenderableWidget(new FilterList<>(rightX, listY, listHeight, "no_biomes", selected -> {
            biome = selected;
            selectionChanged();
        }));

        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(leftX, buttonY, Math.min(92, columnWidth), 20).build());
        apply = addRenderableWidget(Button.builder(Component.translatable(ADMIN + "apply"), button -> submit())
                .bounds(rightX, buttonY, columnWidth, 20).build());
        filterIslands();
        filterBiomes();
        updateControls();
    }

    private EditBox searchBox(int x, String key, String value, Consumer<String> responder) {
        Component label = Component.translatable(ADMIN + key);
        var field = new EditBox(font, x, panelY + 43, columnWidth, 20, label);
        field.setMaxLength(128);
        field.setValue(value);
        field.setHint(label);
        field.setResponder(responder);
        return field;
    }

    private void filterIslands() {
        islandList.setChoices(filter(islands, islandQuery), island);
    }

    private void filterBiomes() {
        biomeList.setChoices(filter(biomes, biomeQuery), biome);
    }

    private Component choiceTooltip(Choice<?> choice) {
        var tooltip = choice.name().copy().append("\n").append(choice.detail());
        if (choice.value() instanceof Identifier) {
            Component description = biomeDescription(choice.value().toString(), Component.literal(""));
            if (!description.getString().isEmpty()) {
                tooltip.append("\n").append(description);
            }
        }
        return tooltip;
    }

    private static <T> List<Choice<T>> filter(List<Choice<T>> choices, String query) {
        String text = query.strip().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            return choices;
        }
        return choices.stream().filter(choice -> choice.name().getString().toLowerCase(Locale.ROOT).contains(text)
                || choice.detail().toLowerCase(Locale.ROOT).contains(text)).toList();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, Component.translatable(ADMIN + "island"), leftX, panelY + 32, PANEL_TEXT, false);
        graphics.text(font, Component.translatable(ADMIN + "biome"), rightX, panelY + 32, PANEL_TEXT, false);
        var status = error;
        if (status == null) {
            status = island == null || biome == null ? Component.translatable(ADMIN + "select")
                    : Component.translatable(ADMIN + "selection", island.name(), biome.name());
        }
        int statusY = buttonY - 13;
        boolean hovered = mouseX >= leftX && mouseX < panelX + panelWidth - MARGIN && mouseY >= statusY && mouseY < buttonY;
        drawLabel(graphics, status, leftX, statusY, panelWidth - MARGIN * 2, error == null ? PANEL_DETAILS : ERROR_COLOR,
                hovered, mouseX, mouseY);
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
        ClientPacketDistributor.sendToServer(new AdminBiomePayloads.Apply(menu, island.value(), biome.value()));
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
        updateControls();
        minecraft.getNarrator().saySystemNow(error);
    }

    private void updateControls() {
        apply.active = !submitting && island != null && biome != null;
        apply.setMessage(Component.translatable(ADMIN + (submitting ? "applying" : "apply")));
        islandSearch.setEditable(!submitting);
        biomeSearch.setEditable(!submitting);
        islandList.active = !submitting;
        biomeList.active = !submitting;
    }

    private record Choice<T>(T value, Component name, String detail, ItemStack icon) {
    }

    private final class FilterList<T> extends PanelList<Row<T>> {
        private final Component empty;
        private final Consumer<Choice<T>> onSelect;

        FilterList(int x, int y, int height, String empty, Consumer<Choice<T>> onSelect) {
            super(x, y, columnWidth, height, ROW_HEIGHT);
            this.empty = Component.translatable(ADMIN + empty);
            this.onSelect = onSelect;
        }

        void setChoices(List<Choice<T>> choices, Choice<T> selected) {
            clearEntries();
            Row<T> selectedRow = null;
            for (Choice<T> choice : choices) {
                var row = new Row<>(this, choice);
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
                scrollToEntry(selectedRow);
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
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            if (children().isEmpty()) {
                graphics.centeredText(font, empty, getX() + getWidth() / 2, getY() + 10, 0xffd0d0d0);
            }
        }
    }

    private final class Row<T> extends ObjectSelectionList.Entry<Row<T>> {
        private final FilterList<T> list;
        private final Choice<T> choice;

        Row(FilterList<T> list, Choice<T> choice) {
            this.list = list;
            this.choice = choice;
        }

        @Override
        public Component getNarration() {
            return choice.name();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (!list.active) {
                return false;
            }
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
            graphics.item(choice.icon(), left + 3, top + 4);
            drawLabel(graphics, choice.name(), left + 23, top + 3, width - 25, 0xfff0f0f0, false, mouseX, mouseY);
            drawLabel(graphics, Component.literal(choice.detail()), left + 23, top + 14, width - 25, 0xffbbbbbb, false, mouseX, mouseY);
            if (hovered) {
                graphics.setTooltipForNextFrame(choiceTooltip(choice), mouseX, mouseY);
            }
        }
    }
}
