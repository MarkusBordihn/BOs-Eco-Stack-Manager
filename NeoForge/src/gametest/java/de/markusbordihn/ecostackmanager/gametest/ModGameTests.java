/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.ecostackmanager.gametest;

import de.markusbordihn.ecostackmanager.Constants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// NeoForge has no annotation based game test discovery, so each test is registered here.
@EventBusSubscriber
public final class ModGameTests {

  private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
      DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, Constants.MOD_ID);
  private static final List<TestEntry> TEST_ENTRIES = new ArrayList<>();
  private static final Identifier STRUCTURE =
      Identifier.fromNamespaceAndPath(Constants.MOD_ID, "gametest.3x3x3");
  private static final int MAX_TICKS = 100;
  private static final int HOPPER_MAX_TICKS = 200;

  static {
    register("mod_registered", SmokeTest::testModRegistered);

    register(
        "drops_of_same_type_merge_into_one_entity",
        ItemMergeTests::testDropsOfSameTypeMergeIntoOneEntity);
    register(
        "merged_drop_is_not_left_in_the_tick_list",
        ItemMergeTests::testMergedDropIsNotLeftInTheTickList);
    register(
        "drops_of_different_types_stay_separate",
        ItemMergeTests::testDropsOfDifferentTypesStaySeparate);
    register(
        "merge_above_stack_limit_keeps_all_items",
        ItemMergeTests::testMergeAboveStackLimitKeepsAllItems);
    register("merged_stack_takes_younger_age", ItemMergeTests::testMergedStackTakesYoungerAge);
    register(
        "item_tag_deny_list_keeps_drops_separate",
        ItemMergeTests::testItemTagDenyListKeepsDropsSeparate);
    register("death_drops_stay_separate", ItemMergeTests::testDeathDropsStaySeparate);
    register(
        "despawn_time_is_applied_to_new_drops",
        ItemMergeTests::testDespawnTimeIsAppliedToNewDrops);
    register(
        "move_position_to_last_drop_moves_stack_only_when_enabled",
        ItemMergeTests::testMovePositionToLastDropMovesStackOnlyWhenEnabled);

    register(
        "orbs_within_radius_merge_into_one",
        ExperienceOrbMergeTests::testOrbsWithinRadiusMergeIntoOne);
    register(
        "many_orbs_keep_their_total_experience",
        ExperienceOrbMergeTests::testManyOrbsKeepTheirTotalExperience);
    register(
        "merge_above_maximum_value_keeps_all_experience",
        ExperienceOrbMergeTests::testMergeAboveMaximumValueKeepsAllExperience);
    register("merged_orb_keeps_entity_tags", ExperienceOrbMergeTests::testMergedOrbKeepsEntityTags);
    register(
        "stale_orb_is_removed_once_it_reaches_the_stale_age",
        ExperienceOrbMergeTests::testStaleOrbIsRemovedOnceItReachesTheStaleAge);
    register(
        "disabled_stale_orb_removal_keeps_old_orbs",
        ExperienceOrbMergeTests::testDisabledStaleOrbRemovalKeepsOldOrbs);
    register(
        "move_position_to_last_drop_moves_orb_only_when_enabled",
        ExperienceOrbMergeTests::testMovePositionToLastDropMovesOrbOnlyWhenEnabled);

    register(
        "ingots_compact_into_block_and_nuggets_stay",
        InventoryCompactTests::testIngotsCompactIntoBlockAndNuggetsStay);
    register(
        "nuggets_compact_through_ingots_into_block",
        InventoryCompactTests::testNuggetsCompactThroughIngotsIntoBlock);
    register(
        "irreversible_recipe_is_skipped", InventoryCompactTests::testIrreversibleRecipeIsSkipped);
    register(
        "named_items_are_not_compacted", InventoryCompactTests::testNamedItemsAreNotCompacted);

    register(
        "only_pickable_drops_within_radius_are_collected",
        DropCollectTests::testOnlyPickableDropsWithinRadiusAreCollected);

    register(
        "thousand_drops_become_one_pile", OversizedStackTests::testThousandDropsBecomeOnePile);
    register(
        "hopper_drains_pile_without_loss",
        OversizedStackTests::testHopperDrainsPileWithoutLoss,
        HOPPER_MAX_TICKS);
    register(
        "player_picks_up_summoned_pile_without_loss",
        OversizedStackTests::testPlayerPicksUpSummonedPileWithoutLoss);
    register("saved_pile_keeps_reserve", OversizedStackTests::testSavedPileKeepsReserve);
    register(
        "defaults_keep_vanilla_stack_limit",
        OversizedStackTests::testDefaultsKeepVanillaStackLimit);
    register(
        "pile_stops_at_max_oversized_count_and_keeps_remainder",
        OversizedStackTests::testPileStopsAtMaxOversizedCountAndKeepsRemainder);
    register(
        "burned_pile_is_lost_like_vanilla_stack",
        OversizedStackTests::testBurnedPileIsLostLikeVanillaStack);
    register(
        "pile_fallen_out_of_world_is_lost_like_vanilla_stack",
        OversizedStackTests::testPileFallenOutOfWorldIsLostLikeVanillaStack);
    register(
        "pile_label_color_shows_item_value",
        OversizedStackTests::testPileLabelColorShowsItemValue);

    register(
        "drops_with_different_data_stay_separate",
        ItemProtectionTests::testDropsWithDifferentDataStaySeparate);
    register(
        "drops_with_same_data_merge_and_keep_data",
        ItemProtectionTests::testDropsWithSameDataMergeAndKeepData);
    register(
        "type_limit_removes_plain_items_before_items_with_data",
        ItemProtectionTests::testTypeLimitRemovesPlainItemsBeforeItemsWithData);
    register(
        "young_drops_survive_the_type_limit",
        ItemProtectionTests::testYoungDropsSurviveTheTypeLimit);
    register(
        "container_contents_survive_the_type_limit",
        ItemProtectionTests::testContainerContentsSurviveTheTypeLimit);
    register(
        "player_drops_survive_the_type_limit",
        ItemProtectionTests::testPlayerDropsSurviveTheTypeLimit);
    register(
        "decoration_survives_merging_and_limits",
        ItemProtectionTests::testDecorationSurvivesMergingAndLimits);
    register("resting_drops_merge", RestingItemTests::testRestingDropsMerge);
    register(
        "resting_drops_merge_before_the_limit_removes_any",
        RestingItemTests::testRestingDropsMergeBeforeTheLimitRemovesAny);
    register("resting_drops_in_use_never_merge", RestingItemTests::testRestingDropsInUseNeverMerge);
    register(
        "resting_drops_respect_the_stack_limits",
        RestingItemTests::testRestingDropsRespectTheStackLimits);
    register(
        "resting_merge_interval_of_zero_turns_the_pass_off",
        RestingItemTests::testRestingMergeIntervalOfZeroTurnsThePassOff);
    register(
        "new_drops_do_not_merge_through_walls",
        RestingItemTests::testNewDropsDoNotMergeThroughWalls);
    register(
        "drop_cancelled_by_another_mod_takes_no_items",
        CancelledJoinTests::testDropCancelledByAnotherModTakesNoItems);
    register(
        "restored_drop_is_limited_like_a_new_drop",
        ItemProtectionTests::testRestoredDropIsLimitedLikeANewDrop);
    register(
        "items_with_data_are_never_removed", ItemProtectionTests::testItemsWithDataAreNeverRemoved);
    register(
        "vanilla_merge_keeps_the_protection", ItemProtectionTests::testVanillaMergeKeepsTheProtection);
    register(
        "allow_list_limits_merging_to_listed_items",
        ItemProtectionTests::testAllowListLimitsMergingToListedItems);
    register("zero_limits_keep_every_drop", ItemProtectionTests::testZeroLimitsKeepEveryDrop);
    register(
        "lower_max_stack_size_keeps_remainder",
        ItemProtectionTests::testLowerMaxStackSizeKeepsRemainder);

    register(
        "drop_despawns_after_configured_seconds",
        ItemDespawnTests::testDropDespawnsAfterConfiguredSeconds);
    register(
        "never_despawning_drop_keeps_its_age",
        ItemDespawnTests::testNeverDespawningDropKeepsItsAge);

    register(
        "player_death_drops_keep_every_item_and_its_data",
        DeathDropTests::testPlayerDeathDropsKeepEveryItemAndItsData);
    register(
        "death_drops_use_death_drop_despawn_seconds",
        DeathDropTests::testDeathDropsUseDeathDropDespawnSeconds);
  }

  private ModGameTests() {}

  public static void register(IEventBus modEventBus) {
    TEST_FUNCTIONS.register(modEventBus);
  }

  private static void register(String name, Consumer<GameTestHelper> testFunction) {
    register(name, testFunction, MAX_TICKS);
  }

  private static void register(String name, Consumer<GameTestHelper> testFunction, int maxTicks) {
    TEST_ENTRIES.add(new TestEntry(TEST_FUNCTIONS.register(name, () -> testFunction), maxTicks));
  }

  @SubscribeEvent
  public static void registerGameTests(RegisterGameTestsEvent event) {
    Holder<TestEnvironmentDefinition<?>> environment =
        event.registerEnvironment(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "default"),
            new TestEnvironmentDefinition.AllOf(List.of()));
    for (TestEntry testEntry : TEST_ENTRIES) {
      event.registerTest(
          testEntry.testFunction().getId(),
          new FunctionGameTestInstance(
              testEntry.testFunction().getKey(),
              new TestData<>(environment, STRUCTURE, testEntry.maxTicks(), 0, true)));
    }
  }

  private record TestEntry(
      DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> testFunction,
      int maxTicks) {}
}
