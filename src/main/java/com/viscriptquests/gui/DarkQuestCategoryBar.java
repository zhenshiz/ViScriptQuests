package com.viscriptquests.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.*;
import com.lowdragmc.lowdraglib2.gui.ui.elements.*;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.utils.TextUtilities;
import com.viscript_lib.util.RichTextUtil;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.gui.theme.QuestTheme;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.runtime.QuestCategoryData;
import com.viscriptquests.quest.data.runtime.QuestCategoryListData;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** 深色任务书的分类栏。只创建可见页签，目录按需挂载匹配的分类。 */
final class DarkQuestCategoryBar extends UIElement {
    private static final int TAB_WIDTH = 66;
    private static final int TAB_PADDING = 5;
    private static final int FONT_SIZE = 8;
    private static final int ICON_SIZE = 14;
    private static final int ICON_GAP = 4;
    private static final int TOOL_WIDTH = 19;
    private static final int ROW_HEIGHT = 23;
    private final QuestTheme theme;
    private final Function<DisplayIcon, UIElement> icons;
    private final Consumer<String> select;
    private final UIElement strip = new UIElement();
    private final UIElement tabs = new UIElement();
    private final Button previous;
    private final Button next;
    private final Button search;
    private Button all;
    private QuestCategoryListData data;
    private String selected = "";
    private int first, capacity, lastWidth;
    private Dialog dialog;

