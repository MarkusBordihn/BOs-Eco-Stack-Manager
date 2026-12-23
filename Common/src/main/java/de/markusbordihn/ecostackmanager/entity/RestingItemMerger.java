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

package de.markusbordihn.ecostackmanager.entity;

import de.markusbordihn.ecostackmanager.accessor.ItemEntityAccessor;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class RestingItemMerger {

  private static final double RESTING_SPEED_SQUARED = 1.0E-6d;
  private static final double SAME_HEIGHT_TOLERANCE = 0.01d;

  // Hopper minecarts collect through one full block, so the rail can be two blocks below the item.
  private static final int COLLECTOR_SEARCH_DEPTH = 2;

  private static final Comparator<ItemEntity> LARGEST_STACK_FIRST =
      Comparator.comparingInt(OversizedStackManager::getTotalCount).reversed();

  private RestingItemMerger() {}

  static void mergeNearbyItems(List<ItemEntity> itemsOfSameType) {
    if (ItemEntityConfig.collectRadius <= 0 || itemsOfSameType.size() < 2) {
      return;
    }

    List<ItemEntity> candidates =
        itemsOfSameType.stream()
            .filter(RestingItemMerger::isMergeCandidate)
            .sorted(LARGEST_STACK_FIRST)
            .toList();
    Map<Cell, List<ItemEntity>> candidatesByCell = new HashMap<>();
    for (ItemEntity candidate : candidates) {
      candidatesByCell
          .computeIfAbsent(Cell.of(candidate), cell -> new ArrayList<>())
          .add(candidate);
    }

    for (ItemEntity target : candidates) {
      mergeNeighborsInto(target, candidatesByCell);
    }
  }

  private static void mergeNeighborsInto(
      ItemEntity target, Map<Cell, List<ItemEntity>> candidatesByCell) {
    Cell targetCell = Cell.of(target);
    for (int x = targetCell.x() - 1; x <= targetCell.x() + 1; x++) {
      for (int z = targetCell.z() - 1; z <= targetCell.z() + 1; z++) {
        for (ItemEntity source : candidatesByCell.getOrDefault(new Cell(x, z), List.of())) {
          if (target.isRemoved()) {
            return;
          }

          if (source != target && canMerge(source, target)) {
            ItemEntityManager.mergeItemEntities(source, target);
          }
        }
      }
    }
  }

  private static boolean isMergeCandidate(ItemEntity itemEntity) {
    return ((ItemEntityAccessor) itemEntity).getPickupDelay() <= 0
        && itemEntity.onGround()
        && itemEntity.getDeltaMovement().horizontalDistanceSqr() <= RESTING_SPEED_SQUARED
        && ItemEntityManager.isItemEntityMergeable(itemEntity)
        && itemEntity.level().isLoaded(itemEntity.blockPosition())
        && !isUsedByBlocks(itemEntity);
  }

  private static boolean canMerge(ItemEntity source, ItemEntity target) {
    int collectRadius = ItemEntityConfig.collectRadius;
    return !source.isRemoved()
        && Math.abs(target.getX() - source.getX()) <= collectRadius
        && Math.abs(target.getZ() - source.getZ()) <= collectRadius
        && Math.abs(target.getY() - source.getY()) <= SAME_HEIGHT_TOLERANCE
        && ItemEntityManager.hasMergeCapacity(source, source.getItem(), target, target.getItem())
        && OversizedStackManager.getTotalCount(source) + OversizedStackManager.getTotalCount(target)
            <= ItemEntityManager.getMaxTotalCount(target.getItem())
        && target
            .level()
            .noCollision(
                target.getBoundingBox().minmax(source.getBoundingBox()).deflate(1.0E-7d));
  }

  private static boolean isUsedByBlocks(ItemEntity itemEntity) {
    Level level = itemEntity.level();
    BlockPos itemPosition = itemEntity.blockPosition();
    for (int depth = 0; depth <= COLLECTOR_SEARCH_DEPTH; depth++) {
      BlockState blockState = level.getBlockState(itemPosition.below(depth));
      if (blockState.hasBlockEntity()
          || blockState.isSignalSource()
          || blockState.is(Blocks.TRIPWIRE)
          || blockState.is(BlockTags.RAILS)
          || !blockState.getFluidState().isEmpty()) {
        return true;
      }
    }
    return false;
  }

  private record Cell(int x, int z) {

    private static Cell of(ItemEntity itemEntity) {
      return new Cell(
          Mth.floor(itemEntity.getX() / ItemEntityConfig.collectRadius),
          Mth.floor(itemEntity.getZ() / ItemEntityConfig.collectRadius));
    }
  }
}
