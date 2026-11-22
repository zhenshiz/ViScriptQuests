package com.viscriptquests.uitest;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.viscript_lib.util.item.ItemStackCompareMode;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.quest.data.BlockTargetType;
import com.viscriptquests.quest.data.ItemMatchRule;
import com.viscriptquests.quest.data.ItemTargetType;
import com.viscriptquests.quest.data.ItemUseHand;
import com.viscriptquests.quest.data.QuestSubmitMode;
import com.viscriptquests.quest.data.runtime.TaskObjectiveProgress;
import com.viscriptquests.quest.data.task.BreakBlockTask;
import com.viscriptquests.quest.data.task.EatFoodTask;
import com.viscriptquests.quest.data.task.ITask;
import com.viscriptquests.quest.data.task.ItemTask;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.function.Supplier;

@LDLRegisterClient(name = "quest_target_tags", group = ViScriptQuests.MOD_ID,
        registry = UIScenario.REGISTRY, environment = RegistrationEnvironment.DEV_ONLY)
public final class QuestTargetTagScenario implements UIScenario {
    private static final String LOGS = "minecraft:logs";
    private static final String FRUIT = "c:foods/fruit";
    private static final List<String> INVALID_TAGS = List.of("", "viscript_quests:uitest_missing_target", "invalid tag");
    private ListTag originalInventory;

    @Override
    public void configure(ScenarioOptions options) {
        options.defaultTimeoutMs(30_000).tags("quests", "targets", "tags");
    }

