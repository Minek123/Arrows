package android.graphics;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class Canvas {
    public final Graphics2D g;

    public Canvas(Graphics2D g) {
        this.g = g;
    }

    /** White mask picture, painted in the colour of the paint. */
    public void drawBitmap(Bitmap b, Object src, RectF to, Paint p) {
        BufferedImage in = b.image;
        int w = in.getWidth(), h = in.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, (in.getRGB(x, y) >>> 24) == 0 ? 0 : p.colour);
            }
        }
        g.drawImage(out, Math.round(to.left), Math.round(to.top),
                Math.round(to.right - to.left), Math.round(to.bottom - to.top), null);
    }
}
