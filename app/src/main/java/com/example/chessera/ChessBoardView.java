package com.example.chessera;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import java.util.ArrayList;
import java.util.List;

/**
 * Custom 3D Wooden Chess Board View with handcrafted wood frame, 3D beveled inlaid squares,
 * procedural wood grain, 3D pedestal chess pieces, coordinate engravings, audio/haptic integration,
 * and Apple SpringAnimation motion physics (piece slide, pickup bounce, and square touch ripple).
 */
public class ChessBoardView extends View {

    private final chessGame game;
    private final SoundAndSettingsManager settingsManager;
    private final OnMoveListener moveListener;

    private Paint framePaint, frameShadowLipPaint, frameBevelLightPaint, frameBevelDarkPaint;
    private Paint inlayGoldPaint, inlayGroovePaint, coordPaint, grainPaint;
    private Paint lightSquarePaint, darkSquarePaint, tileBevelLightPaint, tileBevelDarkPaint;
    private Paint selectPaint, selectBorderPaint, lastMovePaint, lastMoveYouPaint, lastMoveOppPaint, dotPaint, captureRingPaint, checkPaint;
    private Paint pieceFillPaint, pieceStrokePaint, pieceShadowPaint, pedestalPaint, pedestalRimPaint;
    private Paint ripplePaint;

    private int selectedRow = -1, selectedCol = -1;
    private int lastFromR = -1, lastFromC = -1, lastToR = -1, lastToC = -1;

    // Separate Historical Review Preview Board (keeps live play state uncorrupted while scrubbing)
    private chessGame reviewPreviewGame = null;

    // Destination Square Classification Badge & Starting-Square Move Origin Marker ("YOU" / "OPP" / "W" / "B")
    private String activeBadgeSymbol = "";
    private String activeBadgeColorHex = "#81B64C";
    private String activeMoveActorCode = "";
    private final RectF actorBadgeRect = new RectF();
    private Paint badgeBgPaint, badgeRimPaint, badgeTextPaint, originBurstPaint;

    // Post-Game Analysis Best-Move Arrow Coordinates (hidden during live mid-game play, shown in Post-Game Review)
    private boolean showBestMoveArrows = false;
    private int bestFromR = -1, bestFromC = -1, bestToR = -1, bestToC = -1;
    private Paint bestArrowPaint, bestArrowHeadPaint;

    // Interactive Pawn Promotion Callback
    public interface OnPromotionRequestedListener {
        void onPromotionRequested(int fromR, int fromC, int toR, int toC, boolean isWhite);
    }

    private OnPromotionRequestedListener promotionListener;

    public void setPromotionListener(OnPromotionRequestedListener listener) {
        this.promotionListener = listener;
    }

    // 1. Interruptible Apple SpringAnimation for Piece Slide (STIFFNESS_MEDIUM, DAMPING_RATIO_NO_BOUNCY)
    private SpringAnimation pieceSlideSpring;
    private boolean isAnimating = false;
    private int animFromR = -1, animFromC = -1, animToR = -1, animToC = -1;
    private char animatingPiece = '.';
    private float animProgress = 1f;

    // 2. Interruptible Apple SpringAnimation for Piece Pickup Bounce (1.0f -> 1.14f, MEDIUM_BOUNCY)
    private SpringAnimation pickupScaleSpring;
    private float selectedPieceScale = 1.0f;

    // 3. Subtle Expanding Touch Ripple on Square Tap
    private ValueAnimator rippleAnimator;
    private float rippleX = -1f, rippleY = -1f;
    private float rippleProgress = 1f;
    private boolean isRippleActive = false;

    private float frameSize;
    private float depthLipHeight;
    private float gridLeft, gridTop, gridSize, squareSize;

    private final List<int[]> legalTargets = new ArrayList<>();
    private final Path gridClipPath = new Path();
    private final RectF outerFrameRect = new RectF();
    private final RectF depthLipRect = new RectF();
    private final RectF innerGrooveRect = new RectF();
    private final RectF goldInlayRect = new RectF();
    private final RectF gridRect = new RectF();

    public interface OnMoveListener {
        void onBoardUpdated(String fen, boolean isGameOver, String statusMessage);
    }

    public ChessBoardView(Context context, chessGame game, SoundAndSettingsManager settingsManager, OnMoveListener listener) {
        super(context);
        this.game = game;
        this.settingsManager = settingsManager;
        this.moveListener = listener;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        initPaints();
    }

