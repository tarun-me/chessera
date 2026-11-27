package com.example.chessera;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

/**
 * Renders crisp vector Apple SF-Symbol-style icons on Canvas (replacing text/emoji navigation)
 * and provides Apple SF Pro / New York typography helpers.
 */
public class AppleSymbolView extends View {

    public static final String SYM_HOME = "house";
    public static final String SYM_BACK = "chevron.left";
    public static final String SYM_CHEVRON_RIGHT = "chevron.right";
    public static final String SYM_GEAR = "gearshape";
    public static final String SYM_UNDO = "arrow.uturn.backward";
    public static final String SYM_SAVE = "square.and.arrow.down";
    public static final String SYM_NEW_GAME = "arrow.clockwise";
    public static final String SYM_PLAY = "play.fill";
    public static final String SYM_CPU = "cpu";
    public static final String SYM_PERSONS = "person.2";
    public static final String SYM_SPARKLES = "sparkles";
    public static final String SYM_VOLUME = "speaker.wave.2";
    public static final String SYM_APPEARANCE = "paintbrush";
    public static final String SYM_CLOSE = "xmark";
    public static final String SYM_HISTORY = "clock.arrow.circlepath";
    public static final String SYM_PROFILE = "person.crop.circle";
    public static final String SYM_TROPHY = "trophy";

    private String symbolName;
    private int iconColor;
    private float strokeWidthDp = 2.1f;
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public AppleSymbolView(Context context, String symbolName, int iconColor) {
        super(context);
        this.symbolName = symbolName;
        this.iconColor = iconColor;
        initPaints();
    }

    public AppleSymbolView(Context context, String symbolName, int iconColor, float strokeWidthDp) {
        super(context);
        this.symbolName = symbolName;
        this.iconColor = iconColor;
        this.strokeWidthDp = strokeWidthDp;
        initPaints();
    }

    private void initPaints() {
        float density = getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(strokeWidthDp * density);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(iconColor);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(iconColor);
    }

    public void setIconColor(int color) {
        this.iconColor = color;
        strokePaint.setColor(color);
        fillPaint.setColor(color);
        invalidate();
    }

