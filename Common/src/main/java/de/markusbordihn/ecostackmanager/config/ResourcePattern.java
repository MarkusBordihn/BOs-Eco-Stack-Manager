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

package de.markusbordihn.ecostackmanager.config;

import de.markusbordihn.ecostackmanager.Constants;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public record ResourcePattern(Kind kind, String name, TagKey<Item> itemTag) {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String ITEM_TAG_PREFIX = "#";
  private static final String NAMESPACE_WILDCARD_SUFFIX = ":*";

  public static Optional<ResourcePattern> parse(String entry) {
    if (entry.endsWith(NAMESPACE_WILDCARD_SUFFIX)) {
      String namespace = entry.substring(0, entry.length() - NAMESPACE_WILDCARD_SUFFIX.length());
      if (!namespace.isEmpty() && ResourceLocation.tryParse(namespace + ':') != null) {
        return Optional.of(new ResourcePattern(Kind.NAMESPACE, namespace, null));
      }
    } else if (entry.startsWith(ITEM_TAG_PREFIX)) {
      ResourceLocation tagLocation =
          ResourceLocation.tryParse(entry.substring(ITEM_TAG_PREFIX.length()));
      if (tagLocation != null) {
        return Optional.of(
            new ResourcePattern(
                Kind.ITEM_TAG, tagLocation.toString(), TagKey.create(Registries.ITEM, tagLocation)));
      }
    } else {
      ResourceLocation location = ResourceLocation.tryParse(entry);
      if (location != null) {
        return Optional.of(new ResourcePattern(Kind.NAME, location.toString(), null));
      }
    }

    log.warn("[Config] Ignoring invalid entry '{}'", entry);
    return Optional.empty();
  }

  public static List<ResourcePattern> parseAll(Collection<String> entries) {
    return entries.stream().map(ResourcePattern::parse).flatMap(Optional::stream).toList();
  }

  public static boolean matchesAny(List<ResourcePattern> resourcePatterns, String resourceName) {
    return matchesAny(resourcePatterns, resourceName, ItemStack.EMPTY);
  }

  public static boolean matchesAny(
      List<ResourcePattern> resourcePatterns, String resourceName, ItemStack itemStack) {
    for (ResourcePattern resourcePattern : resourcePatterns) {
      if (resourcePattern.matches(resourceName, itemStack)) {
        return true;
      }
    }
    return false;
  }

  public boolean matches(String resourceName, ItemStack itemStack) {
    return switch (this.kind) {
      case NAME -> this.name.equals(resourceName);
      case NAMESPACE ->
          resourceName.length() > this.name.length()
              && resourceName.charAt(this.name.length()) == ':'
              && resourceName.startsWith(this.name);
      case ITEM_TAG -> itemStack.is(this.itemTag);
    };
  }

  public String entry() {
    return switch (this.kind) {
      case NAME -> this.name;
      case NAMESPACE -> this.name + NAMESPACE_WILDCARD_SUFFIX;
      case ITEM_TAG -> ITEM_TAG_PREFIX + this.name;
    };
  }

  // Declaration order is the match precedence used by ItemDespawnManager#findDespawnSeconds.
  public enum Kind {
    NAME,
    ITEM_TAG,
    NAMESPACE
  }
}
