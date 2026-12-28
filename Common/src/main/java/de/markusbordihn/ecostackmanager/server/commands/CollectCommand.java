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

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.ecostackmanager.commands.Command;
import de.markusbordihn.ecostackmanager.entity.DropCollector;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public class CollectCommand extends Command {

  public static final int DEFAULT_RADIUS = 16;
  public static final int MAX_RADIUS = 64;

  private CollectCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("collect")
        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
        .executes(context -> collect(context.getSource(), DEFAULT_RADIUS))
        .then(
            Commands.argument("radius", IntegerArgumentType.integer(1, MAX_RADIUS))
                .executes(
                    context ->
                        collect(
                            context.getSource(),
                            IntegerArgumentType.getInteger(context, "radius"))));
  }

  public static int collect(final CommandSourceStack context, final int radius)
      throws CommandSyntaxException {
    ServerPlayer serverPlayer = context.getPlayerOrException();
    DropCollector.CollectedDrops collectedDrops =
        DropCollector.collect(serverPlayer.level(), serverPlayer.position(), radius);
    return sendSuccessMessage(
        context,
        "Collected "
            + collectedDrops.dropCount()
            + " drops ("
            + collectedDrops.itemCount()
            + " items) and "
            + collectedDrops.experienceOrbCount()
            + " experience orbs within "
            + radius
            + " blocks.");
  }
}
