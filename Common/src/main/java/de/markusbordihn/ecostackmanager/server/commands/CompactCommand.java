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
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.MapCodec;
import de.markusbordihn.ecostackmanager.commands.Command;
import de.markusbordihn.ecostackmanager.config.CommandConfig;
import de.markusbordihn.ecostackmanager.inventory.InventoryCompactor;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CompactCommand extends Command {

  private CompactCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("compact")
        .requires(Commands.hasPermission(new ConfiguredPermissionLevelCheck()))
        .executes(context -> compact(context.getSource()));
  }

  private record ConfiguredPermissionLevelCheck() implements PermissionCheck {

    private static final MapCodec<ConfiguredPermissionLevelCheck> MAP_CODEC =
        MapCodec.unit(new ConfiguredPermissionLevelCheck());

    @Override
    public boolean check(final PermissionSet permissionSet) {
      return permissionSet.hasPermission(
          new Permission.HasCommandLevel(
              PermissionLevel.byId(CommandConfig.compactPermissionLevel)));
    }

    @Override
    public MapCodec<ConfiguredPermissionLevelCheck> codec() {
      return MAP_CODEC;
    }
  }

  public static int compact(final CommandSourceStack context) throws CommandSyntaxException {
    ServerPlayer serverPlayer = context.getPlayerOrException();
    InventoryCompactor.CompactResult compactResult = InventoryCompactor.compact(serverPlayer);
    if (compactResult.consumedItems() == 0) {
      return sendFailureMessage(context, "Nothing to compact.");
    }

    return sendSuccessMessage(context, createSuccessMessage(compactResult));
  }

  private static Component createSuccessMessage(InventoryCompactor.CompactResult compactResult) {
    MutableComponent message =
        Component.literal("Compacted " + compactResult.consumedItems() + " items into ");
    String separator = "";
    for (Map.Entry<Item, Integer> createdItem : compactResult.createdItems().entrySet()) {
      message
          .append(separator)
          .append(new ItemStack(createdItem.getKey()).getHoverName())
          .append(" ×" + createdItem.getValue());
      separator = ", ";
    }
    return message.append(".");
  }
}
