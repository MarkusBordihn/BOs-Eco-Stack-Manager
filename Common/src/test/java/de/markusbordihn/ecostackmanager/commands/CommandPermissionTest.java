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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import net.minecraft.commands.ParseBox;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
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

  private static CommandSourceStack mockSource(PermissionLevel permissionLevel) {
    CommandSourceStack source =
        mock(CommandSourceStack.class, withSettings().mockMaker(MockMakers.SUBCLASS));
    when(source.permissions()).thenReturn(LevelBasedPermissionSet.forLevel(permissionLevel));
    return source;
  }

  private static boolean canExecute(String command, PermissionLevel permissionLevel) {
    ParseResults<CommandSourceStack> parseResults =
        commandDispatcher.parse(
            Constants.MOD_COMMAND + " " + command, mockSource(permissionLevel));
    return !parseResults.getReader().canRead()
        && parseResults.getExceptions().isEmpty()
        && parseResults.getContext().getCommand() != null;
  }

  @Test
  @DisplayName("Command tree converts into the server parse and suggestion trees")
  void commandTreeConvertsIntoServerParseAndSuggestionTrees() {
    assertDoesNotThrow(() -> ParseBox.fromFullTree(commandDispatcher));
    assertDoesNotThrow(() -> SuggestionBox.fromFullTree(commandDispatcher));
  }

  @Test
  @DisplayName("collect needs gamemaster permission")
  void collectNeedsGamemasterPermission() {
    assertFalse(canExecute("collect", PermissionLevel.MODERATORS));
    assertTrue(canExecute("collect", PermissionLevel.GAMEMASTERS));
  }

  @Test
  @DisplayName("collect accepts radius 1 to 64 only")
  void collectRadiusIsLimited() {
    assertTrue(canExecute("collect 1", PermissionLevel.GAMEMASTERS));
    assertTrue(canExecute("collect 64", PermissionLevel.GAMEMASTERS));
    assertFalse(canExecute("collect 0", PermissionLevel.GAMEMASTERS));
    assertFalse(canExecute("collect 65", PermissionLevel.GAMEMASTERS));
  }

  @Test
  @DisplayName("compact follows compact_permission_level")
  void compactFollowsConfiguredPermissionLevel() {
    int originalCompactPermissionLevel = CommandConfig.compactPermissionLevel;
    try {
      assertFalse(canExecute("compact", PermissionLevel.ALL));
      assertTrue(canExecute("compact", PermissionLevel.GAMEMASTERS));

      CommandConfig.compactPermissionLevel = PermissionLevel.ALL.id();
      assertTrue(canExecute("compact", PermissionLevel.ALL));

      CommandConfig.compactPermissionLevel = PermissionLevel.OWNERS.id();
      assertFalse(canExecute("compact", PermissionLevel.ADMINS));
    } finally {
      CommandConfig.compactPermissionLevel = originalCompactPermissionLevel;
    }
  }

  @Test
  @DisplayName("reload needs admin permission, stats and debug need gamemaster permission")
  void serverCommandsNeedOperatorPermission() {
    assertFalse(canExecute("reload", PermissionLevel.GAMEMASTERS));
    assertTrue(canExecute("reload", PermissionLevel.ADMINS));
    assertFalse(canExecute("stats", PermissionLevel.MODERATORS));
    assertTrue(canExecute("stats", PermissionLevel.GAMEMASTERS));
    assertFalse(canExecute("debug true", PermissionLevel.MODERATORS));
    assertTrue(canExecute("debug true", PermissionLevel.GAMEMASTERS));
  }
}