    DarkQuestCategoryBar(QuestTheme theme, Function<DisplayIcon, UIElement> icons, Consumer<String> select) {
        this.theme = theme;
        this.icons = icons;
        this.select = select;
        setId("quest_book_category_tabs");
        layout(l -> l.width(0).flex(1).heightPercent(100).flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER));
        strip.setId("quest_book_category_scroll");
        strip.layout(l -> l.width(0).flex(1).heightPercent(100).flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER));
        tabs.layout(l -> l.width(0).flex(1).heightPercent(100).flexDirection(FlexDirection.ROW));
        tabs.setOverflowVisible(false);
        previous = tool("previous", "previous_page", Icons.LEFT_ARROW_NO_BAR_S_WHITE, 7, () -> shift(-capacity));
        next = tool("next", "next_page", Icons.RIGHT_ARROW_NO_BAR_S_WHITE, 7, () -> shift(capacity));
        search = tool("search", "category_search", SpriteTexture.of(ViScriptQuests.id("textures/gui/dark/search.png")), 11, this::openDirectory);
        strip.addChildren(previous, tabs, next, search);
        addChild(strip);
        strip.addEventListener(UIEvents.LAYOUT_CHANGED, e -> {
            int width = (int) strip.getContentWidth();
            if (width > 0 && width != lastWidth) {
                lastWidth = width;
                rebuild(true);
            }
        });
        addEventListener(UIEvents.MOUSE_WHEEL, e -> {
            float axis = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
            if (axis != 0 && capacity < categories().size()) {
                shift(axis > 0 ? -1 : 1);
                e.stopPropagation();
            }
        });
    }

    void update(QuestCategoryListData data, String selected, Supplier<UIElement> allIcon) {
        if (this.data == data && this.selected.equals(selected)) return;
        if (this.data != data) {
            if (dialog != null) dialog.close();
            this.data = data;
            if (all != null) removeChild(all);
            all = tab("quest_book_category_all", allIcon.get(), tr("all_categories"), 47, () -> select.accept(""));
            addChildAt(all, 0);
        }
        this.selected = selected;
        mark(all, selected.isEmpty());
        rebuild(true);
    }

    private List<QuestCategoryData> categories() {
        return data.categories;
    }

    private void shift(int by) {
        int to = Mth.clamp(first + by, 0, Math.max(0, categories().size() - capacity));
        if (to == first) return;
        first = to;
        rebuild(false);
    }

    private void rebuild(boolean revealSelection) {
        if (data == null || lastWidth <= 0) return;
        int count = categories().size();
        boolean overflow = count * (long) TAB_WIDTH > lastWidth;
        int room = Math.max(1, lastWidth - (overflow ? 3 * TOOL_WIDTH : 0));
        capacity = Math.max(1, room / TAB_WIDTH);
        first = Mth.clamp(first, 0, Math.max(0, count - capacity));
        if (revealSelection && !selected.isEmpty()) {
            for (int i = 0; i < count; i++) {
                if (!selected.equals(categories().get(i).id)) continue;
                if (i < first || i >= first + capacity) first = Math.max(0, Math.min(i, count - capacity));
                break;
            }
        }
        previous.setDisplay(overflow);
        next.setDisplay(overflow);
        search.setDisplay(overflow);
        setEnabled(previous, first > 0);
        setEnabled(next, first + capacity < count);
        tabs.clearAllChildren();
        int width = Math.min(86, room / Math.max(1, Math.min(count, capacity)));
        for (int i = first; i < Math.min(count, first + capacity); i++) {
            QuestCategoryData category = categories().get(i);
            Button button = tab("quest_book_category_" + i, icons.apply(category.displayIcon),
                    title(category), width, () -> select.accept(category.id));
            mark(button, category.id.equals(selected));
            tabs.addChild(button);
        }
    }

    private void setEnabled(Button button, boolean enabled) {
        button.setActive(enabled);
        button.style(style -> style.opacity(enabled ? 1f : 0.3f));
    }

    private Button tool(String id, String key, SpriteTexture icon, int size, Runnable action) {
        Button button = new Button().noText();
        button.setId("quest_book_category_" + id);
        button.layout(l -> l.width(TOOL_WIDTH).height(22).paddingAll(0).alignItems(AlignItems.CENTER));
        button.style(s -> s.tooltips(tr(key)));
        UIElement graphic = new UIElement();
        graphic.layout(l -> l.width(size).height(size));
        graphic.style(s -> s.backgroundTexture(icon.copy().setColor(theme.secondaryText())));
        graphic.setAllowHitTest(false);
        button.addChild(graphic);
        button.setOnClick(e -> action.run());
        paint(button, false);
        return button;
    }

    private Button tab(String id, UIElement icon, Component name, int width, Runnable action) {
        Button tab = new Button().noText();
        tab.setId(id);
        tab.layout(l -> l.width(width).heightPercent(100).paddingHorizontal(TAB_PADDING).paddingVertical(0)
                .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).gapAll(ICON_GAP)
                .justifyContent(AlignContent.CENTER));
        tab.style(s -> s.tooltips(name));
        icon.layout(l -> l.width(ICON_SIZE).height(ICON_SIZE));
        icon.setAllowHitTest(false);
        Label label = new Label();
        // 页签按文字实际宽度居中整组图文。目录行占满剩余空间，让各行文字从同一列开始。
        boolean fixedTab = width > 0;
        int available = Math.max(0, width - 2 * TAB_PADDING - ICON_SIZE - ICON_GAP);
        label.setText(fixedTab ? fitName(label, name, available) : name);
        label.setOverflowVisible(false);
        label.setAllowHitTest(false);
        label.layout(l -> {
            l.height(16);
            if (fixedTab) l.maxWidth(available);
            else l.width(0).flex(1);
        });
        label.textStyle(s -> s.adaptiveWidth(fixedTab).fontSize(FONT_SIZE).textShadow(false).textWrap(TextWrap.NONE)
                .textAlignVertical(Vertical.CENTER).textColor(theme.secondaryText()));
        tab.addChildren(icon, label);
        tab.setOnClick(e -> action.run());
        return tab;
    }

    private static Component fitName(Label label, Component name, int available) {
        var font = label.getFont();
        int width = available * font.lineHeight / FONT_SIZE;
        if (font.width(name) <= width) return name;
        String dots = "…";
        int room = width - font.width(dots);
        if (room <= 0) return Component.empty();
        String prefix = font.substrByWidth(name, room).getString().stripTrailing();
        return TextUtilities.truncateStyled(name, prefix.length()).copy().append(dots);
    }

    private void paint(Button button, boolean selected) {
        button.buttonStyle(s -> s.baseTexture(selected ? theme.selectedCardBackground() : IGuiTexture.EMPTY)
                .hoverTexture(theme.cardBackground()).pressedTexture(theme.selectedCardBackground()));
    }

    private void mark(Button tab, boolean selected) {
        paint(tab, selected);
        if (selected) tab.addClass("selected");
        else tab.removeClass("selected");
        for (var child : tab.getChildren()) {
            if (child instanceof Label label) label.textStyle(s -> s.textColor(selected ? theme.accentText() : theme.secondaryText()));
        }
        var line = tab.selectId(tab.getId() + "_underline").findFirst().orElseGet(() -> {
            UIElement underline = new UIElement();
            underline.setId(tab.getId() + "_underline");
            underline.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(0).right(0).height(1.5f).bottom(0));
            underline.style(s -> s.backgroundTexture(new ColorRectTexture(theme.accentText())));
            underline.setAllowHitTest(false);
            tab.addChild(underline);
            return underline;
        });
        line.setVisible(selected);
    }

    private void openDirectory() {
        if (dialog != null) return;
        var ui = getModularUI();
        if (ui == null) return;
        Dialog popup = new Dialog().setClickOutsideClose(true);
        dialog = popup;
        boolean closeBookOnEsc = ui.shouldCloseOnEsc();
        ui.shouldCloseOnEsc(false);
        popup.setOnClose(() -> {
            ui.shouldCloseOnEsc(closeBookOnEsc);
            dialog = null;
        });
        popup.setId("quest_category_directory");
        popup.style(s -> s.backgroundTexture(new ColorRectTexture(0x970B0A0A)));
        popup.overlay.layout(l -> l.width(274).maxWidthPercent(90));
        popup.contentContainer.layout(l -> l.paddingAll(8).gapAll(5));
        popup.contentContainer.style(s -> s.backgroundTexture(theme.shellBackground()));
        UIElement top = new UIElement();
        top.layout(l -> l.widthPercent(100).height(21).flexDirection(FlexDirection.ROW).gapAll(4));
        TextField field = new TextField();
        field.setId("quest_category_query");
        field.layout(l -> l.width(0).flex(1).height(21).paddingHorizontal(5));
        field.textFieldStyle(s -> s.fontSize(9).textShadow(false).textColor(theme.primaryText())
                .placeholder(tr("category_search")).focusOverlay(IGuiTexture.EMPTY));
        field.style(s -> s.backgroundTexture(theme.sectionBackground()));
        Button close = new Button().setText(Component.literal("×"));
        close.setId("quest_category_dismiss");
        close.layout(l -> l.width(21).height(21));
        close.textStyle(s -> s.fontSize(12).textColor(theme.primaryText()).textShadow(false));
        close.setOnClick(e -> popup.close());
        paint(close, false);
        top.addChildren(field, close);
        VirtualScrollerView<QuestCategoryData> list = new VirtualScrollerView<>();
        list.setId("quest_category_matches");
        list.layout(l -> l.widthPercent(100).height(ROW_HEIGHT * 7));
        list.scrollerStyle(s -> s.mode(ScrollerMode.VERTICAL).horizontalScrollDisplay(ScrollDisplay.NEVER)
                .verticalScrollDisplay(ScrollDisplay.AUTO).scrollerViewStyle(1));
        list.viewPort.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        list.viewPort.layout(l -> l.paddingAll(0));
        list.viewContainer.layout(l -> l.widthPercent(100));
        list.virtualScrollerViewStyle(s -> s.itemHeightMode(VirtualItemHeightMode.FIXED).estimatedItemHeight(ROW_HEIGHT));
        list.setItemUIProvider(category -> {
            Button row = tab("quest_category_match_" + category.id, icons.apply(category.displayIcon),
                    title(category), 0, () -> chooseFromDirectory(category));
            row.layout(l -> l.widthPercent(100).height(ROW_HEIGHT));
            paint(row, category.id.equals(selected));
            return row;
        });
        Label empty = new Label();
        empty.setId("quest_category_no_match");
        empty.setText(tr("category_not_found"));
        empty.layout(l -> l.widthPercent(100).height(ROW_HEIGHT * 7));
        empty.textStyle(s -> s.textColor(theme.mutedText()).textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER).textShadow(false));
        empty.setDisplay(false);
        list.setItems(categories());
        field.setTextResponder(value -> {
            var matches = matchingCategories(value);
            list.setDisplay(!matches.isEmpty());
            empty.setDisplay(matches.isEmpty());
            list.setItems(matches);
            list.scrollToTop();
        });
        field.addEventListener(UIEvents.KEY_DOWN, e -> {
            if (e.keyCode == GLFW.GLFW_KEY_ENTER && list.getItemCount() > 0) {
                var firstMatch = matchingCategories(field.getValue()).get(0);
                chooseFromDirectory(firstMatch);
                e.stopPropagation();
            }
        });
        popup.contentContainer.addChildren(top, list, empty);
        popup.show(ui);
        field.focus();
    }

    private void chooseFromDirectory(QuestCategoryData category) {
        dialog.close();
        if (category.id.equals(selected)) rebuild(true);
        else select.accept(category.id);
    }

    private List<QuestCategoryData> matchingCategories(String value) {
        String query = value.strip().toLowerCase(Locale.ROOT);
        return query.isEmpty() ? categories() : categories().stream()
                .filter(c -> c.id.toLowerCase(Locale.ROOT).contains(query)
                        || title(c).getString().toLowerCase(Locale.ROOT).contains(query)).toList();
    }

    private static Component title(QuestCategoryData category) {
        return RichTextUtil.parse(category.title == null || category.title.isBlank() ? category.id : category.title);
    }

    private static Component tr(String key) {
        return Component.translatable("viscript_quests.quest_book." + key);
    }
}
