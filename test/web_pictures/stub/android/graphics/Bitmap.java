package android.graphics;

import java.awt.image.BufferedImage;

public class Bitmap {
    public enum Config { ARGB_8888 }
    public BufferedImage image;

    public static Bitmap createBitmap(int[] argb, int w, int h, Config c) {
        Bitmap b = new Bitmap();
        b.image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        b.image.setRGB(0, 0, w, h, argb, 0, w);
        return b;
    }

    public Bitmap extractAlpha() {
        return this;
    }
}
