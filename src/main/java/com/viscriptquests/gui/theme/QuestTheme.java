package com.viscriptquests.gui.theme;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelper;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.config.ClientConfig;
import com.viscriptquests.config.QuestUiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * 任务书界面的客户端视觉主题。
 *
 * <p>旧 HUD 颜色字段保留供兼容使用；追踪 HUD 与完成提示读取独立的 HUD 主题配置。
 * 主题不保存任务数据，也不参与任务状态判断。
 */
public record QuestTheme(
        QuestUiTheme type,
        int primaryText,
        int secondaryText,
        int mutedText,
        int accentText,
        int dangerText,
        int rootOverlay,
        IGuiTexture shellBackground,
        IGuiTexture headerBackground,
        IGuiTexture panelBackground,
        IGuiTexture cardBackground,
        IGuiTexture selectedCardBackground,
        IGuiTexture sectionBackground,
        IGuiTexture buttonBase,
        IGuiTexture buttonHover,
        IGuiTexture buttonPressed,
        IGuiTexture hudBackground,
        int hudText,
        int hudAccent
) {
    private static final QuestTheme CLASSIC = classicBook();
    private static final QuestTheme GLASS = glassDark();

    /** 返回当前客户端配置选择的主题。 */
    public static QuestTheme current() {
        return switch (ClientConfig.QUEST_UI_THEME.get()) {
            case GLASS_DARK -> GLASS;
            case CLASSIC_BOOK -> CLASSIC;
        };
    }

    public boolean isClassicBook() {
        return type == QuestUiTheme.CLASSIC_BOOK;
    }

    private static QuestTheme classicBook() {
        return new QuestTheme(
                QuestUiTheme.CLASSIC_BOOK,
                0xFF61382F,
                0xFF8A6657,
                0xFF8A6657,
                0xFFFFD85A,
                0xFF9A352E,
                0x70000000,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                IGuiTexture.EMPTY,
                0xFFF1F1F1,
                0xFFFFD84B
        );
    }

    private static QuestTheme glassDark() {
        return new QuestTheme(
                QuestUiTheme.GLASS_DARK,
                0xFFF2E9D7,
                0xFFDED6C9,
                0xFFBBB4A9,
                0xFFE8BD73,
                0xFFFF9385,
                0x990D0C0D,
                rounded(0xF81B1B1C, 0xFF89704A, 0.8f, 1),
                new ColorRectTexture(0xFF232122),
                new ColorRectTexture(0xBA161618),
                new ColorRectTexture(0x633B3834),
                new ColorRectTexture(0x7859432C),
                rounded(0xFF2B2927, 0xFF584D3E, 0.5f, 0),
                rounded(0x252F2A21, 0xFF897457, 0.6f, 0),
                rounded(0xFF483828, 0xFFCA9F62, 0.6f, 0),
                rounded(0xFF362B22, 0xFFCFAC74, 0.6f, 0),
                rounded(0xE51B1C1F, 0xA0787060, 0.5f, 1),
                0xFFF1F1F1,
                0xFFE5C272
        );
    }

    public static final int SUCCESS = 0xFFA1D5A3;
    public static final int BANNER_BASE = 0xFF282526;
    public static final int HEADING = 0xFFFFE7B9;
    public static final int BUTTON_INK = 0xFF302115;

    /** 两种主题读取同一资源，书本主题的着色版本使用独立的纹理缓存键。 */
    public IGuiTexture taskBanner(String path) {
        if (path == null || path.isBlank()) return IGuiTexture.EMPTY;
        ResourceLocation source = ResourceLocation.tryParse(path.trim());
        var client = Minecraft.getInstance();
        if (source == null || !source.getPath().endsWith(".png")
                || client.getResourceManager().getResource(source).isEmpty()) return IGuiTexture.EMPTY;
        var id = isClassicBook() ? ViScriptQuests.id("dynamic/parchment/" + source.getNamespace() + "/" + source.getPath()) : source;
        var textures = client.getTextureManager();
        if (textures.getTexture(id, null) == null) {
            textures.register(id, isClassicBook() ? new ParchmentBannerTexture(source) : new SimpleTexture(source));
        }
        if (textures.getTexture(id) == MissingTextureAtlasSprite.getTexture()) return IGuiTexture.EMPTY;
        SpriteTexture sprite = SpriteTexture.of(id);
        return (graphics, mouseX, mouseY, x, y, width, height, ticks) -> {
            var size = sprite.getImageSize();
            if (size.width <= 0 || size.height <= 0) return;
            float ratio = Math.min(width / size.width, height / size.height);
            float w = size.width * ratio;
            float h = size.height * ratio;
            float left = x + width - w;
            float top = y + (isClassicBook() ? height - h : (height - h) / 2);
            sprite.draw(graphics, mouseX, mouseY, left, top, w, h, ticks);
            if (!isClassicBook()) {
                DrawerHelper.drawGradientRect(graphics, left, y, w * 0.46f, height,
                        BANNER_BASE, BANNER_BASE & 0x00FFFFFF, true);
            }
        };
    }

    private static SDFRectTexture rounded(int fill, int border, float stroke, float radius) {
        return SDFRectTexture.of(fill)
                .setBorderColor(border)
                .setStroke(stroke)
                .setRadius(radius);
    }

    /** 创建主题共用的细分隔线。 */
    public IGuiTexture divider() {
        return isClassicBook()
                ? new ColorRectTexture(0xFFB9956C)
                : new ColorRectTexture(0x687F6A4C);
    }

    /**
     * 返回深色任务书中选中任务的底板。
     *
     * @return 从暖棕色过渡到透明的任务底板
     */
    public IGuiTexture glassSelectedTask() {
        return (graphics, mouseX, mouseY, x, y, width, height, ticks) ->
                DrawerHelper.drawGradientRect(graphics, x, y, width, height, 0xBB644727, 0x26986A31, true);
    }

}