    public void setSymbolName(String symbolName) {
        this.symbolName = symbolName;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float s = Math.min(w, h) * 0.34f; // symbol radius scale

        path.reset();

        switch (symbolName) {
            case SYM_BACK: {
                // iOS chevron.left (<)
                path.moveTo(cx + s * 0.35f, cy - s * 0.78f);
                path.lineTo(cx - s * 0.42f, cy);
                path.lineTo(cx + s * 0.35f, cy + s * 0.78f);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_CHEVRON_RIGHT: {
                // iOS chevron.right (>)
                path.moveTo(cx - s * 0.30f, cy - s * 0.65f);
                path.lineTo(cx + s * 0.35f, cy);
                path.lineTo(cx - s * 0.30f, cy + s * 0.65f);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_HOME: {
                // iOS house symbol
                path.moveTo(cx - s * 0.95f, cy - s * 0.05f);
                path.lineTo(cx, cy - s * 0.92f);
                path.lineTo(cx + s * 0.95f, cy - s * 0.05f);
                canvas.drawPath(path, strokePaint);

                path.reset();
                path.moveTo(cx - s * 0.68f, cy - s * 0.22f);
                path.lineTo(cx - s * 0.68f, cy + s * 0.82f);
                path.lineTo(cx + s * 0.68f, cy + s * 0.82f);
                path.lineTo(cx + s * 0.68f, cy - s * 0.22f);
                canvas.drawPath(path, strokePaint);

                // Door
                path.reset();
                path.moveTo(cx - s * 0.22f, cy + s * 0.82f);
                path.lineTo(cx - s * 0.22f, cy + s * 0.22f);
                path.lineTo(cx + s * 0.22f, cy + s * 0.22f);
                path.lineTo(cx + s * 0.22f, cy + s * 0.82f);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_GEAR: {
                // iOS gearshape symbol
                float outerR = s * 0.62f;
                float innerR = s * 0.32f;
                canvas.drawCircle(cx, cy, innerR, strokePaint);
                canvas.drawCircle(cx, cy, outerR, strokePaint);
                for (int i = 0; i < 8; i++) {
                    double angle = i * (Math.PI / 4.0);
                    float x1 = cx + (float) Math.cos(angle) * (outerR - s * 0.04f);
                    float y1 = cy + (float) Math.sin(angle) * (outerR - s * 0.04f);
                    float x2 = cx + (float) Math.cos(angle) * (s * 0.92f);
                    float y2 = cy + (float) Math.sin(angle) * (s * 0.92f);
                    canvas.drawLine(x1, y1, x2, y2, strokePaint);
                }
                break;
            }
            case SYM_UNDO: {
                // iOS arrow.uturn.backward symbol
                // Arrowhead pointing left at top
                float topY = cy - s * 0.32f;
                float botY = cy + s * 0.56f;
                path.moveTo(cx - s * 0.30f, topY - s * 0.38f);
                path.lineTo(cx - s * 0.75f, topY);
                path.lineTo(cx - s * 0.30f, topY + s * 0.38f);
                canvas.drawPath(path, strokePaint);

                // Horizontal stem + U-turn curve
                path.reset();
                path.moveTo(cx - s * 0.70f, topY);
                path.lineTo(cx + s * 0.25f, topY);
                rect.set(cx - s * 0.15f, topY, cx + s * 0.78f, botY);
                path.arcTo(rect, -90f, 180f, false);
                path.lineTo(cx - s * 0.55f, botY);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_SAVE: {
                // iOS square.and.arrow.down (Bookmark / Save tray)
                // Tray box at bottom
                rect.set(cx - s * 0.78f, cy - s * 0.12f, cx + s * 0.78f, cy + s * 0.82f);
                path.moveTo(rect.left, cy - s * 0.05f);
                path.lineTo(rect.left, rect.bottom);
                path.lineTo(rect.right, rect.bottom);
                path.lineTo(rect.right, cy - s * 0.05f);
                canvas.drawPath(path, strokePaint);

                // Downward arrow into tray
                canvas.drawLine(cx, cy - s * 0.88f, cx, cy + s * 0.36f, strokePaint);
                path.reset();
                path.moveTo(cx - s * 0.38f, cy);
                path.lineTo(cx, cy + s * 0.40f);
                path.lineTo(cx + s * 0.38f, cy);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_NEW_GAME: {
                // iOS arrow.clockwise circular refresh symbol
                rect.set(cx - s * 0.78f, cy - s * 0.78f, cx + s * 0.78f, cy + s * 0.78f);
                canvas.drawArc(rect, -35f, 295f, false, strokePaint);

                // Arrowhead at top-right
                float ax = cx + s * 0.64f;
                float ay = cy - s * 0.46f;
                path.moveTo(ax - s * 0.44f, ay - s * 0.06f);
                path.lineTo(ax + s * 0.05f, ay + s * 0.06f);
                path.lineTo(ax + s * 0.08f, ay - s * 0.44f);
                canvas.drawPath(path, strokePaint);
                break;
            }
            case SYM_PLAY: {
                // iOS play.fill triangle
                path.moveTo(cx - s * 0.45f, cy - s * 0.72f);
                path.lineTo(cx + s * 0.72f, cy);
                path.lineTo(cx - s * 0.45f, cy + s * 0.72f);
                path.close();
                canvas.drawPath(path, fillPaint);
                break;
            }
            case SYM_CPU: {
                // iOS cpu chip symbol
                rect.set(cx - s * 0.58f, cy - s * 0.58f, cx + s * 0.58f, cy + s * 0.58f);
                canvas.drawRoundRect(rect, s * 0.18f, s * 0.18f, strokePaint);
                RectF core = new RectF(cx - s * 0.24f, cy - s * 0.24f, cx + s * 0.24f, cy + s * 0.24f);
                canvas.drawRoundRect(core, s * 0.06f, s * 0.06f, fillPaint);
                // Pins
                float[] offsets = {-s * 0.28f, s * 0.28f};
                for (float off : offsets) {
                    canvas.drawLine(cx + off, rect.top, cx + off, rect.top - s * 0.30f, strokePaint);
                    canvas.drawLine(cx + off, rect.bottom, cx + off, rect.bottom + s * 0.30f, strokePaint);
                    canvas.drawLine(rect.left, cy + off, rect.left - s * 0.30f, cy + off, strokePaint);
                    canvas.drawLine(rect.right, cy + off, rect.right + s * 0.30f, cy + off, strokePaint);
                }
                break;
            }
            case SYM_PERSONS: {
                // iOS person.2 symbol
                canvas.drawCircle(cx - s * 0.22f, cy - s * 0.36f, s * 0.32f, strokePaint);
                rect.set(cx - s * 0.82f, cy + s * 0.10f, cx + s * 0.38f, cy + s * 1.15f);
                canvas.drawArc(rect, 195f, 150f, false, strokePaint);

                canvas.drawCircle(cx + s * 0.42f, cy - s * 0.28f, s * 0.25f, strokePaint);
                rect.set(cx + s * 0.02f, cy + s * 0.16f, cx + s * 0.92f, cy + s * 1.05f);
                canvas.drawArc(rect, 210f, 130f, false, strokePaint);
                break;
            }
            case SYM_SPARKLES: {
                // iOS sparkles 4-point star
                drawFourPointStar(canvas, cx - s * 0.12f, cy + s * 0.06f, s * 0.78f);
                drawFourPointStar(canvas, cx + s * 0.56f, cy - s * 0.52f, s * 0.36f);
                break;
            }
            case SYM_VOLUME: {
                // iOS speaker.wave.2
                path.moveTo(cx - s * 0.78f, cy - s * 0.26f);
                path.lineTo(cx - s * 0.42f, cy - s * 0.26f);
                path.lineTo(cx - s * 0.02f, cy - s * 0.66f);
                path.lineTo(cx - s * 0.02f, cy + s * 0.66f);
                path.lineTo(cx - s * 0.42f, cy + s * 0.26f);
                path.lineTo(cx - s * 0.78f, cy + s * 0.26f);
                path.close();
                canvas.drawPath(path, fillPaint);

                rect.set(cx - s * 0.20f, cy - s * 0.45f, cx + s * 0.45f, cy + s * 0.45f);
                canvas.drawArc(rect, -45f, 90f, false, strokePaint);
                rect.set(cx - s * 0.35f, cy - s * 0.78f, cx + s * 0.78f, cy + s * 0.78f);
                canvas.drawArc(rect, -45f, 90f, false, strokePaint);
                break;
            }
            case SYM_APPEARANCE: {
                // iOS circle.lefthalf.filled (Appearance contrast icon)
                canvas.drawCircle(cx, cy, s * 0.78f, strokePaint);
                rect.set(cx - s * 0.78f, cy - s * 0.78f, cx + s * 0.78f, cy + s * 0.78f);
                canvas.drawArc(rect, 90f, 180f, true, fillPaint);
                break;
            }
            case SYM_HISTORY: {
                // iOS clock.arrow.circlepath (History clock with counter-clockwise arrow)
                rect.set(cx - s * 0.78f, cy - s * 0.78f, cx + s * 0.78f, cy + s * 0.78f);
                canvas.drawArc(rect, -135f, 300f, false, strokePaint);
                // Arrowhead at top-left
                float ax = cx - s * 0.56f;
                float ay = cy - s * 0.56f;
                path.moveTo(ax - s * 0.06f, ay + s * 0.42f);
                path.lineTo(ax - s * 0.04f, ay - s * 0.06f);
                path.lineTo(ax + s * 0.44f, ay - s * 0.04f);
                canvas.drawPath(path, strokePaint);
                // Clock hands
                canvas.drawLine(cx, cy - s * 0.40f, cx, cy, strokePaint);
                canvas.drawLine(cx, cy, cx + s * 0.34f, cy + s * 0.22f, strokePaint);
                break;
            }
            case SYM_PROFILE: {
                // iOS person.crop.circle (Circular user profile avatar)
                canvas.drawCircle(cx, cy, s * 0.85f, strokePaint);
                canvas.drawCircle(cx, cy - s * 0.22f, s * 0.28f, strokePaint);
                rect.set(cx - s * 0.58f, cy + s * 0.20f, cx + s * 0.58f, cy + s * 0.96f);
                canvas.drawArc(rect, 195f, 150f, false, strokePaint);
                break;
            }
            case SYM_TROPHY: {
                // iOS trophy cup
                rect.set(cx - s * 0.48f, cy - s * 0.72f, cx + s * 0.48f, cy + s * 0.14f);
                canvas.drawArc(rect, 0f, 180f, false, strokePaint);
                canvas.drawLine(cx - s * 0.48f, cy - s * 0.72f, cx + s * 0.48f, cy - s * 0.72f, strokePaint);
                canvas.drawLine(cx, cy + s * 0.14f, cx, cy + s * 0.68f, strokePaint);
                canvas.drawLine(cx - s * 0.42f, cy + s * 0.68f, cx + s * 0.42f, cy + s * 0.68f, strokePaint);
                break;
            }
            case SYM_CLOSE:
            default: {
                // iOS xmark
                canvas.drawLine(cx - s * 0.52f, cy - s * 0.52f, cx + s * 0.52f, cy + s * 0.52f, strokePaint);
                canvas.drawLine(cx + s * 0.52f, cy - s * 0.52f, cx - s * 0.52f, cy + s * 0.52f, strokePaint);
                break;
            }
        }
    }

    private void drawFourPointStar(Canvas canvas, float x, float y, float radius) {
        Path star = new Path();
        float inner = radius * 0.26f;
        star.moveTo(x, y - radius);
        star.quadTo(x, y, x + radius, y);
        star.quadTo(x, y, x, y + radius);
        star.quadTo(x, y, x - radius, y);
        star.quadTo(x, y, x, y - radius);
        star.close();
        canvas.drawPath(star, fillPaint);
    }

    // =========================================================================
    // APPLE TYPOGRAPHY ENGINE (SF Pro Display, SF Pro Rounded, New York Serif)
    // =========================================================================

    public static void applyAppleFont(TextView tv, SoundAndSettingsManager settings, boolean isBold, boolean isTitle) {
        int fontStyle = (settings != null) ? settings.getAppleFontStyle() : 0;
        Typeface baseTypeface;
        switch (fontStyle) {
            case 1: // SF Pro Rounded feel
                baseTypeface = Typeface.create("sans-serif-medium", isBold ? Typeface.BOLD : Typeface.NORMAL);
                tv.setLetterSpacing(isTitle ? -0.01f : 0.0f);
                break;
            case 2: // Apple New York Editorial Serif
                baseTypeface = Typeface.create(Typeface.SERIF, isBold ? Typeface.BOLD : Typeface.NORMAL);
                tv.setLetterSpacing(isTitle ? -0.015f : 0.0f);
                break;
            case 0: // SF Pro Display / SF Pro Text (Default iPhone Typography)
            default:
                baseTypeface = Typeface.create(isBold ? "sans-serif-medium" : "sans-serif", isBold ? Typeface.BOLD : Typeface.NORMAL);
                // Authentic Apple SF Pro tight negative tracking
                tv.setLetterSpacing(isTitle ? -0.025f : -0.01f);
                break;
        }
        tv.setTypeface(baseTypeface);
    }
}