    @Override
    public void define(ScenarioBuilder scenario) {
        scenario.server("back up the real player inventory", context ->
                        originalInventory = context.player().getInventory().save(new ListTag()))
                .server("count mixed log items and consume an exact automatic submission", context -> {
                    inventory(context, new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.BIRCH_LOG, 1),
                            new ItemStack(Items.STONE, 20));
                    var task = logs(3, QuestSubmitMode.AUTO, true);
                    var progress = TaskObjectiveProgress.fromTask(task, context.player());
                    context.check("only two tagged logs contribute to progress", progress.currentAmount == 2);
                    context.check("unrelated stone cannot complete the log target", !task.checkCompletion(context.player()));
                    context.check("insufficient auto submission is rejected", !task.autoCompleteObjective(context.player(), progress));
                    context.check("failed auto submission keeps both logs", logCount(context) == 2);
                    inventory(context, new ItemStack(Items.OAK_LOG, 3), new ItemStack(Items.BIRCH_LOG, 4),
                            new ItemStack(Items.STONE, 20));
                    task.itemCount = 5;
                    progress = TaskObjectiveProgress.fromTask(task, context.player());
                    context.check("mixed logs satisfy one tag target", task.checkCompletion(context.player()));
                    context.check("auto submission completes", task.autoCompleteObjective(context.player(), progress));
                    context.check("auto submission records the exact requirement", progress.isCompleted() && progress.currentAmount == 5);
                    context.check("auto submission removes exactly five mixed logs", logCount(context) == 2);
                    context.check("auto submission preserves unrelated stone", count(context, Items.STONE) == 20);
                    context.check("completed auto target cannot consume twice", !task.autoCompleteObjective(context.player(), progress)
                            && logCount(context) == 2);
                })
                .server("submit a tag target in batches containing different logs", context -> {
                    inventory(context, new ItemStack(Items.OAK_LOG, 2), new ItemStack(Items.BIRCH_LOG, 1),
                            new ItemStack(Items.STONE, 9));
                    var task = logs(6, QuestSubmitMode.MANUAL, true);
                    var progress = TaskObjectiveProgress.fromTask(task, context.player());
                    context.check("manual progress starts unsubmitted", progress.manualSubmitRequired && progress.currentAmount == 0);
                    context.check("manual target does not auto-submit", !task.autoCompleteObjective(context.player(), progress));
                    context.check("first mixed batch is submitted", task.submitObjective(context.player(), progress));
                    context.check("first batch records three logs and remains active", progress.currentAmount == 3 && progress.isActive());
                    context.check("first batch consumes its three logs", logCount(context) == 0);
                    context.player().getInventory().setItem(0, new ItemStack(Items.OAK_LOG, 1));
                    context.player().getInventory().setItem(1, new ItemStack(Items.BIRCH_LOG, 4));
                    task.refreshObjectiveProgress(context.player(), progress);
                    context.check("refresh preserves previously submitted progress", progress.currentAmount == 3);
                    context.check("second mixed batch completes the target", task.submitObjective(context.player(), progress));
                    context.check("manual progress stops at six", progress.isCompleted() && progress.currentAmount == 6);
                    context.check("second batch consumes only the remaining three logs", logCount(context) == 2);
                    context.check("both batches preserve unrelated stone", count(context, Items.STONE) == 9);
                    context.check("completed manual target cannot consume twice", !task.submitObjective(context.player(), progress)
                            && logCount(context) == 2);
                })
                .server("non-consuming tag targets preserve inventory in both submission modes", context -> {
                    for (var mode : QuestSubmitMode.values()) {
                        inventory(context, new ItemStack(Items.OAK_LOG, 2), new ItemStack(Items.BIRCH_LOG, 3),
                                new ItemStack(Items.STONE, 7));
                        var before = context.player().getInventory().save(new ListTag());
                        var task = logs(4, mode, false);
                        var progress = TaskObjectiveProgress.fromTask(task, context.player());
                        boolean completed = mode == QuestSubmitMode.AUTO
                                ? task.autoCompleteObjective(context.player(), progress) : task.submitObjective(context.player(), progress);
                        context.check(mode + " non-consuming target completes", completed && progress.isCompleted());
                        context.check(mode + " non-consuming target keeps all inventory", before.equals(context.player().getInventory().save(new ListTag())));
                    }
                })
                .server("invalid item tags cannot complete or remove items", context -> {
                    for (var tag : INVALID_TAGS) {
                        for (var mode : QuestSubmitMode.values()) {
                            inventory(context, new ItemStack(Items.OAK_LOG, 8), new ItemStack(Items.BIRCH_LOG, 8));
                            var before = context.player().getInventory().save(new ListTag());
                            var task = logs(1, mode, true);
                            task.itemTag = tag;
                            var progress = TaskObjectiveProgress.fromTask(task, context.player());
                            String label = mode + " invalid tag '" + tag + "'";
                            context.check(label + " has no matching inventory", progress.currentAmount == 0 && !task.checkCompletion(context.player()));
                            boolean submitted = mode == QuestSubmitMode.AUTO
                                    ? task.autoCompleteObjective(context.player(), progress) : task.submitObjective(context.player(), progress);
                            context.check(label + " cannot complete", !submitted && !progress.isCompleted());
                            context.check(label + " preserves inventory", before.equals(context.player().getInventory().save(new ListTag())));
                        }
                    }
                })
                .server("specific item targets retain item and custom-name restrictions", QuestTargetTagScenario::verifySpecificItems)
                .server("block tag targets match all log variants only", context -> {
                    var task = new BreakBlockTask();
                    task.blockTargetType = BlockTargetType.TAG;
                    task.blockTag = LOGS;
                    task.block = Blocks.STONE;
                    context.check("block tag accepts oak logs", task.matches(Blocks.OAK_LOG.defaultBlockState()));
                    context.check("block tag accepts birch logs", task.matches(Blocks.BIRCH_LOG.defaultBlockState()));
                    context.check("block tag ignores the inactive concrete stone target", !task.matches(Blocks.STONE.defaultBlockState()));
                    for (var tag : INVALID_TAGS) {
                        task.blockTag = tag;
                        context.check("invalid block tag '" + tag + "' rejects logs", !task.matches(Blocks.OAK_LOG.defaultBlockState()));
                    }
                    task.blockTargetType = BlockTargetType.BLOCK;
                    task.block = Blocks.OAK_LOG;
                    context.check("concrete block mode still accepts oak only", task.matches(Blocks.OAK_LOG.defaultBlockState())
                            && !task.matches(Blocks.BIRCH_LOG.defaultBlockState()));
                })
                .server("food tags retain edible-item and hand restrictions", QuestTargetTagScenario::verifyFoodTargets)
                .server("task NBT preserves tag targets and defaults old data to concrete targets", QuestTargetTagScenario::verifyPersistence)
                .teardownServer("restore the original player inventory", context -> {
                    if (originalInventory != null) {
                        context.player().getInventory().clearContent();
                        context.player().getInventory().load(originalInventory);
                        context.player().inventoryMenu.broadcastChanges();
                    }
                });
    }

    private static void verifySpecificItems(ServerContext context) {
        var task = new ItemTask();
        task.itemStack = new ItemStack(Items.OAK_LOG);
        task.itemCount = 2;
        task.itemTag = LOGS;
        inventory(context, new ItemStack(Items.BIRCH_LOG, 5));
        context.check("concrete item mode rejects a different wood from the saved tag", !task.checkCompletion(context.player()));
        inventory(context, new ItemStack(Items.OAK_LOG, 2), new ItemStack(Items.BIRCH_LOG, 5));
        context.check("concrete item mode accepts its exact wood", task.autoCompleteObjective(context.player(), TaskObjectiveProgress.fromTask(task, context.player())));
        context.check("concrete item consumption leaves other wood untouched", count(context, Items.OAK_LOG) == 0 && count(context, Items.BIRCH_LOG) == 5);

        task.itemStack = named(Items.OAK_LOG, 1, "Quest delivery");
        task.itemMatchRule = new ItemMatchRule(ItemStackCompareMode.INCLUDE_COMPONENTS, List.of(DataComponents.CUSTOM_NAME));
        inventory(context, named(Items.OAK_LOG, 1, "Quest delivery"), named(Items.OAK_LOG, 3, "Other delivery"), new ItemStack(Items.OAK_LOG, 3));
        var progress = TaskObjectiveProgress.fromTask(task, context.player());
        context.check("specific component rule counts only the requested custom name", progress.currentAmount == 1 && !task.checkCompletion(context.player()));
        context.player().getInventory().setItem(0, named(Items.OAK_LOG, 2, "Quest delivery"));
        context.check("matching named items complete the target", task.autoCompleteObjective(context.player(), progress));
        context.check("named consumption preserves differently named and unnamed items", count(context, Items.OAK_LOG) == 6
                && context.player().getInventory().getItem(1).getCount() == 3 && context.player().getInventory().getItem(2).getCount() == 3);
    }

    private static void verifyFoodTargets(ServerContext context) {
        var task = fruit();
        context.check("food tag accepts apples in the requested hand", task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.MAIN_HAND));
        context.check("food tag accepts melon slices in the same tag", task.matches(context.player(), new ItemStack(Items.MELON_SLICE), InteractionHand.MAIN_HAND));
        context.check("food tag rejects edible bread outside the tag", !task.matches(context.player(), new ItemStack(Items.BREAD), InteractionHand.MAIN_HAND));
        context.check("food tag rejects the other hand", !task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.OFF_HAND));
        task.hand = ItemUseHand.OFF_HAND;
        context.check("off-hand filter accepts the requested hand only", task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.OFF_HAND)
                && !task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.MAIN_HAND));
        task.hand = ItemUseHand.ANY;
        task.itemTag = LOGS;
        context.check("tag membership does not make logs edible", !task.matches(context.player(), new ItemStack(Items.OAK_LOG), InteractionHand.MAIN_HAND));
        for (var tag : INVALID_TAGS) {
            task.itemTag = tag;
            context.check("invalid food tag '" + tag + "' rejects apples", !task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.MAIN_HAND));
        }
        task.itemTargetType = ItemTargetType.ITEM;
        task.itemStack = named(Items.APPLE, 1, "Quest snack");
        context.check("concrete food target preserves its named component", task.matches(context.player(), named(Items.APPLE, 1, "Quest snack"), InteractionHand.MAIN_HAND)
                && !task.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.MAIN_HAND)
                && !task.matches(context.player(), new ItemStack(Items.MELON_SLICE), InteractionHand.MAIN_HAND));
        task.anyFood = true;
        context.check("any-food mode continues to accept other edible items", task.matches(context.player(), new ItemStack(Items.BREAD), InteractionHand.MAIN_HAND));
        context.check("any-food mode still rejects non-food items", !task.matches(context.player(), new ItemStack(Items.OAK_LOG), InteractionHand.MAIN_HAND));
    }

    private static void verifyPersistence(ServerContext context) {
        var item = logs(6, QuestSubmitMode.MANUAL, false);
        item.itemStack = new ItemStack(Items.OAK_LOG);
        var itemCopy = copy(context, item, ItemTask::new);
        context.check("item NBT preserves tag mode and ID", itemCopy.itemTargetType == ItemTargetType.TAG && itemCopy.itemTag.equals(LOGS));
        context.check("item NBT preserves submission settings", itemCopy.itemCount == 6 && itemCopy.submitMode == QuestSubmitMode.MANUAL && !itemCopy.consumeItem);
        inventory(context, new ItemStack(Items.OAK_LOG, 3), new ItemStack(Items.BIRCH_LOG, 3));
        context.check("decoded item tag matches mixed inventory", itemCopy.checkCompletion(context.player()));
        var legacyItem = item.serializeNBT(context.player().registryAccess());
        legacyItem.remove("itemTargetType");
        legacyItem.remove("itemTag");
        var oldItem = new ItemTask();
        oldItem.deserializeNBT(context.player().registryAccess(), legacyItem);
        context.check("old item NBT defaults to concrete item mode", oldItem.itemTargetType == ItemTargetType.ITEM);
        context.check("old item NBT retains its concrete item restriction", oldItem.itemStack.is(Items.OAK_LOG) && !oldItem.checkCompletion(context.player()));

        var block = new BreakBlockTask();
        block.blockTargetType = BlockTargetType.TAG;
        block.blockTag = LOGS;
        block.block = Blocks.OAK_LOG;
        var blockCopy = copy(context, block, BreakBlockTask::new);
        context.check("block NBT preserves tag mode and ID", blockCopy.blockTargetType == BlockTargetType.TAG && blockCopy.blockTag.equals(LOGS));
        context.check("decoded block tag matches both log variants", blockCopy.matches(Blocks.OAK_LOG.defaultBlockState()) && blockCopy.matches(Blocks.BIRCH_LOG.defaultBlockState()));
        var legacyBlock = block.serializeNBT(context.player().registryAccess());
        legacyBlock.remove("blockTargetType");
        legacyBlock.remove("blockTag");
        var oldBlock = new BreakBlockTask();
        oldBlock.deserializeNBT(context.player().registryAccess(), legacyBlock);
        context.check("old block NBT defaults to concrete block mode", oldBlock.blockTargetType == BlockTargetType.BLOCK);
        context.check("old block NBT retains its concrete block", oldBlock.matches(Blocks.OAK_LOG.defaultBlockState()) && !oldBlock.matches(Blocks.BIRCH_LOG.defaultBlockState()));

        var food = fruit();
        food.itemStack = new ItemStack(Items.APPLE);
        var foodCopy = copy(context, food, EatFoodTask::new);
        context.check("food NBT preserves tag mode and ID", foodCopy.itemTargetType == ItemTargetType.TAG && foodCopy.itemTag.equals(FRUIT));
        context.check("decoded food tag retains its hand restriction", foodCopy.matches(context.player(), new ItemStack(Items.MELON_SLICE), InteractionHand.MAIN_HAND)
                && !foodCopy.matches(context.player(), new ItemStack(Items.MELON_SLICE), InteractionHand.OFF_HAND));
        var legacyFood = food.serializeNBT(context.player().registryAccess());
        legacyFood.remove("itemTargetType");
        legacyFood.remove("itemTag");
        var oldFood = new EatFoodTask();
        oldFood.deserializeNBT(context.player().registryAccess(), legacyFood);
        context.check("old food NBT defaults to concrete item mode", oldFood.itemTargetType == ItemTargetType.ITEM);
        context.check("old food NBT retains its concrete food", oldFood.matches(context.player(), new ItemStack(Items.APPLE), InteractionHand.MAIN_HAND)
                && !oldFood.matches(context.player(), new ItemStack(Items.MELON_SLICE), InteractionHand.MAIN_HAND));
    }

    private static ItemTask logs(int count, QuestSubmitMode mode, boolean consume) {
        var task = new ItemTask();
        task.itemTargetType = ItemTargetType.TAG;
        task.itemTag = LOGS;
        task.itemCount = count;
        task.submitMode = mode;
        task.consumeItem = consume;
        return task;
    }

    private static EatFoodTask fruit() {
        var task = new EatFoodTask();
        task.anyFood = false;
        task.itemTargetType = ItemTargetType.TAG;
        task.itemTag = FRUIT;
        task.hand = ItemUseHand.MAIN_HAND;
        return task;
    }

    private static <T extends ITask> T copy(ServerContext context, T task, Supplier<T> factory) {
        var result = factory.get();
        result.deserializeNBT(context.player().registryAccess(), task.serializeNBT(context.player().registryAccess()));
        return result;
    }

    private static ItemStack named(Item item, int count, String name) {
        var stack = new ItemStack(item, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static void inventory(ServerContext context, ItemStack... stacks) {
        var inventory = context.player().getInventory();
        inventory.clearContent();
        for (int slot = 0; slot < stacks.length; slot++) inventory.setItem(slot, stacks[slot]);
        context.player().inventoryMenu.broadcastChanges();
    }

    private static int count(ServerContext context, Item item) {
        return context.player().getInventory().countItem(item);
    }

    private static int logCount(ServerContext context) {
        return count(context, Items.OAK_LOG) + count(context, Items.BIRCH_LOG);
    }
}
