package com.viscriptquests.gui.blueprint;

import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.GraphElementModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.graph.Graph;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.NodeAttribute;
import com.lowdragmc.lowdraglib2.nodegraphtookit.gui.itemlibrary.GraphNodeCreationData;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.ChangeHint;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.GraphModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.AbstractNodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import com.viscriptquests.gui.blueprint.model.QuestBlueprintNodeModel;
import com.viscriptquests.gui.blueprint.model.QuestSubQuestNodeModel;
import com.viscriptquests.gui.blueprint.model.QuestMathOperationNodeModel;
import com.viscriptquests.gui.blueprint.node.QuestBlueprintNode;
import com.viscriptquests.gui.blueprint.node.flow.QuestBranchNode;
import com.viscriptquests.gui.blueprint.node.flow.SubQuestStartNode;
import com.viscriptquests.gui.blueprint.node.flow.SubQuestNode;
import com.viscriptquests.gui.blueprint.node.math.MathOperationNode;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

// 自定义图模型，支持数值类型之间的隐式连线转换（INT ↔ FLOAT）
public class QuestBlueprintGraphModel extends CustomGraphModelImpl {
    private static final String SUB_QUEST_NODE_TYPE = "quest_sub_quest";
    private boolean subQuestContentGraph;

    public QuestBlueprintGraphModel(QuestBlueprintGraph graph) {
        super(graph);
    }

    public static AbstractNodeModel createNodeFromData(GraphNodeCreationData data, Class<? extends Node> nodeClass) {
        if (nodeClass == SubQuestNode.class) {
            return data.graphModel().createNode(
                    QuestSubQuestNodeModel.class,
                    "",
                    data.position(),
                    data.uuid(),
                    node -> {
                        if (node instanceof QuestSubQuestNodeModel customNode) {
                            customNode.initCustomNode(new SubQuestNode());
                        }
                    },
                    data.spawnFlags()
            );
        }
        if (nodeClass == MathOperationNode.class) {
            return data.graphModel().createNode(
                    QuestMathOperationNodeModel.class,
                    "",
                    data.position(),
                    data.uuid(),
                    node -> {
                        if (node instanceof QuestMathOperationNodeModel customNode) {
                            customNode.initCustomNode(new MathOperationNode());
                        }
                    },
                    data.spawnFlags()
            );
        }
        return data.graphModel().createNode(
                QuestBlueprintNodeModel.class,
                "",
                data.position(),
                data.uuid(),
                node -> {
                    if (node instanceof QuestBlueprintNodeModel customNode) {
                        customNode.initCustomNode(createNode(nodeClass));
                    }
                },
                data.spawnFlags()
        );
    }

    private static Node createNode(Class<? extends Node> nodeClass) {
        try {
            return nodeClass.getConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("Failed to instantiate quest blueprint node " + nodeClass.getName(), e);
        }
    }

    @Override
    public List<Class<? extends Node>> getSupportNodes() {
        return getGraph().getSupportNodes().stream()
                .filter(this::isNodeAvailableInCurrentGraph)
                .toList();
    }

    @Override
    public boolean allowSubgraphCreation() {
        return false;
    }

    @Override
    public CustomGraphModelImpl createLocalSubgraphInstance() {
        CustomGraphModelImpl subgraph = super.createLocalSubgraphInstance();
        markSubQuestContentGraph(subgraph);
        return subgraph;
    }

    @Override
    public CustomGraphModelImpl createLocalSubgraphInstance(@Nullable Class<? extends Graph> graphType) {
        CustomGraphModelImpl subgraph = super.createLocalSubgraphInstance(graphType);
        markSubQuestContentGraph(subgraph);
        return subgraph;
    }

    private static void markSubQuestContentGraph(@Nullable CustomGraphModelImpl subgraph) {
        if (subgraph instanceof QuestBlueprintGraphModel questSubgraph) {
            // LDLib2 在反序列化本地子图后才设置 parentGraph，因此这里提前标记子图用途。
            questSubgraph.subQuestContentGraph = true;
        }
    }

