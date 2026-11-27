package com.example.chessera;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Custom 5-Layer Optical Drawable that renders Apple's latest iOS "Liquid Glass" UI material:
 * 1. Frosted refractive glass body gradient
 * 2. Curved top-edge liquid lens specular sheen
 * 3. Bottom-edge caustic light reflection
 * 4. Inner 3D droplet thickness contour ring
 * 5. Variable-angle specular rim highlight (bright top-left & bottom-right glints)
 */
public class LiquidGlassDrawable extends Drawable {

    private final float cornerRadius;
    private final boolean isDarkGlass;
    private final int tintColor;
    private final float glassOpacity;

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topSheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottomCausticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerBevelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF boundsF = new RectF();
    private final RectF innerBoundsF = new RectF();
    private final RectF sheenRectF = new RectF();
    private final Path clipPath = new Path();

    /**
     * @param cornerRadiusPx Corner radius in pixels (use height/2 for capsule/circle)
     * @param isDarkGlass    True for dark frosted glass (modals/sheets), false for standard clear liquid glass
     * @param tintColor      Accent tint color reflected inside the glass
     * @param glassOpacity   Overall opacity multiplier (0.5f to 1.0f)
     */
    public LiquidGlassDrawable(float cornerRadiusPx, boolean isDarkGlass, int tintColor, float glassOpacity) {
        this.cornerRadius = cornerRadiusPx;
        this.isDarkGlass = isDarkGlass;
        this.tintColor = tintColor;
        this.glassOpacity = glassOpacity;

        bodyPaint.setStyle(Paint.Style.FILL);
        topSheenPaint.setStyle(Paint.Style.FILL);
        bottomCausticPaint.setStyle(Paint.Style.FILL);

        outerRimPaint.setStyle(Paint.Style.STROKE);
        outerRimPaint.setStrokeWidth(3.2f);

        innerBevelPaint.setStyle(Paint.Style.STROKE);
        innerBevelPaint.setStrokeWidth(1.5f);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        float w = bounds.width();
        float h = bounds.height();
        if (w <= 0 || h <= 0) return;

        float inset = 1.8f;
        boundsF.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset);
        innerBoundsF.set(boundsF.left + 3f, boundsF.top + 3f, boundsF.right - 3f, boundsF.bottom - 3f);
        sheenRectF.set(boundsF.left, boundsF.top, boundsF.right, boundsF.top + (h * 0.52f));

        clipPath.reset();
        clipPath.addRoundRect(boundsF, cornerRadius, cornerRadius, Path.Direction.CW);

        int tr = Color.red(tintColor);
        int tg = Color.green(tintColor);
        int tb = Color.blue(tintColor);

        if (isDarkGlass) {
            // Deep Refractive Smoked Liquid Glass (for modal sheets & popups over Gemini background)
            int cTopLeft = Color.argb((int) (238 * glassOpacity), 18, 22, 42);
            int cMid = Color.argb((int) (228 * glassOpacity), 12, 15, 30);
            int cBotRight = Color.argb((int) (235 * glassOpacity),
                    Math.min(255, 16 + tr / 7),
                    Math.min(255, 18 + tg / 7),
                    Math.min(255, 36 + tb / 6));

            bodyPaint.setShader(new LinearGradient(
                    boundsF.left, boundsF.top, boundsF.right, boundsF.bottom,
                    new int[]{cTopLeft, cMid, cBotRight},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP
            ));
        } else {
            // Translucent iOS Liquid Glass Card / Pill / Circle Button
            int c1 = Color.argb((int) (82 * glassOpacity), 255, 255, 255);
            int c2 = Color.argb((int) (36 * glassOpacity),
                    Math.min(255, 220 + tr / 8),
                    Math.min(255, 225 + tg / 8),
                    255);
            int c3 = Color.argb((int) (58 * glassOpacity),
                    Math.min(255, 195 + tr / 5),
                    Math.min(255, 205 + tg / 5),
                    Math.min(255, 235 + tb / 8));

            bodyPaint.setShader(new LinearGradient(
                    boundsF.left, boundsF.top, boundsF.right, boundsF.bottom,
                    new int[]{c1, c2, c3},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }

        // Top Curved Liquid Lens Specular Gloss
        topSheenPaint.setShader(new LinearGradient(
                boundsF.left, boundsF.top,
                boundsF.left, boundsF.top + (h * 0.48f),
                new int[]{
                        Color.argb(isDarkGlass ? 65 : 95, 255, 255, 255),
                        Color.argb(isDarkGlass ? 16 : 25, 255, 255, 255),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        ));

        // Bottom Caustic Refraction Glow (Gemini prism bounce light)
        bottomCausticPaint.setShader(new LinearGradient(
                boundsF.left, boundsF.bottom,
                boundsF.left, boundsF.bottom - (h * 0.42f),
                new int[]{
                        Color.argb(isDarkGlass ? 55 : 70, tr, tg, tb),
                        Color.TRANSPARENT
                },
                null,
                Shader.TileMode.CLAMP
        ));

        // Variable-Angle Specular Liquid Rim Highlight
        outerRimPaint.setShader(new LinearGradient(
                boundsF.left, boundsF.top, boundsF.right, boundsF.bottom,
                new int[]{
                        Color.parseColor("#EEFFFFFF"), // Bright top-left specular glint
                        Color.parseColor("#44A5F3FC"), // Mid translucent refraction
                        Color.parseColor("#28C084FC"), // Mid-low violet prism
                        Color.parseColor("#BBE0F2FE")  // Bottom-right secondary glint
                },
                new float[]{0f, 0.38f, 0.68f, 1f},
                Shader.TileMode.CLAMP
        ));

        // Inner 3D Droplet Thickness Contour
        innerBevelPaint.setShader(new LinearGradient(
                innerBoundsF.left, innerBoundsF.top, innerBoundsF.right, innerBoundsF.bottom,
                new int[]{
                        Color.parseColor("#55FFFFFF"),
                        Color.parseColor("#10FFFFFF"),
                        Color.parseColor("#38FFFFFF")
                },
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    public void draw(Canvas canvas) {
        if (boundsF.isEmpty()) return;

        // 1. Clipped Liquid Glass Interior (Body + Top Lens Gloss + Bottom Caustic Glow)
        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRoundRect(boundsF, cornerRadius, cornerRadius, bodyPaint);
        canvas.drawRect(sheenRectF, topSheenPaint);
        canvas.drawRect(boundsF, bottomCausticPaint);
        canvas.restore();

        // 2. Inner 3D Droplet Contour Ring
        float innerR = Math.max(2f, cornerRadius - 2.5f);
        canvas.drawRoundRect(innerBoundsF, innerR, innerR, innerBevelPaint);

        // 3. Outer Specular Liquid Glass Rim Highlight
        canvas.drawRoundRect(boundsF, cornerRadius, cornerRadius, outerRimPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        bodyPaint.setAlpha(alpha);
        outerRimPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        bodyPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
