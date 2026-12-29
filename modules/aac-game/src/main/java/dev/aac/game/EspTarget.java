package dev.aac.game;

/** One entity snapshot for the 2D ESP/tracer overlay renderer. */
final class EspTarget {
    final double x, y, z;
    final double width, height;
    final String name;
    final double health;
    final boolean player;
    final double distance;

    EspTarget(double x, double y, double z, double width, double height, String name, double health,
              boolean player, double distance) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.width = width;
        this.height = height;
        this.name = name;
        this.health = health;
        this.player = player;
        this.distance = distance;
    }
}