    @Override
    public CopyPasteData copyElements(List<? extends GraphElementModel> elements, HolderLookup.Provider provider) {
        var data = super.copyElements(elements, provider);
        // LDLib2 只会打包原生 SubgraphNodeModel 的子图，小任务需要附上自己持有的子图。
        for (var element : data.tag().getList("nodes", Tag.TAG_COMPOUND)) {
            var nodeTag = (CompoundTag) element;
            if (SUB_QUEST_NODE_TYPE.equals(nodeTag.getString("_type"))
                    && getModel(UUID.fromString(nodeTag.getString("uid"))) instanceof QuestSubQuestNodeModel node) {
                var subgraph = node.getSubgraphModel();
                if (subgraph != null) QuestSubQuestNodeModel.putCopiedSubgraph(nodeTag, subgraph.serializeNBT(provider));
            }
        }
        return data;
    }

    @Override
    public boolean canPaste(CopyPasteData data) {
        return super.canPaste(pasteDataForCurrentGraph(data));
    }

    @Override
    public PasteResult pasteElementsWithMap(CopyPasteData data, Vector2f positionOffset,
                                           Predicate<IResourcePath> acceptsExternalPath) {
        return super.pasteElementsWithMap(pasteDataForCurrentGraph(data), positionOffset, acceptsExternalPath);
    }

    private CopyPasteData pasteDataForCurrentGraph(CopyPasteData data) {
        if (!isSubQuestContentGraph()) return data;

        CompoundTag copy = null;
        var nodes = data.tag().getList("nodes", Tag.TAG_COMPOUND);
        for (int i = 0; i < nodes.size(); i++) {
            if (!SUB_QUEST_NODE_TYPE.equals(nodes.getCompound(i).getString("_type"))) continue;
            if (copy == null) copy = data.tag().copy();
            // 子图不能嵌套小任务。交给 LDLib2 的普通节点类型检查跳过该条目并提示。
            copy.getList("nodes", Tag.TAG_COMPOUND).getCompound(i).putString("_type", "custom");
        }
        return copy == null ? data : new CopyPasteData(copy, data.provider());
    }

    @Override
    public NodeModel createNodeModel(Node node, Vector2f position) {
        if (node instanceof SubQuestNode) {
            return createNodeWithType(QuestSubQuestNodeModel.class, "", position, null,
                    model -> model.initCustomNode(node), null);
        }
        if (node instanceof MathOperationNode) {
            return createNodeWithType(QuestMathOperationNodeModel.class, "", position, null,
                    model -> model.initCustomNode(node), null);
        }
        return createNodeWithType(QuestBlueprintNodeModel.class, "", position, null,
                model -> model.initCustomNode(node), null);
    }

    @Override
    protected String getNodeDiscriminator(AbstractNodeModel node) {
        if (node instanceof QuestSubQuestNodeModel
                || node instanceof CustomNodeModelImpl custom && custom.getNode() instanceof SubQuestNode) {
            return SUB_QUEST_NODE_TYPE;
        }
        if (node instanceof QuestMathOperationNodeModel
                || node instanceof CustomNodeModelImpl custom && custom.getNode() instanceof MathOperationNode) {
            return "quest_math_operation";
        }
        return super.getNodeDiscriminator(node);
    }

    @Override
    protected AbstractNodeModel createNodeFromDiscriminator(String type) {
        if ("custom".equals(type)) {
            return new QuestBlueprintNodeModel();
        }
        if (SUB_QUEST_NODE_TYPE.equals(type)) {
            return new QuestSubQuestNodeModel();
        }
        if ("quest_math_operation".equals(type)) {
            return new QuestMathOperationNodeModel();
        }
        return super.createNodeFromDiscriminator(type);
    }

    @Override
    public void deserializeAdditionalNBT(Tag tag, HolderLookup.Provider provider) {
        super.deserializeAdditionalNBT(tag, provider);
        splitSharedSubQuestSubgraphs(provider);
    }