    private void initPaints() {
        framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        framePaint.setStyle(Paint.Style.FILL);

        frameShadowLipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        frameShadowLipPaint.setStyle(Paint.Style.FILL);

        frameBevelLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        frameBevelLightPaint.setStyle(Paint.Style.STROKE);
        frameBevelLightPaint.setStrokeWidth(4f);
        frameBevelLightPaint.setColor(Color.parseColor("#66FFD7A3"));

        frameBevelDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        frameBevelDarkPaint.setStyle(Paint.Style.STROKE);
        frameBevelDarkPaint.setStrokeWidth(5f);
        frameBevelDarkPaint.setColor(Color.parseColor("#AA190A02"));

        inlayGroovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        inlayGroovePaint.setStyle(Paint.Style.STROKE);
        inlayGroovePaint.setStrokeWidth(6f);
        inlayGroovePaint.setColor(Color.parseColor("#1D0B02"));

        inlayGoldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        inlayGoldPaint.setStyle(Paint.Style.STROKE);
        inlayGoldPaint.setStrokeWidth(2.8f);
        inlayGoldPaint.setColor(Color.parseColor("#D8A657"));

        coordPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        coordPaint.setTextAlign(Paint.Align.CENTER);
        coordPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        coordPaint.setColor(Color.parseColor("#EAD1AC"));
        coordPaint.setShadowLayer(2f, 1f, 1f, Color.parseColor("#CC1A0902"));

        grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        grainPaint.setStyle(Paint.Style.STROKE);
        grainPaint.setStrokeWidth(1.3f);

        lightSquarePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lightSquarePaint.setStyle(Paint.Style.FILL);

        darkSquarePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        darkSquarePaint.setStyle(Paint.Style.FILL);

        tileBevelLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tileBevelLightPaint.setStyle(Paint.Style.STROKE);
        tileBevelLightPaint.setStrokeWidth(2f);
        tileBevelLightPaint.setColor(Color.parseColor("#45FFF8EB"));

        tileBevelDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tileBevelDarkPaint.setStyle(Paint.Style.STROKE);
        tileBevelDarkPaint.setStrokeWidth(2f);
        tileBevelDarkPaint.setColor(Color.parseColor("#452A1103"));

        // Warm Golden-Amber Highlight for Selected Piece
        selectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        selectPaint.setColor(Color.parseColor("#78FFB300"));

        selectBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        selectBorderPaint.setStyle(Paint.Style.STROKE);
        selectBorderPaint.setStrokeWidth(3.5f);
        selectBorderPaint.setColor(Color.parseColor("#FFFFE082"));

        // Honey-Gold Highlight for Last Move + Distinct Blue/Amber Actor Tints
        lastMovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lastMovePaint.setColor(Color.parseColor("#52FFC107"));

        lastMoveYouPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lastMoveYouPaint.setColor(Color.parseColor("#3B0A84FF"));

        lastMoveOppPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lastMoveOppPaint.setColor(Color.parseColor("#44FF9F0A"));

        // 3D Brass/Gold Legal Move Orb
        dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(Color.parseColor("#CC7C4A12"));
        dotPaint.setShadowLayer(6f, 0f, 3f, Color.parseColor("#99000000"));

        captureRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        captureRingPaint.setStyle(Paint.Style.STROKE);
        captureRingPaint.setStrokeWidth(6.5f);
        captureRingPaint.setColor(Color.parseColor("#DDDC2626"));
        captureRingPaint.setShadowLayer(8f, 0f, 2f, Color.parseColor("#AA000000"));

        // Crimson Danger Glow when King is in Check
        checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        checkPaint.setColor(Color.parseColor("#99DC2626"));

        // 3D Sculpted Piece Paints
        pedestalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pedestalPaint.setStyle(Paint.Style.FILL);

        pedestalRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pedestalRimPaint.setStyle(Paint.Style.STROKE);
        pedestalRimPaint.setStrokeWidth(2.2f);

        pieceFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pieceFillPaint.setTextAlign(Paint.Align.CENTER);
        pieceFillPaint.setStyle(Paint.Style.FILL);

        pieceStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pieceStrokePaint.setTextAlign(Paint.Align.CENTER);
        pieceStrokePaint.setStyle(Paint.Style.STROKE);
        pieceStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        pieceShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pieceShadowPaint.setTextAlign(Paint.Align.CENTER);
        pieceShadowPaint.setStyle(Paint.Style.FILL);
        pieceShadowPaint.setColor(Color.parseColor("#88120702"));

        ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ripplePaint.setStyle(Paint.Style.FILL);

        bestArrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bestArrowPaint.setStyle(Paint.Style.STROKE);
        bestArrowPaint.setStrokeCap(Paint.Cap.ROUND);
        bestArrowPaint.setColor(Color.parseColor("#CC81B64C"));
        bestArrowPaint.setShadowLayer(10f, 0f, 3f, Color.parseColor("#AA000000"));

        bestArrowHeadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bestArrowHeadPaint.setStyle(Paint.Style.FILL);
        bestArrowHeadPaint.setColor(Color.parseColor("#E681B64C"));
        bestArrowHeadPaint.setShadowLayer(10f, 0f, 3f, Color.parseColor("#AA000000"));

        // Chess.com-style Destination Square Classification Badge Paints
        badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeBgPaint.setStyle(Paint.Style.FILL);
        badgeBgPaint.setShadowLayer(8f, 0f, 3f, Color.parseColor("#CC000000"));

        badgeRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeRimPaint.setStyle(Paint.Style.STROKE);
        badgeRimPaint.setStrokeWidth(2.4f);
        badgeRimPaint.setColor(Color.WHITE);

        badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeTextPaint.setTextAlign(Paint.Align.CENTER);
        badgeTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        badgeTextPaint.setColor(Color.WHITE);
        badgeTextPaint.setShadowLayer(2.5f, 0f, 1.2f, Color.parseColor("#99000000"));

        originBurstPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        originBurstPaint.setStyle(Paint.Style.STROKE);
        originBurstPaint.setStrokeCap(Paint.Cap.ROUND);
        originBurstPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        int size;
        if (widthMode != MeasureSpec.UNSPECIFIED && heightMode != MeasureSpec.UNSPECIFIED) {
            size = Math.min(widthSize, heightSize);
        } else if (widthMode != MeasureSpec.UNSPECIFIED) {
            size = widthSize;
        } else if (heightMode != MeasureSpec.UNSPECIFIED) {
            size = heightSize;
        } else {
            size = 800;
        }
        // Extra height for the 3D wooden board thickness lip at the bottom
        int totalHeight = (int) (size * 1.028f);
        setMeasuredDimension(size, totalHeight);
    }

    private int[] getWoodPalette() {
        int style = (settingsManager != null) ? settingsManager.getWoodStyle() : 0;
        return ChessPieceVectorRenderer.getBoardPalette(style);
    }

    private boolean isNothingMinimalMode() {
        return settingsManager != null && settingsManager.isLowProcessorAmoledMode();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0) return;

        if (isNothingMinimalMode()) {
            drawNothingMinimalBoard(canvas, width, height);
            return;
        }

        int[] palette = getWoodPalette();

        float outerPadding = 8f;
        float boardWidth = width - (outerPadding * 2f);
        depthLipHeight = Math.max(12f, width * 0.024f);
        frameSize = boardWidth * 0.064f;
        float cornerRadius = 28f;

        // 1. 3D Wooden Slab Thickness Lip (Bottom 3D Edge + Drop Shadow)
        depthLipRect.set(
                outerPadding + 2f,
                outerPadding + depthLipHeight,
                width - outerPadding - 2f,
                outerPadding + boardWidth + depthLipHeight
        );
        frameShadowLipPaint.setColor(palette[3]);
        frameShadowLipPaint.setShadowLayer(18f, 0f, 10f, Color.parseColor("#CC000000"));
        canvas.drawRoundRect(depthLipRect, cornerRadius, cornerRadius, frameShadowLipPaint);

