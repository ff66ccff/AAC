package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.HitColorModule;
import dev.aac.core.state.ModuleManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Extra state shared by the two single-pass entity renderers. */
final class EntityTint {
    private static final ThreadLocal<EntityTint> LOCAL = ThreadLocal.withInitial(EntityTint::new);
    private final Object[] entities = new Object[16];
    private final boolean[] saved = new boolean[entities.length];
    private final boolean[] overrideColor = new boolean[entities.length];
    private final int[] colors = new int[entities.length];
    private int depth, overflow;
    private Class<?> clientType;
    private GlAttributes attributes;
    private Method color, blend, enable;
    private Class<?> player;
    private Field hurt;

    static void enter(Object client, Object entity) {
        if (entity == null) return;
        EntityTint scope = LOCAL.get();
        try {
            ModuleManager modules = RootState.get().modules();
            Object raw = modules.get("chams");
            ChamsModule chams = raw instanceof ChamsModule && ((ChamsModule) raw).isEnabled()
                    ? (ChamsModule) raw : null;
            raw = modules.get("hit_color");
            HitColorModule hit = raw instanceof HitColorModule && ((HitColorModule) raw).isEnabled()
                    ? (HitColorModule) raw : null;
            if (scope.depth == 0 && chams == null && hit == null) return;
            if (client != null && scope.clientType != client.getClass()) scope.bind(client.getClass());
            scope.begin(entity, chams, hit);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Optional GL bindings must not prevent the adapter from collecting the entity.
        }
    }

    private void bind(Class<?> client) throws ReflectiveOperationException {
        clientType = client;
        ClassLoader loader = client.getClassLoader();
        attributes = null;
        hurt = null;
        player = null;
        bindGl(Class.forName("org.lwjgl.opengl.GL11", false, loader));
        NameResolver names = NameResolver.forClass(client);
        CbNames cb = names.mode() == NameResolver.Mode.CB ? CbNames.forMinecraftClass(client.getName()) : null;
        String living = "net/minecraft/entity/EntityLivingBase";
        String playerName = cb == null ? names.className("net/minecraft/entity/player/EntityPlayer") : cb.entityPlayerClass;
        player = Class.forName(playerName.replace('/', '.'), false, loader);
        String livingName = cb == null ? names.className(living) : cb.livingBaseClass;
        Class<?> type = Class.forName(livingName.replace('/', '.'), false, loader);
        bindLiving(player, type.getDeclaredField(cb == null ? names.fieldName(living, "hurtTime") : cb.fieldHurtTime));
    }

    void bindLiving(Class<?> playerType, Field hurtTime) {
        player = playerType;
        hurtTime.setAccessible(true);
        hurt = hurtTime;
    }

    void bindGl(Class<?> gl) throws NoSuchMethodException {
        color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
        blend = gl.getMethod("glBlendFunc", int.class, int.class);
        enable = gl.getMethod("glEnable", int.class);
        attributes = new GlAttributes(gl);
    }

    void begin(Object entity, ChamsModule chams, HitColorModule hit) throws ReflectiveOperationException {
        if (depth == entities.length) {
            overflow++;
            return;
        }
        int index = depth++;
        entities[index] = entity;
        saved[index] = false;
        if (attributes == null || (chams == null && hit == null)) return;
        boolean isPlayer = player != null && player.isInstance(entity);
        boolean shape = chams != null && (chams.fill() || chams.outline()) && chams.shouldRender(isPlayer);
        boolean tint = hit != null && hit.fill() && hit.shouldApply(isPlayer) && hurt != null
                && hurt.getDeclaringClass().isInstance(entity);
        if (!shape && !tint) return;
        int ticks = tint ? hurt.getInt(entity) : 0;
        // Chams owns polygon mode and the base color. HitColor supplies hurt feedback
        // (or both colors on its own). Do not use the sign of ARGB as an enabled flag.
        overrideColor[index] = tint && (!shape || ticks > 0);
        colors[index] = overrideColor[index] ? hit.colorFor(ticks > 0, ticks)
                : chams.renderVisiblePass() ? chams.visibleColor() : chams.hiddenColor();
        attributes.push(GlAttributes.COLOR | GlAttributes.SHAPE | 0x00002000);
        saved[index] = true;
    }

    static void apply() {
        LOCAL.get().applyCurrent();
    }

    void applyCurrent() {
        int index = depth - 1;
        if (overflow != 0 || index < 0 || !saved[index]) return;
        try {
            int argb = colors[index];
            alphaBlend(argb);
            if (overrideColor[index]) {
                color.invoke(null, (argb >>> 16 & 255) / 255f, (argb >>> 8 & 255) / 255f,
                        (argb & 255) / 255f, (argb >>> 24) / 255f);
            }
        } catch (ReflectiveOperationException ignored) {
            // Keep the saved attributes for normal or exceptional cleanup.
        }
    }

    private void alphaBlend(int argb) throws ReflectiveOperationException {
        if ((argb >>> 24) == 255) return;
        enable.invoke(null, 0x0BE2);
        blend.invoke(null, 0x0302, 0x0303);
    }

    static void exit(Object entity) {
        LOCAL.get().finish(entity);
    }

    void finish(Object entity) {
        if (overflow > 0) {
            overflow--;
            return;
        }
        int index = depth - 1;
        while (index >= 0 && entities[index] != entity) index--;
        if (index >= 0) popTo(index);
    }

    static void unwind() {
        EntityTint scope = LOCAL.get();
        scope.overflow = 0;
        scope.popTo(0);
    }

    private void popTo(int index) {
        while (depth > index) {
            entities[--depth] = null;
            if (saved[depth]) attributes.pop();
        }
    }
}
