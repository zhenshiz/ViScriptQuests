package com.viscriptquests.gui.blueprint.node.flow;

import com.lowdragmc.lowdraglib2.gui.ui.data.Tooltips;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IOptionDefinitionContext;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.definition.IPortDefinitionContext;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.node.QuestBlueprintNode;
import net.minecraft.network.chat.Component;

// 小任务节点，作为目标和奖励的分组容器
@NodeAttribute(name = QuestBlueprintNode.ID + "sub_quest", group = QuestBlueprintNode.FLOW_GROUP, graphTypes = QuestBlueprintGraph.class)
public class SubQuestNode extends QuestBlueprintNode {
    /** 两套主题共用题图，保留原选项 ID 以读取已有蓝图。 */
    public static final String DARK_BANNER = "dark_banner";

    @Override
    public Component getDisplayName() {
        return nodeName("sub_quest");
    }

    @Override
    public void onDefineOptions(IOptionDefinitionContext context) {
        stringOption(context, "title", "");
        stringOption(context, "subtitle", "");
        stringArrayOption(context, "description");
        context.addOption(DARK_BANNER, TypeHandles.STRING)
                .withDisplayName(portName(DARK_BANNER))
                .withTooltips(Tooltips.of(portName(DARK_BANNER + ".tooltip")))
                .withDefaultValue("")
                .build();
    }

    @Override
    public void onDefinePorts(IPortDefinitionContext context) {
        inputFlow(context);
        outputFlow(context, "success");
        outputFlow(context, "failure");
    }
}
