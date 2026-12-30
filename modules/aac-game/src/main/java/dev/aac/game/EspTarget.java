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
    final int count;
    final boolean opened;
    final boolean lineOfSight, invisible, self;
    final double maxHealth;
    final int armorPoints;
    final String heldItem;

    EspTarget(double x, double y, double z, double width, double height, String name, double health,
              boolean player, double distance) {
        this(x, y, z, width, height, name, health, player, distance, "");
    }

    EspTarget(double x, double y, double z, double width, double height, String name, double health,
              boolean player, double distance, String id) {
        this(x, y, z, width, height, name, health, player, distance, id, -1, false,
                true, false, false, 20, -1, null);
    }

    static EspTarget item(double x, double y, double z, String label, String id, int count, boolean visible) {
        return new EspTarget(x, y, z, 0.25, 0.25, label, 0, false, 0, id, count, false,
                visible, false, false, 0, -1, null);
    }

    static EspTarget storage(double[] pos, String name, String id, boolean opened) {
        return new EspTarget(pos[0] + 0.5, pos[1] + 0.5, pos[2] + 0.5, 1, 1, name, 0, false, 0,
                id, -1, opened, true, false, false, 0, -1, null);
    }

    static EspTarget projectile(double x, double y, double z, double width, double height,
                                String name, double distance, boolean visible) {
        return new EspTarget(x, y, z, width, height, name, 0, false, distance, "", -1, false,
                visible, false, false, 0, -1, null);
    }

    static EspTarget living(double x, double y, double z, double width, double height, String name,
                            double health, double maxHealth, boolean player, double distance,
                            boolean visible, boolean invisible, boolean self, int armor, String heldItem) {
        return new EspTarget(x, y, z, width, height, name, health, player, distance, "", -1, false,
                visible, invisible, self, maxHealth, armor, heldItem);
    }

    private EspTarget(double x, double y, double z, double width, double height, String name,
                      double health, boolean player, double distance, String id, int count, boolean opened,
                      boolean visible, boolean invisible, boolean self, double maxHealth, int armor, String heldItem) {
        this.count = count;
        this.opened = opened;
        this.lineOfSight = visible;
        this.invisible = invisible;
        this.self = self;
        this.maxHealth = Double.isFinite(maxHealth) && maxHealth > 0 ? maxHealth : 20;
        this.armorPoints = armor;
        this.heldItem = heldItem;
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

    double healthRatio() {
        return Double.isFinite(health) ? Math.max(0, Math.min(1, health / maxHealth)) : 0;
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
