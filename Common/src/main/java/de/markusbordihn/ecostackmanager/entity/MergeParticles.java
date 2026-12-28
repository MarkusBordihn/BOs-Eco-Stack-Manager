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

import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;

final class MergeParticles {

  // Busy farms merge several drops per tick into one pile, a packet for each would flood clients.
  static final int SEND_INTERVAL_TICKS = 10;

  private static final int PARTICLES_PER_ITEM_ENTITY = 3;
  private static final double HEIGHT_ABOVE_ITEM_ENTITY = 0.35d;
  private static final double SPREAD = 0.3d;

  private static final Set<ItemEntity> mergedItemEntities = new LinkedHashSet<>();

  private static int ticksSinceLastSend = 0;

  private MergeParticles() {}

  static void queue(ItemEntity mergedItemEntity) {
    if (ItemEntityConfig.mergeParticles) {
      mergedItemEntities.add(mergedItemEntity);
    }
  }

  static void handleServerTick() {
    if (++ticksSinceLastSend < SEND_INTERVAL_TICKS) {
      return;
    }

    ticksSinceLastSend = 0;
    mergedItemEntities.forEach(MergeParticles::sendParticles);
    mergedItemEntities.clear();
  }

  static void handleServerStopping() {
    mergedItemEntities.clear();
    ticksSinceLastSend = 0;
  }

  private static void sendParticles(ItemEntity itemEntity) {
    if (!itemEntity.isRemoved() && itemEntity.level() instanceof ServerLevel serverLevel) {
      serverLevel.sendParticles(
          ParticleTypes.HAPPY_VILLAGER,
          itemEntity.getX(),
          itemEntity.getY() + HEIGHT_ABOVE_ITEM_ENTITY,
          itemEntity.getZ(),
          PARTICLES_PER_ITEM_ENTITY,
          SPREAD,
          SPREAD,
          SPREAD,
          0.0d);
    }
  }
}
