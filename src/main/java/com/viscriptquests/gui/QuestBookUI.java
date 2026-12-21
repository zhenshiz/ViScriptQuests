package com.viscriptquests.gui;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.*;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import com.lowdragmc.lowdraglib2.syncdata.ISubscription;
import com.lowdragmc.lowdraglib2.math.Size;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.viscript_lib.util.RichTextUtil;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.compat.ponder.PonderCompat;
import com.viscriptquests.config.ClientConfig;
import com.viscriptquests.gui.theme.QuestTheme;
import com.viscriptquests.network.c2s.C2SPayload;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.runtime.*;
import com.viscriptquests.util.QuestFileHelper;
import dev.vfyjxf.taffy.style.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 玩家任务书。书本主题使用固定 480×380 坐标系，深色主题使用全屏分类导航与双栏布局；
 * 两种主题的任务与进度操作都由同一套运行时数据驱动。
 */
public class QuestBookUI extends UIElement {
    private static final int BOOK_WIDTH = 480;
    private static final int BOOK_HEIGHT = 380;
    private static final float MAX_SCREEN_WIDTH_RATIO = 0.80f;
    private static final float MAX_SCREEN_HEIGHT_RATIO = 0.90f;

    private static final int CATEGORY_X = 13;
    private static final int CATEGORY_Y = 68;
    private static final int CATEGORY_HEIGHT = 18;
    private static final int CATEGORY_GAP = 5;
    private static final int CATEGORIES_PER_PAGE = 5;

    private static final int QUEST_LIST_X = 51;
    private static final int QUEST_LIST_Y = 63;
    private static final int QUEST_LIST_WIDTH = 167;
    private static final int QUEST_LIST_HEIGHT = 274;
    private static final int QUEST_SUMMARY_HEIGHT = 40;
    private static final int QUEST_GROUP_GAP = 4;
    private static final int SUB_TASK_SPRITE_HEIGHT = 12;
    private static final int SUB_TASK_HEIGHT = 16;

    private static final int DETAIL_X = 252;
    private static final int DETAIL_Y = 38;
    private static final int DETAIL_WIDTH = 188;
    private static final int DETAIL_HEIGHT = 314;

    private static final int TEXT_DARK = 0xFF61382F;
    private static final int TEXT_BLACK = 0xFF000000;
    private static final int TEXT_MUTED = 0xFF8A6657;
    private static final int TEXT_GREEN = 0xFF4D702F;
    private static final int TEXT_RED = 0xFF9A352E;
    private static final int TEXT_SELECTED = 0xFFFFD85A;

    private static final float FONT_TITLE = 9.0f;
    private static final float FONT_NORMAL = 8.0f;
    private static final float FONT_SMALL = 7.0f;

    private static final ItemStack DEFAULT_ICON = new ItemStack(Items.WRITABLE_BOOK);

    private static final IGuiTexture BOOK_BACKGROUND = sprite("book.png");
    private static final IGuiTexture QUEST_LIST_HEADER = sprite("quest_list_header.png");
    private static final IGuiTexture QUEST_TITLE_DECORATION = sprite("quest_title_decoration.png");
    private static final IGuiTexture QUEST_SUMMARY_BACKGROUND =
            spriteRegion("quest_list_entry.png", 0, 0, QUEST_LIST_WIDTH, QUEST_SUMMARY_HEIGHT);
    private static final IGuiTexture SUB_TASK_BACKGROUND =
            spriteRegion("quest_list_entry.png", 0, QUEST_SUMMARY_HEIGHT, QUEST_LIST_WIDTH, SUB_TASK_SPRITE_HEIGHT);
    private static final IGuiTexture OBJECTIVE_ICON_FRAME = sprite("objective_icon_frame.png");
    private static final IGuiTexture REWARD_ICON_FRAME = sprite("reward_icon_frame.png");
    private static final IGuiTexture SECTION_BACKGROUND_SHORT = sprite("section_background_short.png");
    private static final IGuiTexture SECTION_BACKGROUND_TALL = sprite("section_background_tall.png");
    private static final IGuiTexture DESCRIPTION_ICON = sprite("icon/quest_description.png");
    private static final IGuiTexture OBJECTIVES_ICON = sprite("icon/icon_task.png");
    private static final IGuiTexture REWARDS_ICON = sprite("icon/quest_reward.png");
    private static final IGuiTexture BUTTON_DEFAULT = borderedSprite("button/button_default.png", 3);
    private static final IGuiTexture BUTTON_HOVER = borderedSprite("button/button_hover.png", 3);
    private static final IGuiTexture BUTTON_HOLD = borderedSprite("button/button_hold.png", 3);
    private static final IGuiTexture STATUS_BOOKMARK = borderedSprite("tag/status_bookmark.png", 3);
    private static final IGuiTexture STATUS_BOOKMARK_SELECTED = borderedSprite("tag/status_bookmark_selected.png", 3);

    private QuestPlayerData playerData;
    private QuestCategoryListData categoryData;
    private String selectedCategoryId = "";
    private PlayerQuestState selectedQuest;
    private String selectedStepId = "";
    private int categoryPage;
    private final Set<String> collapsedQuestIds = new HashSet<>();
    private final Set<String> collapsedCategoryIds = new HashSet<>();
    private final Map<UIElement, ItemStack> recipeLookupItems = new IdentityHashMap<>();
    private final QuestTheme theme;
    private QuestStatusFilter statusFilter = QuestStatusFilter.ACTIVE;

    private UIElement categoryListPanel;
    private Button categoryPager;
    private DarkQuestCategoryBar darkCategories;
    private UIElement statusFilterPanel;
    private Button activeFilterButton;
    private Button completedFilterButton;
    private UIElement statusSelectionUnderline;
    private ISubscription statusUnderlineTransition;
    private boolean statusUnderlineInitialized;
    private QuestStatusFilter lastAnimatedStatus;
    private ScrollerView questListView;
    private Label questListEmptyLabel;
    private UIElement detailPanel;
    private UIElement bookElement;
    private ISubscription detailTransition;
    private ISubscription selectedHighlightTransition;

    public QuestBookUI(QuestBookData bookData) {
        this.playerData = bookData == null || bookData.playerData == null
                ? new QuestPlayerData()
                : bookData.playerData;
        this.categoryData = bookData == null || bookData.categoryData == null
                ? new QuestCategoryListData()
                : bookData.categoryData;
        this.theme = QuestTheme.current();
        selectedCategoryId = QuestCategoryData.normalizeId(playerData.lastViewedCategoryId);
        categoryPage = Math.max(0, categoryIndex(selectedCategoryId)) / CATEGORIES_PER_PAGE;
        buildUI();
    }

    public void syncBookData(QuestBookData bookData) {
        categoryData = bookData == null || bookData.categoryData == null
                ? new QuestCategoryListData()
                : bookData.categoryData;
        syncPlayerData(bookData == null ? null : bookData.playerData);
    }

    /**
     * 更新任务进度与状态，同时保留当前浏览的分类、任务和分类分页。
     *
     * @param data 服务端同步的玩家任务数据；为 <code>null</code> 时清空任务展示
     */
    public void syncPlayerData(QuestPlayerData data) {
        String selectedQuestId = selectedQuest == null ? "" : selectedQuest.questId;
        playerData = data == null ? new QuestPlayerData() : data;
        selectedQuest = playerData.findQuest(selectedQuestId).orElse(null);
        ensureSelectedCategory();
        ensureSelectedEntry();
        reloadCategoryTabs();
        reloadQuestList();
        reloadDetail();
        if (!theme.isClassicBook()) updateStatusFilterButtons();
    }

    /**
     * 获取命中元素所属目标行的真实物品，按钮和非物品目标不提供查询物品。
     *
     * @param hoveredElement 经过界面命中检测的鼠标悬停元素
     * @return 可查询的目标物品；未命中目标时返回空物品栈
     */
    public ItemStack getRecipeLookupItem(UIElement hoveredElement) {
        for (var element = hoveredElement; element != null; element = element.getParent()) {
            if (element instanceof Button) return ItemStack.EMPTY;
            var item = recipeLookupItems.get(element);
            if (item != null) return item;
        }
        return ItemStack.EMPTY;
    }

