package dev.aac.core.modules;

/** Classifies entities from a snapshot of their observed attributes. */
public final class AntiBotModel {
    private AntiBotModel() {
    }

    public static final class EntityInfo {
        public final String name;
        public final double x, y, z;
        public final int ticksExisted;
        public final boolean hasArmor;
        public final boolean hasPing;
        public final boolean validName;
        public final boolean duplicateName;

        public EntityInfo(String name, double x, double y, double z, int ticksExisted,
                          boolean hasArmor, boolean hasPing, boolean validName,
                          boolean duplicateName) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ticksExisted = ticksExisted;
            this.hasArmor = hasArmor;
            this.hasPing = hasPing;
            this.validName = validName;
            this.duplicateName = duplicateName;
        }
    }

    public static boolean isBot(EntityInfo e, String mode, boolean requireArmor,
                                boolean requirePing, boolean requireValidName) {
        if (e == null) {
            return true;
        }
        boolean hypixel2 = "HYPIXEL_2".equalsIgnoreCase(mode);
        if (hypixel2 || "HYPIXEL".equalsIgnoreCase(mode)) {
            return !e.validName || !e.hasPing || e.ticksExisted < 10
                    || (hypixel2 && (!e.hasArmor || e.duplicateName));
        }
        if ("CUSTOM".equalsIgnoreCase(mode)) {
            return (requireValidName && !e.validName)
                    || (requireArmor && !e.hasArmor)
                    || (requirePing && !e.hasPing);
        }
        return false;
    }
}
