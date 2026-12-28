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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class InventoryCompactor {

  private static final List<Integer> GRID_SIZES = List.of(3, 2);
  private static final int MAX_COMPACTING_PASSES = 8;
  private static final AbstractContainerMenu COMPACTING_MENU = new CompactingMenu();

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
    Map<Item, Integer> itemCountChanges = new LinkedHashMap<>();
    for (int pass = 0; pass < MAX_COMPACTING_PASSES; pass++) {
      if (!compactOnce(player.getInventory(), player.level(), itemCountChanges)) {
        break;
      }
    }
    return CompactResult.of(itemCountChanges);
  }

  private static boolean compactOnce(
      Inventory inventory, Level level, Map<Item, Integer> itemCountChanges) {
    boolean hasCompactedItems = false;
    for (Map.Entry<Item, Integer> itemCount : countUntaggedItems(inventory).entrySet()) {
      for (int gridSize : GRID_SIZES) {
        int ingredientsPerCraft = gridSize * gridSize;
        if (itemCount.getValue() < ingredientsPerCraft) {
          continue;
        }

        Optional<ItemStack> result =
            findReversibleResult(level, new ItemStack(itemCount.getKey()), gridSize);
        if (result.isEmpty()) {
          continue;
        }

        int crafts = itemCount.getValue() / ingredientsPerCraft;
        removeUntaggedItems(inventory, itemCount.getKey(), crafts * ingredientsPerCraft);
        inventory.placeItemBackInInventory(result.get().copyWithCount(crafts));
        itemCountChanges.merge(itemCount.getKey(), -crafts * ingredientsPerCraft, Integer::sum);
        itemCountChanges.merge(result.get().getItem(), crafts, Integer::sum);
        hasCompactedItems = true;
        break;
      }
    }
    return hasCompactedItems;
  }

  private static Optional<ItemStack> findReversibleResult(
      Level level, ItemStack ingredient, int gridSize) {
    Optional<ItemStack> result =
        craft(level, ingredient, gridSize)
            .filter(resultStack -> resultStack.getCount() == 1 && !resultStack.hasTag());
    if (result.isEmpty()) {
      return Optional.empty();
    }

    boolean isReversible =
        craft(level, result.get(), 1)
            .filter(
                reversedStack ->
                    ItemStack.isSameItemSameTags(reversedStack, ingredient)
                        && reversedStack.getCount() == gridSize * gridSize)
            .isPresent();
    if (!isReversible) {
      return Optional.empty();
    }

    return result;
  }

  private static Optional<ItemStack> craft(Level level, ItemStack ingredient, int gridSize) {
    NonNullList<ItemStack> craftingItems = NonNullList.withSize(gridSize * gridSize, ItemStack.EMPTY);
    for (int slot = 0; slot < craftingItems.size(); slot++) {
      craftingItems.set(slot, ingredient.copyWithCount(1));
    }
    CraftingContainer craftingContainer =
        new TransientCraftingContainer(COMPACTING_MENU, gridSize, gridSize, craftingItems);
    return level
        .getRecipeManager()
        .getRecipeFor(RecipeType.CRAFTING, craftingContainer, level)
        .filter(
            recipe ->
                recipe.getRemainingItems(craftingContainer).stream().allMatch(ItemStack::isEmpty))
        .map(recipe -> recipe.assemble(craftingContainer, level.registryAccess()))
        .filter(resultStack -> !resultStack.isEmpty());
  }

  private static Map<Item, Integer> countUntaggedItems(Inventory inventory) {
    Map<Item, Integer> itemCounts = new LinkedHashMap<>();
    for (ItemStack itemStack : inventory.items) {
      if (!itemStack.isEmpty() && !itemStack.hasTag()) {
        itemCounts.merge(itemStack.getItem(), itemStack.getCount(), Integer::sum);
      }
    }
    return itemCounts;
  }

  private static void removeUntaggedItems(Inventory inventory, Item item, int amount) {
    int remainingAmount = amount;
    for (ItemStack itemStack : inventory.items) {
      if (remainingAmount <= 0) {
        break;
      }
      if (itemStack.is(item) && !itemStack.hasTag()) {
        int removedAmount = Math.min(remainingAmount, itemStack.getCount());
        itemStack.shrink(removedAmount);
        remainingAmount -= removedAmount;
      }
    }
    inventory.setChanged();
  }

  private static final class CompactingMenu extends AbstractContainerMenu {

    private CompactingMenu() {
      super(null, -1);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
      return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
      return false;
    }
  }
}
