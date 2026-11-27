package com.example.chessera;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Crisp, resolution-independent vector renderer for 9 iconic chess piece designs
 * (Chess.com Neo, Lichess CBurnett, Classic Merida, 3D Carved Wood, Chess Prince Royal Gold,
 * Alpha Bold Flat, Crystal Glass, Minimal Mono, and Chessera Wood Disc) plus 8 board themes.
 *
 * Shared by both the live gameplay `ChessBoardView` and the Settings/Profile Live Board Preview
 * so the preview is 100% pixel-identical to gameplay.
 */
public final class ChessPieceVectorRenderer {

    // Piece Style IDs
    public static final int PIECE_STYLE_NEO = 0;         // Chess.com Neo
    public static final int PIECE_STYLE_CBURNETT = 1;    // Lichess CBurnett
    public static final int PIECE_STYLE_MERIDA = 2;      // Classic Tournament Merida
    public static final int PIECE_STYLE_WOOD = 3;        // 3D Carved Wood
    public static final int PIECE_STYLE_ROYAL_GOLD = 4;  // Chess Prince Royal Gold
    public static final int PIECE_STYLE_ALPHA = 5;       // Alpha Bold Flat
    public static final int PIECE_STYLE_GLASS = 6;       // Crystal Liquid Glass
    public static final int PIECE_STYLE_MINIMAL = 7;     // Minimal Geometric
    public static final int PIECE_STYLE_DISC = 8;        // Chessera Wood Medallion Disc
    public static final int PIECE_STYLE_COUNT = 9;

    // Board Style IDs (0..2 preserve existing Chessera wooden finishes)
    public static final int BOARD_WALNUT = 0;
    public static final int BOARD_ROSEWOOD = 1;
    public static final int BOARD_EBONY = 2;
    public static final int BOARD_TOURNAMENT_GREEN = 3;  // Chess.com Green
    public static final int BOARD_LICHESS_BROWN = 4;     // Lichess Classic Brown
    public static final int BOARD_OCEAN_BLUE = 5;        // Tournament Blue
    public static final int BOARD_EMERALD_MARBLE = 6;    // Chess Prince Jade Marble
    public static final int BOARD_MIDNIGHT_SLATE = 7;    // Modern Dark Slate
    public static final int BOARD_STYLE_COUNT = 8;

    private ChessPieceVectorRenderer() {}

    public static String getPieceStyleName(int style) {
        switch (style) {
            case PIECE_STYLE_NEO: return "Neo";
            case PIECE_STYLE_CBURNETT: return "CBurnett";
            case PIECE_STYLE_MERIDA: return "Merida";
            case PIECE_STYLE_WOOD: return "3D Wood";
            case PIECE_STYLE_ROYAL_GOLD: return "Royal Gold";
            case PIECE_STYLE_ALPHA: return "Alpha";
            case PIECE_STYLE_GLASS: return "Crystal";
            case PIECE_STYLE_MINIMAL: return "Minimal";
            case PIECE_STYLE_DISC: return "Wood Disc";
            default: return "Neo";
        }
    }

    public static String getPieceStyleSubtitle(int style) {
        switch (style) {
            case PIECE_STYLE_NEO: return "Chess.com";
            case PIECE_STYLE_CBURNETT: return "Lichess";
            case PIECE_STYLE_MERIDA: return "Classic";
            case PIECE_STYLE_WOOD: return "Carved";
            case PIECE_STYLE_ROYAL_GOLD: return "Chess Prince";
            case PIECE_STYLE_ALPHA: return "Bold Flat";
            case PIECE_STYLE_GLASS: return "Liquid Glass";
            case PIECE_STYLE_MINIMAL: return "Geometric";
            case PIECE_STYLE_DISC: return "Medallion";
            default: return "Chess.com";
        }
    }

    public static String getBoardStyleName(int style) {
        switch (style) {
            case BOARD_WALNUT: return "Walnut";
            case BOARD_ROSEWOOD: return "Rosewood";
            case BOARD_EBONY: return "Ebony";
            case BOARD_TOURNAMENT_GREEN: return "Green";
            case BOARD_LICHESS_BROWN: return "Lichess";
            case BOARD_OCEAN_BLUE: return "Ocean";
            case BOARD_EMERALD_MARBLE: return "Marble";
            case BOARD_MIDNIGHT_SLATE: return "Slate";
            default: return "Walnut";
        }
    }

    public static boolean isWoodGrainedBoard(int style) {
        return style == BOARD_WALNUT || style == BOARD_ROSEWOOD || style == BOARD_EBONY;
    }

