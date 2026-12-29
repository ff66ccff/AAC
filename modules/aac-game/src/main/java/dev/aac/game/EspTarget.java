package dev.aac.game;

/** Snapshot shared by 2D and 3D renderers. Storage uses a block center, entities use feet. */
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
        this.id = id == null ? "" : id.trim();
    }

    String identifier() {
        return id.isEmpty() ? name : id;
    }

    boolean finite() {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Double.isFinite(width) && Double.isFinite(height);
    }

    double boxWidth(boolean storage) {
        return width > 0 ? width : (storage ? 1.0 : 0.25);
    }

    double boxHeight(boolean storage) {
        return height > 0 ? height : (storage ? 1.0 : 0.25);
    }

    double boxBottom(boolean storage) {
        return storage ? y - boxHeight(true) / 2.0 : y;
    }

    double distanceFrom(double eyeX, double eyeY, double eyeZ) {
        double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
