package dev.aac.game;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Smooth anti-aliased text rendered with AWT glyph rasterization and OpenGL textures.
 * Uses reflection for LWJGL GL11 so the core bridge has no compile-time LWJGL dependency.
 * Falls back cleanly (available() == false) when AWT or a GL context is unavailable.
 */
final class SmoothFont {
    private static final int GL_TEXTURE_2D = 0x0DE1;
    private static final int GL_BLEND = 0x0BE2;
    private static final int GL_SRC_ALPHA = 0x0302;
    private static final int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int GL_QUADS = 0x0007;
    private static final int GL_RGBA = 0x1908;
    private static final int GL_UNSIGNED_BYTE = 0x1401;
    private static final int GL_TEXTURE_MIN_FILTER = 0x2801;
    private static final int GL_TEXTURE_MAG_FILTER = 0x2800;
    private static final int GL_TEXTURE_WRAP_S = 0x2802;
    private static final int GL_TEXTURE_WRAP_T = 0x2803;
    private static final int GL_LINEAR = 0x2601;
    private static final int GL_CLAMP_TO_EDGE = 0x812F;
    private static final int GL_TEXTURE_ENV = 0x2300;
    private static final int GL_TEXTURE_ENV_MODE = 0x2200;
    private static final int GL_MODULATE = 0x2100;

    private static final float TEX_SCALE = 2.5f;
    private static final int PAGE_SIZE = 512;

    private final Method glGenTextures, glDeleteTextures, glBindTexture, glTexParameteri;
    private final Method glTexImage2D, glTexSubImage2D, glTexCoord2f, glTexEnvi;
    private final Method glEnable, glDisable, glBlendFunc, glColor4f, glBegin, glEnd, glVertex2f;
    private final boolean available;
    private final String family;
    private final Map<Integer, Atlas> atlases = new HashMap<Integer, Atlas>();

    SmoothFont(ClassLoader loader) {
        Class<?> gl = null;
        try {
            gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
        } catch (Throwable ignored) {
        }
        Method gen = null, del = null, bind = null, param = null, image = null, subImage = null;
        Method coord = null, env = null, enable = null, disable = null, blend = null, color = null;
        Method begin = null, end = null, vertex = null;
        if (gl != null) {
            try {
                gen = gl.getMethod("glGenTextures");
                del = gl.getMethod("glDeleteTextures", int.class);
                bind = gl.getMethod("glBindTexture", int.class, int.class);
                param = gl.getMethod("glTexParameteri", int.class, int.class, int.class);
                image = gl.getMethod("glTexImage2D", int.class, int.class, int.class, int.class,
                        int.class, int.class, int.class, int.class, ByteBuffer.class);
                subImage = gl.getMethod("glTexSubImage2D", int.class, int.class, int.class, int.class,
                        int.class, int.class, int.class, int.class, ByteBuffer.class);
                coord = gl.getMethod("glTexCoord2f", float.class, float.class);
                env = gl.getMethod("glTexEnvi", int.class, int.class, int.class);
                enable = gl.getMethod("glEnable", int.class);
                disable = gl.getMethod("glDisable", int.class);
                blend = gl.getMethod("glBlendFunc", int.class, int.class);
                color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
                begin = gl.getMethod("glBegin", int.class);
                end = gl.getMethod("glEnd");
                vertex = gl.getMethod("glVertex2f", float.class, float.class);
            } catch (Throwable ignored) {
            }
        }
        glGenTextures = gen;
        glDeleteTextures = del;
        glBindTexture = bind;
        glTexParameteri = param;
        glTexImage2D = image;
        glTexSubImage2D = subImage;
        glTexCoord2f = coord;
        glTexEnvi = env;
        glEnable = enable;
        glDisable = disable;
        glBlendFunc = blend;
        glColor4f = color;
        glBegin = begin;
        glEnd = end;
        glVertex2f = vertex;
        String chosen = null;
        try {
            String[] candidates = {"Microsoft YaHei UI", "Microsoft YaHei", "Segoe UI", "Arial"};
            BufferedImage probe = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = probe.createGraphics();
            for (String c : candidates) {
                Font f = new Font(c, Font.PLAIN, 12);
                if (f != null && c.equalsIgnoreCase(f.getFamily())) {
                    chosen = c;
                    break;
                }
            }
            g.dispose();
        } catch (Throwable ignored) {
        }
        family = chosen;
        available = glGenTextures != null && glBindTexture != null && glTexParameteri != null
                && glTexImage2D != null && glTexSubImage2D != null && glTexCoord2f != null
                && glEnable != null && glDisable != null && glBlendFunc != null && glColor4f != null
                && glBegin != null && glEnd != null && glVertex2f != null && family != null;
    }

    boolean available() {
        return available;
    }

    float width(String s, float size, boolean bold) {
        if (!available || s == null || s.isEmpty()) return 0f;
        Atlas atlas = atlas(size, bold);
        if (atlas == null) return 0f;
        Float cached = atlas.widths.get(s);
        if (cached != null) return cached.floatValue();
        float w = 0f;
        for (int i = 0; i < s.length(); i++) {
            w += glyph(atlas, s.charAt(i)).advance;
        }
        if (atlas.widths.size() > 1024) atlas.widths.clear();
        atlas.widths.put(s, Float.valueOf(w));
        return w;
    }

