package app.betterui.skin;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.View;

import java.lang.reflect.Method;

/** The panel of BetterUi: colour, blur, round corners and the fine light along the upper edge, with its numbers. */
final class PanelDrawable extends Drawable {
    private static final int DARK = 0xFF161616;
    private static final int LIGHT = 0xFFE8E9EE;
    private static final int DARK_EDGE = 0x2EFFFFFF;
    private static final int LIGHT_EDGE = 0x99FFFFFF;
    private static final float CORNER_DP = 29.25f;
    private static final float BLUR_DP = 30;
    private static final float EDGE_DP = 0.8f;

    private final View host;
    private final float corner;
    private final int blurRadius;
    private final Rect panel = new Rect();
    private final Path shape = new Path();
    private final RectF edge = new RectF();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean docked = true;
    private boolean dark = true;
    private boolean blurWanted;
    private int seeThrough;
    /** Belongs to one window connection and is made anew with the next one. */
    private Object connection;
    private Drawable blur;
    private boolean blurRefused;

    PanelDrawable(View host) {
        this.host = host;
        float density = host.getResources().getDisplayMetrics().density;
        corner = CORNER_DP * density;
        blurRadius = Math.round(BLUR_DP * density);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(EDGE_DP * density);
    }

    void setLook(boolean isDark, boolean isBlurred, int transparency) {
        if (dark != isDark || blurWanted != isBlurred || seeThrough != transparency) {
            dark = isDark;
            blurWanted = isBlurred;
            seeThrough = transparency;
            connection = null;
            blur = null;
            update();
        }
    }

    void setPanel(Rect bounds, boolean isDocked) {
        panel.set(bounds);
        docked = isDocked;
        update();
    }

    boolean isDocked() {
        return docked;
    }

    private void update() {
        float low = docked ? 0 : corner;
        shape.reset();
        shape.addRoundRect(new RectF(panel), new float[] {corner, corner, corner, corner, low, low, low, low},
                Path.Direction.CW);
        float half = line.getStrokeWidth() / 2;
        edge.set(panel);
        edge.inset(half, half);
        int light = dark ? DARK_EDGE : LIGHT_EDGE;
        line.setShader(new LinearGradient(0, panel.top, 0, panel.top + corner, light, light & 0xFFFFFF,
                Shader.TileMode.CLAMP));
        invalidateSelf();
        host.invalidate();
    }

    @Override
    public void draw(Canvas canvas) {
        if (panel.isEmpty()) {
            return;
        }
        int solid = dark ? DARK : LIGHT;
        Drawable glass = blurWanted && canvas.isHardwareAccelerated() ? blur() : null;
        if (glass != null) {
            glass.setBounds(panel);
            glass.draw(canvas);
        } else {
            // BetterUi does the same: without a blur the text behind the keys would only disturb.
            fill.setColor(solid);
            canvas.drawPath(shape, fill);
        }
        canvas.save();
        canvas.clipRect(panel.left, panel.top, panel.right, panel.top + corner);
        canvas.drawRoundRect(edge.left, edge.top, edge.right, edge.bottom + 2 * corner, corner, corner, line);
        canvas.restore();
    }

    private Drawable blur() {
        if (blurRefused) {
            return null;
        }
        try {
            Object root = View.class.getMethod("getViewRootImpl").invoke(host);
            if (root == null) {
                return null;
            }
            if (root != connection || blur == null) {
                blur = (Drawable) root.getClass().getMethod("createBackgroundBlurDrawable").invoke(root);
                connection = root;
                Class<?> type = blur.getClass();
                type.getMethod("setBlurRadius", int.class).invoke(blur, blurRadius);
                int alpha = Math.round((100 - seeThrough) * 2.55f);
                type.getMethod("setColor", int.class).invoke(blur, (dark ? DARK : LIGHT) & 0xFFFFFF | alpha << 24);
            }
            float low = docked ? 0 : corner;
            Method corners = blur.getClass()
                    .getMethod("setCornerRadius", float.class, float.class, float.class, float.class);
            corners.invoke(blur, corner, corner, low, low);
            return blur;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(SkinModule.TAG, "no blur, plain panel instead", e);
            blurRefused = true;
            blur = null;
            return null;
        }
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void setAlpha(int alpha) {
        // The panel has the opacity from the settings.
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        // Nothing tints the panel.
    }
}
