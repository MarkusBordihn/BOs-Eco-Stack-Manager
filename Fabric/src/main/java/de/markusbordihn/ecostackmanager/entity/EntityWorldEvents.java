/*
 * Copyright 2024 Markus Bordihn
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

import de.markusbordihn.ecostackmanager.accessor.LoadedFromDiskMarker;
import de.markusbordihn.ecostackmanager.mods.ConflictingMods;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;

public class EntityWorldEvents {

  private EntityWorldEvents() {}

  public static void register() {
    ServerEntityEvents.ENTITY_LOAD.register(EntityWorldEvents::handleEntityJoinWorldEvent);
    ServerEntityEvents.ENTITY_UNLOAD.register(EntityWorldEvents::handleEntityLeaveWorldEvent);
    ServerLifecycleEvents.SERVER_STOPPING.register(EntityWorldEvents::handleServerStoppingEvent);
    ServerTickEvents.END_SERVER_TICK.register(EntityWorldEvents::handleServerTickEvent);
  }

  public static void handleServerTickEvent(final MinecraftServer minecraftServer) {
    OversizedStackManager.handleServerTick();
    if (ConflictingMods.allowsItemMerging()) {
      ItemEntityManager.handleServerTick();
    }
    if (ConflictingMods.allowsExperienceOrbMerging()) {
      ExperienceOrbManager.handleServerTick();
    }
  }

  public static void handleEntityJoinWorldEvent(
      final Entity entity, final ServerLevel serverLevel) {
    if (entity instanceof ExperienceOrb experienceOrb
        && ConflictingMods.allowsExperienceOrbMerging()) {
      ExperienceOrbManager.handleExperienceOrbJoinWorldEvent(experienceOrb, serverLevel);
    } else if (entity instanceof ItemEntity itemEntity) {
      if (ConflictingMods.allowsItemMerging()) {
        // Fabric API ServerEntityEvents.ENTITY_LOAD has no loaded-from-disk flag.
        boolean loadedFromDisk =
            itemEntity instanceof LoadedFromDiskMarker loadedFromDiskMarker
                && loadedFromDiskMarker.ecostackmanager$isLoadedFromDisk();
        ItemEntityManager.handleItemJoinWorldEvent(itemEntity, serverLevel, loadedFromDisk);
      }
      OversizedStackManager.handleItemJoinWorldEvent(itemEntity);
    }
  }

  public static void handleServerStoppingEvent(final MinecraftServer minecraftServer) {
    ItemEntityManager.handleServerStopping();
    ExperienceOrbManager.handleServerStopping();
    OversizedStackManager.handleServerStopping();
  }

  public static void handleEntityLeaveWorldEvent(
      final Entity entity, final ServerLevel serverLevel) {
    if (entity instanceof ExperienceOrb experienceOrb
        && ConflictingMods.allowsExperienceOrbMerging()) {
      ExperienceOrbManager.handleExperienceOrbLeaveWorldEvent(experienceOrb, serverLevel);
    } else if (entity instanceof ItemEntity itemEntity) {
      if (ConflictingMods.allowsItemMerging()) {
        ItemEntityManager.handleItemLeaveWorldEvent(itemEntity, serverLevel);
      }
      OversizedStackManager.handleItemLeaveWorldEvent(itemEntity, serverLevel);
    }
  }
}
