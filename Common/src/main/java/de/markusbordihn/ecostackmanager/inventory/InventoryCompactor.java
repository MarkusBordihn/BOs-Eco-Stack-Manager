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

package de.markusbordihn.ecostackmanager.inventory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

public final class InventoryCompactor {

  private static final List<Integer> GRID_SIZES = List.of(3, 2);
  private static final int MAX_COMPACTING_PASSES = 8;

  private InventoryCompactor() {}

  public record CompactResult(int consumedItems, Map<Item, Integer> createdItems) {

    private static CompactResult of(Map<Item, Integer> itemCountChanges) {
      int consumedItems =
          -itemCountChanges.values().stream()
              .filter(countChange -> countChange < 0)
              .mapToInt(Integer::intValue)
              .sum();
      Map<Item, Integer> createdItems = new LinkedHashMap<>(itemCountChanges);
      createdItems.values().removeIf(countChange -> countChange <= 0);
      return new CompactResult(consumedItems, createdItems);
    }
  }

  public static CompactResult compact(Player player) {
    if (!(player.level() instanceof ServerLevel serverLevel)) {
      return new CompactResult(0, Map.of());
    }

    Map<Item, Integer> itemCountChanges = new LinkedHashMap<>();
    for (int pass = 0; pass < MAX_COMPACTING_PASSES; pass++) {
      if (!compactOnce(player.getInventory(), serverLevel, itemCountChanges)) {
        break;
      }
    }
    return CompactResult.of(itemCountChanges);
  }

  private static boolean compactOnce(
      Inventory inventory, ServerLevel serverLevel, Map<Item, Integer> itemCountChanges) {
    boolean hasCompactedItems = false;
    for (Map.Entry<Item, Integer> itemCount : countUntaggedItems(inventory).entrySet()) {
      for (int gridSize : GRID_SIZES) {
        int ingredientsPerCraft = gridSize * gridSize;
        if (itemCount.getValue() < ingredientsPerCraft) {
          continue;
        }

        Optional<ItemStack> result =
            findReversibleResult(serverLevel, new ItemStack(itemCount.getKey()), gridSize);
        if (result.isEmpty()) {
          continue;
        }

        int crafts = itemCount.getValue() / ingredientsPerCraft;
        removeUntaggedItems(inventory, itemCount.getKey(), crafts * ingredientsPerCraft);
        inventory.placeItemBackInInventory(
            result.get().copyWithCount(crafts), Prediction.SERVER_ONLY);
        itemCountChanges.merge(itemCount.getKey(), -crafts * ingredientsPerCraft, Integer::sum);
        itemCountChanges.merge(result.get().getItem(), crafts, Integer::sum);
        hasCompactedItems = true;
        break;
      }
    }
    return hasCompactedItems;
  }

  private static Optional<ItemStack> findReversibleResult(
      ServerLevel serverLevel, ItemStack ingredient, int gridSize) {
    Optional<ItemStack> result =
        craft(serverLevel, ingredient, gridSize)
            .filter(
                resultStack ->
                    resultStack.getCount() == 1 && resultStack.getComponentsPatch().isEmpty());
    if (result.isEmpty()) {
      return Optional.empty();
    }

    boolean isReversible =
        craft(serverLevel, result.get(), 1)
            .filter(
                reversedStack ->
                    ItemStack.isSameItemSameComponents(reversedStack, ingredient)
                        && reversedStack.getCount() == gridSize * gridSize)
            .isPresent();
    if (!isReversible) {
      return Optional.empty();
    }

    return result;
  }

  private static Optional<ItemStack> craft(
      ServerLevel serverLevel, ItemStack ingredient, int gridSize) {
    CraftingInput craftingInput =
        CraftingInput.of(
            gridSize,
            gridSize,
            Collections.nCopies(gridSize * gridSize, ingredient.copyWithCount(1)));
    return serverLevel
        .recipeAccess()
        .getRecipeFor(RecipeType.CRAFTING, craftingInput, serverLevel)
        .filter(
            recipeHolder ->
                recipeHolder.value().getRemainingItems(craftingInput).stream()
                    .allMatch(ItemStack::isEmpty))
        .map(recipeHolder -> recipeHolder.value().assemble(craftingInput))
        .filter(resultStack -> !resultStack.isEmpty());
  }

  private static Map<Item, Integer> countUntaggedItems(Inventory inventory) {
    Map<Item, Integer> itemCounts = new LinkedHashMap<>();
    for (ItemStack itemStack : inventory.getNonEquipmentItems()) {
      if (!itemStack.isEmpty() && itemStack.getComponentsPatch().isEmpty()) {
        itemCounts.merge(itemStack.getItem(), itemStack.getCount(), Integer::sum);
      }
    }
    return itemCounts;
  }

  private static void removeUntaggedItems(Inventory inventory, Item item, int amount) {
    int remainingAmount = amount;
    for (ItemStack itemStack : inventory.getNonEquipmentItems()) {
      if (remainingAmount <= 0) {
        break;
      }
      if (itemStack.is(item) && itemStack.getComponentsPatch().isEmpty()) {
        int removedAmount = Math.min(remainingAmount, itemStack.getCount());
        itemStack.shrink(removedAmount);
        remainingAmount -= removedAmount;
      }
    }
    inventory.setChanged();
  }
}
