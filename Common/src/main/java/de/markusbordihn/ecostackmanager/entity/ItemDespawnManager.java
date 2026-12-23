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
import de.markusbordihn.ecostackmanager.config.ResourcePattern;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public class ItemDespawnManager {

  private static final int TICKS_PER_SECOND = 20;

  // Forge items can override ItemEntity#lifespan, despawn times are still based on vanilla 6000.
  private static final int VANILLA_LIFETIME_TICKS =
      ItemEntityConfig.VANILLA_DESPAWN_SECONDS * TICKS_PER_SECOND;

  private ItemDespawnManager() {}

  public static void applyDespawnTime(ItemEntity itemEntity, String itemName) {
    // ItemEntity#setExtendedLifetime and other mods set an age that must not be overwritten.
    if (itemEntity.getAge() != 0) {
      return;
    }

    OptionalInt despawnSeconds =
        DeathDropProtection.isDeathDrop(itemEntity)
            ? OptionalInt.of(ItemEntityConfig.deathDropDespawnSeconds)
            : findDespawnSeconds(itemName, itemEntity.getItem());
    if (despawnSeconds.isPresent()) {
      setDespawnSeconds(itemEntity, despawnSeconds.getAsInt());
    }
  }

  static boolean neverDespawns(ItemEntity itemEntity) {
    OptionalInt despawnSeconds =
        findDespawnSeconds(ItemEntityManager.getItemName(itemEntity), itemEntity.getItem());
    return despawnSeconds.isPresent()
        && despawnSeconds.getAsInt() == ItemEntityConfig.NEVER_DESPAWN_SECONDS;
  }

  static int getTicksSinceDrop(ItemEntity itemEntity) {
    if (itemEntity.getAge() == DropProtection.UNLIMITED_AGE) {
      return itemEntity.tickCount;
    }

    OptionalInt despawnSeconds =
        findDespawnSeconds(ItemEntityManager.getItemName(itemEntity), itemEntity.getItem());
    if (despawnSeconds.isEmpty()
        || despawnSeconds.getAsInt() == ItemEntityConfig.NEVER_DESPAWN_SECONDS) {
      return itemEntity.getAge();
    }

    return itemEntity.getAge() - getInitialAge(despawnSeconds.getAsInt());
  }

  static OptionalInt findDespawnSeconds(String itemName, ItemStack itemStack) {
    ResourcePattern.Kind matchedKind = null;
    int matchedSeconds = 0;
    for (Map.Entry<ResourcePattern, Integer> despawnEntry :
        ItemEntityConfig.despawnSeconds.entrySet()) {
      ResourcePattern resourcePattern = despawnEntry.getKey();
      if (!resourcePattern.matches(itemName, itemStack)) {
        continue;
      }

      int seconds = despawnEntry.getValue();
      if (matchedKind == null
          || resourcePattern.kind().compareTo(matchedKind) < 0
          || (resourcePattern.kind() == matchedKind && isLonger(seconds, matchedSeconds))) {
        matchedKind = resourcePattern.kind();
        matchedSeconds = seconds;
      }
    }
    return matchedKind == null ? OptionalInt.empty() : OptionalInt.of(matchedSeconds);
  }

  private static boolean isLonger(int seconds, int otherSeconds) {
    if (otherSeconds == ItemEntityConfig.NEVER_DESPAWN_SECONDS) {
      return false;
    }

    return seconds == ItemEntityConfig.NEVER_DESPAWN_SECONDS || seconds > otherSeconds;
  }

  private static void setDespawnSeconds(ItemEntity itemEntity, int seconds) {
    if (seconds == ItemEntityConfig.NEVER_DESPAWN_SECONDS) {
      itemEntity.setUnlimitedLifetime();
      itemEntity.addTag(DropProtection.NEVER_DESPAWNS_TAG);
      return;
    }

    ((ItemEntityAccessor) itemEntity).setAge(getInitialAge(seconds));
  }

  private static int getInitialAge(int seconds) {
    return VANILLA_LIFETIME_TICKS - seconds * TICKS_PER_SECOND;
  }
}
