package io.github.danclypse.minelock.fabric.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/**
 * Loads every target class of MineLock's mixin configs, so a mixin that no longer applies fails a
 * test instead of a player's game.
 *
 * <p>Reads each config's mixin list and each mixin's {@code @Mixin} targets from the class files
 * without loading the mixins, then loads the targets, which applies the mixins to them.
 */
public final class MixinTargets {
  private static final String MIXIN_ANNOTATION = "Lorg/spongepowered/asm/mixin/Mixin;";

  private MixinTargets() {}

  /**
   * Loads the targets of the mixins listed in a mixin config, for the sections of the current side.
   *
   * @param configName Mixin config resource name, such as {@code minelock.mixins.json}.
   * @param sections Sections of the config to read: {@code mixins}, {@code client}, {@code server}.
   * @return One line per target that failed to load or transform; empty when all loaded.
   * @throws IOException When the config or a mixin class file cannot be read.
   */
  public static List<String> loadAll(String configName, List<String> sections) throws IOException {
    List<String> failures = new ArrayList<>();
    for (String target : targets(configName, sections)) {
      // Loading a target applies its mixins; a required injector that misses throws here.
      try {
        Class.forName(target, false, MixinTargets.class.getClassLoader());
      } catch (Throwable error) {
        failures.add(target + ": " + error);
      }
    }
    return failures;
  }

  /**
   * Lists the target classes of the mixins in the given sections of a mixin config.
   *
   * @param configName Mixin config resource name.
   * @param sections Sections of the config to read.
   * @return Binary class names of the targets, in config order.
   * @throws IOException When the config or a mixin class file cannot be read.
   */
  public static Set<String> targets(String configName, List<String> sections) throws IOException {
    JsonObject config = readJson(configName);
    String mixinPackage = config.get("package").getAsString();
    Set<String> targets = new LinkedHashSet<>();
    for (String section : sections) {
      if (!config.has(section)) {
        continue;
      }
      for (JsonElement mixin : config.getAsJsonArray(section)) {
        String className = mixinPackage + "." + mixin.getAsString();
        targets.addAll(targetsOf(className));
      }
    }
    return targets;
  }

  private static Set<String> targetsOf(String mixinClass) throws IOException {
    ClassNode node = new ClassNode();
    try (InputStream in = resource(mixinClass.replace('.', '/') + ".class")) {
      new ClassReader(in).accept(node, ClassReader.SKIP_CODE);
    }
    Set<String> targets = new LinkedHashSet<>();
    List<AnnotationNode> annotations =
        node.invisibleAnnotations == null ? List.of() : node.invisibleAnnotations;
    for (AnnotationNode annotation : annotations) {
      if (!annotation.desc.equals(MIXIN_ANNOTATION) || annotation.values == null) {
        continue;
      }
      // Annotation values alternate name and value: value holds classes, targets holds names.
      for (int i = 0; i < annotation.values.size(); i += 2) {
        String name = (String) annotation.values.get(i);
        List<?> values = (List<?>) annotation.values.get(i + 1);
        for (Object value : values) {
          targets.add(
              name.equals("value")
                  ? ((Type) value).getClassName()
                  : ((String) value).replace('/', '.'));
        }
      }
    }
    return targets;
  }

  private static JsonObject readJson(String name) throws IOException {
    try (Reader reader = new InputStreamReader(resource(name), StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }

  private static InputStream resource(String name) throws IOException {
    InputStream in = MixinTargets.class.getClassLoader().getResourceAsStream(name);
    if (in == null) {
      throw new IOException("Resource not found: " + name);
    }
    return in;
  }
}
