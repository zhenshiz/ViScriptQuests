package com.viscriptquests.quest.data;

import net.minecraft.util.StringRepresentable;

/** 观察目标所匹配的世界对象类型。 */
public enum ObservationTargetType implements StringRepresentable {
    BLOCK("viscript_quests.observation_target_type.block"),
    ENTITY("viscript_quests.observation_target_type.entity");

    private final String name;

    ObservationTargetType(String name) {
        this.name = name;
    }

    /**
     * 解析蓝图中的观察类型。
     *
     * @param value 蓝图选项保存的值
     * @return 保存的观察类型，缺失时使用方块
     */
    public static ObservationTargetType fromValue(Object value) {
        return value instanceof ObservationTargetType type ? type : BLOCK;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