        // 2. Top Surface of 3D Wooden Cabinet Frame
        outerFrameRect.set(
                outerPadding,
                outerPadding,
                width - outerPadding,
                outerPadding + boardWidth
        );
        framePaint.setShader(new LinearGradient(
                outerFrameRect.left, outerFrameRect.top,
                outerFrameRect.right, outerFrameRect.bottom,
                new int[]{palette[0], palette[1], palette[2], palette[1]},
                new float[]{0f, 0.38f, 0.72f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(outerFrameRect, cornerRadius, cornerRadius, framePaint);

        // 3. Mitered Wooden Corner Joints (45-degree corner lines on frame)
        grainPaint.setColor(Color.parseColor("#44140702"));
        grainPaint.setStrokeWidth(2f);
        gridLeft = outerFrameRect.left + frameSize;
        gridTop = outerFrameRect.top + frameSize;
        gridSize = boardWidth - (frameSize * 2f);
        squareSize = gridSize / 8f;

        canvas.drawLine(outerFrameRect.left + 6f, outerFrameRect.top + 6f, gridLeft, gridTop, grainPaint);
        canvas.drawLine(outerFrameRect.right - 6f, outerFrameRect.top + 6f, gridLeft + gridSize, gridTop, grainPaint);
        canvas.drawLine(outerFrameRect.left + 6f, outerFrameRect.bottom - 6f, gridLeft, gridTop + gridSize, grainPaint);
        canvas.drawLine(outerFrameRect.right - 6f, outerFrameRect.bottom - 6f, gridLeft + gridSize, gridTop + gridSize, grainPaint);

        // 4. Outer 3D Wooden Edge Bevels
        canvas.drawRoundRect(outerFrameRect, cornerRadius, cornerRadius, frameBevelDarkPaint);
        RectF highlightFrame = new RectF(
                outerFrameRect.left + 2f,
                outerFrameRect.top + 2f,
                outerFrameRect.right - 2f,
                outerFrameRect.bottom - 2f
        );
        canvas.drawRoundRect(highlightFrame, cornerRadius - 2f, cornerRadius - 2f, frameBevelLightPaint);

        // 5. Recessed Brass & Dark Wood Inlay Molding around the 8x8 Grid
        innerGrooveRect.set(gridLeft - 5f, gridTop - 5f, gridLeft + gridSize + 5f, gridTop + gridSize + 5f);
        canvas.drawRoundRect(innerGrooveRect, 10f, 10f, inlayGroovePaint);

        goldInlayRect.set(gridLeft - 3.5f, gridTop - 3.5f, gridLeft + gridSize + 3.5f, gridTop + gridSize + 3.5f);
        canvas.drawRoundRect(goldInlayRect, 8f, 8f, inlayGoldPaint);

        final boolean flipped = isBoardFlippedForBlack();

        // 6. Engraved Wood-Inlay Coordinates (a-h, 1-8) on the Frame
        if (settingsManager == null || settingsManager.isShowCoordinates()) {
            coordPaint.setTextSize(frameSize * 0.44f);
            float textOffset = (coordPaint.descent() + coordPaint.ascent()) / 2f;

            for (int i = 0; i < 8; i++) {
                String fileLabel = String.valueOf((char) ('A' + toBoardIndex(i, flipped)));
                float fileX = gridLeft + (i + 0.5f) * squareSize;
                canvas.drawText(fileLabel, fileX, outerFrameRect.bottom - (frameSize * 0.46f) - textOffset, coordPaint);
                canvas.drawText(fileLabel, fileX, outerFrameRect.top + (frameSize * 0.48f) - textOffset, coordPaint);

                String rankLabel = String.valueOf(8 - toBoardIndex(i, flipped));
                float rankY = gridTop + (i + 0.5f) * squareSize - textOffset;
                canvas.drawText(rankLabel, outerFrameRect.left + (frameSize * 0.46f), rankY, coordPaint);
                canvas.drawText(rankLabel, outerFrameRect.right - (frameSize * 0.46f), rankY, coordPaint);
            }
        }

        // 7. Clip and Draw 8x8 3D Wooden Inlaid Squares
        gridRect.set(gridLeft, gridTop, gridLeft + gridSize, gridTop + gridSize);
        gridClipPath.reset();
        gridClipPath.addRoundRect(gridRect, 6f, 6f, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(gridClipPath);

        chessGame activeGame = (reviewPreviewGame != null) ? reviewPreviewGame : game;
        boolean whiteInCheck = activeGame.isKingInCheck(true);
        boolean blackInCheck = activeGame.isKingInCheck(false);

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int dr = toDisplayIndex(r, flipped);
                int dc = toDisplayIndex(c, flipped);
                float left = gridLeft + dc * squareSize;
                float top = gridTop + dr * squareSize;
                float right = left + squareSize;
                float bottom = top + squareSize;

                boolean isLight = ((r + c) % 2 == 0);
                if (isLight) {
                    lightSquarePaint.setShader(new LinearGradient(
                            left, top, right, bottom,
                            palette[4], palette[5],
                            Shader.TileMode.CLAMP
                    ));
                    canvas.drawRect(left, top, right, bottom, lightSquarePaint);
                } else {
                    darkSquarePaint.setShader(new LinearGradient(
                            left, top, right, bottom,
                            palette[6], palette[7],
                            Shader.TileMode.CLAMP
                    ));
                    canvas.drawRect(left, top, right, bottom, darkSquarePaint);
                }

                // Procedural Wood Grain Streaks (only on wood board themes; tournament/marble themes stay ultra-clean)
                int activeBoardStyle = (settingsManager != null) ? settingsManager.getWoodStyle() : 0;
                if (ChessPieceVectorRenderer.isWoodGrainedBoard(activeBoardStyle)) {
                    grainPaint.setStrokeWidth(1.2f);
                    grainPaint.setColor(isLight ? Color.parseColor("#18784418") : Color.parseColor("#241F0A02"));
                    for (int g = 1; g <= 4; g++) {
                        float gy = top + (squareSize * g / 5f);
                        float wave = ((r * 7 + c * 13 + g * 5) % 7) - 3f;
                        canvas.drawLine(left + 2f, gy, right - 2f, gy + wave, grainPaint);
                    }
                }

                // 3D Inlaid Wooden Block Bevel (Top-Left Sunlit Edge + Bottom-Right Shadow Edge)
                canvas.drawLine(left + 1f, top + 1f, right - 1f, top + 1f, tileBevelLightPaint);
                canvas.drawLine(left + 1f, top + 1f, left + 1f, bottom - 1f, tileBevelLightPaint);
                canvas.drawLine(left + 1f, bottom - 1f, right - 1f, bottom - 1f, tileBevelDarkPaint);
                canvas.drawLine(right - 1f, top + 1f, right - 1f, bottom - 1f, tileBevelDarkPaint);

                // Last Move Highlight (Blue = You, Amber = Opponent, Gold = Local 2P)
                if ((r == lastFromR && c == lastFromC) || (r == lastToR && c == lastToC)) {
                    Paint lmPaint = "YOU".equals(activeMoveActorCode)
                            ? lastMoveYouPaint
                            : ("OPP".equals(activeMoveActorCode) ? lastMoveOppPaint : lastMovePaint);
                    canvas.drawRect(left, top, right, bottom, lmPaint);
                }

                // Selected Square Highlight
                boolean isSelectedSq = (r == selectedRow && c == selectedCol);
                if (isSelectedSq) {
                    canvas.drawRect(left, top, right, bottom, selectPaint);
                    canvas.drawRect(left + 2f, top + 2f, right - 2f, bottom - 2f, selectBorderPaint);
                }

                char piece = activeGame.getPieceAt(r, c);

                // King in Check Crimson Glow
                if ((piece == 'K' && whiteInCheck) || (piece == 'k' && blackInCheck)) {
                    canvas.drawRect(left, top, right, bottom, checkPaint);
                }

                // Draw 3D Wooden / Ivory-Ebony Sculpted Chess Piece (with Spring Pickup Bounce if selected)
                if (piece != '.' && !(isAnimating && r == animToR && c == animToC)) {
                    if (isSelectedSq && selectedPieceScale != 1.0f) {
                        float cx = left + squareSize * 0.5f;
                        float cy = top + squareSize * 0.5f;
                        float liftAmt = (selectedPieceScale - 1.0f) / 0.14f;
                        canvas.save();
                        canvas.scale(selectedPieceScale, selectedPieceScale, cx, cy);
                        draw3DWoodenPiece(canvas, piece, left, top - liftAmt * 4f, squareSize, liftAmt);
                        canvas.restore();
                    } else {
                        draw3DWoodenPiece(canvas, piece, left, top, squareSize, 0f);
                    }
                }
            }
        }

        // Subtle Expanding Touch Ripple Animation at Exact Tap Coordinates
        if (isRippleActive && rippleX >= 0f && rippleY >= 0f) {
            float curRadius = Math.max(4f, squareSize * 0.92f * rippleProgress);
            int alpha = (int) ((1f - rippleProgress) * 115f);
            if (alpha > 2) {
                ripplePaint.setShader(new RadialGradient(
                        rippleX, rippleY, curRadius,
                        new int[]{
                                Color.argb(alpha / 3, 255, 245, 220),
                                Color.argb(alpha, 255, 232, 178),
                                Color.argb(0, 255, 245, 220)
                        },
                        new float[]{0f, 0.72f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawCircle(rippleX, rippleY, curRadius, ripplePaint);
            }
        }

        // 7B. Draw Starting-Square Departure Symbol (where the piece moved from)
        if (lastFromR >= 0 && lastFromC >= 0 && activeMoveActorCode != null && !activeMoveActorCode.isEmpty()) {
            drawOriginMoveSymbol(canvas);
        }

        // 8. Draw 3D Legal Move Dots & Capture Rings (if enabled in Settings)
        if (reviewPreviewGame == null && (settingsManager == null || settingsManager.isShowLegalMoves())) {
            for (int[] target : legalTargets) {
                float cx = gridLeft + (toDisplayIndex(target[1], flipped) + 0.5f) * squareSize;
                float cy = gridTop + (toDisplayIndex(target[0], flipped) + 0.5f) * squareSize;
                if (activeGame.getPieceAt(target[0], target[1]) == '.') {
                    float radius = squareSize * 0.16f;
                    dotPaint.setShader(new RadialGradient(
                            cx - radius * 0.3f, cy - radius * 0.3f, radius * 1.3f,
                            Color.parseColor("#EEFFE082"),
                            Color.parseColor("#CC8D5511"),
                            Shader.TileMode.CLAMP
                    ));
                    canvas.drawCircle(cx, cy, radius, dotPaint);
                } else {
                    canvas.drawCircle(cx, cy, squareSize * 0.41f, captureRingPaint);
                }
            }
        }

        // 9. Draw Smoothly Spring-Animating Moving Piece in Flight (with Elevated 3D Arc Lift & Shadow)
        if (isAnimating && animatingPiece != '.') {
            float clampedProgress = Math.max(0f, Math.min(1.04f, animProgress));
            float startDc = toDisplayIndex(animFromC, flipped);
            float endDc = toDisplayIndex(animToC, flipped);
            float startDr = toDisplayIndex(animFromR, flipped);
            float endDr = toDisplayIndex(animToR, flipped);
            float curCol = startDc + (endDc - startDc) * clampedProgress;
            float curRow = startDr + (endDr - startDr) * clampedProgress;
            float curLeft = gridLeft + curCol * squareSize;
            float curTop = gridTop + curRow * squareSize;

            float lift = (float) Math.sin(Math.PI * Math.min(1f, clampedProgress));
            float scale = 1.0f + 0.14f * lift;
            float liftOffsetY = -lift * (squareSize * 0.13f);

            canvas.save();
            canvas.scale(scale, scale, curLeft + squareSize * 0.5f, curTop + squareSize * 0.5f + liftOffsetY);
            draw3DWoodenPiece(canvas, animatingPiece, curLeft, curTop + liftOffsetY, squareSize, lift);
            canvas.restore();
        }

        // 10. Draw Post-Game / Review Best-Move Hint Arrow (Shown ONLY during Post-Game Review)
        if (showBestMoveArrows && bestFromR >= 0 && bestFromC >= 0 && bestToR >= 0 && bestToC >= 0) {
            drawBestMoveArrow(canvas);
        }

        // 11. Draw Move Rating Symbol Badge in Top-Right Corner of (lastToR, lastToC)
        if (lastToR >= 0 && lastToC >= 0 && activeBadgeSymbol != null && !activeBadgeSymbol.isEmpty()) {
            drawDestinationSquareBadge(canvas);
        }

        canvas.restore();
    }

    private void drawDestinationSquareBadge(Canvas canvas) {
        boolean flipped = isBoardFlippedForBlack();
        float badgeRadius = squareSize * 0.195f;
        float cx = gridLeft + (toDisplayIndex(lastToC, flipped) + 0.80f) * squareSize;
        float cy = gridTop + (toDisplayIndex(lastToR, flipped) + 0.20f) * squareSize;

        cx = Math.min(cx, gridLeft + gridSize - badgeRadius - 3f);
        cy = Math.max(cy, gridTop + badgeRadius + 3f);

        int bgColor;
        try {
            bgColor = Color.parseColor(activeBadgeColorHex != null ? activeBadgeColorHex : "#81B64C");
        } catch (Exception e) {
            bgColor = Color.parseColor("#81B64C");
        }
        badgeBgPaint.setColor(bgColor);
        canvas.drawCircle(cx, cy, badgeRadius, badgeBgPaint);
        canvas.drawCircle(cx, cy, badgeRadius, badgeRimPaint);

        float textSize = activeBadgeSymbol.length() >= 2 ? badgeRadius * 0.96f : badgeRadius * 1.12f;
        badgeTextPaint.setColor(Color.WHITE);
        badgeTextPaint.setTextSize(textSize);
        float textY = cy - ((badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f);
        canvas.drawText(activeBadgeSymbol, cx, textY, badgeTextPaint);
    }

    /**
     * Draws a crisp departure burst symbol (inspired by 💢) on the starting square (lastFromR, lastFromC)
     * so the player immediately sees both where the piece moved from and whether You or Opponent made the move.
     */
    private void drawOriginMoveSymbol(Canvas canvas) {
        if (activeMoveActorCode == null || activeMoveActorCode.isEmpty()) return;
        boolean flipped = isBoardFlippedForBlack();
        float cx = gridLeft + (toDisplayIndex(lastFromC, flipped) + 0.5f) * squareSize;
        float cy = gridTop + (toDisplayIndex(lastFromR, flipped) + 0.5f) * squareSize;

        String label;
        int mainColor;
        int fgColor = Color.WHITE;
        int rimColor = Color.WHITE;
        float pillW;
        if ("YOU".equals(activeMoveActorCode)) {
            label = "YOU";
            mainColor = Color.parseColor("#0A84FF");
            pillW = squareSize * 0.42f;
        } else if ("OPP".equals(activeMoveActorCode)) {
            label = "OPP";
            mainColor = Color.parseColor("#FF5E1A");
            pillW = squareSize * 0.42f;
        } else if ("W".equals(activeMoveActorCode)) {
            label = "W";
            mainColor = Color.parseColor("#F2F2F7");
            fgColor = Color.parseColor("#1C1C1E");
            rimColor = Color.parseColor("#3A3A3C");
            pillW = squareSize * 0.28f;
        } else if ("B".equals(activeMoveActorCode)) {
            label = "B";
            mainColor = Color.parseColor("#242429");
            pillW = squareSize * 0.28f;
        } else {
            return;
        }

        // 4 curved radial burst ticks around the starting square center (💢 motif)
        float innerR = squareSize * 0.22f;
        float outerR = squareSize * 0.34f;
        float curveBend = squareSize * 0.055f;
        float burstStroke = Math.max(2.6f, squareSize * 0.044f);

        for (int pass = 0; pass < 2; pass++) {
            originBurstPaint.setColor(pass == 0 ? Color.argb(170, 0, 0, 0) : mainColor);
            originBurstPaint.setStrokeWidth(pass == 0 ? (burstStroke + 2.4f) : burstStroke);
            for (int q = 0; q < 4; q++) {
                float sx = (q == 0 || q == 3) ? 1f : -1f;
                float sy = (q == 0 || q == 1) ? -1f : 1f;
                float startX = cx + sx * (innerR * 0.55f);
                float startY = cy + sy * outerR;
                float ctrlX = cx + sx * (innerR * 0.85f - curveBend);
                float ctrlY = cy + sy * (innerR * 0.85f - curveBend);
                float endX = cx + sx * outerR;
                float endY = cy + sy * (innerR * 0.55f);

                Path arc = new Path();
                arc.moveTo(startX, startY);
                arc.quadTo(ctrlX, ctrlY, endX, endY);
                canvas.drawPath(arc, originBurstPaint);
            }
        }

        // Compact center pill identifying who moved from this square
        float pillH = squareSize * 0.21f;
        actorBadgeRect.set(cx - pillW * 0.5f, cy - pillH * 0.5f, cx + pillW * 0.5f, cy + pillH * 0.5f);
        float cornerR = pillH * 0.5f;

        badgeBgPaint.setColor(mainColor);
        badgeRimPaint.setColor(rimColor);
        badgeRimPaint.setStrokeWidth(Math.max(1.5f, squareSize * 0.016f));
        canvas.drawRoundRect(actorBadgeRect, cornerR, cornerR, badgeBgPaint);
        canvas.drawRoundRect(actorBadgeRect, cornerR, cornerR, badgeRimPaint);
        badgeRimPaint.setColor(Color.WHITE);
        badgeRimPaint.setStrokeWidth(2.4f);

        badgeTextPaint.setColor(fgColor);
        badgeTextPaint.setTextSize(pillH * 0.58f);
        float textY = actorBadgeRect.centerY() - ((badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f);
        canvas.drawText(label, actorBadgeRect.centerX(), textY, badgeTextPaint);
        badgeTextPaint.setColor(Color.WHITE);
    }

    private void drawBestMoveArrow(Canvas canvas) {
        boolean flipped = isBoardFlippedForBlack();
        float startX = gridLeft + (toDisplayIndex(bestFromC, flipped) + 0.5f) * squareSize;
        float startY = gridTop + (toDisplayIndex(bestFromR, flipped) + 0.5f) * squareSize;
        float endX = gridLeft + (toDisplayIndex(bestToC, flipped) + 0.5f) * squareSize;
        float endY = gridTop + (toDisplayIndex(bestToR, flipped) + 0.5f) * squareSize;

        float dx = endX - startX;
        float dy = endY - startY;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;

        float ux = dx / len;
        float uy = dy / len;
        float headLen = squareSize * 0.34f;
        float headWidth = squareSize * 0.24f;

        bestArrowPaint.setStrokeWidth(squareSize * 0.14f);
        canvas.drawLine(startX, startY, endX - ux * (headLen * 0.65f), endY - uy * (headLen * 0.65f), bestArrowPaint);

        Path headPath = new Path();
        headPath.moveTo(endX, endY);
        headPath.lineTo(endX - ux * headLen - uy * headWidth, endY - uy * headLen + ux * headWidth);
        headPath.lineTo(endX - ux * headLen + uy * headWidth, endY - uy * headLen - ux * headWidth);
        headPath.close();
        canvas.drawPath(headPath, bestArrowHeadPaint);
    }

    /**
     * Renders each chess piece using the player's selected vector design (Chess.com Neo, Lichess CBurnett,
     * Classic Merida, 3D Carved Wood, Chess Prince Royal Gold, Alpha, Crystal Glass, Minimal, or Wood Disc).
     */
    private void draw3DWoodenPiece(Canvas canvas, char piece, float left, float top, float size, float elevationFactor) {
        boolean isWhite = Character.isUpperCase(piece);
        chessGame activeGameRef = (reviewPreviewGame != null) ? reviewPreviewGame : game;
        boolean flipBlackUpward = !isWhite
                && activeGameRef != null
                && activeGameRef.isPassAndPlayMode()
                && (settingsManager == null || settingsManager.isPvpOppositePieces());
        int activePieceStyle = (settingsManager != null)
                ? settingsManager.getPieceStyle()
                : ChessPieceVectorRenderer.PIECE_STYLE_NEO;
        ChessPieceVectorRenderer.drawPiece(
                canvas,
                piece,
                left,
                top,
                size,
                activePieceStyle,
                elevationFactor,
                flipBlackUpward
        );
    }

    /**
     * Ultra-lightweight Nothing OS minimal flat monochrome board for Low-Processor Mode:
     * Zero shadows, zero gradients, zero wood grain, zero animations, crisp industrial hairlines & Nothing Red accent.
     */
    private void drawNothingMinimalBoard(Canvas canvas, int width, int height) {
        float outerPadding = 8f;
        float boardWidth = Math.min(width, height) - (outerPadding * 2f);
        frameSize = (settingsManager == null || settingsManager.isShowCoordinates())
                ? Math.max(20f, boardWidth * 0.048f)
                : 10f;
        float cornerRadius = 22f;

        outerFrameRect.set(
                (width - boardWidth) / 2f,
                (height - boardWidth) / 2f,
                (width + boardWidth) / 2f,
                (height + boardWidth) / 2f
        );

        boolean isLightNothing = settingsManager != null && settingsManager.isNothingLightMode();

        // Flat matte frame + crisp 1px hairline
        framePaint.setShader(null);
        framePaint.setColor(Color.parseColor(isLightNothing ? "#FFFFFF" : "#0C0C0E"));
        canvas.drawRoundRect(outerFrameRect, cornerRadius, cornerRadius, framePaint);

        frameBevelLightPaint.setStrokeWidth(2f);
        frameBevelLightPaint.setColor(Color.parseColor(isLightNothing ? "#D4D4DC" : "#2E2E33"));
        canvas.drawRoundRect(outerFrameRect, cornerRadius, cornerRadius, frameBevelLightPaint);
        frameBevelLightPaint.setStrokeWidth(4f);
        frameBevelLightPaint.setColor(Color.parseColor("#66FFD7A3"));

        gridLeft = outerFrameRect.left + frameSize;
        gridTop = outerFrameRect.top + frameSize;
        gridSize = boardWidth - (frameSize * 2f);
        squareSize = gridSize / 8f;

        final boolean flipped = isBoardFlippedForBlack();

        // Monospace minimal coordinates
        if (settingsManager == null || settingsManager.isShowCoordinates()) {
            Paint flatCoord = new Paint(Paint.ANTI_ALIAS_FLAG);
            flatCoord.setTextAlign(Paint.Align.CENTER);
            flatCoord.setTypeface(Typeface.MONOSPACE);
            flatCoord.setTextSize(frameSize * 0.50f);
            flatCoord.setColor(Color.parseColor(isLightNothing ? "#484850" : "#8E8E93"));
            float textOffset = (flatCoord.descent() + flatCoord.ascent()) / 2f;
            for (int i = 0; i < 8; i++) {
                String fileLabel = String.valueOf((char) ('a' + toBoardIndex(i, flipped)));
                float fileX = gridLeft + (i + 0.5f) * squareSize;
                canvas.drawText(fileLabel, fileX, outerFrameRect.bottom - frameSize * 0.48f - textOffset, flatCoord);

                String rankLabel = String.valueOf(8 - toBoardIndex(i, flipped));
                float rankY = gridTop + (i + 0.5f) * squareSize - textOffset;
                canvas.drawText(rankLabel, outerFrameRect.left + frameSize * 0.48f, rankY, flatCoord);
            }
        }

        gridRect.set(gridLeft, gridTop, gridLeft + gridSize, gridTop + gridSize);
        gridClipPath.reset();
        gridClipPath.addRoundRect(gridRect, 12f, 12f, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(gridClipPath);

        chessGame activeGame = (reviewPreviewGame != null) ? reviewPreviewGame : game;
        boolean whiteInCheck = activeGame.isKingInCheck(true);
        boolean blackInCheck = activeGame.isKingInCheck(false);

        Paint flatFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        flatFill.setStyle(Paint.Style.FILL);
        Paint flatStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        flatStroke.setStyle(Paint.Style.STROKE);

        int lightSqColor = Color.parseColor(isLightNothing ? "#F0F0F4" : "#2A2A2F");
        int darkSqColor = Color.parseColor(isLightNothing ? "#C5C5CE" : "#141417");

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int dr = toDisplayIndex(r, flipped);
                int dc = toDisplayIndex(c, flipped);
                float left = gridLeft + dc * squareSize;
                float top = gridTop + dr * squareSize;
                float right = left + squareSize;
                float bottom = top + squareSize;

                boolean isLight = ((r + c) % 2 == 0);
                flatFill.setColor(isLight ? lightSqColor : darkSqColor);
                canvas.drawRect(left, top, right, bottom, flatFill);

                // Minimalist Last Move Tint (Blue = You, Amber = Opponent)
                if ((r == lastFromR && c == lastFromC) || (r == lastToR && c == lastToC)) {
                    String tintHex = "YOU".equals(activeMoveActorCode)
                            ? (isLightNothing ? "#240A84FF" : "#340A84FF")
                            : ("OPP".equals(activeMoveActorCode)
                                    ? (isLightNothing ? "#26FF9F0A" : "#34FF9F0A")
                                    : (isLightNothing ? "#24D71921" : "#26FFFFFF"));
                    flatFill.setColor(Color.parseColor(tintHex));
                    canvas.drawRect(left, top, right, bottom, flatFill);
                }

                // Selected Square: Nothing Red (#D71921) Sharp Border
                if (r == selectedRow && c == selectedCol) {
                    flatFill.setColor(Color.parseColor("#2AD71921"));
                    canvas.drawRect(left, top, right, bottom, flatFill);
                    flatStroke.setStrokeWidth(3.5f);
                    flatStroke.setColor(Color.parseColor("#D71921"));
                    canvas.drawRect(left + 2f, top + 2f, right - 2f, bottom - 2f, flatStroke);
                }

                char piece = activeGame.getPieceAt(r, c);

                // Check Highlight (Nothing Red)
                if ((piece == 'K' && whiteInCheck) || (piece == 'k' && blackInCheck)) {
                    flatFill.setColor(Color.parseColor("#88D71921"));
                    canvas.drawRect(left, top, right, bottom, flatFill);
                }

                // Selected Piece Style rendered cleanly on Nothing Minimal board too!
                if (piece != '.') {
                    boolean isWhite = Character.isUpperCase(piece);
                    boolean flipBlackUpward = !isWhite
                            && activeGame.isPassAndPlayMode()
                            && (settingsManager == null || settingsManager.isPvpOppositePieces());
                    int activePieceStyle = (settingsManager != null)
                            ? settingsManager.getPieceStyle()
                            : ChessPieceVectorRenderer.PIECE_STYLE_NEO;
                    ChessPieceVectorRenderer.drawPiece(
                            canvas,
                            piece,
                            left,
                            top,
                            squareSize,
                            activePieceStyle,
                            0f,
                            flipBlackUpward
                    );
                }
            }
        }

        // Starting-Square Departure Symbol (where piece moved from)
        if (lastFromR >= 0 && lastFromC >= 0 && activeMoveActorCode != null && !activeMoveActorCode.isEmpty()) {
            drawOriginMoveSymbol(canvas);
        }

        // Minimal Legal Move Dots (Flat Monochrome + Nothing Red Capture Ring)
        if (reviewPreviewGame == null && (settingsManager == null || settingsManager.isShowLegalMoves())) {
            for (int[] target : legalTargets) {
                float cx = gridLeft + (toDisplayIndex(target[1], flipped) + 0.5f) * squareSize;
                float cy = gridTop + (toDisplayIndex(target[0], flipped) + 0.5f) * squareSize;
                if (activeGame.getPieceAt(target[0], target[1]) == '.') {
                    flatFill.setColor(Color.parseColor(isLightNothing ? "#99111114" : "#CCFFFFFF"));
                    canvas.drawCircle(cx, cy, squareSize * 0.13f, flatFill);
                } else {
                    flatStroke.setStrokeWidth(4.5f);
                    flatStroke.setColor(Color.parseColor("#D71921"));
                    canvas.drawCircle(cx, cy, squareSize * 0.40f, flatStroke);
                }
            }
        }

        // Post-Game Best Move Arrow (if post-game review is active)
        if (showBestMoveArrows && bestFromR >= 0 && bestFromC >= 0 && bestToR >= 0 && bestToC >= 0) {
            drawBestMoveArrow(canvas);
        }

        // Destination Square Rating Badge
        if (lastToR >= 0 && lastToC >= 0 && activeBadgeSymbol != null && !activeBadgeSymbol.isEmpty()) {
            drawDestinationSquareBadge(canvas);
        }

        canvas.restore();
    }

    // =========================================================================
    // APPLE SPRING-PHYSICS PIECE SLIDE, PICKUP BOUNCE & SQUARE RIPPLE
    // =========================================================================

    private boolean shouldSkipBoardAnimations() {
        return isNothingMinimalMode() || (settingsManager != null && settingsManager.isReduceAnimations());
    }

    private void startMoveAnimation(int fromR, int fromC, int toR, int toC, char movedPiece) {
        if (shouldSkipBoardAnimations()) {
            isAnimating = false;
            animProgress = 1f;
            invalidate();
            return;
        }
        if (pieceSlideSpring != null && pieceSlideSpring.isRunning()) {
            pieceSlideSpring.cancel();
        }
        animFromR = fromR;
        animFromC = fromC;
        animToR = toR;
        animToC = toC;
        animatingPiece = movedPiece;
        isAnimating = true;
        animProgress = 0f;

        FloatValueHolder progressHolder = new FloatValueHolder(0f);
        pieceSlideSpring = new SpringAnimation(progressHolder);
        SpringForce force = new SpringForce(1f)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY);
        pieceSlideSpring.setSpring(force);
        pieceSlideSpring.setMinimumVisibleChange(0.002f);
        pieceSlideSpring.addUpdateListener((animation, value, velocity) -> {
            animProgress = value;
            invalidate();
        });
        pieceSlideSpring.addEndListener((animation, canceled, value, velocity) -> {
            isAnimating = false;
            animProgress = 1f;
            invalidate();
        });
        pieceSlideSpring.start();
    }

    private void triggerPiecePickupBounce() {
        if (shouldSkipBoardAnimations()) {
            selectedPieceScale = 1.0f;
            return;
        }
        if (pickupScaleSpring != null && pickupScaleSpring.isRunning()) {
            pickupScaleSpring.cancel();
        }
        selectedPieceScale = 1.0f;
        FloatValueHolder scaleHolder = new FloatValueHolder(1.0f);
        pickupScaleSpring = new SpringAnimation(scaleHolder);
        SpringForce force = new SpringForce(1.14f)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                .setDampingRatio(SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
        pickupScaleSpring.setSpring(force);
        pickupScaleSpring.setMinimumVisibleChange(0.002f);
        pickupScaleSpring.addUpdateListener((animation, value, velocity) -> {
            selectedPieceScale = value;
            invalidate();
        });
        pickupScaleSpring.start();
    }

    private void triggerSquareRipple(float x, float y) {
        if (shouldSkipBoardAnimations()) {
            isRippleActive = false;
            return;
        }
        if (rippleAnimator != null && rippleAnimator.isRunning()) {
            rippleAnimator.cancel();
        }
        rippleX = x;
        rippleY = y;
        rippleProgress = 0f;
        isRippleActive = true;

        rippleAnimator = ValueAnimator.ofFloat(0f, 1f);
        rippleAnimator.setDuration(360);
        rippleAnimator.setInterpolator(new DecelerateInterpolator(1.8f));
        rippleAnimator.addUpdateListener(animation -> {
            rippleProgress = (float) animation.getAnimatedValue();
            if (rippleProgress >= 0.99f) {
                isRippleActive = false;
            }
            invalidate();
        });
        rippleAnimator.start();
    }

    private boolean touchLocked = false;

    public void setTouchLocked(boolean locked) {
        this.touchLocked = locked;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (touchLocked || reviewPreviewGame != null || game.isGameOver() || event.getAction() != MotionEvent.ACTION_DOWN) {
            return !touchLocked;
        }
        if (game.isOnlineMultiplayerMode()) {
            if (!game.isLocalOnlinePlayerTurn()) {
                return true;
            }
        } else if (!game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isWhiteTurn()) {
            return true;
        }

        float touchX = event.getX() - gridLeft;
        float touchY = event.getY() - gridTop;
        if (touchX < 0 || touchY < 0 || touchX >= gridSize || touchY >= gridSize) {
            return true;
        }

        triggerSquareRipple(event.getX(), event.getY());

        int displayCol = (int) (touchX / squareSize);
        int displayRow = (int) (touchY / squareSize);
        if (displayRow < 0 || displayRow > 7 || displayCol < 0 || displayCol > 7) return true;
        boolean flipped = isBoardFlippedForBlack();
        int col = toBoardIndex(displayCol, flipped);
        int row = toBoardIndex(displayRow, flipped);

        char clickedPiece = game.getPieceAt(row, col);

        if (selectedRow == -1) {
            if (clickedPiece != '.' && canSelectPiece(clickedPiece)) {
                if (settingsManager != null) settingsManager.playClickSound();
                selectSquare(row, col);
            }
        } else {
            if (row == selectedRow && col == selectedCol) {
                clearSelection();
            } else if (!game.isFreestyleMode() && clickedPiece != '.' && canSelectPiece(clickedPiece)) {
                if (settingsManager != null) settingsManager.playClickSound();
                selectSquare(row, col);
            } else {
                if (promotionListener != null && game.isPawnPromotionMove(selectedRow, selectedCol, row, col)) {
                    int fromR = selectedRow;
                    int fromC = selectedCol;
                    boolean isWhitePawn = Character.isUpperCase(game.getPieceAt(fromR, fromC));
                    clearSelection();
                    promotionListener.onPromotionRequested(fromR, fromC, row, col, isWhitePawn);
                    return true;
                }

                boolean moved = game.makeMove(selectedRow, selectedCol, row, col);
                if (moved) {
                    int fromR = selectedRow;
                    int fromC = selectedCol;
                    syncVisualsWithMoveRecord(game.getLastMoveRecord());
                    char landedPiece = game.getPieceAt(row, col);
                    clearSelection();
                    startMoveAnimation(fromR, fromC, row, col, landedPiece);
                    playAppropriateMoveSound();

                    if (moveListener != null) {
                        moveListener.onBoardUpdated(game.toFEN(), game.isGameOver(), buildStatusText());
                    }
                } else if (game.isFreestyleMode() && clickedPiece != '.') {
                    if (settingsManager != null) settingsManager.playClickSound();
                    selectSquare(row, col);
                } else {
                    clearSelection();
                }
            }
        }
        return true;
    }

    private boolean isBoardFlippedForBlack() {
        return game != null && game.isOnlineMultiplayerMode() && !game.isOnlinePlayerWhite();
    }

    private int toDisplayIndex(int boardIndex, boolean flipped) {
        return flipped ? (7 - boardIndex) : boardIndex;
    }

    private int toBoardIndex(int displayIndex, boolean flipped) {
        return flipped ? (7 - displayIndex) : displayIndex;
    }

    private boolean canSelectPiece(char piece) {
        if (game.isFreestyleMode()) {
            return true;
        }
        if (game.isOnlineMultiplayerMode()) {
            return game.isOnlinePlayerWhite() ? Character.isUpperCase(piece) : Character.isLowerCase(piece);
        }
        if (game.isPassAndPlayMode()) {
            return game.isWhiteTurn() ? Character.isUpperCase(piece) : Character.isLowerCase(piece);
        }
        return Character.isUpperCase(piece);
    }

    private void playAppropriateMoveSound() {
        if (settingsManager == null) return;
        chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
        String san = (lastRec != null && lastRec.sanNotation != null) ? lastRec.sanNotation : "";
        if (game.isGameOver()) {
            settingsManager.playGameOverSound();
        } else if (!game.isFreestyleMode() && game.isKingInCheck(game.isWhiteTurn())) {
            settingsManager.playCheckSound();
        } else if (san.contains("=")) {
            settingsManager.playPromotionSound();
        } else if (san.startsWith("O-O")) {
            settingsManager.playCastleSound();
        } else if (game.didLastMoveCapture()) {
            settingsManager.playCaptureSound();
        } else {
            settingsManager.playMoveSound();
        }
    }

    private void selectSquare(int row, int col) {
        selectedRow = row;
        selectedCol = col;
        legalTargets.clear();

        if (!game.isFreestyleMode()) {
            String prefix = "" + (char) ('a' + col) + (8 - row);
            List<String> allLegal = game.getAllLegalMoves(game.isWhiteTurn());
            for (String mv : allLegal) {
                if (mv.startsWith(prefix) && mv.length() >= 4) {
                    int tCol = mv.charAt(2) - 'a';
                    int tRow = 8 - Character.getNumericValue(mv.charAt(3));
                    legalTargets.add(new int[]{tRow, tCol});
                }
            }
        }
        triggerPiecePickupBounce();
        invalidate();
    }

    public void clearSelection() {
        if (pickupScaleSpring != null && pickupScaleSpring.isRunning()) {
            pickupScaleSpring.cancel();
        }
        selectedRow = -1;
        selectedCol = -1;
        selectedPieceScale = 1.0f;
        legalTargets.clear();
        invalidate();
    }

    public void playEngineMove(String uciMove) {
        if (uciMove == null || uciMove.length() < 4 || uciMove.equals("0000")) return;

        int fromCol = uciMove.charAt(0) - 'a';
        int fromRow = 8 - Character.getNumericValue(uciMove.charAt(1));
        int toCol = uciMove.charAt(2) - 'a';
        int toRow = 8 - Character.getNumericValue(uciMove.charAt(3));

        if (game.makeMove(uciMove)) {
            reviewPreviewGame = null;
            syncVisualsWithMoveRecord(game.getLastMoveRecord());
            char landedPiece = game.getPieceAt(toRow, toCol);
            startMoveAnimation(fromRow, fromCol, toRow, toCol, landedPiece);
            playAppropriateMoveSound();
            invalidate();
        }
    }

    public void completePawnPromotion(int fromR, int fromC, int toR, int toC, char chosenPiece) {
        if (game.makeMove(fromR, fromC, toR, toC, chosenPiece)) {
            reviewPreviewGame = null;
            syncVisualsWithMoveRecord(game.getLastMoveRecord());
            char landedPiece = game.getPieceAt(toR, toC);
            clearSelection();
            startMoveAnimation(fromR, fromC, toR, toC, landedPiece);
            playAppropriateMoveSound();

            if (moveListener != null) {
                moveListener.onBoardUpdated(game.toFEN(), game.isGameOver(), buildStatusText());
            }
        }
    }

    public void setPostGameReviewArrowsEnabled(boolean enabled) {
        this.showBestMoveArrows = enabled;
        if (!enabled) {
            bestFromR = -1;
            bestFromC = -1;
            bestToR = -1;
            bestToC = -1;
        }
        invalidate();
    }

    public void syncVisualsWithMoveRecord(chessGame.MoveAnalysisRecord record) {
        if (record == null) {
            lastFromR = -1;
            lastFromC = -1;
            lastToR = -1;
            lastToC = -1;
            bestFromR = -1;
            bestFromC = -1;
            bestToR = -1;
            bestToC = -1;
            activeBadgeSymbol = "";
            activeBadgeColorHex = "#81B64C";
            activeMoveActorCode = "";
            invalidate();
            return;
        }

        String playedUci = record.playedMoveUci;
        if (playedUci != null && playedUci.length() >= 4) {
            lastFromC = playedUci.charAt(0) - 'a';
            lastFromR = 8 - Character.getNumericValue(playedUci.charAt(1));
            lastToC = playedUci.charAt(2) - 'a';
            lastToR = 8 - Character.getNumericValue(playedUci.charAt(3));
        } else {
            lastFromR = -1;
            lastFromC = -1;
            lastToR = -1;
            lastToC = -1;
        }

        activeBadgeSymbol = record.badgeSymbol != null ? record.badgeSymbol : "";
        activeBadgeColorHex = record.badgeColorHex != null ? record.badgeColorHex : "#81B64C";
        activeMoveActorCode = (game != null) ? game.resolveMoveActorCode(record) : "";

        String bestUci = (showBestMoveArrows && record.shouldShowBestMoveArrow()) ? record.bestMoveUci : null;
        if (bestUci != null && bestUci.length() >= 4) {
            bestFromC = bestUci.charAt(0) - 'a';
            bestFromR = 8 - Character.getNumericValue(bestUci.charAt(1));
            bestToC = bestUci.charAt(2) - 'a';
            bestToR = 8 - Character.getNumericValue(bestUci.charAt(3));
        } else {
            bestFromR = -1;
            bestFromC = -1;
            bestToR = -1;
            bestToC = -1;
        }
        invalidate();
    }

    public void showHistoricalReviewPosition(chessGame.MoveAnalysisRecord record, String startBoardSerialized) {
        if (reviewPreviewGame == null) {
            reviewPreviewGame = new chessGame();
        }
        if (record != null) {
            reviewPreviewGame.deserializeState(record.afterStateSerialized);
            syncVisualsWithMoveRecord(record);
        } else {
            if (startBoardSerialized != null && !startBoardSerialized.isEmpty()) {
                reviewPreviewGame.deserializeState(startBoardSerialized);
            } else {
                reviewPreviewGame.resetBoard();
            }
            syncVisualsWithMoveRecord(null);
        }
        clearSelection();
    }

    public void exitHistoricalReviewToLive() {
        reviewPreviewGame = null;
        syncVisualsWithMoveRecord(game.getLastMoveRecord());
        clearSelection();
    }

    public boolean isInHistoricalReviewMode() {
        return reviewPreviewGame != null;
    }

    public void setAnalysisMoveHighlight(String playedUci, String bestUci) {
        setAnalysisMoveHighlight(playedUci, bestUci, "", "#81B64C");
    }

    public void setAnalysisMoveHighlight(String playedUci, String bestUci, String badgeSymbol, String badgeColorHex) {
        if (playedUci != null && playedUci.length() >= 4) {
            lastFromC = playedUci.charAt(0) - 'a';
            lastFromR = 8 - Character.getNumericValue(playedUci.charAt(1));
            lastToC = playedUci.charAt(2) - 'a';
            lastToR = 8 - Character.getNumericValue(playedUci.charAt(3));
        } else {
            lastFromR = -1;
            lastFromC = -1;
            lastToR = -1;
            lastToC = -1;
        }

        activeBadgeSymbol = badgeSymbol != null ? badgeSymbol : "";
        activeBadgeColorHex = badgeColorHex != null ? badgeColorHex : "#81B64C";
        activeMoveActorCode = "";

        if (bestUci != null && bestUci.length() >= 4) {
            bestFromC = bestUci.charAt(0) - 'a';
            bestFromR = 8 - Character.getNumericValue(bestUci.charAt(1));
            bestToC = bestUci.charAt(2) - 'a';
            bestToR = 8 - Character.getNumericValue(bestUci.charAt(3));
        } else {
            bestFromR = -1;
            bestFromC = -1;
            bestToR = -1;
            bestToC = -1;
        }
        invalidate();
    }

    public void refreshBoard() {
        if (pieceSlideSpring != null && pieceSlideSpring.isRunning()) {
            pieceSlideSpring.cancel();
        }
        isAnimating = false;
        reviewPreviewGame = null;
        syncVisualsWithMoveRecord(game.getLastMoveRecord());
        clearSelection();
    }

    public String buildStatusText() {
        String aiName = (settingsManager != null) ? settingsManager.getSelectedEngineName() : "Chess Bot";
        if (game.isFreestyleMode()) {
            return "Freestyle Sandbox • Move Any Piece";
        }
        if (game.isOnlineMultiplayerMode()) {
            String opp = game.getOnlineOpponentName();
            String codeTag = (game.getOnlineRoomCode() != null && !game.getOnlineRoomCode().isEmpty())
                    ? (" • #" + game.getOnlineRoomCode())
                    : "";
            if (game.isGameOver()) {
                if (game.isKingInCheck(game.isWhiteTurn())) {
                    boolean localLost = (game.isWhiteTurn() == game.isOnlinePlayerWhite());
                    String winner = localLost ? opp : "You";
                    return "Checkmate — " + winner + " Wins";
                }
                String reason = game.getGameOverReason();
                if (reason != null && !reason.isEmpty() && !reason.equals("Stalemate")) {
                    return reason;
                }
                return "Stalemate — Draw";
            }
            if (game.isKingInCheck(game.isWhiteTurn())) {
                return game.isLocalOnlinePlayerTurn()
                        ? "Check — Protect Your King"
                        : opp + " is in Check";
            }
            return game.isLocalOnlinePlayerTurn()
                    ? ("Your Turn vs " + opp + codeTag)
                    : ("Waiting for " + opp + "..." + codeTag);
        }
        if (game.isGameOver()) {
            if (game.isKingInCheck(game.isWhiteTurn())) {
                if (game.isPassAndPlayMode()) {
                    String winner = game.isWhiteTurn() ? "Black (Player 2)" : "White (Player 1)";
                    return "Checkmate — " + winner + " Wins";
                }
                String winner = game.isWhiteTurn() ? aiName + " (Black)" : "You (White)";
                return "Checkmate — " + winner + " Wins";
            }
            String reason = game.getGameOverReason();
            if (reason != null && !reason.isEmpty() && !reason.equals("Stalemate")) {
                return reason;
            }
            return "Stalemate — Draw";
        }
        if (game.isKingInCheck(game.isWhiteTurn())) {
            if (game.isPassAndPlayMode()) {
                return game.isWhiteTurn() ? "White is in Check" : "Black is in Check";
            }
            return game.isWhiteTurn() ? "Check — Protect Your King" : aiName + " is in Check";
        }
        if (game.isPassAndPlayMode()) {
            return game.isWhiteTurn() ? "White's Turn (Player 1)" : "Black's Turn (Player 2)";
        }
        return game.isWhiteTurn() ? "Your Turn vs " + aiName : aiName + " is thinking...";
    }

    private String getPieceUnicode(char piece) {
        switch (Character.toLowerCase(piece)) {
            case 'k': return "♚";
            case 'q': return "♛";
            case 'r': return "♜";
            case 'b': return "♝";
            case 'n': return "♞";
            case 'p': return "♟";
            default: return "";
        }
    }
}
