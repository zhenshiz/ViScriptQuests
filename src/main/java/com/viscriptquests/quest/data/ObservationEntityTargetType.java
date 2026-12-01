package com.viscriptquests.quest.data;

import net.minecraft.util.StringRepresentable;

/** 观察实体时所用的类型筛选方式。 */
public enum ObservationEntityTargetType implements StringRepresentable {
    ENTITY("viscript_quests.observation_entity_target_type.entity"),
    TAG("viscript_quests.observation_entity_target_type.tag"),
    ANY("viscript_quests.observation_entity_target_type.any");

    private final String name;

    ObservationEntityTargetType(String name) {
        this.name = name;
    }

    /**
     * 读取观察节点的实体筛选方式。
     *
     * @param value 蓝图选项保存的值
     * @return 保存的筛选方式，缺失时使用具体实体类型
     */
    public static ObservationEntityTargetType fromValue(Object value) {
        return value instanceof ObservationEntityTargetType type ? type : ENTITY;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
