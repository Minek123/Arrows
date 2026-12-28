package android.graphics;

public class Paint {
    public static final int FILTER_BITMAP_FLAG = 2;
    public int colour;

    public Paint() { }

    public Paint(int flags) { }

    public void setColor(int c) {
        colour = c;
    }
}