    /**
     * Returns 8 palette colors for any board theme:
     * [0]=FrameStart, [1]=FrameMid, [2]=FrameEnd, [3]=Bottom3DLip,
     * [4]=LightSqStart, [5]=LightSqEnd, [6]=DarkSqStart, [7]=DarkSqEnd
     */
    public static int[] getBoardPalette(int style) {
        switch (style) {
            case BOARD_ROSEWOOD:
                return new int[]{
                        Color.parseColor("#4A1814"),
                        Color.parseColor("#2E0D0A"),
                        Color.parseColor("#3E1310"),
                        Color.parseColor("#1F0705"),
                        Color.parseColor("#F7E3C6"),
                        Color.parseColor("#E5C69C"),
                        Color.parseColor("#8B332A"),
                        Color.parseColor("#651F18")
                };
            case BOARD_EBONY:
                return new int[]{
                        Color.parseColor("#2A211B"),
                        Color.parseColor("#17120E"),
                        Color.parseColor("#221B15"),
                        Color.parseColor("#0D0A07"),
                        Color.parseColor("#F0D39E"),
                        Color.parseColor("#D8B170"),
                        Color.parseColor("#47362A"),
                        Color.parseColor("#2D2118")
                };
            case BOARD_TOURNAMENT_GREEN: // Chess.com Tournament Green
                return new int[]{
                        Color.parseColor("#354728"),
                        Color.parseColor("#223019"),
                        Color.parseColor("#2C3B21"),
                        Color.parseColor("#151F0F"),
                        Color.parseColor("#EEEED2"),
                        Color.parseColor("#E7E7C8"),
                        Color.parseColor("#769656"),
                        Color.parseColor("#6B8B4B")
                };
            case BOARD_LICHESS_BROWN: // Lichess Classic Brown
                return new int[]{
                        Color.parseColor("#543A26"),
                        Color.parseColor("#3A2719"),
                        Color.parseColor("#483120"),
                        Color.parseColor("#24170E"),
                        Color.parseColor("#F0D9B5"),
                        Color.parseColor("#EAD1AA"),
                        Color.parseColor("#B58863"),
                        Color.parseColor("#A97C57")
                };
            case BOARD_OCEAN_BLUE: // Tournament Ocean Slate
                return new int[]{
                        Color.parseColor("#283D52"),
                        Color.parseColor("#1A2A3B"),
                        Color.parseColor("#213447"),
                        Color.parseColor("#101B27"),
                        Color.parseColor("#E3E9EE"),
                        Color.parseColor("#D6DFE6"),
                        Color.parseColor("#6087AD"),
                        Color.parseColor("#50769C")
                };
            case BOARD_EMERALD_MARBLE: // Chess Prince Jade Marble
                return new int[]{
                        Color.parseColor("#1D3E32"),
                        Color.parseColor("#122921"),
                        Color.parseColor("#173329"),
                        Color.parseColor("#0B1A15"),
                        Color.parseColor("#EDF4F0"),
                        Color.parseColor("#DCEAE2"),
                        Color.parseColor("#3D7D63"),
                        Color.parseColor("#2E664F")
                };
            case BOARD_MIDNIGHT_SLATE: // Modern Charcoal Slate
                return new int[]{
                        Color.parseColor("#242B36"),
                        Color.parseColor("#161B23"),
                        Color.parseColor("#1E242E"),
                        Color.parseColor("#0E1117"),
                        Color.parseColor("#C7D0DB"),
                        Color.parseColor("#B7C1CE"),
                        Color.parseColor("#465366"),
                        Color.parseColor("#384454")
                };
            case BOARD_WALNUT:
            default:
                return new int[]{
                        Color.parseColor("#5E3016"),
                        Color.parseColor("#3B1C0A"),
                        Color.parseColor("#4D2611"),
                        Color.parseColor("#240F04"),
                        Color.parseColor("#F5DFBA"),
                        Color.parseColor("#E0BE8B"),
                        Color.parseColor("#9A5B34"),
                        Color.parseColor("#733F1F")
                };
        }
    }

