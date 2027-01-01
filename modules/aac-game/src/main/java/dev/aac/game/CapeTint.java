package dev.aac.game;

import java.awt.image.BufferedImage;

/** Retain just the last original so live color changes never compound or require a new download. */
final class CapeTint {
    private String url;
    private BufferedImage original;
    private final java.util.Map<String, Integer> colors = new java.util.HashMap<>();

    BufferedImage original(String target) {
        return target.equals(url) ? original : null;
    }

    boolean matches(String target, int tint) {
        Integer color = colors.get(target);
        return tint == (color == null ? 0xFFFFFFFF : color.intValue());
    }

    void uploaded(String target, BufferedImage image, int tint) {
        url = target;
        original = image;
        colors.put(target, tint);
    }

    static BufferedImage apply(BufferedImage image, int tint) {
        if (tint == 0xFFFFFFFF) return image;
        int w = image.getWidth(), h = image.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int pixel = image.getRGB(x, y);
                int out = 0;
                for (int shift = 0; shift < 32; shift += 8) {
                    int channel = ((pixel >>> shift) & 255) * ((tint >>> shift) & 255);
                    out |= ((channel + 127) / 255) << shift;
                }
                result.setRGB(x, y, out);
            }
        }
        return result;
    }
}
