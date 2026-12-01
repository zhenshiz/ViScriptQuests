package com.viscriptquests.quest.data;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/**
 * 方块目标的匹配范围，可指定方块或方块标签。
 */
@Getter
@AllArgsConstructor
public enum BlockTargetType implements StringRepresentable {
    BLOCK("viscript_quests.block_target_type.block"),
    TAG("viscript_quests.block_target_type.tag");

    private final String name;

    /**
     * 解析蓝图选项中的目标类型，缺失或不兼容的值使用具体方块。
     *
     * @param value 蓝图选项保存的值
     * @return 对应的目标类型，或默认的 <code>BLOCK</code>
     */
    public static BlockTargetType fromValue(Object value) {
        return value instanceof BlockTargetType type ? type : BLOCK;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}
