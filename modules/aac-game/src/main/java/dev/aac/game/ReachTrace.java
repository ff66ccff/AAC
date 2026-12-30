package dev.aac.game;

import java.lang.reflect.Field;
import java.util.function.Predicate;

/** Ray/entity-box intersection used by the Reach getMouseOver override. */
final class ReachTrace {
    static final class Hit {
        final Object entity;
        final double distance;
        final double hitX, hitY, hitZ;

        Hit(Object entity, double distance, double hitX, double hitY, double hitZ) {
            this.entity = entity;
            this.distance = distance;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
        }
    }

    private ReachTrace() {
    }

    static Hit trace(Iterable<?> entities, Object self, Class<?> livingClass,
                     Field posX, Field posY, Field posZ, Field width, Field height,
                     double eyeX, double eyeY, double eyeZ,
                     double dirX, double dirY, double dirZ, double maxDistance,
                     double defaultWidth, double border, Predicate<Object> filter) {
        if (entities == null || self == null || posX == null || posY == null || posZ == null
                || !(maxDistance > 0.0)) return null;
        double len = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        if (!(len > 1.0e-6)) return null;
        double dx = dirX / len, dy = dirY / len, dz = dirZ / len;
        Hit best = null;
        for (Object entity : entities) {
            if (entity == null || entity == self) continue;
            if (livingClass != null && !livingClass.isInstance(entity)) continue;
            if (filter != null && !filter.test(entity)) continue;
            try {
                double x = posX.getDouble(entity);
                double y = posY.getDouble(entity);
                double z = posZ.getDouble(entity);
                if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) continue;
                double w = readFloat(width, entity, (float) defaultWidth);
                if (!(w > 0.0) || !Double.isFinite(w)) w = defaultWidth;
                double h = readFloat(height, entity, 1.8f);
                if (!(h > 0.0) || !Double.isFinite(h)) h = 1.8;
                double half = w * 0.5 + border;
                double t = intersect(eyeX, eyeY, eyeZ, dx, dy, dz,
                        x - half, y - border, z - half,
                        x + half, y + h + border, z + half,
                        maxDistance);
                if (t < 0.0) continue;
                if (best == null || t < best.distance) {
                    best = new Hit(entity, t, eyeX + dx * t, eyeY + dy * t, eyeZ + dz * t);
                }
            } catch (Throwable ignored) {
            }
        }
        return best;
    }

    private static float readFloat(Field field, Object target, float fallback) {
        if (field == null) return fallback;
        try {
            return field.getFloat(target);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static double intersect(double ox, double oy, double oz, double dx, double dy, double dz,
                                    double minX, double minY, double minZ, double maxX, double maxY,
                                    double maxZ, double maxDistance) {
        double[] result = slab(ox, dx, minX, maxX, 0.0, maxDistance);
        if (result == null) return -1.0;
        result = slab(oy, dy, minY, maxY, result[0], result[1]);
        if (result == null) return -1.0;
        result = slab(oz, dz, minZ, maxZ, result[0], result[1]);
        if (result == null) return -1.0;
        return result[0] <= maxDistance ? Math.max(0.0, result[0]) : -1.0;
    }

    private static double[] slab(double origin, double dir, double min, double max, double tMin, double tMax) {
        if (Math.abs(dir) < 1.0e-9) {
            return origin >= min && origin <= max ? new double[] {tMin, tMax} : null;
        }
        double a = (min - origin) / dir;
        double b = (max - origin) / dir;
        if (a > b) { double tmp = a; a = b; b = tmp; }
        tMin = Math.max(tMin, a);
        tMax = Math.min(tMax, b);
        return tMin <= tMax ? new double[] {tMin, tMax} : null;
    }
}
