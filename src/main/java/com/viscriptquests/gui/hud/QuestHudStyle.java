package com.viscriptquests.gui.hud;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.config.QuestHudTheme;
import com.viscriptquests.quest.data.DisplayIcon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class QuestHudStyle {
    static final float FONT_TITLE = 8.5f;
    static final float FONT_BODY = 8.0f;
    static final int TEXT_MAIN = 0xFFFFFFFF;
    static final int TEXT_MUTED = 0xFFBCB8AC;
    static final IGuiTexture ROW_BACKGROUND = new ColorRectTexture(0x49373330);
    static final IGuiTexture DIVIDER = new ColorRectTexture(0xA0927B51);
    private static final IGuiTexture CHARCOAL_BACKGROUND = SDFRectTexture.of(0xE51B1C1F)
            .setBorderColor(0xA0787060).setStroke(0.5f).setRadius(1);

    private QuestHudStyle() {
    }

    static IGuiTexture cardBackground(QuestHudTheme theme) {
        return theme == QuestHudTheme.CHARCOAL ? CHARCOAL_BACKGROUND : IGuiTexture.EMPTY;
    }

    static int titleColor(QuestHudTheme theme) {
        return theme == QuestHudTheme.CHARCOAL ? 0xFFE5C272 : 0xFFFFD84B;
    }

    static Label label(float fontSize, int color, boolean wrap) {
        Label label = new Label();
        label.setAllowHitTest(false);
        label.layout(layout -> layout.widthPercent(100));
        label.textStyle(style -> style.fontSize(fontSize)
                .textColor(color)
                .textShadow(true)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER)
                .textWrap(wrap ? TextWrap.WRAP : TextWrap.HIDE)
                .adaptiveHeight(wrap));
        return label;
    }

    static UIElement icon(DisplayIcon icon, Item fallback, int size) {
        UIElement element;
        if (icon != null && icon.isTexture() && icon.getTexture() != null && !icon.getTexture().isBlank()) {
            ResourceLocation location = ResourceLocation.tryParse(icon.getTexture());
            element = new UIElement();
            element.style(style -> style.backgroundTexture(SpriteTexture.of(location == null
                    ? ViScriptQuests.id("textures/gui/icon/icon_task.png") : location)));
        } else {
            ItemStack stack = icon == null ? ItemStack.EMPTY : icon.renderItemStack();
            ItemSlot slot = new ItemSlot();
            slot.setItem(stack == null || stack.isEmpty() ? fallback.getDefaultInstance() : stack);
            slot.style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
            slot.slotStyle(style -> style.slotOverlay(IGuiTexture.EMPTY)
                    .hoverOverlay(IGuiTexture.EMPTY).showItemTooltips(false));
            element = slot;
        }
        element.setAllowHitTest(false);
        element.layout(layout -> layout.width(size).height(size).flexShrink(0));
        return element;
    }
}
