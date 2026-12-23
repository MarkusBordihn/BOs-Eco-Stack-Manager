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

import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.item.ItemEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

final class ItemLimitEnforcer {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private static final int TICKS_PER_SECOND = 20;

  private ItemLimitEnforcer() {}

  static List<ItemEntity> removeItems(
      List<ItemEntity> limitedItems, int limit, int maxRemovals, String limitName) {
    Map<ChunkColumn, Integer> itemCountByChunk = new HashMap<>();
    for (ItemEntity itemEntity : limitedItems) {
      itemCountByChunk.merge(ChunkColumn.of(itemEntity), 1, Integer::sum);
    }

    // The sort is stable and limitedItems are in join order, so equal items leave oldest first.
    List<ItemEntity> removals =
        limitedItems.stream()
            .filter(ItemLimitEnforcer::isRemovable)
            .sorted(
                Comparator.<ItemEntity>comparingInt(
                        itemEntity -> countNearbyItems(itemEntity, itemCountByChunk))
                    .reversed()
                    .thenComparingInt(itemEntity -> itemEntity.getItem().getCount()))
            .limit(maxRemovals)
            .toList();

    for (ItemEntity itemEntity : removals) {
      log.debug(
          "[Item Entity {} Limit {}/{}] Removing item {}",
          limitName,
          limitedItems.size(),
          limit,
          itemEntity);
      itemEntity.discard();
    }
    return removals;
  }

  private static boolean isRemovable(ItemEntity itemEntity) {
    return !OversizedStackManager.hasReserve(itemEntity)
        && ItemDespawnManager.getTicksSinceDrop(itemEntity)
            >= ItemEntityConfig.minimumRemovalAgeSeconds * TICKS_PER_SECOND;
  }

  private static int countNearbyItems(
      ItemEntity itemEntity, Map<ChunkColumn, Integer> itemCountByChunk) {
    ChunkColumn chunkColumn = ChunkColumn.of(itemEntity);
    int itemCount = 0;
    for (int x = chunkColumn.x() - 1; x <= chunkColumn.x() + 1; x++) {
      for (int z = chunkColumn.z() - 1; z <= chunkColumn.z() + 1; z++) {
        itemCount += itemCountByChunk.getOrDefault(new ChunkColumn(x, z), 0);
      }
    }
    return itemCount;
  }

  private record ChunkColumn(int x, int z) {

    private static ChunkColumn of(ItemEntity itemEntity) {
      return new ChunkColumn(
          SectionPos.blockToSectionCoord(itemEntity.getBlockX()),
          SectionPos.blockToSectionCoord(itemEntity.getBlockZ()));
    }
  }
}
