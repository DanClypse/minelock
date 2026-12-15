package io.github.danclypse.minelock.fabric;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

/** Checks the built mod jar, which Gradle builds before this test and names in a property. */
class ShippedJarTest {
  private static final Set<String> ALLOWED_DEPENDENCIES =
      Set.of("fabricloader", "minecraft", "java");

  private static ZipFile openJar() throws IOException {
    String path = System.getProperty("minelock.jar");
    assertNotNull(path, "system property minelock.jar is not set");
    return new ZipFile(path);
  }

  private static JsonObject modJson(ZipFile jar) throws IOException {
    ZipEntry entry = jar.getEntry("fabric.mod.json");
    assertNotNull(entry, "fabric.mod.json is missing from the jar");
    try (Reader reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }

  // Players install only the loader and MineLock: no Fabric API, no other mod.
  @Test
  void dependsOnlyOnLoaderMinecraftAndJava() throws IOException {
    try (ZipFile jar = openJar()) {
      JsonObject json = modJson(jar);
      assertEquals(
          new TreeSet<>(ALLOWED_DEPENDENCIES),
          new TreeSet<>(json.getAsJsonObject("depends").keySet()));
      for (String field : List.of("recommends", "suggests", "jars")) {
        assertFalse(json.has(field), "fabric.mod.json must not declare " + field);
      }
    }
  }

  // Nested jars would ship libraries or Fabric API modules inside MineLock.
  @Test
  void bundlesNoJarsAndNoTestCode() throws IOException {
    try (ZipFile jar = openJar()) {
      jar.stream()
          .map(ZipEntry::getName)
          .forEach(name -> {
            assertFalse(name.startsWith("META-INF/jars/"), "nested jar: " + name);
            assertFalse(name.contains("/fabric/test/"), "test class in jar: " + name);
          });
    }
  }

  // The shipped jar carries common's classes, since common is not a separate mod.
  @Test
  void containsCommonClasses() throws IOException {
    try (ZipFile jar = openJar()) {
      assertNotNull(jar.getEntry("io/github/danclypse/minelock/MineLockIds.class"));
    }
  }
}
