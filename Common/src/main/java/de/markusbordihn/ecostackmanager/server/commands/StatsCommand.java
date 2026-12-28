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

package de.markusbordihn.ecostackmanager.server.commands;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.markusbordihn.ecostackmanager.commands.Command;
import de.markusbordihn.ecostackmanager.config.ItemEntityConfig;
import de.markusbordihn.ecostackmanager.entity.ExperienceOrbManager;
import de.markusbordihn.ecostackmanager.entity.ItemEntityManager;
import de.markusbordihn.ecostackmanager.entity.OversizedStackManager;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;

public class StatsCommand extends Command {

  private static final int HOTSPOT_LIMIT = 3;

  private StatsCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("stats")
        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
        .executes(context -> showStats(context.getSource()));
  }

  public static int showStats(final CommandSourceStack context) {
    sendStatsLine(
        context,
        "Item limits: "
            + formatLimit(ItemEntityConfig.maxNumberOfItemsPerWorld)
            + " per dimension, "
            + formatLimit(ItemEntityConfig.maxNumberOfItemsPerType)
            + " per item type");
    for (ServerLevel serverLevel : context.getServer().getAllLevels()) {
      sendStatsLine(
          context,
          createDimensionLine(
              serverLevel.dimension().identifier().toString(),
              serverLevel.getEntities(EntityTypes.ITEM, Entity::isAlive).size(),
              ItemEntityManager.getTrackedItemEntityCount(serverLevel),
              serverLevel.getEntities(EntityTypes.EXPERIENCE_ORB, Entity::isAlive).size(),
              ExperienceOrbManager.getTrackedExperienceOrbCount(serverLevel),
              OversizedStackManager.getOversizedStackCount(serverLevel),
              OversizedStackManager.getReservedItemCount(serverLevel)));
      sendHotspots(context, serverLevel);
    }
    return SINGLE_SUCCESS;
  }

  static String createDimensionLine(
      String dimensionId,
      int loadedItems,
      int trackedItems,
      int loadedOrbs,
      int trackedOrbs,
      int piles,
      long reservedItems) {
    if (loadedItems == 0 && loadedOrbs == 0) {
      return "- " + dimensionId + ": no drops";
    }

    return String.format(
        "- %s: items %d (%d tracked), orbs %d (%d tracked), piles %d (+%d items)",
        dimensionId, loadedItems, trackedItems, loadedOrbs, trackedOrbs, piles, reservedItems);
  }

  private static String formatLimit(int limit) {
    return limit > 0 ? String.valueOf(limit) : "off";
  }

  private static void sendHotspots(final CommandSourceStack context, ServerLevel serverLevel) {
    Map<ChunkPos, Integer> dropCountPerChunk = new HashMap<>();
    for (Entity entity : serverLevel.getAllEntities()) {
      if (entity.isAlive() && (entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
        dropCountPerChunk.merge(entity.chunkPosition(), 1, Integer::sum);
      }
    }

    dropCountPerChunk.entrySet().stream()
        .sorted(Map.Entry.<ChunkPos, Integer>comparingByValue().reversed())
        .limit(HOTSPOT_LIMIT)
        .forEach(
            hotspot ->
                sendHotspotLine(context, serverLevel, hotspot.getKey(), hotspot.getValue()));
  }

  static String createTeleportCommand(String dimensionId, int blockX, int blockZ) {
    return "/execute in " + dimensionId + " run tp @s " + blockX + " ~ " + blockZ;
  }

  private static void sendHotspotLine(
      final CommandSourceStack context, ServerLevel serverLevel, ChunkPos chunkPos, int dropCount) {
    int blockX = chunkPos.getMiddleBlockX();
    int blockZ = chunkPos.getMiddleBlockZ();
    Component message =
        Component.literal(
                "  hotspot at " + blockX + " ~ " + blockZ + ": " + dropCount + " items and orbs")
            .withStyle(
                style ->
                    style.withClickEvent(
                        new ClickEvent.SuggestCommand(
                            createTeleportCommand(
                                serverLevel.dimension().identifier().toString(),
                                blockX,
                                blockZ))));
    context.sendSuccess(() -> message, false);
  }

  private static void sendStatsLine(final CommandSourceStack context, final String message) {
    context.sendSuccess(() -> Component.literal(message), false);
  }
}
