package com.viscriptquests.gui.blueprint.node.task;

import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IOptionDefinitionContext;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IPortDefinitionContext;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.QuestBlueprintTypes;
import com.viscriptquests.gui.blueprint.node.QuestBlueprintNode;
import com.viscriptquests.quest.data.BlockTargetType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

// 破坏方块目标节点，支持具体方块或方块标签。
@NodeAttribute(name = QuestBlueprintNode.ID + "break_block_task", group = QuestBlueprintNode.TASK_GROUP, graphTypes = QuestBlueprintGraph.class)
public class BreakBlockTaskNode extends QuestBlueprintNode {
    @Override
    public Component getDisplayName() {
        return nodeName("break_block_task");
    }

    @Override
    public void onDefineOptions(IOptionDefinitionContext context) {
        enumOption(context, "block_target_type", QuestBlueprintTypes.BLOCK_TARGET_TYPE, BlockTargetType.BLOCK);
        if (BlockTargetType.fromValue(getOptionValue("block_target_type")) == BlockTargetType.TAG) {
            blockTagOption(context, "block_tag", "minecraft:logs");
        } else {
            blockOption(context, "block", Blocks.STONE);
        }
        taskCommonOptions(context);
    }

    @Override
    public boolean retainsOptionValue(String optionId) {
        return "block".equals(optionId) || "block_tag".equals(optionId)
                || super.retainsOptionValue(optionId);
    }

    @Override
    public void onDefinePorts(IPortDefinitionContext context) {
        taskFlowPorts(context);
        intInput(context, "break_count", 1);
    }
}
