package com.viscriptquests.quest.data;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/**
 * 物品目标的匹配范围，可指定物品或物品标签。
 */
@Getter
@AllArgsConstructor
public enum ItemTargetType implements StringRepresentable {
    ITEM("viscript_quests.item_target_type.item"),
    TAG("viscript_quests.item_target_type.tag");

    private final String name;

    /**
     * 解析蓝图选项中的目标类型，缺失或不兼容的值使用具体物品。
     *
     * @param value 蓝图选项保存的值
     * @return 对应的目标类型，或默认的 <code>ITEM</code>
     */
    public static ItemTargetType fromValue(Object value) {
        return value instanceof ItemTargetType type ? type : ITEM;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}
