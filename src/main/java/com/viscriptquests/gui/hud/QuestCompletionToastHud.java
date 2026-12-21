package com.viscriptquests.gui.hud;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import com.viscriptquests.config.ClientConfig;
import com.viscriptquests.config.QuestHudTheme;
import com.viscriptquests.quest.data.runtime.QuestCompletionToastData;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/** 在屏幕上按配置位置排队展示大任务和小任务完成提示。 */
public class QuestCompletionToastHud extends UIElement {
    private static final float TOAST_WIDTH_PERCENT = 25.0f;
    private static final int MAX_WIDTH = 190;
    private static final int ICON_SIZE = 16;
    private static final int MAX_VISIBLE = 3;
    private static final int MAX_PENDING = 16;
    private static final long DISPLAY_MILLIS = 5_000L;

    private static final Deque<QuestCompletionToastData> PENDING = new ConcurrentLinkedDeque<>();

    private final UIElement toastStack = new UIElement();
    private final List<ActiveToast> activeToasts = new ArrayList<>();
    private float lastX = Float.NaN;
    private float lastY = Float.NaN;
    private QuestHudTheme theme = ClientConfig.QUEST_HUD_THEME.get();

    public QuestCompletionToastHud() {
        setAllowHitTest(false);
        layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(0);
            layout.topPercent(0);
            layout.widthPercent(100);
            layout.heightPercent(100);
        });

        toastStack.setId("quest_completion_toasts");
        toastStack.setAllowHitTest(false);
        toastStack.setVisible(false);
        toastStack.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(0);
            layout.topPercent(0);
            layout.widthPercent(TOAST_WIDTH_PERCENT);
            layout.maxWidth(MAX_WIDTH);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(3);
        });
        addChild(toastStack);
    }

    /**
     * 将一条任务完成提示加入客户端等待队列。
     *
     * <p>客户端配置关闭时忽略该数据；队列达到容量上限时优先丢弃最早等待的提示。
     *
     * @param data 服务端同步的任务完成提示数据
     */
    public static void enqueue(QuestCompletionToastData data) {
        if (data == null || !ClientConfig.SHOW_QUEST_COMPLETION_TOAST.get()) {
            return;
        }
        while (PENDING.size() >= MAX_PENDING) {
            PENDING.pollFirst();
        }
        PENDING.addLast(data);
    }

    @Override
    public void screenTick() {
        super.screenTick();
        updateLayoutFromConfig();
        if (!ClientConfig.SHOW_QUEST_COMPLETION_TOAST.get() || Minecraft.getInstance().player == null) {
            clearToasts();
            return;
        }

        long now = Util.getMillis();
        activeToasts.removeIf(toast -> {
            if (toast.expiresAt > now) return false;
            toastStack.removeChild(toast.card);
            return true;
        });
        QuestHudTheme current = ClientConfig.QUEST_HUD_THEME.get();
        if (current != theme) {
            theme = current;
            for (ActiveToast toast : activeToasts) {
                toast.card.applyTheme(theme);
            }
        }
        QuestCompletionToastData pending;
        while (activeToasts.size() < MAX_VISIBLE && (pending = PENDING.pollFirst()) != null) {
            ToastCard card = new ToastCard(pending, theme);
            activeToasts.add(new ActiveToast(card, now + DISPLAY_MILLIS));
            toastStack.addChild(card);
            animateIn(card);
        }
        toastStack.setVisible(!activeToasts.isEmpty());
    }

    private void updateLayoutFromConfig() {
        float x = ClientConfig.QUEST_COMPLETION_TOAST_X_PERCENT.get().floatValue();
        float y = ClientConfig.QUEST_COMPLETION_TOAST_Y_PERCENT.get().floatValue();
        if (x == lastX && y == lastY) {
            return;
        }
        lastX = x;
        lastY = y;
        toastStack.layout(layout -> {
            layout.leftPercent(x);
            layout.topPercent(y);
        });
    }

    private void clearToasts() {
        if (activeToasts.isEmpty() && PENDING.isEmpty()) {
            return;
        }
        activeToasts.clear();
        PENDING.clear();
        toastStack.clearAllChildren();
        toastStack.setVisible(false);
    }

    private void animateIn(UIElement element) {
        if (!ClientConfig.ENABLE_QUEST_UI_ANIMATIONS.get()) {
            element.style(style -> style.opacity(1f));
            return;
        }
        element.style(style -> style.opacity(0f));
        element.animation(animation -> animation
                .duration(0.22f)
                .ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.OPACITY, 1f)
                .start());
    }

    private static final class ToastCard extends UIElement {
        private final UIElement iconWell = new UIElement();
        private final UIElement divider = new UIElement();
        private final Label title;
        private final Label completed;

        private ToastCard(QuestCompletionToastData data, QuestHudTheme theme) {
            addClass("quest-completion-toast");
            setAllowHitTest(false);
            layout(layout -> layout.widthPercent(100).flexDirection(FlexDirection.ROW)
                    .alignItems(AlignItems.CENTER).paddingAll(4).gapAll(4));

            iconWell.setAllowHitTest(false);
            iconWell.layout(layout -> layout.width(22).height(22).flexShrink(0)
                    .alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER));
            iconWell.addChild(QuestHudStyle.icon(data.icon,
                    data.questCompletion ? Items.WRITABLE_BOOK : Items.PAPER, ICON_SIZE));

            UIElement text = new UIElement();
            text.setAllowHitTest(false);
            text.layout(layout -> layout.width(0).minWidth(0).flex(1)
                    .flexDirection(FlexDirection.COLUMN).gapAll(2));
            title = QuestHudStyle.label(QuestHudStyle.FONT_TITLE, QuestHudStyle.titleColor(theme), true);
            title.addClass("quest-completion-title");
            title.setText(Component.literal(data.title == null ? "" : data.title));
            divider.setAllowHitTest(false);
            divider.layout(layout -> layout.widthPercent(100).height(1));
            divider.style(style -> style.backgroundTexture(QuestHudStyle.DIVIDER));
            completed = QuestHudStyle.label(QuestHudStyle.FONT_BODY, QuestHudStyle.TEXT_MAIN, true);
            completed.addClass("quest-completion-status");
            completed.setText(Component.translatable(data.questCompletion
                    ? "viscript_quests.completion_toast.quest_completed"
                    : "viscript_quests.completion_toast.task_completed"));
            text.addChildren(title, divider, completed);
            addChildren(iconWell, text);
            applyTheme(theme);
        }

        private void applyTheme(QuestHudTheme theme) {
            boolean charcoal = theme == QuestHudTheme.CHARCOAL;
            style(style -> style.backgroundTexture(QuestHudStyle.cardBackground(theme)));
            iconWell.style(style -> style.backgroundTexture(charcoal ? QuestHudStyle.ROW_BACKGROUND : IGuiTexture.EMPTY));
            divider.setDisplay(charcoal);
            title.textStyle(style -> style.textColor(QuestHudStyle.titleColor(theme)));
            completed.textStyle(style -> style.textColor(charcoal ? QuestHudStyle.TEXT_MUTED : QuestHudStyle.TEXT_MAIN));
        }
    }

    private record ActiveToast(ToastCard card, long expiresAt) {
    }
}