    float height(float size) {
        float sizePx = size * TEX_SCALE;
        return sizePx * 1.12f / TEX_SCALE;
    }

    void draw(String s, float x, float y, float size, boolean bold, int argb) {
        if (!available || s == null || s.isEmpty()) return;
        Atlas atlas = atlas(size, bold);
        if (atlas == null) return;
        float alpha = ((argb >>> 24) & 255) / 255f;
        if (alpha <= 0f) return;
        float r = ((argb >>> 16) & 255) / 255f;
        float g = ((argb >>> 8) & 255) / 255f;
        float b = (argb & 255) / 255f;
        float baseline = y + size * 0.82f;
        float penX = x;
        int bound = -1;
        try {
            glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
            if (glTexEnvi != null) glTexEnvi.invoke(null, Integer.valueOf(GL_TEXTURE_ENV),
                    Integer.valueOf(GL_TEXTURE_ENV_MODE), Integer.valueOf(GL_MODULATE));
            glEnable.invoke(null, Integer.valueOf(GL_BLEND));
            glBlendFunc.invoke(null, Integer.valueOf(GL_SRC_ALPHA), Integer.valueOf(GL_ONE_MINUS_SRC_ALPHA));
            glColor4f.invoke(null, Float.valueOf(r), Float.valueOf(g), Float.valueOf(b), Float.valueOf(alpha));
            for (int i = 0; i < s.length(); i++) {
                Glyph gl = glyph(atlas, s.charAt(i));
                if (gl == null || gl.page == null) {
                    if (gl != null) penX += gl.advance;
                    continue;
                }
                if (gl.page.texId != bound) {
                    bound = gl.page.texId;
                    glBindTexture.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(bound));
                }
                float gx = penX;
                float gy = baseline - gl.ascent;
                glBegin.invoke(null, Integer.valueOf(GL_QUADS));
                glTexCoord2f.invoke(null, Float.valueOf(gl.u0), Float.valueOf(gl.v0));
                glVertex2f.invoke(null, Float.valueOf(gx), Float.valueOf(gy));
                glTexCoord2f.invoke(null, Float.valueOf(gl.u1), Float.valueOf(gl.v0));
                glVertex2f.invoke(null, Float.valueOf(gx + gl.w), Float.valueOf(gy));
                glTexCoord2f.invoke(null, Float.valueOf(gl.u1), Float.valueOf(gl.v1));
                glVertex2f.invoke(null, Float.valueOf(gx + gl.w), Float.valueOf(gy + gl.h));
                glTexCoord2f.invoke(null, Float.valueOf(gl.u0), Float.valueOf(gl.v1));
                glVertex2f.invoke(null, Float.valueOf(gx), Float.valueOf(gy + gl.h));
                glEnd.invoke(null);
                penX += gl.advance;
            }
            glDisable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
        } catch (Throwable ignored) {
        }
    }

    private Atlas atlas(float size, boolean bold) {
        int key = (Float.floatToIntBits(size) << 1) ^ (bold ? 1 : 0);
        Atlas a = atlases.get(Integer.valueOf(key));
        if (a != null) return a;
        try {
            a = new Atlas(size, bold);
            atlases.put(Integer.valueOf(key), a);
            return a;
        } catch (Throwable t) {
            return null;
        }
    }

    private Glyph glyph(Atlas atlas, char ch) {
        Glyph cached = atlas.glyphs.get(Character.valueOf(ch));
        if (cached != null) return cached;
        Glyph glyph = new Glyph();
        try {
            if (ch < 32) {
                glyph.advance = atlas.spaceAdvance;
                atlas.glyphs.put(Character.valueOf(ch), glyph);
                return glyph;
            }
            String text = String.valueOf(ch);
            GlyphVector gv = atlas.font.createGlyphVector(atlas.frc, text);
            double adv = gv.getGlyphPosition(gv.getNumGlyphs()).getX();
            double advance = Math.max(0.0, adv / TEX_SCALE);
            int gw = Math.max(1, (int) Math.ceil(adv)) + 2;
            int gh = Math.max(1, (int) Math.ceil(atlas.ascent + atlas.descent)) + 2;
            BufferedImage img = new BufferedImage(gw, gh, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setFont(atlas.font);
            g.setColor(Color.WHITE);
            g.drawString(text, 1, 1 + atlas.ascent);
            g.dispose();
            glyph.advance = (float) advance;
            glyph.ascent = atlas.ascent / TEX_SCALE;
            glyph.w = gw / TEX_SCALE;
            glyph.h = gh / TEX_SCALE;
            Page page = atlas.pack(gw, gh);
            if (page != null) {
                byte[] data = new byte[gw * gh * 4];
                for (int yy = 0; yy < gh; yy++) {
                    int row = yy * gw * 4;
                    for (int xx = 0; xx < gw; xx++) {
                        int p = img.getRGB(xx, yy);
                        int alpha = (p >>> 24) & 255;
                        int off = row + xx * 4;
                        data[off] = (byte) 255;
                        data[off + 1] = (byte) 255;
                        data[off + 2] = (byte) 255;
                        data[off + 3] = (byte) alpha;
                    }
                }
                uploadGlyph(page, glyph, gw, gh, page.x, page.y, data);
                glyph.page = page;
                glyph.u0 = page.x / (float) PAGE_SIZE;
                glyph.v0 = page.y / (float) PAGE_SIZE;
                glyph.u1 = (page.x + gw) / (float) PAGE_SIZE;
                glyph.v1 = (page.y + gh) / (float) PAGE_SIZE;
            }
        } catch (Throwable ignored) {
            glyph.page = null;
        }
        atlas.glyphs.put(Character.valueOf(ch), glyph);
        return glyph;
    }

    private void uploadGlyph(Page page, Glyph glyph, int gw, int gh, int px, int py, byte[] data)
            throws Exception {
        glEnable.invoke(null, Integer.valueOf(GL_TEXTURE_2D));
        glBindTexture.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(page.texId));
        ByteBuffer buf = ByteBuffer.allocateDirect(data.length);
        buf.put(data);
        buf.flip();
        glTexSubImage2D.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(0),
                Integer.valueOf(px), Integer.valueOf(py), Integer.valueOf(gw), Integer.valueOf(gh),
                Integer.valueOf(GL_RGBA), Integer.valueOf(GL_UNSIGNED_BYTE), buf);
    }

    private final class Atlas {
        final Font font;
        final FontRenderContext frc = new FontRenderContext(null, true, true);
        final int ascent, descent;
        final float spaceAdvance;
        final Map<Character, Glyph> glyphs = new HashMap<Character, Glyph>();
        final Map<String, Float> widths = new HashMap<String, Float>();
        final List<Page> pages = new ArrayList<Page>();
        Page current;

        Atlas(float size, boolean bold) throws Exception {
            float px = Math.max(4f, size * TEX_SCALE);
            font = new Font(family, bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(px);
            LineMetrics lm = font.getLineMetrics("Ag", frc);
            ascent = Math.max(1, (int) Math.ceil(lm.getAscent()));
            descent = Math.max(1, (int) Math.ceil(lm.getDescent()));
            int sp = (int) Math.ceil(font.createGlyphVector(frc, " ").getGlyphPosition(1).getX());
            spaceAdvance = Math.max(1, sp) / TEX_SCALE;
        }

        Page pack(int w, int h) throws Exception {
            if (w + 2 > PAGE_SIZE || h + 2 > PAGE_SIZE) return null;
            if (current == null || current.x + w + 1 > PAGE_SIZE) {
                if (current != null && current.y + current.rowH + h + 1 <= PAGE_SIZE) {
                    current.x = 1;
                    current.y += current.rowH + 1;
                    current.rowH = 0;
                } else {
                    Page p = newPage();
                    if (p == null) return null;
                    pages.add(p);
                    current = p;
                }
            }
            if (current.y + h + 1 > PAGE_SIZE) {
                Page p = newPage();
                if (p == null) return null;
                pages.add(p);
                current = p;
            }
            current.x += w + 1;
            if (h > current.rowH) current.rowH = h;
            Page p = new Page();
            p.texId = current.texId;
            p.x = current.x - w - 1;
            p.y = current.y;
            return p;
        }

        Page newPage() throws Exception {
            Integer id = (Integer) glGenTextures.invoke(null);
            int tex = id.intValue();
            if (tex <= 0) return null;
            glBindTexture.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(tex));
            glTexParameteri.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(GL_TEXTURE_MIN_FILTER), Integer.valueOf(GL_LINEAR));
            glTexParameteri.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(GL_TEXTURE_MAG_FILTER), Integer.valueOf(GL_LINEAR));
            glTexParameteri.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(GL_TEXTURE_WRAP_S), Integer.valueOf(GL_CLAMP_TO_EDGE));
            glTexParameteri.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(GL_TEXTURE_WRAP_T), Integer.valueOf(GL_CLAMP_TO_EDGE));
            ByteBuffer empty = ByteBuffer.allocateDirect(PAGE_SIZE * PAGE_SIZE * 4);
            glTexImage2D.invoke(null, Integer.valueOf(GL_TEXTURE_2D), Integer.valueOf(0), Integer.valueOf(GL_RGBA),
                    Integer.valueOf(PAGE_SIZE), Integer.valueOf(PAGE_SIZE), Integer.valueOf(0),
                    Integer.valueOf(GL_RGBA), Integer.valueOf(GL_UNSIGNED_BYTE), empty);
            Page p = new Page();
            p.texId = tex;
            p.x = 1;
            p.y = 1;
            p.rowH = 0;
            return p;
        }
    }

    private static final class Page {
        int texId;
        int x, y, rowH;
    }

    private static final class Glyph {
        Page page;
        float u0, v0, u1, v1;
        float w, h, advance, ascent;
    }
}