    private void buildUI() {
        layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(AlignContent.CENTER);
        });
        style(style -> style.backgroundTexture(new ColorRectTexture(theme.rootOverlay())));

        if (theme.isClassicBook()) {
            bookElement = texturedPanel(BOOK_BACKGROUND);
            bookElement.setId("quest_book_panel");
            bookElement.layout(layout -> {
                layout.width(BOOK_WIDTH);
                layout.height(BOOK_HEIGHT);
            });
            addChild(bookElement);

            buildCategoryTabs(bookElement);
            buildQuestList(bookElement);
            buildDetailPanel(bookElement);
            buildStatusFilters(bookElement, true);
        } else {
            buildGlassDarkUI();
        }
        // 初次构建直接显示首个任务，动画只用于用户主动切换分类、状态或任务。
        refreshAll(false);
    }

    /** 构建深色任务书。分类、状态及追踪操作固定，长列表、正文和奖励分别滚动。 */
    private void buildGlassDarkUI() {
        bookElement = texturedPanel(theme.shellBackground());
        bookElement.setId("quest_book_panel_glass_dark");
        bookElement.layout(l -> l.widthPercent(91).heightPercent(89).maxWidth(820).maxHeight(480)
                .flexDirection(FlexDirection.COLUMN).paddingAll(1));
        addChild(bookElement);

        UIElement header = texturedPanel(theme.headerBackground());
        header.setId("quest_book_header");
        header.layout(l -> l.widthPercent(100).height(34).flexDirection(FlexDirection.ROW)
                .alignItems(AlignItems.CENTER).paddingHorizontal(10).gapAll(5));
        UIElement icon = createDisplayIcon(DisplayIcon.item("minecraft:book"), Component.empty());
        icon.setId("quest_book_icon");
        icon.layout(l -> l.width(18).height(18));
        Label title = label(Component.translatable("viscript_quests.quest_book.title"), 12, QuestTheme.HEADING);
        title.setId("quest_book_title");
        title.setOverflowVisible(false);
        title.layout(l -> l.height(23).maxWidth(82).marginRight(7));
        title.textStyle(s -> s.adaptiveWidth(true).textWrap(TextWrap.HOVER_ROLL).textAlignVertical(Vertical.CENTER));
        darkCategories = new DarkQuestCategoryBar(theme, image -> createDisplayIcon(image, Component.empty()), this::selectCategory);
        Button close = actionButton(Component.literal("×"));
        close.setId("quest_book_close");
        close.layout(l -> l.width(19).height(20).paddingAll(0));
        close.textStyle(s -> s.fontSize(13));
        close.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY).hoverTexture(theme.cardBackground()));
        close.style(s -> s.tooltips(Component.translatable("gui.close")));
        close.setOnClick(event -> {
            var screen = Minecraft.getInstance().screen;
            if (screen != null) screen.onClose();
        });
        header.addChildren(icon, title, darkCategories, close);
        bookElement.addChildren(header, darkDivider());

        UIElement body = new UIElement();
        body.layout(l -> l.widthPercent(100).height(0).flex(1).flexDirection(FlexDirection.ROW));
        UIElement sidebar = texturedPanel(theme.panelBackground());
        sidebar.layout(l -> l.widthPercent(30).minWidth(145).maxWidth(221).heightPercent(100)
                .paddingHorizontal(8).paddingTop(3).paddingBottom(6).gapAll(3).flexDirection(FlexDirection.COLUMN));
        buildStatusFilters(sidebar, false);
        questListView = new ScrollerView();
        questListView.setId("quest_book_list");
        questListView.layout(l -> l.widthPercent(100).height(0).flex(1));
        configureVerticalScroller(questListView, 0, 0);
        questListEmptyLabel = centeredLabel(Component.translatable("viscript_quests.quest_book.empty_filter"),
                8, theme.mutedText());
        questListEmptyLabel.setId("quest_book_list_empty");
        questListEmptyLabel.layout(l -> l.positionType(TaffyPosition.ABSOLUTE)
                .left(0).top(0).widthPercent(100).heightPercent(100).paddingAll(10));
        questListEmptyLabel.textStyle(s -> s.textWrap(TextWrap.WRAP));
        questListEmptyLabel.setAllowHitTest(false);
        questListEmptyLabel.setDisplay(false);
        questListView.viewPort.addChild(questListEmptyLabel);
        sidebar.addChild(questListView);

        UIElement spine = texturedPanel(theme.divider());
        spine.layout(l -> l.width(0.6f).heightPercent(100));
        detailPanel = new UIElement();
        detailPanel.setId("quest_book_detail");
        detailPanel.layout(l -> l.width(0).flex(1).heightPercent(100).flexDirection(FlexDirection.COLUMN));
        body.addChildren(sidebar, spine, detailPanel);
        bookElement.addChild(body);
    }

    private UIElement darkDivider() {
        UIElement line = texturedPanel(theme.divider());
        line.layout(l -> l.widthPercent(100).height(0.6f));
        line.setAllowHitTest(false);
        return line;
    }

    private UIElement darkIcon(String name, int size, int color) {
        UIElement icon = texturedPanel(sprite("dark/" + name + ".png").setColor(color));
        icon.layout(l -> l.width(size).height(size));
        icon.setAllowHitTest(false);
        return icon;
    }

    private void nextCategoryPage() {
        int maxPage = maxCategoryPage();
        if (maxPage <= 0) {
            return;
        }
        categoryPage = categoryPage >= maxPage ? 0 : categoryPage + 1;
        reloadCategoryTabs();
    }

    private void buildCategoryTabs(UIElement book) {
        categoryListPanel = place(new UIElement(), CATEGORY_X, CATEGORY_Y, 30,
                CATEGORIES_PER_PAGE * (CATEGORY_HEIGHT + CATEGORY_GAP));
        categoryListPanel.layout(layout -> {
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(CATEGORY_GAP);
        });
        book.addChild(categoryListPanel);

        categoryPager = new Button().noText();
        categoryPager.setId("quest_book_category_pager");
        categoryPager.buttonStyle(style -> style
                .baseTexture(SpriteTexture.of(QuestCategoryData.DEFAULT_TAB_BACKGROUND))
                .hoverTexture(SpriteTexture.of(QuestCategoryData.DEFAULT_SELECTED_TAB_BACKGROUND))
                .pressedTexture(SpriteTexture.of(QuestCategoryData.DEFAULT_SELECTED_TAB_BACKGROUND)));
        place(categoryPager, CATEGORY_X, CATEGORY_Y + CATEGORIES_PER_PAGE * (CATEGORY_HEIGHT + CATEGORY_GAP),
                20, CATEGORY_HEIGHT);
        Label pagerText = centeredLabel(Component.literal("»"), FONT_NORMAL, TEXT_DARK);
        pagerText.setAllowHitTest(false);
        categoryPager.addChild(pagerText);
        categoryPager.setOnClick(event -> {
            nextCategoryPage();
        });
        book.addChild(categoryPager);
    }

    private void buildStatusFilters(UIElement parent, boolean classic) {
        statusFilterPanel = new UIElement();
        statusFilterPanel.setId("quest_book_status_filters");
        statusFilterPanel.layout(layout -> {
            if (classic) {
                layout.positionType(TaffyPosition.ABSOLUTE);
                layout.right(36);
                layout.top(BOOK_HEIGHT - 20);
                layout.width(76);
                layout.height(28);
            } else {
                layout.widthPercent(100).height(25);
            }
            layout.flexDirection(FlexDirection.ROW);
            layout.gapAll(classic ? 4 : 0);
        });
        activeFilterButton = createStatusFilterButton("viscript_quests.quest_book.status.active");
        activeFilterButton.setId("quest_book_status_active");
        completedFilterButton = createStatusFilterButton("viscript_quests.quest_book.status.completed");
        completedFilterButton.setId("quest_book_status_completed");
        statusFilterPanel.addChildren(activeFilterButton, completedFilterButton);
        if (!classic) {
            statusSelectionUnderline = texturedPanel(new ColorRectTexture(theme.accentText()));
            statusSelectionUnderline.setId("quest_book_status_underline");
            statusSelectionUnderline.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                    .left(0).bottom(0).widthPercent(50).height(1.5f));
            statusSelectionUnderline.setAllowHitTest(false);
            statusFilterPanel.addChild(statusSelectionUnderline);
        }
        parent.addChild(statusFilterPanel);
        updateStatusFilterButtons();
    }

    private Button createStatusFilterButton(String translationKey) {
        Button button = new Button();
        button.setText(Component.translatable(translationKey));
        button.style(style -> style.tooltips(Component.translatable(translationKey)));
        button.layout(layout -> {
            if (theme.isClassicBook()) {
                layout.width(36).height(24);
                layout.paddingHorizontal(2);
                layout.paddingTop(2);
                layout.paddingBottom(7);
            } else layout.widthPercent(50).height(25).paddingAll(0);
        });
        button.setOnClick(event -> {
            QuestStatusFilter next = button == activeFilterButton
                    ? QuestStatusFilter.ACTIVE : QuestStatusFilter.COMPLETED;
            if (statusFilter != next) {
                statusFilter = next;
                selectedQuest = null;
                selectedStepId = "";
                refreshAll();
            }
        });
        return button;
    }

    private void updateStatusFilterButtons() {
        if (activeFilterButton == null || completedFilterButton == null) {
            return;
        }
        if (!theme.isClassicBook()) {
            int active = 0, completed = 0;
            for (var quest : getFilteredQuests()) {
                for (var task : quest.taskProgresses) {
                    if (task.status == TaskStatus.COMPLETED || task.status == TaskStatus.SKIPPED) completed++;
                    else if (quest.status != QuestStatus.COMPLETED && task.status != TaskStatus.HIDDEN
                            && task.status != TaskStatus.LOCKED) active++;
                }
            }
            activeFilterButton.setText(Component.translatable("viscript_quests.quest_book.status.active").append("  " + active));
            completedFilterButton.setText(Component.translatable("viscript_quests.quest_book.status.completed").append("  " + completed));
        }
        updateStatusFilterButton(activeFilterButton, statusFilter == QuestStatusFilter.ACTIVE);
        updateStatusFilterButton(completedFilterButton, statusFilter == QuestStatusFilter.COMPLETED);
    }

    private void updateStatusFilterButton(Button button, boolean selected) {
        if (!theme.isClassicBook()) {
            if (selected) button.addClass("selected");
            else button.removeClass("selected");
            button.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY).hoverTexture(theme.cardBackground())
                    .pressedTexture(theme.selectedCardBackground()));
            button.text.layout(l -> l.width(0).flex(1).minWidth(0));
            button.text.setOverflowVisible(false);
            button.textStyle(s -> s.fontSize(8).textShadow(false).adaptiveWidth(false)
                    .textColor(selected ? theme.accentText() : theme.secondaryText())
                    .textAlignHorizontal(Horizontal.CENTER).textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HOVER_ROLL));
            if (selected) moveStatusSelectionUnderline();
            return;
        }
        IGuiTexture normal = theme.isClassicBook() ? STATUS_BOOKMARK : theme.buttonBase();
        IGuiTexture selectedTexture = theme.isClassicBook() ? STATUS_BOOKMARK_SELECTED : theme.buttonHover();
        if (selected) button.addClass("selected");
        else button.removeClass("selected");
        if (theme.isClassicBook()) button.layout(layout -> layout.height(selected ? 28 : 24));
        button.buttonStyle(style -> style
                .baseTexture(selected ? selectedTexture : normal)
                .hoverTexture(selectedTexture)
                .pressedTexture(theme.isClassicBook() ? STATUS_BOOKMARK_SELECTED : theme.buttonPressed()));
        button.textStyle(style -> style
                .textColor(theme.isClassicBook() ? selected ? TEXT_SELECTED : 0xFFF2DBB2 : theme.primaryText())
                .fontSize(theme.isClassicBook() ? FONT_SMALL : 8)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(theme.isClassicBook() ? TextWrap.WRAP : TextWrap.HIDE));
    }

    private void moveStatusSelectionUnderline() {
        if (statusSelectionUnderline == null || lastAnimatedStatus == statusFilter) return;
        lastAnimatedStatus = statusFilter;
        if (statusUnderlineTransition != null) statusUnderlineTransition.unsubscribe();
        var target = Transform2D.identity().translatePercent(statusFilter == QuestStatusFilter.COMPLETED ? 100 : 0, 0);
        if (!statusUnderlineInitialized || !ClientConfig.ENABLE_QUEST_UI_ANIMATIONS.get()) {
            statusSelectionUnderline.getStyle().transform2D(target);
            statusUnderlineInitialized = true;
        } else {
            statusUnderlineTransition = statusSelectionUnderline.animation().duration(0.20f)
                    .ease(Eases.QUART_OUT).style(PropertyRegistry.TRANSFORM_2D, target).start();
        }
    }

    private void buildQuestList(UIElement book) {
        UIElement header = place(new UIElement(), QUEST_LIST_X, 47, QUEST_LIST_WIDTH, 15);
        UIElement decoration = place(texturedPanel(QUEST_LIST_HEADER), 0, 5, 113, 9);
        decoration.setAllowHitTest(false);
        header.addChild(decoration);

        Label title = place(label(Component.translatable("viscript_quests.quest_book.quest_list"), FONT_TITLE,
                TEXT_DARK), 10, 3, 145, 11);
        title.setAllowHitTest(false);
        header.addChild(title);
        book.addChild(header);

        questListView = place(new ScrollerView(), QUEST_LIST_X, QUEST_LIST_Y, QUEST_LIST_WIDTH, QUEST_LIST_HEIGHT);
        configureVerticalScroller(questListView, 0, 0);
        book.addChild(questListView);
    }

    private void buildDetailPanel(UIElement book) {
        detailPanel = place(new UIElement(), DETAIL_X, DETAIL_Y, DETAIL_WIDTH, DETAIL_HEIGHT);
        book.addChild(detailPanel);
    }

    private void refreshAll() {
        refreshAll(true);
    }

    private void refreshAll(boolean animateDetail) {
        ensureSelectedCategory();
        ensureSelectedEntry();
        reloadCategoryTabs();
        reloadQuestList();
        if (animateDetail) {
            animateDetailTransition();
        } else {
            reloadDetail();
        }
        updateStatusFilterButtons();
    }

    private void ensureSelectedCategory() {
        categoryPage = Math.clamp(categoryPage, 0, maxCategoryPage());
        if (!theme.isClassicBook()) {
            if (findCategory(selectedCategoryId) == null) selectedCategoryId = "";
            return;
        }
        if (categoryData.categories.isEmpty()) {
            selectedCategoryId = "";
            return;
        }
        if (findCategory(selectedCategoryId) == null) {
            selectedCategoryId = categoryData.categories.getFirst().id;
            categoryPage = 0;
        }
    }

    private void ensureSelectedEntry() {
        if (!theme.isClassicBook()) {
            List<QuestListEntry> entries = getQuestListEntries();
            QuestListEntry entry = entries.stream()
                    .filter(candidate -> selectedQuest != null
                            && candidate.quest.questId.equals(selectedQuest.questId)
                            && candidate.stepId().equals(selectedStepId))
                    .findFirst().orElseGet(() -> entries.stream()
                            .filter(candidate -> isTrackedTask(candidate.quest, candidate.task))
                            .findFirst().orElse(entries.isEmpty() ? null : entries.getFirst()));
            selectedQuest = entry == null ? null : entry.quest;
            selectedStepId = entry == null ? "" : entry.stepId();
            return;
        }
        if (selectedQuest == null || selectedStepId == null || selectedStepId.isBlank()) {
            selectedQuest = null;
            selectedStepId = "";
            return;
        }

        QuestListEntry selected = getQuestListEntries().stream()
                .filter(entry -> entry.quest.questId.equals(selectedQuest.questId)
                        && entry.stepId().equals(selectedStepId))
                .findFirst()
                .orElse(null);
        if (selected == null) {
            selectedQuest = null;
            selectedStepId = "";
            return;
        }
        selectedQuest = selected.quest;
        selectedStepId = selected.stepId();
    }

    private void selectCategory(String categoryId) {
        float previousSelectedY = selectedQuestRowY();
        selectedCategoryId = QuestCategoryData.normalizeId(categoryId);
        int index = categoryIndex(selectedCategoryId);
        if (index >= 0) categoryPage = index / CATEGORIES_PER_PAGE;
        selectedQuest = null;
        selectedStepId = "";
        refreshAll();
        animateSelectedQuestFrom(previousSelectedY);
        if (!selectedCategoryId.equals(playerData.lastViewedCategoryId)) {
            playerData.lastViewedCategoryId = selectedCategoryId;
            RPCPacketDistributor.rpcToServer(C2SPayload.SAVE_QUEST_BOOK_CATEGORY, selectedCategoryId);
        }
    }

    private void selectEntry(QuestListEntry entry) {
        float previousSelectedY = selectedQuestRowY();
        selectedQuest = entry.quest;
        selectedStepId = entry.stepId();
        reloadQuestList();
        animateDetailTransition();
        animateSelectedQuestFrom(previousSelectedY);
    }

    private void toggleQuestCollapsed(PlayerQuestState quest) {
        if (!collapsedQuestIds.add(quest.questId)) {
            collapsedQuestIds.remove(quest.questId);
        }
        reloadQuestList();
    }

    private void reloadCategoryTabs() {
        if (!theme.isClassicBook()) {
            darkCategories.update(categoryData, selectedCategoryId, this::createAllCategoryIcon);
            return;
        }
        categoryPage = Math.clamp(categoryPage, 0, maxCategoryPage());
        categoryListPanel.clearAllChildren();
        for (QuestCategoryData category : pagedCategories()) {
            boolean selected = category.id.equals(selectedCategoryId);
            Button tab = new Button().noText();
            tab.setId("quest_book_category_" + categoryIndex(category.id));
            IGuiTexture normalTexture = SpriteTexture.of(category.tabBackgroundLocation(false));
            IGuiTexture selectedTexture = SpriteTexture.of(category.tabBackgroundLocation(true));
            tab.buttonStyle(style -> style
                    .baseTexture(selected ? selectedTexture : normalTexture)
                    .hoverTexture(selectedTexture)
                    .pressedTexture(selectedTexture));
            tab.layout(layout -> {
                layout.width(selected ? 30 : 20);
                layout.height(CATEGORY_HEIGHT);
            });
            String categoryTitle = category.title == null || category.title.isBlank() ? category.id : category.title;
            tab.style(style -> style.tooltips(richText(categoryTitle)));
            tab.setOnClick(event -> selectCategory(category.id));

            UIElement icon = createDisplayIcon(category.displayIcon, Component.empty());
            place(icon, 5, 2, 14, 14);
            icon.setAllowHitTest(false);
            tab.addChild(icon);
            categoryListPanel.addChild(tab);
        }

        int maxPage = maxCategoryPage();
        categoryPager.setVisible(maxPage > 0);
        if (maxPage > 0) {
            categoryPager.style(style -> style.tooltips(Component.literal(
                    (categoryPage + 1) + "/" + (maxPage + 1))));
        }
    }

    /** 创建深色主题分类和任务展开使用的紧凑箭头。 */
    private UIElement glassCollapseArrow(boolean collapsed, int color) {
        UIElement arrow = texturedPanel((collapsed ? Icons.RIGHT_ARROW_NO_BAR : Icons.DOWN_ARROW_NO_BAR)
                .copy().setColor(color));
        arrow.layout(layout -> layout.width(10).height(10));
        arrow.setAllowHitTest(false);
        return arrow;
    }

    private void reloadGlassQuestList() {
        List<QuestListGroup> groups = getQuestListGroups();
        if (!selectedCategoryId.isEmpty()) {
            questListEmptyLabel.setDisplay(groups.isEmpty());
            for (QuestListGroup group : groups) addGlassQuestGroup(questListView.viewContainer, group);
            return;
        }
        // 按配置顺序分组。同一任务出现在多个分类时，沿用首个显式归属，避免为每行遍历全部分类。
        var categories = categoryData.categories;
        Map<String, List<QuestListGroup>> categorized = new HashMap<>();
        Map<String, String> assignment = new HashMap<>();
        for (QuestCategoryData category : categories) {
            categorized.put(category.id, new ArrayList<>());
            for (String id : category.questIds) assignment.putIfAbsent(id, category.id);
        }
        List<QuestListGroup> other = new ArrayList<>();
        for (QuestListGroup group : groups) {
            String id = assignment.getOrDefault(QuestFileHelper.normalizeQuestId(group.quest.questId),
                    QuestCategoryData.normalizeId(group.quest.categoryId));
            categorized.getOrDefault(id, other).add(group);
        }
        boolean hasVisibleCategory = false;
        for (int i = 0; i <= categories.size(); i++) {
            QuestCategoryData category = i < categories.size() ? categories.get(i) : null;
            String categoryId = category == null ? "" : category.id;
            var inCategory = categorized.getOrDefault(categoryId, other);
            if (inCategory.isEmpty() && (category == null || !category.showWhenEmpty)) continue;
            hasVisibleCategory = true;
            Button heading = new Button().noText();
            heading.setId("quest_book_category_group_" + (category == null ? "uncategorized" : i));
            heading.addClass("quest-category-group");
            heading.buttonStyle(style -> style.baseTexture(theme.headerBackground())
                    .hoverTexture(theme.cardBackground()).pressedTexture(theme.buttonPressed()));
            heading.layout(layout -> layout.widthPercent(100).height(22)
                    .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).paddingHorizontal(5).gapAll(3));
            boolean collapsed = collapsedCategoryIds.contains(categoryId);
            if (collapsed) heading.addClass("collapsed");
            UIElement arrow = glassCollapseArrow(collapsed, theme.accentText());
            UIElement icon = createDisplayIcon(category == null ? null : category.displayIcon, Component.empty());
            icon.layout(layout -> layout.width(13).height(13));
            Component categoryTitle = category == null
                    ? Component.translatable("viscript_quests.quest_book.uncategorized")
                    : richText(category.title == null || category.title.isBlank() ? category.id : category.title);
            Label title = label(categoryTitle, 8, theme.accentText());
            title.layout(layout -> layout.width(0).flex(1).height(16));
            title.setOverflowVisible(false);
            title.textStyle(style -> style.textWrap(TextWrap.HIDE).textAlignVertical(Vertical.CENTER));
            title.setAllowHitTest(false);
            heading.style(s -> s.tooltips(categoryTitle));
            heading.addChildren(icon, title, arrow);
            heading.setOnClick(event -> {
                if (!collapsedCategoryIds.add(categoryId)) collapsedCategoryIds.remove(categoryId);
                reloadQuestList();
            });
            questListView.addScrollViewChild(heading);
            if (!collapsed && !inCategory.isEmpty()) {
                UIElement contents = new UIElement();
                contents.layout(layout -> layout.widthPercent(100).paddingLeft(2)
                        .flexDirection(FlexDirection.COLUMN).gapAll(0));
                for (QuestListGroup group : inCategory) addGlassQuestGroup(contents, group);
                questListView.addScrollViewChild(contents);
            }
        }
        questListEmptyLabel.setDisplay(!hasVisibleCategory);
    }

    private void addGlassQuestGroup(UIElement parent, QuestListGroup group) {
        if (!parent.getChildren().isEmpty()) parent.addChild(darkDivider());
        parent.addChild(createGlassQuestSummary(group.quest));
        if (collapsedQuestIds.contains(group.quest.questId)) return;
        UIElement steps = new UIElement();
        steps.layout(layout -> layout.widthPercent(100).paddingBottom(3)
                .flexDirection(FlexDirection.COLUMN).gapAll(0));
        for (TaskProgress task : group.tasks) steps.addChild(createGlassSubTaskEntry(new QuestListEntry(group.quest, task)));
        parent.addChild(steps);
    }

    private QuestCategoryData categoryForQuest(PlayerQuestState quest) {
        return categoryData.categories.stream().filter(category -> category.containsQuest(quest.questId))
                .findFirst().orElseGet(() -> findCategory(quest.categoryId));
    }

    private void reloadQuestList() {
        questListView.clearAllScrollViewChildren();
        if (!theme.isClassicBook()) {
            reloadGlassQuestList();
            return;
        }
        boolean firstGroup = true;
        for (QuestListGroup group : getQuestListGroups()) {
            if (!firstGroup) {
                questListView.addScrollViewChild(createQuestGroupSpacer());
            }
            firstGroup = false;
            questListView.addScrollViewChild(createQuestSummary(group.quest));
            if (!collapsedQuestIds.contains(group.quest.questId)) {
                for (TaskProgress task : group.tasks) {
                    questListView.addScrollViewChild(createSubTaskEntry(new QuestListEntry(group.quest, task)));
                }
            }
        }
    }

    private UIElement createQuestGroupSpacer() {
        UIElement spacer = new UIElement();
        spacer.layout(layout -> {
            if (theme.isClassicBook()) {
                layout.width(QUEST_LIST_WIDTH);
            } else {
                layout.widthPercent(100);
            }
            layout.height(QUEST_GROUP_GAP);
        });
        spacer.setAllowHitTest(false);
        return spacer;
    }

    private UIElement createQuestSummary(PlayerQuestState quest) {
        if (!theme.isClassicBook()) {
            return createGlassQuestSummary(quest);
        }
        UIElement row = texturedPanel(QUEST_SUMMARY_BACKGROUND);
        row.layout(layout -> {
            layout.width(QUEST_LIST_WIDTH);
            layout.height(QUEST_SUMMARY_HEIGHT);
        });
        row.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.CLICK,
                event -> toggleQuestCollapsed(quest));

        UIElement iconFrame = place(texturedPanel(OBJECTIVE_ICON_FRAME), 10, 5, 22, 22);
        UIElement icon = place(createDisplayIcon(quest.icon, Component.empty()), 3, 3, 16, 16);
        icon.setAllowHitTest(false);
        iconFrame.addChild(icon);
        iconFrame.setAllowHitTest(false);
        row.addChild(iconFrame);

        String questTitle = quest.title == null || quest.title.isBlank() ? quest.questId : quest.title;
        Label title = place(label(richText(questTitle), FONT_NORMAL, TEXT_DARK), 39, 5, 116, 10);
        title.textStyle(style -> style.textWrap(TextWrap.HIDE));
        title.setAllowHitTest(false);
        row.addChild(title);

        String subtitleText = quest.subtitle == null ? "" : quest.subtitle;
        Label subtitle = place(label(richText(subtitleText), FONT_SMALL, TEXT_MUTED), 39, 16, 116, 9);
        subtitle.textStyle(style -> style.textWrap(TextWrap.HIDE));
        subtitle.setAllowHitTest(false);
        row.addChild(subtitle);
        return row;
    }

    private UIElement createGlassQuestSummary(PlayerQuestState quest) {
        Button row = new Button().noText();
        row.setId("quest_group_" + quest.questId);
        row.addClass("quest-group");
        boolean collapsed = collapsedQuestIds.contains(quest.questId);
        if (collapsed) row.addClass("collapsed");
        row.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(theme.cardBackground()).pressedTexture(theme.selectedCardBackground()));
        boolean hasSubtitle = quest.subtitle != null && !quest.subtitle.isBlank();
        row.layout(l -> l.widthPercent(100).height(hasSubtitle ? 32 : 26)
                .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).paddingHorizontal(2).gapAll(5));
        row.setOnClick(event -> toggleQuestCollapsed(quest));
        UIElement tile = texturedPanel(theme.sectionBackground());
        tile.layout(l -> l.width(20).height(20).alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER));
        UIElement icon = createDisplayIcon(quest.icon, Component.empty());
        icon.layout(l -> l.width(16).height(16));
        tile.addChild(icon);
        tile.setAllowHitTest(false);
        UIElement textColumn = new UIElement();
        textColumn.layout(l -> l.width(0).flex(1).flexDirection(FlexDirection.COLUMN));
        textColumn.setAllowHitTest(false);
        Component questTitle = richText(quest.title == null || quest.title.isBlank() ? quest.questId : quest.title);
        Label title = label(questTitle, 9, theme.primaryText());
        title.layout(l -> l.widthPercent(100).height(12));
        title.textStyle(s -> s.textWrap(TextWrap.HIDE).textAlignVertical(Vertical.CENTER));
        textColumn.addChild(title);
        if (hasSubtitle) {
            Label subtitle = label(richText(quest.subtitle), 7, theme.mutedText());
            subtitle.layout(l -> l.widthPercent(100).height(10));
            subtitle.textStyle(s -> s.textWrap(TextWrap.HIDE).textAlignVertical(Vertical.CENTER));
            textColumn.addChild(subtitle);
            row.style(s -> s.tooltips(questTitle, richText(quest.subtitle)));
        } else row.style(s -> s.tooltips(questTitle));
        row.addChildren(tile, textColumn, glassCollapseArrow(collapsed, theme.mutedText()));
        return row;
    }

    private UIElement createSubTaskEntry(QuestListEntry entry) {
        if (!theme.isClassicBook()) {
            return createGlassSubTaskEntry(entry);
        }
        boolean selected = selectedQuest != null
                && selectedQuest.questId.equals(entry.quest.questId)
                && selectedStepId.equals(entry.stepId());
        UIElement row = texturedPanel(SUB_TASK_BACKGROUND);
        row.setId("quest_step_" + entry.stepId());
        row.layout(layout -> {
            layout.width(QUEST_LIST_WIDTH);
            layout.height(SUB_TASK_HEIGHT);
        });
        row.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.CLICK, event -> selectEntry(entry));

        UIElement content = new UIElement();
        content.layout(layout -> {
            layout.widthPercent(100);
            layout.height(SUB_TASK_SPRITE_HEIGHT);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.paddingHorizontal(4);
            layout.gapAll(3);
        });
        row.addChild(content);

        Label title = label(entry.title(), FONT_SMALL, selected ? TEXT_SELECTED : TEXT_DARK);
        title.layout(layout -> {
            layout.width(0);
            layout.flex(1);
            layout.minWidth(20);
            layout.height(10);
        });
        title.textStyle(style -> style
                .textAlignVertical(Vertical.CENTER)
                .textWrap(TextWrap.HIDE));
        title.setAllowHitTest(false);
        content.addChild(title);

        Label status = label(entry.statusName(), FONT_SMALL, TEXT_BLACK);
        status.layout(layout -> {
            layout.height(12);
            layout.paddingHorizontal(5);
        });
        status.style(style -> style.backgroundTexture(
                SpriteTexture.of(entry.task.status.getTagTexture()).setBorder(2)));
        status.textStyle(style -> style
                .adaptiveWidth(true)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(TextWrap.NONE));
        status.setAllowHitTest(false);
        content.addChild(status);
        return row;
    }

    private UIElement createGlassSubTaskEntry(QuestListEntry entry) {
        boolean selected = selectedQuest != null && selectedQuest.questId.equals(entry.quest.questId)
                && selectedStepId.equals(entry.stepId());
        Button row = new Button().noText();
        row.setId("quest_step_" + entry.stepId());
        row.addClass("quest-step");
        if (selected) row.addClass("selected");
        row.buttonStyle(style -> style.baseTexture(IGuiTexture.EMPTY)
                .hoverTexture(selected ? theme.glassSelectedTask() : theme.cardBackground())
                .pressedTexture(theme.selectedCardBackground()));
        row.layout(layout -> layout.widthPercent(100).height(20)
                .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).paddingHorizontal(7).gapAll(5));
        row.setOnClick(event -> selectEntry(entry));
        row.style(style -> style.tooltips(entry.title()));
        if (selected) {
            UIElement selection = texturedPanel(theme.glassSelectedTask());
            selection.setId("quest_step_" + entry.stepId() + "_selection");
            selection.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                    .left(0).top(0).widthPercent(100).heightPercent(100));
            selection.setAllowHitTest(false);
            UIElement accent = texturedPanel(new ColorRectTexture(theme.accentText()));
            accent.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                    .left(0).top(0).width(2).heightPercent(100));
            accent.setAllowHitTest(false);
            selection.addChild(accent);
            row.addChild(selection);
        }
        row.addChild(darkIcon(selected ? "selected" : "diamond", 8, selected ? theme.accentText() : 0xFFAC8B56));
        Label title = label(entry.title(), 8, selected ? QuestTheme.HEADING : theme.primaryText());
        title.layout(l -> l.width(0).flex(1).height(16));
        title.textStyle(s -> s.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
        title.setAllowHitTest(false);
        row.addChild(title);
        boolean tracked = isTrackedTask(entry.quest, entry.task) && entry.task.status == TaskStatus.ACTIVE;
        if (tracked || entry.task.status != TaskStatus.ACTIVE) {
            if (tracked) row.addChild(darkIcon("pin", 7, theme.accentText()));
            int color = switch (entry.task.status) {
                case FAILED -> theme.dangerText();
                case COMPLETED -> QuestTheme.SUCCESS;
                default -> tracked ? theme.accentText() : theme.mutedText();
            };
            Label status = label(tracked ? Component.translatable("viscript_quests.quest_book.tracked") : entry.statusName(), 7, color);
            status.layout(l -> l.height(14).maxWidth(48));
            status.textStyle(s -> s.adaptiveWidth(true).textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HIDE));
            status.setAllowHitTest(false);
            row.addChild(status);
        }
        return row;
    }

    private void reloadDetail() {
        reloadDetail(false);
    }

    /**
     * 在任务内容切换时先淡出旧内容，再重建详情并淡入新内容。详情面板本身不参与布局动画，
     * 因此快速连续点击任务时只会保留最后一次切换的内容。
     */
    private void animateDetailTransition() {
        if (detailPanel == null) {
            return;
        }
        if (detailTransition != null) {
            detailTransition.unsubscribe();
            detailTransition = null;
        }
        if (theme.isClassicBook() || !ClientConfig.ENABLE_QUEST_UI_ANIMATIONS.get()) {
            reloadDetail();
            detailPanel.style(style -> style.opacity(1f));
            return;
        }
        detailTransition = detailPanel.animation()
                .duration(0.08f)
                .ease(Eases.QUAD_IN)
                .style(PropertyRegistry.OPACITY, 0f)
                .onFinished(element -> {
                    reloadDetail();
                    animateIn(element, 0f);
                })
                .start();
    }

    private void reloadDetail(boolean animate) {
        recipeLookupItems.clear();
        detailPanel.clearAllChildren();
        TaskProgress task = getSelectedTask(selectedQuest);
        if (selectedQuest == null || task == null) {
            if (!theme.isClassicBook()) {
                Label empty = centeredLabel(Component.translatable("viscript_quests.quest_book.empty_hint"),
                        9, theme.mutedText());
                empty.setId("quest_book_detail_empty");
                detailPanel.addChild(empty);
            }
            return;
        }
        addTaskDetail(selectedQuest, task);
        if (animate) {
            animateIn(detailPanel, 0.02f);
        }
    }

    private void addTaskDetail(PlayerQuestState quest, TaskProgress task) {
        if (!theme.isClassicBook()) {
            addGlassTaskDetail(quest, task);
            return;
        }
        var banner = theme.taskBanner(task.darkBanner);
        if (banner == IGuiTexture.EMPTY) {
            addDetailTitle(richText(taskTitle(task)), richText(task.subtitle));
        } else {
            addIllustratedBookTitle(quest, task, banner);
        }

        List<Component> description = new ArrayList<>();
        if (task.description != null) {
            for (String line : task.description) {
                if (line != null && !line.isBlank()) {
                    description.add(richText(line));
                }
            }
        }
        if (description.isEmpty() && task.subtitle != null && !task.subtitle.isBlank()) {
            description.add(richText(task.subtitle));
        }
        if (description.isEmpty()) {
            description.add(taskHint(task));
        }
        addDescription(description);
        addObjectives(quest, task);
        addRewards(rewardsForStep(quest, task.stepId));
        addTrackButton(quest, task);
    }

    private void addGlassTaskDetail(PlayerQuestState quest, TaskProgress task) {
        addGlassHeading(quest, task);
        UIElement body = new UIElement();
        body.layout(l -> l.widthPercent(100).height(0).flex(1).paddingHorizontal(14).paddingBottom(8)
                .flexDirection(FlexDirection.COLUMN));
        detailPanel.addChild(body);

        ScrollerView content = new ScrollerView();
        content.setId("quest_book_detail_content");
        content.layout(l -> l.widthPercent(100).height(0).flex(1).marginVertical(5));
        configureVerticalScroller(content, 0, 3);
        if (task.description != null) {
            for (String line : task.description) {
                if (line == null || line.isBlank()) continue;
                Label paragraph = wrappedLabel(richText(line), theme.secondaryText());
                paragraph.textStyle(s -> s.fontSize(8));
                paragraph.layout(l -> l.minHeight(12));
                content.addScrollViewChild(paragraph);
            }
        }

        UIElement objectives = new UIElement();
        objectives.setId("quest_objectives");
        objectives.layout(l -> l.widthPercent(100).flexDirection(FlexDirection.COLUMN));
        int completed = 0, total = 0;
        for (int i = 0; i < task.objectives.size(); i++) {
            var objective = task.objectives.get(i);
            if (objective == null || !objective.isVisibleInTaskBook()) continue;
            if (total++ > 0) objectives.addChild(darkDivider());
            if (objective.isCompleted()) completed++;
            objectives.addChild(createGlassObjectiveRow(quest, task, i, objective));
        }
        Component count = total > 0 ? Component.translatable("viscript_quests.quest_book.objective_count", completed, total) : null;
        objectives.addChildAt(glassHeading("goals", "objectives_label", count), 0);
        if (total == 0) {
            Component hint = task.objectives.isEmpty() ? taskHint(task)
                    : Component.translatable("viscript_quests.quest_book.no_objectives");
            objectives.addChild(wrappedLabel(hint, theme.mutedText()));
        }
        content.addScrollViewChild(objectives);
        body.addChild(content);

        List<RewardDisplay> rewards = rewardsForStep(quest, task.stepId);
        if (!rewards.isEmpty()) {
            body.addChild(glassHeading("chest", "step_rewards", null));
            ScrollerView rewardScroller = new ScrollerView();
            rewardScroller.setId("quest_book_rewards");
            rewardScroller.layout(l -> l.widthPercent(100).height(27));
            configureHorizontalScroller(rewardScroller, 0, 15);
            for (RewardDisplay reward : rewards) rewardScroller.addScrollViewChild(createRewardSlot(reward));
            body.addChild(rewardScroller);
        }
        if (task.status == TaskStatus.ACTIVE) {
            body.addChild(darkDivider());
            UIElement footer = new UIElement();
            footer.layout(l -> l.widthPercent(100).height(26).paddingTop(5)
                    .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).justifyContent(AlignContent.FLEX_END));
            boolean tracked = isTrackedTask(quest, task);
            Button track = actionButton(Component.translatable(tracked
                    ? "viscript_quests.quest_book.untrack_task_button" : "viscript_quests.quest_book.track_task_button"));
            track.setId("quest_book_track");
            track.layout(l -> l.minWidth(68).height(19).paddingHorizontal(6).alignItems(AlignItems.CENTER).gapAll(2));
            track.textStyle(s -> s.textColor(QuestTheme.HEADING));
            track.addChildAt(darkIcon("pin", 8, tracked ? theme.accentText() : theme.mutedText()), 0);
            track.setOnClick(event -> toggleTrackedTask(quest, task));
            footer.addChild(track);
            body.addChild(footer);
        }
    }

    private void addGlassHeading(PlayerQuestState quest, TaskProgress task) {
        var banner = theme.taskBanner(task.darkBanner);
        boolean illustrated = banner != IGuiTexture.EMPTY;
        boolean subtitle = task.subtitle != null && !task.subtitle.isBlank();
        UIElement heading = texturedPanel(new ColorRectTexture(QuestTheme.BANNER_BASE));
        heading.setId("quest_book_heading");
        heading.layout(l -> l.widthPercent(100).height(illustrated ? 62 : subtitle ? 55 : 45)
                .alignItems(AlignItems.CENTER).flexDirection(FlexDirection.ROW_REVERSE));
        float titleSize = 16;
        Label title = headingLine(richText(taskTitle(task)), titleSize, 21, QuestTheme.HEADING);
        title.setId("quest_book_detail_title");
        UIElement text = new UIElement();
        text.layout(l -> l.widthPercent(100).paddingHorizontal(14).flexDirection(FlexDirection.COLUMN).gapAll(2));
        if (illustrated) {
            // 保持短标题的原有比例。长标题向右扩展，题图只在渐隐区与文字栏重叠。
            text.layout(l -> l.width(headingTextWidth(title, titleSize) + 30).minWidthPercent(57).maxWidthPercent(75));
            UIElement art = texturedPanel(banner);
            art.setId("quest_book_dark_banner");
            art.layout(l -> l.width(0).flex(1).heightPercent(100).marginLeftPercent(-12));
            art.setAllowHitTest(false);
            heading.addChild(art);
        }
        QuestCategoryData category = selectedCategoryId.isEmpty() ? categoryForQuest(quest) : findCategory(selectedCategoryId);
        Component categoryName = category == null ? Component.translatable("viscript_quests.quest_book.uncategorized")
                : richText(category.title == null || category.title.isBlank() ? category.id : category.title);
        Component breadcrumb = categoryName.copy().append("  /  ")
                .append(richText(quest.title == null || quest.title.isBlank() ? quest.questId : quest.title));
        text.addChild(headingLine(breadcrumb, 8, 12, 0xFFD2B78F));
        text.addChild(title);
        if (subtitle) text.addChild(headingLine(richText(task.subtitle), 8, 12, theme.secondaryText()));
        heading.addChild(text);
        detailPanel.addChildren(heading, darkDivider());
    }

    private Label headingLine(Component content, float size, int height, int color) {
        Label line = label(content, size, color);
        line.layout(l -> l.widthPercent(100).height(height));
        line.setOverflowVisible(false);
        line.textStyle(s -> s.textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HOVER_ROLL));
        return line;
    }

    // 挂载之前样式尚未解析，直接使用传给标题的字号测量。
    private float headingTextWidth(Label line, float fontSize) {
        var font = line.getFont();
        return font.width(line.getText()) * fontSize / font.lineHeight;
    }

    private UIElement glassHeading(String icon, String key, Component count) {
        UIElement row = new UIElement();
        row.layout(l -> l.widthPercent(100).height(16).flexDirection(FlexDirection.ROW)
                .alignItems(AlignItems.CENTER).gapAll(6));
        Label title = label(Component.translatable("viscript_quests.quest_book." + key), 9, theme.accentText());
        title.layout(l -> l.height(14));
        title.textStyle(s -> s.adaptiveWidth(true).textAlignVertical(Vertical.CENTER));
        UIElement rule = darkDivider();
        rule.layout(l -> l.width(0).flex(1));
        row.addChildren(darkIcon(icon, 11, theme.accentText()), title, rule);
        if (count != null) {
            Label progress = label(count, 8, theme.mutedText());
            progress.setId("quest_book_objective_count");
            progress.layout(l -> l.height(14));
            progress.textStyle(s -> s.adaptiveWidth(true).textAlignVertical(Vertical.CENTER));
            row.addChild(progress);
        }
        return row;
    }

    private boolean hasBatchSubmission(TaskObjectiveProgress objective) {
        return objective.manualSubmitRequired && !objective.hasPonderView() && !hasTooltipText(objective.submitButtonText);
    }

    private UIElement createGlassObjectiveRow(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                              TaskObjectiveProgress objective) {
        UIElement row = new UIElement();
        if (!objective.recipeLookupItem.isEmpty()) recipeLookupItems.put(row, objective.recipeLookupItem);
        row.setId("quest_objective_" + objectiveIndex);
        row.layout(l -> l.widthPercent(100).minHeight(30).paddingVertical(3)
                .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER).gapAll(7));
        UIElement tile = texturedPanel(theme.sectionBackground());
        tile.layout(l -> l.width(21).height(21).alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER));
        UIElement icon = createDisplayIcon(objective.displayIcon, objectiveTooltip(objective));
        icon.setId("quest_objective_icon_" + objectiveIndex);
        icon.layout(l -> l.width(16).height(16));
        tile.addChild(icon);
        row.addChild(tile);

        boolean done = objective.isCompleted();
        boolean batch = hasBatchSubmission(objective);
        boolean customProgress = objective.progressTextOverride != null && !objective.progressTextOverride.isBlank();
        boolean numeric = !done && !customProgress && !objective.hasPonderView()
                && (batch || !objective.manualSubmitRequired) && !objective.isFailureCondition();
        UIElement values = new UIElement();
        values.layout(l -> l.width(0).flex(1).gapAll(3).flexDirection(FlexDirection.COLUMN));
        UIElement line = new UIElement();
        line.layout(l -> l.widthPercent(100).minHeight(12).flexDirection(FlexDirection.ROW)
                .gapAll(5).alignItems(AlignItems.CENTER));
        Label hint = wrappedLabel(objectiveTooltip(objective), objective.isFailureCondition()
                ? theme.dangerText() : objective.isOptional() ? theme.mutedText() : theme.primaryText());
        hint.layout(l -> l.width(0).flex(1).minHeight(11));
        hint.textStyle(s -> s.fontSize(8.5f).textAlignVertical(Vertical.CENTER));
        line.addChild(hint);
        int current = Math.max(0, objective.currentAmount);
        int required = Math.max(1, objective.requiredAmount);
        if (numeric || customProgress || (objective.isFailureCondition() && !done)) {
            Component quantity = customProgress ? Component.literal(objective.progressTextOverride)
                    : Component.translatable(batch ? "viscript_quests.quest_book.submitted" : "viscript_quests.quest_book.progress_short",
                            current, required);
            Label amount = label(quantity, 8, batch ? theme.accentText() : theme.secondaryText());
            amount.setId("quest_amount_" + objectiveIndex);
            amount.setOverflowVisible(false);
            amount.layout(l -> l.height(13).maxWidthPercent(48));
            amount.textStyle(s -> s.adaptiveWidth(true).textAlignVertical(Vertical.CENTER).textWrap(TextWrap.HOVER_ROLL));
            line.addChild(amount);
        }
        values.addChild(line);
        if (numeric) {
            UIElement meter = texturedPanel(new ColorRectTexture(0xFF484643));
            meter.layout(l -> l.widthPercent(100).height(2.5f));
            UIElement fill = texturedPanel(new ColorRectTexture(batch ? theme.accentText() : 0xFFDCA85C));
            fill.layout(l -> l.widthPercent(Math.min(1f, (float) current / required) * 100).heightPercent(100));
            meter.addChild(fill);
            values.addChild(meter);
        }
        row.addChild(values);

        boolean action = objective.hasPonderView() || (task.status == TaskStatus.ACTIVE
                && objective.manualSubmitRequired && objective.isActive());
        if (action) {
            addObjectiveAction(row, quest, task, objectiveIndex, objective);
        } else {
            boolean failed = done && objective.isFailureCondition();
            Component state = done ? Component.translatable(failed ? "viscript_quests.quest_book.status.failed"
                    : "viscript_quests.quest_book.status.completed")
                    : numeric && required > 1 && current < required
                        ? Component.translatable("viscript_quests.quest_book.remaining", required - current)
                        : Component.translatable("viscript_quests.quest_book.status.active");
            UIElement status = new UIElement();
            status.layout(l -> l.minWidth(52).height(16).flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER)
                    .justifyContent(AlignContent.CENTER).gapAll(3));
            if (done && !failed) status.addChild(darkIcon("done", 9, QuestTheme.SUCCESS));
            Label stateLabel = label(state, 8, failed ? theme.dangerText() : done ? QuestTheme.SUCCESS : theme.mutedText());
            stateLabel.layout(l -> l.height(14));
            stateLabel.textStyle(s -> s.adaptiveWidth(true).textAlignVertical(Vertical.CENTER));
            status.addChild(stateLabel);
            row.addChild(status);
        }
        return row;
    }

    /** 复用书页顶部的留白。长标题优先占用题图宽度，描述和目标保持原位。 */
    private void addIllustratedBookTitle(PlayerQuestState quest, TaskProgress task, IGuiTexture banner) {
        var heading = place(new UIElement(), 3, 9, DETAIL_WIDTH - 6, 30);
        heading.setId("quest_book_heading");
        float titleSize = 12;
        var title = headingLine(richText(taskTitle(task)), titleSize, 15, TEXT_DARK);
        title.setId("quest_book_detail_title");
        float naturalWidth = headingTextWidth(title, titleSize);
        float textWidth = Math.clamp(naturalWidth + 2, 88, 138);
        if (naturalWidth > textWidth - 2) {
            title.textStyle(s -> s.fontSize(Math.max(FONT_NORMAL, titleSize * (textWidth - 2) / naturalWidth)));
        }

        var art = place(texturedPanel(banner), textWidth + 2, 0, DETAIL_WIDTH - 8 - textWidth, 30);
        art.setId("quest_book_classic_banner");
        art.setAllowHitTest(false);
        boolean subtitle = task.subtitle != null && !task.subtitle.isBlank();
        var parent = richText(quest.title == null || quest.title.isBlank() ? quest.questId : quest.title);
        heading.addChildren(art, place(headingLine(parent, FONT_SMALL, 9, TEXT_MUTED), 0, subtitle ? -1 : 2, textWidth, 9),
                place(title, 0, subtitle ? 7 : 12, textWidth, 15));
        if (subtitle) {
            heading.addChild(place(headingLine(richText(task.subtitle), FONT_SMALL, 8, TEXT_MUTED), 0, 22, textWidth, 8));
        }
        var rule = place(texturedPanel(new ColorRectTexture(0xFF986344)), 3, 39, DETAIL_WIDTH - 6, 1);
        rule.setAllowHitTest(false);
        detailPanel.addChildren(heading, rule);
    }

    private void addDetailTitle(Component titleText, Component subtitleText) {
        UIElement decoration = place(texturedPanel(QUEST_TITLE_DECORATION), 15, 10, 159, 16);
        decoration.setAllowHitTest(false);
        detailPanel.addChild(decoration);

        Label title = place(centeredLabel(titleText, FONT_TITLE, TEXT_DARK), 25, 12, 139, 12);
        title.setId("quest_book_detail_title");
        title.textStyle(style -> style.textWrap(TextWrap.HOVER_ROLL));
        detailPanel.addChild(title);

        if (hasTooltipText(subtitleText)) {
            Label subtitle = place(centeredLabel(subtitleText, FONT_SMALL, TEXT_MUTED), 25, 27, 139, 9);
            subtitle.textStyle(style -> style.textWrap(TextWrap.HOVER_ROLL));
            detailPanel.addChild(subtitle);
        }
    }

    private void addDescription(List<Component> lines) {
        addSectionHeader(DESCRIPTION_ICON, "viscript_quests.quest_book.description_label", 44);
        UIElement card = place(texturedPanel(SECTION_BACKGROUND_SHORT), 0, 62, 188, 42);
        ScrollerView scroller = place(new ScrollerView(), 8, 4, 172, 34);
        configureVerticalScroller(scroller, 0, 1);
        for (Component line : lines) {
            Label text = wrappedLabel(line, TEXT_DARK);
            scroller.addScrollViewChild(text);
        }
        card.addChild(scroller);
        detailPanel.addChild(card);
    }

    private void addObjectives(PlayerQuestState quest, TaskProgress task) {
        addSectionHeader(OBJECTIVES_ICON, "viscript_quests.quest_book.objectives_label", 115);
        UIElement card = place(texturedPanel(SECTION_BACKGROUND_TALL), 0, 133, 188, 72);
        ScrollerView scroller = place(new ScrollerView(), 8, 3, 172, 66);
        scroller.setId("quest_objectives");
        configureVerticalScroller(scroller, 0, 1);

        if (task.objectives.isEmpty()) {
            scroller.addScrollViewChild(wrappedLabel(taskHint(task), TEXT_DARK));
        } else {
            for (int i = 0; i < task.objectives.size(); i++) {
                TaskObjectiveProgress objective = task.objectives.get(i);
                if (objective == null || !objective.isVisibleInTaskBook()) {
                    continue;
                }
                scroller.addScrollViewChild(createObjectiveRow(quest, task, i, objective));
            }
        }
        card.addChild(scroller);
        detailPanel.addChild(card);
    }

    private UIElement createObjectiveRow(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                         TaskObjectiveProgress objective) {
        UIElement row = new UIElement();
        if (!objective.recipeLookupItem.isEmpty()) {
            recipeLookupItems.put(row, objective.recipeLookupItem);
        }
        row.setId("quest_objective_" + objectiveIndex);
        row.layout(layout -> {
            layout.width(172);
            layout.minHeight(22);
            layout.flexDirection(FlexDirection.ROW);
            layout.wrap(FlexWrap.WRAP);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(3);
        });

        UIElement iconFrame = texturedPanel(OBJECTIVE_ICON_FRAME);
        iconFrame.layout(layout -> layout.width(22).height(22));
        UIElement icon = place(createDisplayIcon(objective.displayIcon, objectiveTooltip(objective)), 3, 3, 16, 16);
        icon.setId("quest_objective_icon_" + objectiveIndex);
        iconFrame.addChild(icon);
        row.addChild(iconFrame);

        Label objectiveText = label(richText(objective.progressHintWithType()), FONT_SMALL, objectiveTextColor(objective));
        objectiveText.layout(layout -> {
            layout.width(0);
            layout.flex(1);
            layout.minWidth(60);
            layout.minHeight(20);
        });
        objectiveText.textStyle(style -> style
                .adaptiveHeight(true)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(TextWrap.WRAP));
        row.addChild(objectiveText);

        addObjectiveAction(row, quest, task, objectiveIndex, objective);
        return row;
    }

    private void addRewards(List<RewardDisplay> rewards) {
        addSectionHeader(REWARDS_ICON, "viscript_quests.quest_book.rewards_label", 217);
        ScrollerView rewardScroller = place(new ScrollerView(), 0, 238, 188, 28);
        configureHorizontalScroller(rewardScroller, 0, 8);
        for (RewardDisplay reward : rewards) {
            rewardScroller.addScrollViewChild(createRewardSlot(reward));
        }
        detailPanel.addChild(rewardScroller);
    }

    private UIElement createRewardSlot(RewardDisplay reward) {
        Component tooltip = reward == null ? Component.empty() : richText(reward.displayText());
        if (!theme.isClassicBook()) {
            UIElement card = new UIElement();
            card.layout(layout -> layout.height(24).gapAll(4)
                    .flexDirection(FlexDirection.ROW).alignItems(AlignItems.CENTER));
            UIElement icon = createDisplayIcon(reward == null ? null : reward.icon, tooltip);
            icon.layout(layout -> layout.width(16).height(16));
            Label title = label(tooltip, 8, theme.primaryText());
            title.layout(layout -> layout.height(16));
            title.textStyle(style -> style.adaptiveWidth(true).textAlignVertical(Vertical.CENTER));
            card.addChildren(icon, title);
            return card;
        }
        UIElement frame = texturedPanel(REWARD_ICON_FRAME);
        frame.layout(layout -> layout.width(24).height(24));
        if (hasTooltipText(tooltip)) {
            frame.style(style -> style.tooltips(tooltip));
        }
        DisplayIcon rewardIcon = reward == null ? null : reward.icon;
        UIElement icon = place(createDisplayIcon(rewardIcon, tooltip), 4, 4, 16, 16);
        frame.addChild(icon);
        return frame;
    }

    private void addTrackButton(PlayerQuestState quest, TaskProgress task) {
        if (task.status != TaskStatus.ACTIVE) {
            return;
        }
        boolean tracked = isTrackedTask(quest, task);
        Button button = actionButton(Component.translatable(tracked
                ? "viscript_quests.quest_book.untrack_task_button"
                : "viscript_quests.quest_book.track_task_button"));
        place(button, 110, 294, 78, 18);
        button.text.layout(layout -> {
            layout.width(0);
            layout.flex(1);
            layout.heightPercent(100);
        });
        button.textStyle(style -> style.adaptiveWidth(false).textWrap(TextWrap.HOVER_ROLL));
        button.setOverflowVisible(false);
        button.text.setOverflowVisible(false);
        button.setOnClick(event -> toggleTrackedTask(quest, task));
        detailPanel.addChild(button);
    }

    private void addObjectiveAction(UIElement row, PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                    TaskObjectiveProgress objective) {
        if (objective.hasPonderView()) {
            row.addChild(createPonderButton(quest, task, objectiveIndex, objective));
        } else if (task.status == TaskStatus.ACTIVE && objective.manualSubmitRequired && objective.isActive()) {
            row.addChild(createSubmitButton(quest, task, objectiveIndex, objective));
        }
    }

    private Button createSubmitButton(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                      TaskObjectiveProgress objective) {
        Component customText = richText(objective.submitButtonText);
        boolean custom = hasTooltipText(customText);
        Button button = objectiveButton(
                custom ? customText : Component.translatable(theme.isClassicBook()
                        ? "viscript_quests.quest_book.submit_task_button" : "viscript_quests.quest_book.submit_short"),
                custom ? customText : Component.translatable("viscript_quests.quest_book.submit_task_button.tooltip"));
        button.setId("quest_objective_submit_" + objectiveIndex);
        button.setOnClick(event -> submitObjective(quest, task, objectiveIndex, objective));
        return button;
    }

    private Button createPonderButton(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                      TaskObjectiveProgress objective) {
        Button button = objectiveButton(
                Component.translatable("viscript_quests.quest_book.view_ponder_button"),
                Component.translatable("viscript_quests.quest_book.view_ponder_button.tooltip",
                        objective.ponderComponentId == null ? "" : objective.ponderComponentId));
        button.setOnClick(event -> viewPonderObjective(quest, task, objectiveIndex, objective));
        return button;
    }

    private Button objectiveButton(Component text, Component tooltip) {
        Button button = actionButton(text);
        button.layout(layout -> layout.maxWidth(82));
        if (!theme.isClassicBook()) {
            button.layout(l -> l.minWidth(52).height(19).paddingHorizontal(5));
            button.buttonStyle(s -> s.baseTexture(new ColorRectTexture(theme.accentText()))
                    .hoverTexture(new ColorRectTexture(0xFFFBD699)).pressedTexture(new ColorRectTexture(0xFFCCA15D)));
            button.textStyle(s -> s.textColor(QuestTheme.BUTTON_INK));
        }
        button.text.layout(layout -> layout.minWidth(0));
        button.textStyle(style -> style.textWrap(TextWrap.HOVER_ROLL));
        button.text.setOverflowVisible(false);
        button.style(style -> style.tooltips(tooltip));
        return button;
    }

    private Button actionButton(Component text) {
        Button button = new Button();
        button.setText(text);
        button.buttonStyle(style -> style
                .baseTexture(theme.isClassicBook() ? BUTTON_DEFAULT : theme.buttonBase())
                .hoverTexture(theme.isClassicBook() ? BUTTON_HOVER : theme.buttonHover())
                .pressedTexture(theme.isClassicBook() ? BUTTON_HOLD : theme.buttonPressed()));
        button.textStyle(style -> style
                .textColor(theme.isClassicBook() ? TEXT_DARK : theme.primaryText())
                .fontSize(theme.isClassicBook() ? FONT_SMALL : 8)
                .textShadow(false)
                .adaptiveWidth(true)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(TextWrap.NONE));
        button.layout(layout -> layout.height(18));
        return button;
    }

    private void addSectionHeader(IGuiTexture iconTexture, String translationKey, int y) {
        UIElement icon = place(texturedPanel(iconTexture), 0, y, 16, 16);
        icon.setAllowHitTest(false);
        detailPanel.addChild(icon);

        Label title = place(label(Component.translatable(translationKey), FONT_TITLE, TEXT_DARK),
                18, y, 170, 16);
        title.textStyle(style -> style.textAlignVertical(Vertical.CENTER));
        title.setAllowHitTest(false);
        detailPanel.addChild(title);
    }

    private void configureVerticalScroller(ScrollerView scroller, int padding, int gap) {
        scroller.scrollerStyle(style -> style
                .mode(ScrollerMode.VERTICAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER)
                .verticalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0));
        scroller.viewPort(view -> view
                .layout(layout -> layout.paddingAll(padding))
                .style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        scroller.viewContainer(view -> view.layout(layout -> {
            layout.widthPercent(100);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(gap);
        }));
    }

    private void configureHorizontalScroller(ScrollerView scroller, int padding, int gap) {
        scroller.scrollerStyle(style -> style
                .mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER)
                .verticalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0));
        scroller.viewPort(view -> view
                .layout(layout -> layout.paddingAll(padding))
                .style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        scroller.viewContainer(view -> view.layout(layout -> {
            layout.heightPercent(100);
            layout.flexDirection(FlexDirection.ROW);
            layout.gapAll(gap);
        }));
    }

    private List<QuestListEntry> getQuestListEntries() {
        List<QuestListEntry> entries = new ArrayList<>();
        for (QuestListGroup group : getQuestListGroups()) {
            for (TaskProgress task : group.tasks) {
                entries.add(new QuestListEntry(group.quest, task));
            }
        }
        return entries;
    }

    private List<QuestListGroup> getQuestListGroups() {
        List<QuestListGroup> groups = new ArrayList<>();
        for (PlayerQuestState quest : getFilteredQuests()) {
            if (statusFilter == QuestStatusFilter.COMPLETED && quest.status != QuestStatus.COMPLETED
                    && quest.taskProgresses.stream().noneMatch(task ->
                    task.status == TaskStatus.COMPLETED || task.status == TaskStatus.SKIPPED)) {
                continue;
            }
            if (statusFilter == QuestStatusFilter.ACTIVE && quest.status == QuestStatus.COMPLETED) {
                continue;
            }
            List<TaskProgress> visibleTasks = quest.taskProgresses.stream()
                    .filter(this::isVisibleTaskInBook)
                    .toList();
            if (!visibleTasks.isEmpty()) {
                groups.add(new QuestListGroup(quest, visibleTasks));
            }
        }
        return groups;
    }

    private List<PlayerQuestState> getFilteredQuests() {
        if (!theme.isClassicBook() && selectedCategoryId.isEmpty()) return playerData.quests;
        List<PlayerQuestState> filtered = new ArrayList<>();
        QuestCategoryData category = findCategory(selectedCategoryId);
        if (category == null) {
            return filtered;
        }
        for (PlayerQuestState quest : playerData.quests) {
            if (category.containsQuest(quest.questId) || selectedCategoryId.equals(quest.categoryId)) {
                filtered.add(quest);
            }
        }
        return filtered;
    }

    private boolean isVisibleTaskInBook(TaskProgress task) {
        if (task.status == TaskStatus.HIDDEN || task.status == TaskStatus.LOCKED) {
            return false;
        }
        return statusFilter == QuestStatusFilter.COMPLETED
                ? task.status == TaskStatus.COMPLETED || task.status == TaskStatus.SKIPPED
                : task.status != TaskStatus.COMPLETED && task.status != TaskStatus.SKIPPED;
    }

    private TaskProgress getSelectedTask(PlayerQuestState quest) {
        if (quest == null || selectedStepId == null || selectedStepId.isBlank()) {
            return null;
        }
        return quest.taskProgresses.stream()
                .filter(task -> task.stepId.equals(selectedStepId))
                .findFirst()
                .orElse(null);
    }

    private List<RewardDisplay> rewardsForStep(PlayerQuestState quest, String stepId) {
        String normalizedStepId = stepId == null ? "" : stepId;
        return quest.rewardDisplays.stream()
                .filter(reward -> normalizedStepId.equals(reward.stepId))
                .toList();
    }

    private boolean isTrackedTask(PlayerQuestState quest, TaskProgress task) {
        return quest.questId.equals(playerData.trackedQuestId)
                && task.stepId.equals(playerData.trackedStepId);
    }

    private void toggleTrackedTask(PlayerQuestState quest, TaskProgress task) {
        boolean tracked = isTrackedTask(quest, task);
        if (!tracked && task.status != TaskStatus.ACTIVE) {
            return;
        }
        playerData.trackedQuestId = tracked ? "" : quest.questId;
        playerData.trackedStepId = tracked ? "" : task.stepId;
        CompoundTag tag = new CompoundTag();
        tag.putString("trackedQuestId", playerData.trackedQuestId == null ? "" : playerData.trackedQuestId);
        tag.putString("trackedStepId", playerData.trackedStepId == null ? "" : playerData.trackedStepId);
        RPCPacketDistributor.rpcToServer(C2SPayload.SAVE_TRACKED_QUEST, tag);
        reloadQuestList();
        reloadDetail();
    }

    private void submitObjective(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                 TaskObjectiveProgress objective) {
        CompoundTag tag = new CompoundTag();
        tag.putString("questId", quest.questId);
        tag.putString("stepId", task.stepId);
        tag.putInt("objectiveIndex", objectiveIndex);
        if (objective.objectiveId != null) tag.putString("objectiveId", objective.objectiveId);
        RPCPacketDistributor.rpcToServer(C2SPayload.SUBMIT_QUEST_TASK, tag);
    }

    private void viewPonderObjective(PlayerQuestState quest, TaskProgress task, int objectiveIndex,
                                     TaskObjectiveProgress objective) {
        if (objective == null || !PonderCompat.open(objective.ponderComponentId)) {
            return;
        }
        if (task.status == TaskStatus.ACTIVE && objective.isActive() && !objective.isFailureCondition()) {
            submitObjective(quest, task, objectiveIndex, objective);
        }
    }

    private List<QuestCategoryData> pagedCategories() {
        int start = categoryPage * CATEGORIES_PER_PAGE;
        int end = Math.min(categoryData.categories.size(), start + CATEGORIES_PER_PAGE);
        return start >= end ? List.of() : categoryData.categories.subList(start, end);
    }

    private int maxCategoryPage() {
        int count = categoryData.categories.size();
        return count <= CATEGORIES_PER_PAGE ? 0 : (count - 1) / CATEGORIES_PER_PAGE;
    }

    private QuestCategoryData findCategory(String categoryId) {
        String normalized = QuestCategoryData.normalizeId(categoryId);
        return categoryData.categories.stream()
                .filter(category -> category.id.equals(normalized))
                .findFirst()
                .orElse(null);
    }

    private int categoryIndex(String categoryId) {
        String normalized = QuestCategoryData.normalizeId(categoryId);
        for (int i = 0; i < categoryData.categories.size(); i++) {
            if (categoryData.categories.get(i).id.equals(normalized)) {
                return i;
            }
        }
        return -1;
    }

    private String taskTitle(TaskProgress task) {
        return task.title == null || task.title.isBlank() ? task.stepId : task.title;
    }

    private Component taskHint(TaskProgress task) {
        Component hint = richText(task.displayTaskHint());
        if (hasTooltipText(hint)) {
            return hint;
        }
        return richText(taskTitle(task));
    }

    private Component objectiveTooltip(TaskObjectiveProgress objective) {
        if (objective == null) {
            return Component.empty();
        }
        Component hint = richText(objective.displayHint());
        if (objective.isRequired()) {
            return hint;
        }
        return hasTooltipText(hint)
                ? objective.objectiveTypeLabel().copy().append(" ").append(hint)
                : objective.objectiveTypeLabel();
    }

    private int objectiveTextColor(TaskObjectiveProgress objective) {
        if (objective.isCompleted()) {
            return theme.isClassicBook() ? TEXT_GREEN : theme.accentText();
        }
        if (objective.isFailureCondition()) {
            return theme.isClassicBook() ? TEXT_RED : theme.dangerText();
        }
        if (objective.isOptional()) {
            return theme.isClassicBook() ? TEXT_MUTED : theme.mutedText();
        }
        return theme.isClassicBook() ? TEXT_DARK : theme.primaryText();
    }

    private void animateIn(UIElement element, float delay) {
        if (element == null) {
            return;
        }
        if (!ClientConfig.ENABLE_QUEST_UI_ANIMATIONS.get()) {
            element.style(style -> style.opacity(1f));
            return;
        }
        element.style(style -> style.opacity(0f));
        ISubscription animationSubscription = element.animation()
                .duration(0.16f)
                .delay(delay)
                .ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.OPACITY, 1f)
                .start();
        if (element == detailPanel) {
            detailTransition = animationSubscription;
        }
    }

    private float selectedQuestRowY() {
        if (theme.isClassicBook() || selectedQuest == null || selectedStepId == null
                || selectedStepId.isBlank() || questListView == null) {
            return Float.NaN;
        }
        String rowId = "quest_step_" + selectedStepId;
        return questListView.selectId(rowId).findFirst()
                .map(this::selectedQuestVisualY)
                .orElse(Float.NaN);
    }

    private float selectedQuestVisualY(UIElement row) {
        float y = row.getPositionY();
        UIElement selection = row.selectId(row.getId() + "_selection").findFirst().orElse(null);
        if (selection == null) {
            return y;
        }
        Transform2D transform = selection.getStyleBag().getComputed(PropertyRegistry.TRANSFORM_2D);
        if (transform == null) {
            return y;
        }
        var translateY = transform.translate().getY();
        return y + (translateY.isPercent() ? translateY.resolve(selection.getSizeHeight()) : translateY.getValue());
    }

    /**
     * 让新选中的任务行从旧任务行的位置滑入，形成选中框移动到目标任务的效果。
     * 列表重建后旧行已经被移除，所以这里只移动新行本身；视觉上选中底板会沿旧位置过渡。
     */
    private void animateSelectedQuestFrom(float previousSelectedY) {
        if (theme.isClassicBook() || !ClientConfig.ENABLE_QUEST_UI_ANIMATIONS.get()
                || Float.isNaN(previousSelectedY) || questListView == null || selectedQuest == null
                || selectedStepId == null || selectedStepId.isBlank()) {
            return;
        }
        String rowId = "quest_step_" + selectedStepId;
        UIElement row = questListView.selectId(rowId).findFirst().orElse(null);
        UIElement selection = row == null ? null
                : row.selectId(rowId + "_selection").findFirst().orElse(null);
        if (row == null || selection == null) {
            return;
        }
        UIEventListener[] layoutListener = new UIEventListener[1];
        layoutListener[0] = event -> {
            row.removeEventListener(UIEvents.LAYOUT_CHANGED, layoutListener[0]);
            float deltaY = previousSelectedY - row.getPositionY();
            if (Math.abs(deltaY) < 0.5f) {
                return;
            }
            if (selectedHighlightTransition != null) {
                selectedHighlightTransition.unsubscribe();
            }
            selection.getStyle().transform2D(Transform2D.identity().translate(0, deltaY));
            selectedHighlightTransition = selection.animation()
                    .duration(0.24f)
                    .ease(Eases.QUART_OUT)
                    .style(PropertyRegistry.TRANSFORM_2D, Transform2D.identity())
                    .start();
        };
        row.addEventListener(UIEvents.LAYOUT_CHANGED, layoutListener[0]);
    }

    private UIElement createDisplayIcon(DisplayIcon displayIcon, Component tooltip) {
        if (displayIcon != null && displayIcon.isTexture()) {
            ResourceLocation location = ResourceLocation.tryParse(displayIcon.getTexture());
            UIElement texture = texturedPanel(location == null ? OBJECTIVES_ICON : SpriteTexture.of(location));
            applyOptionalTooltip(texture, tooltip);
            return texture;
        }
        ItemStack stack = displayIcon == null ? ItemStack.EMPTY : displayIcon.renderItemStack();
        ItemSlot slot = new ItemSlot();
        slot.setItem(stack == null || stack.isEmpty() ? DEFAULT_ICON : stack);
        slot.style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
        slot.slotStyle(style -> style
                .slotOverlay(IGuiTexture.EMPTY)
                .hoverOverlay(IGuiTexture.EMPTY)
                .showItemTooltips(false));
        applyOptionalTooltip(slot, tooltip);
        return slot;
    }

    private UIElement createAllCategoryIcon() {
        DisplayIcon configured = categoryData == null ? null : categoryData.allCategoryIcon;
        if (configured != null && (configured.isTexture()
                ? ResourceLocation.tryParse(configured.getTexture()) != null
                : !configured.renderItemStack().isEmpty())) {
            return createDisplayIcon(configured, Component.empty());
        }
        return texturedPanel(Icons.GRID.copy().setColor(theme.secondaryText()));
    }

    private void applyOptionalTooltip(UIElement element, Component tooltip) {
        if (hasTooltipText(tooltip)) {
            element.style(style -> style.tooltips(tooltip));
        } else {
            element.setAllowHitTest(false);
        }
    }

    private boolean hasTooltipText(Component text) {
        return text != null && !text.getString().isBlank();
    }

    private Component richText(String text) {
        return RichTextUtil.parse(text == null ? "" : text);
    }

    private Component richText(Component text) {
        if (text == null) {
            return Component.empty();
        }
        String value = text.getString();
        return value.indexOf(RichTextUtil.AMPERSAND_FORMAT_PREFIX) >= 0 ? RichTextUtil.parse(value) : text;
    }

    private Label label(Component text, float fontSize, int color) {
        Label label = new Label();
        label.setText(text == null ? Component.empty() : text);
        label.textStyle(style -> style
                .textColor(color)
                .fontSize(fontSize)
                .textShadow(false));
        return label;
    }

    private Label centeredLabel(Component text, float fontSize, int color) {
        Label label = label(text, fontSize, color);
        label.layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        label.textStyle(style -> style
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(TextWrap.HIDE));
        return label;
    }

    private Label wrappedLabel(Component text, int color) {
        Label label = label(text, FONT_SMALL, color);
        label.layout(layout -> {
            layout.widthPercent(100);
            layout.minHeight(9);
        });
        label.textStyle(style -> style
                .textWrap(TextWrap.WRAP)
                .adaptiveHeight(true));
        return label;
    }

    private UIElement texturedPanel(IGuiTexture texture) {
        UIElement panel = new UIElement();
        panel.style(style -> style.backgroundTexture(texture));
        return panel;
    }

    private static IGuiTexture sprite(String path) {
        return SpriteTexture.of(ViScriptQuests.id("textures/gui/" + path));
    }

    private static IGuiTexture spriteRegion(String path, int x, int y, int width, int height) {
        return SpriteTexture.of(ViScriptQuests.id("textures/gui/" + path))
                .setSprite(x, y, width, height);
    }

    private static IGuiTexture borderedSprite(String path, int border) {
        return SpriteTexture.of(ViScriptQuests.id("textures/gui/" + path)).setBorder(border);
    }

    private static <T extends UIElement> T place(T element, float x, float y, float width, float height) {
        element.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(x);
            layout.top(y);
            layout.width(width);
            layout.height(height);
        });
        return element;
    }

    private record QuestListGroup(PlayerQuestState quest, List<TaskProgress> tasks) {
    }

    private record QuestListEntry(PlayerQuestState quest, TaskProgress task) {
        String stepId() {
            return task.stepId;
        }

        Component title() {
            String value = task.title == null || task.title.isBlank() ? task.stepId : task.title;
            return RichTextUtil.parse(value);
        }

        Component statusName() {
            return task.status.displayName();
        }

    }

    private enum QuestStatusFilter {
        ACTIVE,
        COMPLETED
    }

    @Override
    public void initScreen(int screenWidth, int screenHeight) {
        super.initScreen(screenWidth, screenHeight);
        applyViewportScale(screenWidth, screenHeight);
    }

    public static Size getViewportSize(Size screenSize) {
        if (QuestTheme.current().isClassicBook()) return screenSize;
        float scale = getGlassGuiScaleFactor();
        return Size.of(Math.max(1, Math.round(screenSize.getWidth() / scale)),
                Math.max(1, Math.round(screenSize.getHeight() / scale)));
    }

    private static float getGlassGuiScaleFactor() {
        Minecraft minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        if (window.getGuiScale() <= 0) return 1;
        int autoScale = window.calculateScale(0, minecraft.isEnforceUnicode());
        // 保留双栏阅读所需的逻辑空间，同时跟随窗口大小缩放。
        float readableScale = Math.max(1, Math.min(window.getWidth() / 640f, window.getHeight() / 360f));
        return (float) (Math.min(autoScale, readableScale) / window.getGuiScale());
    }

    private void applyViewportScale(int screenWidth, int screenHeight) {
        if (!theme.isClassicBook()) {
            float scale = getGlassGuiScaleFactor();
            transform(transform -> transform.pivot(0.5f, 0.5f).scale(scale));
            return;
        }
        float widthScale = screenWidth * MAX_SCREEN_WIDTH_RATIO / BOOK_WIDTH;
        float heightScale = screenHeight * MAX_SCREEN_HEIGHT_RATIO / BOOK_HEIGHT;
        float scale = Math.max(0.01f, Math.min(widthScale, heightScale));
        bookElement.transform(transform -> transform.pivot(0.5f, 0.5f).scale(scale));
    }
}
