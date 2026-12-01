package com.viscriptquests.gui.blueprint.node.task;

import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IOptionDefinitionContext;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IPortDefinitionContext;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.QuestBlueprintTypes;
import com.viscriptquests.gui.blueprint.node.QuestBlueprintNode;
import com.viscriptquests.quest.data.ObservationTargetType;
import com.viscriptquests.quest.data.task.ObservationTask;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

@NodeAttribute(name = QuestBlueprintNode.ID + "observation_task", group = QuestBlueprintNode.TASK_GROUP, graphTypes = QuestBlueprintGraph.class)
public class ObservationTaskNode extends QuestBlueprintNode {
    @Override
    public Component getDisplayName() {
        return nodeName("observation_task");
    }

    @Override
    public void onDefineOptions(IOptionDefinitionContext context) {
        enumOption(context, "observation_target_type", QuestBlueprintTypes.OBSERVATION_TARGET_TYPE, ObservationTargetType.BLOCK);
        if (ObservationTargetType.fromValue(getOptionValue("observation_target_type")) == ObservationTargetType.ENTITY) {
            anyEntityTypeOption(context, "entity_type", ObservationTask.DEFAULT_ENTITY_TYPE);
        } else {
            blockOption(context, "block", Blocks.STONE);
        }
        intOption(context, "duration_seconds", ObservationTask.DEFAULT_DURATION_SECONDS);
        taskCommonOptions(context);
    }

    @Override
    public boolean retainsOptionValue(String optionId) {
        return "block".equals(optionId) || "entity_type".equals(optionId) || super.retainsOptionValue(optionId);
    }

    @Override
    public void onDefinePorts(IPortDefinitionContext context) {
        taskFlowPorts(context);
    }
}
