package io.github.danclypse.minelock.config;

/** The side a config key belongs to, and so the file it is stored in. */
public enum ConfigSide {
  /** Gameplay keys the server decides; stored in {@code minelock-server.json}. */
  SERVER("minelock-server.json"),
  /** Keys each player decides for their own client; stored in {@code minelock-client.json}. */
  CLIENT("minelock-client.json");

  private final String fileName;

  ConfigSide(String fileName) {
    this.fileName = fileName;
  }

  /**
   * Gives the name of this side's file in the game's config folder.
   *
   * @return The file name, such as {@code minelock-server.json}.
   */
  public String fileName() {
    return fileName;
  }
}