    @Override
    public boolean canAssignTo(PortModel destination, PortModel source) {
        TypeHandle destinationType = destination.getDataTypeHandle();
        TypeHandle sourceType = source.getDataTypeHandle();
        // 允许数值类型之间的隐式连接（INT ↔ FLOAT）
        if (isNumericType(destinationType) && isNumericType(sourceType)) {
            return true;
        }
        // 允许任意类型连入 Object 端口，使 DebugPrintVariableNode 等通用节点能接收所有变量类型
        if (destinationType.equals(QuestBlueprintTypes.OBJECT)) {
            return true;
        }
        return super.canAssignTo(destination, source);
    }

    @Override
    public void redefineSubgraphNodeModels() {
        super.redefineSubgraphNodeModels();
        GraphModel parentGraph = getParentGraph();
        if (parentGraph == null) {
            return;
        }
        for (AbstractNodeModel node : parentGraph.getNodeModels()) {
            if (node instanceof QuestSubQuestNodeModel subQuestNode && subQuestNode.getSubgraphModel() == this) {
                subQuestNode.defineNode();
                parentGraph.getCurrentGraphChangeDescription()
                        .addChangedModel(subQuestNode, ChangeHint.GRAPH_TOPOLOGY);
            }
        }
    }

    @Override
    public void updateSubGraphs() {
        super.updateSubGraphs();
        for (AbstractNodeModel node : getNodeModels()) {
            if (node instanceof QuestSubQuestNodeModel subQuestNode) {
                subQuestNode.defineNode();
            }
        }
    }

    private static boolean isNumericType(TypeHandle type) {
        return type.equals(TypeHandles.INT) || type.equals(TypeHandles.FLOAT);
    }

    private boolean isNodeAvailableInCurrentGraph(Class<? extends Node> nodeClass) {
        if (isSubQuestContentGraph()) {
            return isSubQuestContentNode(nodeClass);
        }
        return nodeClass != SubQuestStartNode.class
                && !isNodeInGroup(nodeClass, QuestBlueprintNode.TASK_GROUP)
                && !isNodeInGroup(nodeClass, QuestBlueprintNode.REWARD_GROUP);
    }

    public boolean isSubQuestContentGraph() {
        return subQuestContentGraph || getParentGraph() != null;
    }

    public static boolean isSubQuestContentNode(Class<? extends Node> nodeClass) {
        if (nodeClass == SubQuestStartNode.class || nodeClass == QuestBranchNode.class) {
            return true;
        }
        return isNodeInGroup(nodeClass, QuestBlueprintNode.TASK_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.LOGIC_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.MATH_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.PLAYER_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.DEBUG_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.SCOREBOARD_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.VARIABLE_GROUP)
                || isNodeInGroup(nodeClass, QuestBlueprintNode.REWARD_GROUP);
    }

    public static boolean isNodeInGroup(Class<? extends Node> nodeClass, String group) {
        NodeAttribute attribute = nodeClass.getAnnotation(NodeAttribute.class);
        return attribute != null && group.equals(attribute.group());
    }

    private void splitSharedSubQuestSubgraphs(HolderLookup.Provider provider) {
        List<GraphModel> localSubGraphs = getLocalSubGraphs();
        if (localSubGraphs == null || localSubGraphs.isEmpty()) {
            return;
        }

        Map<UUID, QuestSubQuestNodeModel> firstOwnerByGraph = new HashMap<>();
        for (AbstractNodeModel nodeModel : getNodeModels()) {
            if (!(nodeModel instanceof QuestSubQuestNodeModel subQuestNode)) {
                continue;
            }
            GraphModel subgraph = subQuestNode.getSubgraphModel();
            if (subgraph == null || firstOwnerByGraph.putIfAbsent(subgraph.getUid(), subQuestNode) == null) {
                continue;
            }
            GraphModel copy = createLocalSubgraphInstance();
            if (copy == null) {
                continue;
            }
            copy.deserializeNBT(provider, subgraph.serializeNBT(provider));
            copy.setUid(UUID.randomUUID());
            addLocalSubgraph(copy);
            subQuestNode.setLocalSubgraph(copy);
        }
    }
}
