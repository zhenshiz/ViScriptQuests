package com.viscriptquests.gui.blueprint.node.task;

import com.lowdragmc.lowdraglib2.gui.ui.data.Tooltips;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IOptionDefinitionContext;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IPortDefinitionContext;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.QuestBlueprintTypes;
import com.viscriptquests.gui.blueprint.node.QuestBlueprintNode;
import com.viscriptquests.quest.data.BlockTargetType;
import com.viscriptquests.quest.data.ObservationEntityTargetType;
import com.viscriptquests.quest.data.ObservationTargetType;
import com.viscriptquests.quest.data.task.ObservationTask;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;

@NodeAttribute(name = QuestBlueprintNode.ID + "observation_task", group = QuestBlueprintNode.TASK_GROUP, graphTypes = QuestBlueprintGraph.class)
public class ObservationTaskNode extends QuestBlueprintNode {
    private static final Set<String> TARGET_OPTIONS = Set.of(
            "block_target_type", "block", "block_tag", "entity_target_type", "entity_type", "entity_type_tag", "entity_command_tag");

    @Override
    public Component getDisplayName() {
        return nodeName("observation_task");
    }

    @Override
    public void onDefineOptions(IOptionDefinitionContext context) {
        enumOption(context, "observation_target_type", QuestBlueprintTypes.OBSERVATION_TARGET_TYPE, ObservationTargetType.BLOCK);
        if (ObservationTargetType.fromValue(getOptionValue("observation_target_type")) == ObservationTargetType.ENTITY) {
            enumOption(context, "entity_target_type", QuestBlueprintTypes.OBSERVATION_ENTITY_TARGET_TYPE,
                    ObservationEntityTargetType.ENTITY);
            switch (ObservationEntityTargetType.fromValue(getOptionValue("entity_target_type"))) {
                case ENTITY -> anyEntityTypeOption(context, "entity_type", ObservationTask.DEFAULT_ENTITY_TYPE);
                case TAG -> entityTypeTagOption(context, "entity_type_tag", ObservationTask.DEFAULT_ENTITY_TYPE_TAG);
                case ANY -> { }
            }
            stringOption(context, "entity_command_tag", "");
        } else {
            enumOption(context, "block_target_type", QuestBlueprintTypes.BLOCK_TARGET_TYPE, BlockTargetType.BLOCK);
            if (BlockTargetType.fromValue(getOptionValue("block_target_type")) == BlockTargetType.TAG) {
                blockTagOption(context, "block_tag", ObservationTask.DEFAULT_BLOCK_TAG);
            } else {
                blockOption(context, "block", Blocks.STONE);
            }
        }
        intOption(context, "duration_seconds", ObservationTask.DEFAULT_DURATION_SECONDS);
        context.addOption("observation_distance", TypeHandles.DOUBLE)
                .withDisplayName(portName("observation_distance"))
                .withDefaultValue(0.0)
                .withTooltips(Tooltips.of("viscript_quests.blueprint.port.observation_distance.tips"))
                .build();
        stringOption(context, "observation_text", "");
        taskCommonOptions(context);
    }

    @Override
    public boolean retainsOptionValue(String optionId) {
        return TARGET_OPTIONS.contains(optionId) || super.retainsOptionValue(optionId);
    }

    @Override
    public void onDefinePorts(IPortDefinitionContext context) {
        taskFlowPorts(context);
    }
}
