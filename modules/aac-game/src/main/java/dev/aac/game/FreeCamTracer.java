package dev.aac.game;

import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.RenderMath;

/** Projects the player's torso from the detached camera, independently of entity overlays. */
final class FreeCamTracer {
    private FreeCamTracer() {}

    static RenderMath.Projected project(FreeCamModule camera, double x, double y, double z,
                                        float yaw, float pitch, float fov, int width, int height) {
        if (camera == null || !camera.isEnabled() || !camera.isActive() || !camera.tracers()
                || width <= 0 || height <= 0) return null;
        double[] pos = camera.position();
        RenderMath.Vec3 delta = new RenderMath.Vec3(x - pos[0], y - pos[1] - 0.72, z - pos[2]);
        RenderMath.Projected p = RenderMath.project(delta, CameraMath.viewMatrix(0, 0, 0, yaw, pitch),
                CameraMath.perspective(fov, (float) width / height, 0.05f, 1000f), 0, 0, width, height);
        return p.visible && p.depth > 0.05f && p.screenX >= 0 && p.screenX < width
                && p.screenY >= 0 && p.screenY < height ? p : null;
    }
}
