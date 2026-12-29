package dev.aac.game;

/** One entity snapshot for the 2D ESP/tracer overlay renderer. */
final class EspTarget {
    final double x, y, z;
    final double width, height;
    final String name;
    final double health;
    final boolean player;
    final double distance;
    /** Item or block identifier for item/storage ESP (empty when unknown). */
    final String id;

    EspTarget(double x, double y, double z, double width, double height, String name, double health,
              boolean player, double distance) {
        this(x, y, z, width, height, name, health, player, distance, "");
    }

    EspTarget(double x, double y, double z, double width, double height, String name, double health,
              boolean player, double distance, String id) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.width = width;
        this.height = height;
        this.name = name;
        this.health = health;
        this.player = player;
        this.distance = distance;
        this.id = id == null ? "" : id;
    }
}
