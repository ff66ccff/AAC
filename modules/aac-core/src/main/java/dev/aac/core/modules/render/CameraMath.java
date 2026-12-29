package dev.aac.core.modules.render;

/**
 * Pure camera math for 3D-to-2D overlay projections (ESP boxes, tracers). Matrices are
 * 4x4 column-major arrays exactly like OpenGL, so the result can be fed straight into
 * {@link RenderMath#project(dev.aac.core.modules.render.RenderMath.Vec3, float[], float[],
 * int, int, int, int)}.
 *
 * <p>Minecraft 1.8.9 camera convention: yaw 0 looks toward +Z, yaw 90 toward -X, positive
 * pitch looks down.</p>
 */
public final class CameraMath {
    private CameraMath() {}

    /** Unit look direction of a camera with the given yaw/pitch (degrees). */
    public static double[] lookVector(float yaw, float pitch) {
        double yawR = Math.toRadians(yaw);
        double pitchR = Math.toRadians(pitch);
        double cosP = Math.cos(pitchR);
        return new double[] {
                -Math.sin(yawR) * cosP,
                -Math.sin(pitchR),
                Math.cos(yawR) * cosP
        };
    }

    /** 4x4 column-major view matrix (world -> camera space, camera looks down -Z). */
    public static float[] viewMatrix(double eyeX, double eyeY, double eyeZ, float yaw, float pitch) {
        double[] f = lookVector(yaw, pitch);
        double[] r = cross(f, new double[] {0.0, 1.0, 0.0});
        double rLen = Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]);
        if (rLen < 1.0e-6) {
            // Looking straight up/down: pick an arbitrary right vector to keep the matrix valid.
            r = new double[] {1.0, 0.0, 0.0};
            rLen = 1.0;
        }
        r[0] /= rLen; r[1] /= rLen; r[2] /= rLen;
        double[] u = cross(r, f);
        return new float[] {
                (float) r[0], (float) u[0], (float) -f[0], 0f,
                (float) r[1], (float) u[1], (float) -f[1], 0f,
                (float) r[2], (float) u[2], (float) -f[2], 0f,
                (float) -dot(r, eyeX, eyeY, eyeZ),
                (float) -dot(u, eyeX, eyeY, eyeZ),
                (float) dot(f, eyeX, eyeY, eyeZ),
                1f
        };
    }

    /** 4x4 column-major perspective projection matrix. */
    public static float[] perspective(float fovDegrees, float aspect, float near, float far) {
        float safeFov = fovDegrees < 10f ? 10f : (fovDegrees > 150f ? 150f : fovDegrees);
        float f = (float) (1.0 / Math.tan(Math.toRadians(safeFov) / 2.0));
        float a = aspect <= 0f ? 1f : aspect;
        float nf = 1f / (near - far);
        return new float[] {
                f / a, 0f, 0f, 0f,
                0f, f, 0f, 0f,
                0f, 0f, (far + near) * nf, -1f,
                0f, 0f, 2f * far * near * nf, 0f
        };
    }

    /** Multiplies two 4x4 column-major matrices ({@code a * b}). */
    public static float[] multiply(float[] a, float[] b) {
        float[] out = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[col * 4 + k];
                }
                out[col * 4 + row] = sum;
            }
        }
        return out;
    }

    /** Transforms a point by a 4x4 column-major matrix, returning {x, y, z, w}. */
    public static float[] transform(float[] m, double x, double y, double z) {
        float[] out = new float[4];
        out[0] = (float) (m[0] * x + m[4] * y + m[8] * z + m[12]);
        out[1] = (float) (m[1] * x + m[5] * y + m[9] * z + m[13]);
        out[2] = (float) (m[2] * x + m[6] * y + m[10] * z + m[14]);
        out[3] = (float) (m[3] * x + m[7] * y + m[11] * z + m[15]);
        return out;
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] {
                a[1] * b[2] - a[2] * b[1],
                a[2] * b[0] - a[0] * b[2],
                a[0] * b[1] - a[1] * b[0]
        };
    }

    private static double dot(double[] a, double x, double y, double z) {
        return a[0] * x + a[1] * y + a[2] * z;
    }
}