    /**
     * Draws a single chess piece centered inside (left, top, left + size, top + size)
     * in the chosen piece style, with optional elevation shadow and 180° flip for Pass & Play.
     */
    public static void drawPiece(
            Canvas canvas,
            char piece,
            float left,
            float top,
            float size,
            int pieceStyle,
            float elevationFactor,
            boolean flipUpsideDown
    ) {
        if (piece == '.' || size <= 2f) return;

        boolean isWhite = Character.isUpperCase(piece);
        char type = Character.toUpperCase(piece);
        float elev = Math.max(0f, Math.min(1.2f, elevationFactor));

        if (pieceStyle == PIECE_STYLE_DISC) {
            drawWoodMedallionDiscPiece(canvas, piece, left, top, size, elev, flipUpsideDown);
            return;
        }

        canvas.save();
        float cx = left + size * 0.5f;
        float cy = top + size * 0.5f;
        if (flipUpsideDown) {
            canvas.rotate(180f, cx, cy);
        }

        // Normalize all piece geometry onto a 100x100 virtual canvas
        float scale = size / 100f;
        canvas.translate(left, top);
        canvas.scale(scale, scale);

        // Apply subtle style-specific proportion sculpting
        if (pieceStyle == PIECE_STYLE_MERIDA) {
            canvas.scale(0.95f, 1.03f, 50f, 54f);
        } else if (pieceStyle == PIECE_STYLE_ALPHA) {
            canvas.scale(1.03f, 0.98f, 50f, 54f);
        } else if (pieceStyle == PIECE_STYLE_ROYAL_GOLD) {
            canvas.scale(0.98f, 1.02f, 50f, 54f);
        }

        // Ground contact shadow beneath the piece base
        if (pieceStyle != PIECE_STYLE_MINIMAL) {
            Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setStyle(Paint.Style.FILL);
            int shadowAlpha = (pieceStyle == PIECE_STYLE_GLASS) ? 58 : (int) (88 - elev * 18);
            shadowPaint.setColor(Color.argb(Math.max(24, shadowAlpha), 10, 6, 3));
            float shadowExpand = elev * 4.5f;
            float shadowDrop = elev * 7.5f;
            RectF shadowOval = new RectF(
                    18f - shadowExpand,
                    83f + shadowDrop,
                    82f + shadowExpand,
                    94f + shadowDrop + elev * 2.5f
            );
            canvas.drawOval(shadowOval, shadowPaint);
        }

        // Build primary silhouette + interior detail paths
        Path bodyPath = new Path();
        Path detailPath = new Path();
        Path accentPath = new Path();

        if (pieceStyle == PIECE_STYLE_MINIMAL) {
            buildMinimalPieceGeometry(type, bodyPath, detailPath);
        } else {
            buildStauntonPieceGeometry(type, pieceStyle, bodyPath, detailPath, accentPath);
        }

        // Configure fill, stroke, and interior detail paints per style
        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);

        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);

        Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        detailPaint.setStyle(Paint.Style.STROKE);
        detailPaint.setStrokeJoin(Paint.Join.ROUND);
        detailPaint.setStrokeCap(Paint.Cap.ROUND);

        Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        accentPaint.setStyle(Paint.Style.FILL);

        configureStylePaints(pieceStyle, isWhite, fillPaint, strokePaint, detailPaint, accentPaint);

        // 1. Primary piece fill
        canvas.drawPath(bodyPath, fillPaint);

        // 2. Style-specific specular gleam / highlight sweep
        if (pieceStyle == PIECE_STYLE_GLASS || pieceStyle == PIECE_STYLE_ROYAL_GOLD || pieceStyle == PIECE_STYLE_WOOD) {
            canvas.save();
            canvas.clipPath(bodyPath);
            Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            sheenPaint.setStyle(Paint.Style.FILL);
            int gleamTop = isWhite ? Color.argb(pieceStyle == PIECE_STYLE_GLASS ? 145 : 95, 255, 255, 255)
                    : Color.argb(pieceStyle == PIECE_STYLE_GLASS ? 105 : 68, 255, 240, 210);
            sheenPaint.setShader(new LinearGradient(
                    20f, 12f, 58f, 80f,
                    new int[]{gleamTop, Color.TRANSPARENT},
                    new float[]{0f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRect(14f, 8f, 54f, 88f, sheenPaint);
            canvas.restore();
        }

        // 3. Optional royal accents (crowns, gems, knight eye)
        if (!accentPath.isEmpty()) {
            canvas.drawPath(accentPath, accentPaint);
        }

        // 4. Outer silhouette stroke
        if (strokePaint.getStrokeWidth() > 0f) {
            canvas.drawPath(bodyPath, strokePaint);
        }

        // 5. Interior engraved / contrast detail lines (crown bands, rook masonry, bishop cut, knight mane)
        if (!detailPath.isEmpty() && detailPaint.getStrokeWidth() > 0f) {
            canvas.drawPath(detailPath, detailPaint);
        }

        // 6. Special Knight eye & nostril dot for crisp personality
        if (type == 'N' && pieceStyle != PIECE_STYLE_MINIMAL) {
            Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            eyePaint.setStyle(Paint.Style.FILL);
            eyePaint.setColor(getDetailColor(pieceStyle, isWhite));
            canvas.drawCircle(39.5f, 32.5f, pieceStyle == PIECE_STYLE_ALPHA ? 2.8f : 2.3f, eyePaint);
            canvas.drawCircle(24.5f, 44.5f, 1.5f, eyePaint);
        }

        canvas.restore();
    }

    private static int getDetailColor(int style, boolean isWhite) {
        switch (style) {
            case PIECE_STYLE_ROYAL_GOLD:
                return isWhite ? Color.parseColor("#6B4B16") : Color.parseColor("#F5CB69");
            case PIECE_STYLE_WOOD:
                return isWhite ? Color.parseColor("#542C12") : Color.parseColor("#E6BA7F");
            case PIECE_STYLE_GLASS:
                return isWhite ? Color.parseColor("#3B556E") : Color.parseColor("#D6EAFF");
            case PIECE_STYLE_MINIMAL:
                return isWhite ? Color.parseColor("#18181C") : Color.parseColor("#F4F4F6");
            case PIECE_STYLE_ALPHA:
                return isWhite ? Color.parseColor("#1A1A1E") : Color.parseColor("#EFEFEF");
            default:
                return isWhite ? Color.parseColor("#232326") : Color.parseColor("#EDEDED");
        }
    }

    private static void configureStylePaints(
            int style,
            boolean isWhite,
            Paint fillPaint,
            Paint strokePaint,
            Paint detailPaint,
            Paint accentPaint
    ) {
        switch (style) {
            case PIECE_STYLE_NEO: // Chess.com Neo: clean ivory/charcoal with soft depth
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            22f, 12f, 82f, 88f,
                            new int[]{Color.parseColor("#FFFFFF"), Color.parseColor("#F3F2EE"), Color.parseColor("#DCD9D0")},
                            new float[]{0f, 0.60f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#2B2B2E"));
                    strokePaint.setStrokeWidth(3.0f);
                    detailPaint.setColor(Color.parseColor("#38383C"));
                    detailPaint.setStrokeWidth(2.4f);
                    accentPaint.setColor(Color.parseColor("#F5F4F0"));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            22f, 12f, 82f, 88f,
                            new int[]{Color.parseColor("#545459"), Color.parseColor("#343438"), Color.parseColor("#1E1E21")},
                            new float[]{0f, 0.52f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#121214"));
                    strokePaint.setStrokeWidth(3.0f);
                    detailPaint.setColor(Color.parseColor("#E6E6EA"));
                    detailPaint.setStrokeWidth(2.2f);
                    accentPaint.setColor(Color.parseColor("#47474D"));
                }
                break;

            case PIECE_STYLE_CBURNETT: // Lichess CBurnett: classic crisp high-clarity tournament vector
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            18f, 14f, 84f, 88f,
                            new int[]{Color.parseColor("#FFFFFF"), Color.parseColor("#FBF9F4"), Color.parseColor("#E8E4DA")},
                            new float[]{0f, 0.65f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#111111"));
                    strokePaint.setStrokeWidth(2.7f);
                    detailPaint.setColor(Color.parseColor("#181818"));
                    detailPaint.setStrokeWidth(2.2f);
                    accentPaint.setColor(Color.parseColor("#FFFFFF"));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            18f, 14f, 84f, 88f,
                            new int[]{Color.parseColor("#323234"), Color.parseColor("#161618"), Color.parseColor("#080809")},
                            new float[]{0f, 0.55f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#060607"));
                    strokePaint.setStrokeWidth(2.7f);
                    detailPaint.setColor(Color.parseColor("#F4F4F4"));
                    detailPaint.setStrokeWidth(2.2f);
                    accentPaint.setColor(Color.parseColor("#242426"));
                }
                break;

            case PIECE_STYLE_MERIDA: // Classic European Merida: warm cream ivory vs deep espresso-ink
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            20f, 12f, 85f, 88f,
                            new int[]{Color.parseColor("#FFFDF6"), Color.parseColor("#F5ECD8"), Color.parseColor("#D9C8A9")},
                            new float[]{0f, 0.58f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#1D1610"));
                    strokePaint.setStrokeWidth(3.1f);
                    detailPaint.setColor(Color.parseColor("#261D15"));
                    detailPaint.setStrokeWidth(2.3f);
                    accentPaint.setColor(Color.parseColor("#FAF2E1"));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            20f, 12f, 85f, 88f,
                            new int[]{Color.parseColor("#3D3530"), Color.parseColor("#1E1916"), Color.parseColor("#0D0A08")},
                            new float[]{0f, 0.50f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#0A0806"));
                    strokePaint.setStrokeWidth(3.1f);
                    detailPaint.setColor(Color.parseColor("#F0E4CE"));
                    detailPaint.setStrokeWidth(2.1f);
                    accentPaint.setColor(Color.parseColor("#2E2723"));
                }
                break;

            case PIECE_STYLE_WOOD: // 3D Carved Boxwood vs Dark Walnut/Rosewood
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            18f, 12f, 86f, 88f,
                            new int[]{Color.parseColor("#FFF7E4"), Color.parseColor("#E9CA97"), Color.parseColor("#B88346")},
                            new float[]{0f, 0.55f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#4F2A0F"));
                    strokePaint.setStrokeWidth(3.0f);
                    detailPaint.setColor(Color.parseColor("#5C3315"));
                    detailPaint.setStrokeWidth(2.3f);
                    accentPaint.setColor(Color.parseColor("#F5DFB5"));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            18f, 12f, 86f, 88f,
                            new int[]{Color.parseColor("#7A4525"), Color.parseColor("#45210E"), Color.parseColor("#1E0C04")},
                            new float[]{0f, 0.52f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#140702"));
                    strokePaint.setStrokeWidth(3.0f);
                    detailPaint.setColor(Color.parseColor("#E2B57B"));
                    detailPaint.setStrokeWidth(2.1f);
                    accentPaint.setColor(Color.parseColor("#613319"));
                }
                break;

            case PIECE_STYLE_ROYAL_GOLD: // Chess Prince Royal: Champagne Ivory & Gold vs Obsidian & 24K Gold
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            16f, 10f, 86f, 90f,
                            new int[]{Color.parseColor("#FFFDF2"), Color.parseColor("#F7E4AE"), Color.parseColor("#C99B3B")},
                            new float[]{0f, 0.58f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#6A4810"));
                    strokePaint.setStrokeWidth(3.0f);
                    detailPaint.setColor(Color.parseColor("#785214"));
                    detailPaint.setStrokeWidth(2.3f);
                    accentPaint.setColor(Color.parseColor("#FFE082"));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            16f, 10f, 86f, 90f,
                            new int[]{Color.parseColor("#4A4032"), Color.parseColor("#211C15"), Color.parseColor("#0D0A07")},
                            new float[]{0f, 0.50f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.parseColor("#E5B952"));
                    strokePaint.setStrokeWidth(2.8f);
                    detailPaint.setColor(Color.parseColor("#F7CF6E"));
                    detailPaint.setStrokeWidth(2.2f);
                    accentPaint.setColor(Color.parseColor("#F4C85E"));
                }
                break;

            case PIECE_STYLE_ALPHA: // Alpha Bold Flat: ultra-crisp high contrast for blitz/bullet
                if (isWhite) {
                    fillPaint.setColor(Color.parseColor("#FDFDFC"));
                    strokePaint.setColor(Color.parseColor("#151518"));
                    strokePaint.setStrokeWidth(3.8f);
                    detailPaint.setColor(Color.parseColor("#18181C"));
                    detailPaint.setStrokeWidth(2.8f);
                    accentPaint.setColor(Color.parseColor("#FDFDFC"));
                } else {
                    fillPaint.setColor(Color.parseColor("#18181C"));
                    strokePaint.setColor(Color.parseColor("#0A0A0D"));
                    strokePaint.setStrokeWidth(3.4f);
                    detailPaint.setColor(Color.parseColor("#F2F2F5"));
                    detailPaint.setStrokeWidth(2.7f);
                    accentPaint.setColor(Color.parseColor("#18181C"));
                }
                break;

            case PIECE_STYLE_GLASS: // Apple Liquid Glass / Crystal Translucent
                if (isWhite) {
                    fillPaint.setShader(new LinearGradient(
                            16f, 10f, 84f, 88f,
                            new int[]{Color.argb(232, 245, 252, 255), Color.argb(198, 210, 232, 248), Color.argb(215, 165, 200, 228)},
                            new float[]{0f, 0.55f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.argb(235, 255, 255, 255));
                    strokePaint.setStrokeWidth(2.8f);
                    detailPaint.setColor(Color.argb(195, 58, 92, 122));
                    detailPaint.setStrokeWidth(2.1f);
                    accentPaint.setColor(Color.argb(220, 255, 255, 255));
                } else {
                    fillPaint.setShader(new LinearGradient(
                            16f, 10f, 84f, 88f,
                            new int[]{Color.argb(215, 76, 104, 138), Color.argb(225, 28, 42, 64), Color.argb(242, 12, 18, 30)},
                            new float[]{0f, 0.52f, 1f},
                            Shader.TileMode.CLAMP
                    ));
                    strokePaint.setColor(Color.argb(220, 178, 214, 250));
                    strokePaint.setStrokeWidth(2.6f);
                    detailPaint.setColor(Color.argb(215, 214, 236, 255));
                    detailPaint.setStrokeWidth(2.0f);
                    accentPaint.setColor(Color.argb(190, 148, 194, 240));
                }
                break;

            case PIECE_STYLE_MINIMAL: // Geometric Minimalist (Nothing / Modern)
                if (isWhite) {
                    fillPaint.setColor(Color.parseColor("#FFFFFF"));
                    strokePaint.setColor(Color.parseColor("#18181D"));
                    strokePaint.setStrokeWidth(3.2f);
                    detailPaint.setColor(Color.parseColor("#18181D"));
                    detailPaint.setStrokeWidth(2.6f);
                    accentPaint.setColor(Color.parseColor("#D71921"));
                } else {
                    fillPaint.setColor(Color.parseColor("#16161A"));
                    strokePaint.setColor(Color.parseColor("#EAEAEF"));
                    strokePaint.setStrokeWidth(2.8f);
                    detailPaint.setColor(Color.parseColor("#EAEAEF"));
                    detailPaint.setStrokeWidth(2.6f);
                    accentPaint.setColor(Color.parseColor("#D71921"));
                }
                break;
        }
    }

    /**
     * Handcrafted Staunton vector geometry for all 6 chess pieces on a 100x100 coordinate space.
     */
    private static void buildStauntonPieceGeometry(
            char type,
            int style,
            Path body,
            Path detail,
            Path accent
    ) {
        switch (type) {
            case 'P': { // PAWN
                // Spherical head + neck collar + graceful curved waist + molded base
                body.addCircle(50f, 30f, 12.2f, Path.Direction.CW);

                Path stem = new Path();
                stem.moveTo(39.5f, 41.5f);
                stem.lineTo(60.5f, 41.5f);
                stem.cubicTo(61.5f, 45.5f, 57.5f, 47.5f, 56.5f, 50f);
                stem.cubicTo(59.5f, 61.5f, 67.5f, 70f, 73.5f, 76f);
                stem.lineTo(76f, 84.5f);
                stem.quadTo(50f, 88f, 24f, 84.5f);
                stem.lineTo(26.5f, 76f);
                stem.cubicTo(32.5f, 70f, 40.5f, 61.5f, 43.5f, 50f);
                stem.cubicTo(42.5f, 47.5f, 38.5f, 45.5f, 39.5f, 41.5f);
                stem.close();
                body.op(stem, Path.Op.UNION);

                // Collar + base molding lines
                detail.moveTo(39f, 45f);
                detail.quadTo(50f, 47.5f, 61f, 45f);
                detail.moveTo(29f, 76.5f);
                detail.quadTo(50f, 79.5f, 71f, 76.5f);
                break;
            }

            case 'R': { // ROOK
                body.moveTo(22f, 84.5f);
                body.lineTo(25f, 75.5f);
                body.lineTo(31.5f, 71f);
                body.lineTo(34f, 42f);
                body.lineTo(26f, 35.5f);
                body.lineTo(26f, 19.5f);
                body.lineTo(36f, 19.5f);
                body.lineTo(36f, 27.5f);
                body.lineTo(44.5f, 27.5f);
                body.lineTo(44.5f, 19.5f);
                body.lineTo(55.5f, 19.5f);
                body.lineTo(55.5f, 27.5f);
                body.lineTo(64f, 27.5f);
                body.lineTo(64f, 19.5f);
                body.lineTo(74f, 19.5f);
                body.lineTo(74f, 35.5f);
                body.lineTo(66f, 42f);
                body.lineTo(68.5f, 71f);
                body.lineTo(75f, 75.5f);
                body.lineTo(78f, 84.5f);
                body.quadTo(50f, 88f, 22f, 84.5f);
                body.close();

                // Architectural masonry bands
                detail.moveTo(27.5f, 35.5f);
                detail.lineTo(72.5f, 35.5f);
                detail.moveTo(34.5f, 42.5f);
                detail.lineTo(65.5f, 42.5f);
                detail.moveTo(31.5f, 71f);
                detail.lineTo(68.5f, 71f);
                detail.moveTo(25.5f, 77f);
                detail.quadTo(50f, 80f, 74.5f, 77f);
                break;
            }

            case 'N': { // KNIGHT (Classic Staunton horse profile)
                body.moveTo(23f, 84.5f);
                body.lineTo(26f, 75f);
                // Chest sweep up to chin
                body.cubicTo(30f, 64f, 39f, 58f, 45.5f, 49.5f);
                // Jaw & muzzle
                body.cubicTo(38f, 51f, 31f, 53.5f, 25f, 52.5f);
                body.cubicTo(19f, 51.5f, 17f, 46.5f, 19.5f, 41.5f);
                // Nose bridge up to brow & ear
                body.cubicTo(22.5f, 35.5f, 29.5f, 29f, 36.5f, 24.5f);
                body.lineTo(39f, 15.5f);
                body.lineTo(46.5f, 21.5f);
                // Sculpted arched mane down the back
                body.cubicTo(59.5f, 20.5f, 72.5f, 30f, 75.5f, 47f);
                body.cubicTo(78f, 60f, 75.5f, 70f, 74.5f, 75f);
                body.lineTo(77.5f, 84.5f);
                body.quadTo(50f, 88f, 23f, 84.5f);
                body.close();

                // Mane contour & base line
                detail.moveTo(51.5f, 26f);
                detail.cubicTo(62.5f, 29f, 69f, 40f, 68.5f, 57f);
                detail.cubicTo(68f, 64f, 66.5f, 69f, 65f, 73f);
                detail.moveTo(26.5f, 76.5f);
                detail.quadTo(50f, 79.5f, 74f, 76.5f);
                // Cheek curve
                detail.moveTo(32f, 47.5f);
                detail.quadTo(40f, 45f, 47f, 43f);
                break;
            }

            case 'B': { // BISHOP (Pointed mitre with diagonal cleft & finial)
                body.addCircle(50f, 16.5f, 5.2f, Path.Direction.CW);

                Path mitre = new Path();
                mitre.moveTo(50f, 21f);
                mitre.cubicTo(64.5f, 28f, 69f, 42.5f, 61.5f, 55.5f);
                mitre.lineTo(64f, 60.5f);
                mitre.cubicTo(66.5f, 67f, 70f, 72f, 75.5f, 76f);
                mitre.lineTo(78f, 84.5f);
                mitre.quadTo(50f, 88f, 22f, 84.5f);
                mitre.lineTo(24.5f, 76f);
                mitre.cubicTo(30f, 72f, 33.5f, 67f, 36f, 60.5f);
                mitre.lineTo(38.5f, 55.5f);
                mitre.cubicTo(31f, 42.5f, 35.5f, 28f, 50f, 21f);
                mitre.close();
                body.op(mitre, Path.Op.UNION);

                // Iconic diagonal mitre cut + cross/collar detail
                detail.moveTo(50f, 34.5f);
                detail.lineTo(50f, 46.5f);
                detail.moveTo(44f, 40.5f);
                detail.lineTo(56f, 40.5f);
                // Diagonal bishop slash on right side of mitre
                detail.moveTo(54f, 33f);
                detail.lineTo(63.5f, 26.5f);
                detail.moveTo(37.5f, 56f);
                detail.quadTo(50f, 59f, 62.5f, 56f);
                detail.moveTo(26f, 76.5f);
                detail.quadTo(50f, 80f, 74f, 76.5f);
                break;
            }

            case 'Q': { // QUEEN (5-point jeweled coronet + graceful flared base)
                body.moveTo(21f, 84.5f);
                body.lineTo(24.5f, 74f);
                body.lineTo(26.5f, 66f);
                body.lineTo(17.5f, 32.5f);
                body.lineTo(33.5f, 50.5f);
                body.lineTo(34f, 25f);
                body.lineTo(44.5f, 47f);
                body.lineTo(50f, 22f);
                body.lineTo(55.5f, 47f);
                body.lineTo(66f, 25f);
                body.lineTo(66.5f, 50.5f);
                body.lineTo(82.5f, 32.5f);
                body.lineTo(73.5f, 66f);
                body.lineTo(75.5f, 74f);
                body.lineTo(79f, 84.5f);
                body.quadTo(50f, 88.5f, 21f, 84.5f);
                body.close();

                // 5 crown pearls (part of silhouette + jewel accents)
                float[][] pearls = {
                        {16.5f, 29.5f}, {33.5f, 21.5f}, {50f, 18.5f}, {66.5f, 21.5f}, {83.5f, 29.5f}
                };
                for (float[] pt : pearls) {
                    Path pearl = new Path();
                    pearl.addCircle(pt[0], pt[1], 3.9f, Path.Direction.CW);
                    body.op(pearl, Path.Op.UNION);
                    if (style == PIECE_STYLE_ROYAL_GOLD) {
                        accent.addCircle(pt[0], pt[1], 2.5f, Path.Direction.CW);
                    }
                }

                // Crown headband & base bands
                detail.moveTo(27.5f, 65.5f);
                detail.quadTo(50f, 61.5f, 72.5f, 65.5f);
                detail.moveTo(25f, 73.5f);
                detail.quadTo(50f, 70f, 75f, 73.5f);
                detail.moveTo(23f, 80.5f);
                detail.quadTo(50f, 83.5f, 77f, 80.5f);
                break;
            }

            case 'K': { // KING (Royal cross finial + twin-lobed crown + majestic base)
                // Top Cross
                Path cross = new Path();
                cross.addRoundRect(new RectF(46.8f, 10.5f, 53.2f, 28.5f), 1.8f, 1.8f, Path.Direction.CW);
                cross.addRoundRect(new RectF(41.5f, 15.2f, 58.5f, 21.5f), 1.8f, 1.8f, Path.Direction.CW);

                // Twin curved crown lobes + central crest + base
                Path crown = new Path();
                crown.moveTo(21.5f, 84.5f);
                crown.lineTo(24.5f, 73.5f);
                crown.lineTo(26.5f, 65.5f);
                // Left lobe
                crown.cubicTo(14.5f, 53f, 16.5f, 34f, 31.5f, 33f);
                crown.cubicTo(40f, 32.5f, 45.5f, 36.5f, 47f, 41f);
                // Central collar rising to cross
                crown.lineTo(47f, 28f);
                crown.lineTo(53f, 28f);
                crown.lineTo(53f, 41f);
                // Right lobe
                crown.cubicTo(54.5f, 36.5f, 60f, 32.5f, 68.5f, 33f);
                crown.cubicTo(83.5f, 34f, 85.5f, 53f, 73.5f, 65.5f);
                crown.lineTo(75.5f, 73.5f);
                crown.lineTo(78.5f, 84.5f);
                crown.quadTo(50f, 88.5f, 21.5f, 84.5f);
                crown.close();

                body.set(crown);
                body.op(cross, Path.Op.UNION);

                if (style == PIECE_STYLE_ROYAL_GOLD) {
                    accent.addPath(cross);
                }

                // Royal crown ribs & molded headband
                detail.moveTo(50f, 32f);
                detail.lineTo(50f, 62f);
                detail.moveTo(27f, 65f);
                detail.quadTo(50f, 60.5f, 73f, 65f);
                detail.moveTo(24.5f, 73.5f);
                detail.quadTo(50f, 69.5f, 75.5f, 73.5f);
                detail.moveTo(23f, 80.5f);
                detail.quadTo(50f, 83.5f, 77f, 80.5f);
                break;
            }
        }
    }

    /**
     * Ultra-clean geometric minimalist piece set (Nothing / Modern Bauhaus aesthetic).
     */
    private static void buildMinimalPieceGeometry(char type, Path body, Path detail) {
        switch (type) {
            case 'P':
                body.addCircle(50f, 31f, 13f, Path.Direction.CW);
                body.moveTo(34f, 84f);
                body.lineTo(43f, 48f);
                body.lineTo(57f, 48f);
                body.lineTo(66f, 84f);
                body.close();
                detail.moveTo(31f, 84f);
                detail.lineTo(69f, 84f);
                break;

            case 'R':
                body.addRoundRect(new RectF(27f, 74f, 73f, 85f), 4f, 4f, Path.Direction.CW);
                body.addRect(35f, 38f, 65f, 74f, Path.Direction.CW);
                body.moveTo(27f, 38f);
                body.lineTo(27f, 20f);
                body.lineTo(37f, 20f);
                body.lineTo(37f, 28f);
                body.lineTo(45f, 28f);
                body.lineTo(45f, 20f);
                body.lineTo(55f, 20f);
                body.lineTo(55f, 28f);
                body.lineTo(63f, 28f);
                body.lineTo(63f, 20f);
                body.lineTo(73f, 20f);
                body.lineTo(73f, 38f);
                body.close();
                break;

            case 'N':
                body.moveTo(27f, 85f);
                body.lineTo(34f, 54f);
                body.lineTo(21f, 49f);
                body.lineTo(23f, 36f);
                body.lineTo(41f, 19f);
                body.lineTo(62f, 23f);
                body.lineTo(73f, 44f);
                body.lineTo(73f, 85f);
                body.close();
                detail.moveTo(39f, 34f);
                detail.lineTo(44f, 34f);
                break;

            case 'B':
                body.addCircle(50f, 19f, 5.5f, Path.Direction.CW);
                body.moveTo(50f, 24f);
                body.lineTo(66f, 52f);
                body.lineTo(71f, 85f);
                body.lineTo(29f, 85f);
                body.lineTo(34f, 52f);
                body.close();
                detail.moveTo(50f, 41f);
                detail.lineTo(62f, 31f);
                break;

            case 'Q':
                body.moveTo(26f, 85f);
                body.lineTo(20f, 30f);
                body.lineTo(38f, 50f);
                body.lineTo(50f, 22f);
                body.lineTo(62f, 50f);
                body.lineTo(80f, 30f);
                body.lineTo(74f, 85f);
                body.close();
                detail.moveTo(28f, 73f);
                detail.lineTo(72f, 73f);
                break;

            case 'K':
                body.addRoundRect(new RectF(46.5f, 12f, 53.5f, 32f), 2f, 2f, Path.Direction.CW);
                body.addRoundRect(new RectF(40f, 17f, 60f, 24f), 2f, 2f, Path.Direction.CW);
                body.moveTo(25f, 85f);
                body.lineTo(22f, 44f);
                body.quadTo(50f, 30f, 78f, 44f);
                body.lineTo(75f, 85f);
                body.close();
                detail.moveTo(27f, 72f);
                detail.lineTo(73f, 72f);
                break;
        }
    }

    /**
     * Preserves Chessera's original 3D turned-wood circular pedestal medallion pieces as Style #8.
     */
    private static void drawWoodMedallionDiscPiece(
            Canvas canvas,
            char piece,
            float left,
            float top,
            float size,
            float elev,
            boolean flipUpsideDown
    ) {
        boolean isWhite = Character.isUpperCase(piece);
        float cx = left + size * 0.5f;
        float cy = top + size * 0.5f;
        float pedestalRadius = size * 0.39f;

        Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        discPaint.setStyle(Paint.Style.FILL);
        Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(2.2f);

        // Drop shadow
        discPaint.setColor(Color.argb((int) (104 - elev * 20), 14, 5, 1));
        canvas.drawCircle(
                cx + 2.5f + elev * 2.5f,
                cy + 5.5f + elev * 9f,
                pedestalRadius * (1.0f + elev * 0.06f),
                discPaint
        );

        // Turned-wood base disc
        if (isWhite) {
            discPaint.setShader(new RadialGradient(
                    cx - pedestalRadius * 0.35f,
                    cy - pedestalRadius * 0.35f,
                    pedestalRadius * 1.35f,
                    new int[]{Color.parseColor("#FFFDF7"), Color.parseColor("#F3DEC0"), Color.parseColor("#C69B66")},
                    new float[]{0f, 0.68f, 1f},
                    Shader.TileMode.CLAMP
            ));
            rimPaint.setColor(Color.parseColor("#5C3114"));
        } else {
            discPaint.setShader(new RadialGradient(
                    cx - pedestalRadius * 0.35f,
                    cy - pedestalRadius * 0.35f,
                    pedestalRadius * 1.35f,
                    new int[]{Color.parseColor("#5A341E"), Color.parseColor("#2A150A"), Color.parseColor("#140903")},
                    new float[]{0f, 0.65f, 1f},
                    Shader.TileMode.CLAMP
            ));
            rimPaint.setColor(Color.parseColor("#DFAF6F"));
        }
        canvas.drawCircle(cx, cy, pedestalRadius, discPaint);
        canvas.drawCircle(cx, cy, pedestalRadius, rimPaint);
        rimPaint.setStrokeWidth(1.2f);
        canvas.drawCircle(cx, cy, pedestalRadius * 0.86f, rimPaint);

        // Centered crisp Staunton emblem engraved onto the wooden medallion
        float iconInset = size * 0.16f;
        drawPiece(
                canvas,
                piece,
                left + iconInset,
                top + iconInset,
                size - iconInset * 2f,
                PIECE_STYLE_WOOD,
                0f,
                flipUpsideDown
        );
    }

    /**
     * Draws a complete live preview chess board (8 columns x 4 rows showing all 6 piece types
     * in both White & Black, coordinates, last-move highlight, and legal-move dot) directly on Canvas.
     */
    public static void drawLiveBoardPreview(
            Canvas canvas,
            float width,
            float height,
            int boardStyle,
            int pieceStyle,
            boolean isNothingMinimal,
            boolean isNothingLight
    ) {
        if (width <= 8f || height <= 8f) return;

        final int cols = 8;
        final int rows = 4;

        float pad = 4f;
        float frameW = isNothingMinimal ? 10f : Math.max(12f, width * 0.032f);
        float innerW = width - (pad + frameW) * 2f;
        float innerH = height - (pad + frameW) * 2f;
        float sq = Math.min(innerW / cols, innerH / rows);
        float gridW = sq * cols;
        float gridH = sq * rows;
        float boardW = gridW + frameW * 2f;
        float boardH = gridH + frameW * 2f;
        float boardLeft = (width - boardW) / 2f;
        float boardTop = (height - boardH) / 2f;
        float gridLeft = boardLeft + frameW;
        float gridTop = boardTop + frameW;

        int[] palette = getBoardPalette(boardStyle);
        boolean woodGrain = !isNothingMinimal && isWoodGrainedBoard(boardStyle);

        // Outer Frame
        Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        framePaint.setStyle(Paint.Style.FILL);
        RectF frameRect = new RectF(boardLeft, boardTop, boardLeft + boardW, boardTop + boardH);
        float frameRadius = isNothingMinimal ? 16f : 20f;

        if (isNothingMinimal) {
            framePaint.setColor(Color.parseColor(isNothingLight ? "#FFFFFF" : "#101013"));
            canvas.drawRoundRect(frameRect, frameRadius, frameRadius, framePaint);
            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(2f);
            border.setColor(Color.parseColor(isNothingLight ? "#D4D4DC" : "#2E2E33"));
            canvas.drawRoundRect(frameRect, frameRadius, frameRadius, border);
        } else {
            framePaint.setShader(new LinearGradient(
                    frameRect.left, frameRect.top, frameRect.right, frameRect.bottom,
                    new int[]{palette[0], palette[1], palette[2], palette[1]},
                    new float[]{0f, 0.38f, 0.72f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(frameRect, frameRadius, frameRadius, framePaint);

            Paint goldInlay = new Paint(Paint.ANTI_ALIAS_FLAG);
            goldInlay.setStyle(Paint.Style.STROKE);
            goldInlay.setStrokeWidth(2f);
            goldInlay.setColor(woodGrain ? Color.parseColor("#D8A657") : Color.argb(95, 255, 255, 255));
            canvas.drawRoundRect(
                    new RectF(gridLeft - 2.5f, gridTop - 2.5f, gridLeft + gridW + 2.5f, gridTop + gridH + 2.5f),
                    8f, 8f, goldInlay
            );
        }

        // Clip inner 8x4 grid
        Path clipPath = new Path();
        clipPath.addRoundRect(new RectF(gridLeft, gridTop, gridLeft + gridW, gridTop + gridH), 7f, 7f, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);

        // Showcase all 6 piece types (R, N, B, Q, K, P) in both Black & White plus an active tactical move!
        char[][] previewGrid = {
                {'r', 'n', 'b', 'q', 'k', 'b', 'n', 'r'},
                {'p', 'p', 'p', '.', 'p', 'p', 'p', 'p'},
                {'.', '.', '.', 'p', 'P', '.', '.', '.'},
                {'R', 'N', 'B', 'Q', 'K', 'B', 'N', 'R'}
        };

        Paint sqPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sqPaint.setStyle(Paint.Style.FILL);
        Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        grainPaint.setStyle(Paint.Style.STROKE);
        grainPaint.setStrokeWidth(1f);
        Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        highlightPaint.setStyle(Paint.Style.FILL);

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float sx = gridLeft + c * sq;
                float sy = gridTop + r * sq;
                boolean isLight = ((r + c) % 2 == 0);

                if (isNothingMinimal) {
                    sqPaint.setShader(null);
                    sqPaint.setColor(isLight
                            ? Color.parseColor(isNothingLight ? "#F0F0F4" : "#2A2A2F")
                            : Color.parseColor(isNothingLight ? "#C5C5CE" : "#141417"));
                } else {
                    sqPaint.setShader(new LinearGradient(
                            sx, sy, sx + sq, sy + sq,
                            isLight ? palette[4] : palette[6],
                            isLight ? palette[5] : palette[7],
                            Shader.TileMode.CLAMP
                    ));
                }
                canvas.drawRect(sx, sy, sx + sq, sy + sq, sqPaint);

                if (woodGrain) {
                    grainPaint.setColor(isLight ? Color.parseColor("#18784418") : Color.parseColor("#241F0A02"));
                    for (int g = 1; g <= 3; g++) {
                        float gy = sy + (sq * g / 4f);
                        float wave = ((r * 7 + c * 13 + g * 5) % 5) - 2f;
                        canvas.drawLine(sx + 1f, gy, sx + sq - 1f, gy + wave, grainPaint);
                    }
                }

                // Sample last-move highlight on e4 (row 2, col 4) and d5 (row 2, col 3)
                if ((r == 2 && c == 4) || (r == 1 && c == 3)) {
                    highlightPaint.setColor(isNothingMinimal
                            ? Color.parseColor(isNothingLight ? "#24D71921" : "#26FFFFFF")
                            : Color.parseColor("#52FFC107"));
                    canvas.drawRect(sx, sy, sx + sq, sy + sq, highlightPaint);
                }

                char p = previewGrid[r][c];
                if (p != '.') {
                    drawPiece(canvas, p, sx, sy, sq, pieceStyle, 0f, false);
                }
            }
        }

        // Sample legal move dot on f3 (row 2, col 5)
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(isNothingMinimal ? Color.parseColor("#88D71921") : Color.parseColor("#88222222"));
        canvas.drawCircle(gridLeft + 5.5f * sq, gridTop + 2.5f * sq, sq * 0.14f, dotPaint);

        canvas.restore();
    }
}
