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

package de.markusbordihn.ecostackmanager.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import de.markusbordihn.ecostackmanager.Constants;
import de.markusbordihn.ecostackmanager.commands.manager.CommandManager;
import de.markusbordihn.ecostackmanager.config.CommandConfig;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;

class CommandPermissionTest {

  private static final CommandDispatcher<CommandSourceStack> commandDispatcher =
      new CommandDispatcher<>();

  @BeforeAll
  static void registerCommands() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    Bootstrap.validate();
    CommandManager.registerCommands(commandDispatcher, null);
  }

  private static CommandSourceStack mockSource(int permissionLevel) {
    CommandSourceStack source =
        mock(CommandSourceStack.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    when(source.hasPermission(anyInt()))
        .thenAnswer(invocation -> invocation.<Integer>getArgument(0) <= permissionLevel);
    return source;
  }

  private static boolean canExecute(String command, int permissionLevel) {
    ParseResults<CommandSourceStack> parseResults =
        commandDispatcher.parse(
            Constants.MOD_COMMAND + " " + command, mockSource(permissionLevel));
    return !parseResults.getReader().canRead()
        && parseResults.getExceptions().isEmpty()
        && parseResults.getContext().getCommand() != null;
  }

  @Test
  @DisplayName("collect needs gamemaster permission")
  void collectNeedsGamemasterPermission() {
    assertFalse(canExecute("collect", Commands.LEVEL_MODERATORS));
    assertTrue(canExecute("collect", Commands.LEVEL_GAMEMASTERS));
  }

  @Test
  @DisplayName("collect accepts radius 1 to 64 only")
  void collectRadiusIsLimited() {
    assertTrue(canExecute("collect 1", Commands.LEVEL_GAMEMASTERS));
    assertTrue(canExecute("collect 64", Commands.LEVEL_GAMEMASTERS));
    assertFalse(canExecute("collect 0", Commands.LEVEL_GAMEMASTERS));
    assertFalse(canExecute("collect 65", Commands.LEVEL_GAMEMASTERS));
  }

  @Test
  @DisplayName("compact follows compact_permission_level")
  void compactFollowsConfiguredPermissionLevel() {
    int originalCompactPermissionLevel = CommandConfig.compactPermissionLevel;
    try {
      assertFalse(canExecute("compact", Commands.LEVEL_ALL));
      assertTrue(canExecute("compact", Commands.LEVEL_GAMEMASTERS));

      CommandConfig.compactPermissionLevel = Commands.LEVEL_ALL;
      assertTrue(canExecute("compact", Commands.LEVEL_ALL));

      CommandConfig.compactPermissionLevel = Commands.LEVEL_OWNERS;
      assertFalse(canExecute("compact", Commands.LEVEL_ADMINS));
    } finally {
      CommandConfig.compactPermissionLevel = originalCompactPermissionLevel;
    }
  }

  @Test
  @DisplayName("reload needs admin permission, stats and debug need gamemaster permission")
  void serverCommandsNeedOperatorPermission() {
    assertFalse(canExecute("reload", Commands.LEVEL_GAMEMASTERS));
    assertTrue(canExecute("reload", Commands.LEVEL_ADMINS));
    assertFalse(canExecute("stats", Commands.LEVEL_MODERATORS));
    assertTrue(canExecute("stats", Commands.LEVEL_GAMEMASTERS));
    assertFalse(canExecute("debug true", Commands.LEVEL_MODERATORS));
    assertTrue(canExecute("debug true", Commands.LEVEL_GAMEMASTERS));
  }
}
