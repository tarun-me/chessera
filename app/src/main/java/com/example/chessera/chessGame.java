package com.example.chessera;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import java.util.Stack;

public class chessGame {
    private char[][] board;
    private boolean isWhiteTurn = true;
    private boolean isGameOver = false;

    // Multi-Mode State ("standard", "freestyle", "pass_and_play", "online_multiplayer")
    private String gameMode = "standard";
    private boolean onlinePlayerIsWhite = true;
    private String onlineRoomCode = "";
    private String onlineOpponentName = "Friend";

    // 1. Castling State Flags
    private boolean whiteKingMoved = false;
    private boolean blackKingMoved = false;
    private boolean whiteRookMovedA = false; // a1 (row 7, col 0)
    private boolean whiteRookMovedH = false; // h1 (row 7, col 7)
    private boolean blackRookMovedA = false; // a8 (row 0, col 0)
    private boolean blackRookMovedH = false; // h8 (row 0, col 7)

    // 3. En Passant State Tracking (column 0-7 of the pawn that just moved 2 squares, or -1)
    private int enPassantTargetCol = -1;

    // 4. Official FIDE 50-Move Rule, Full-Move Counter, Repetition & Game Over Reason
    private int halfMoveClock = 0;
    private int fullMoveNumber = 1;
    private String gameOverReason = "";
    private final List<String> positionKeyHistory = new ArrayList<>();

    // 5. Chess.com-Style Move-by-Move Analysis & Review Record
    /** Centipawn value used for "already checkmated" positions (White's perspective, +/-). */
    public static final int MATE_CP_BASE = 10000;

    public static class MoveAnalysisRecord {
        public final int plyNumber;
        public final int moveNumber;
        public final boolean isWhiteMove;
        public final String playedMoveUci;
        public final String sanNotation;
        public final char movingPiece;
        public final char capturedPiece;
        public final String fenBefore;
        public final String fenAfter;
        public final String beforeStateSerialized;
        public final String afterStateSerialized;
        public int evalBefore; // Centipawns from White's perspective
        public int evalAfter;  // Centipawns from White's perspective
        public int mateBefore = 0;
        public int mateAfter = 0;
        public String bestMoveUci = "";
        public String badgeSymbol = "★";
        public String classification = "Best Move";
        public String badgeColorHex = "#81B64C";
        public boolean stockfishAnalyzed = false;

        public MoveAnalysisRecord(int plyNumber, boolean isWhiteMove, String playedMoveUci,
                                  String sanNotation, char movingPiece, char capturedPiece,
                                  String fenBefore, String fenAfter,
                                  String beforeStateSerialized, String afterStateSerialized,
                                  int evalBefore, int evalAfter) {
            this.plyNumber = plyNumber;
            this.moveNumber = (plyNumber + 1) / 2;
            this.isWhiteMove = isWhiteMove;
            this.playedMoveUci = playedMoveUci;
            this.sanNotation = (sanNotation != null && !sanNotation.isEmpty()) ? sanNotation : playedMoveUci;
            this.movingPiece = movingPiece;
            this.capturedPiece = capturedPiece;
            this.fenBefore = (fenBefore != null) ? fenBefore : "";
            this.fenAfter = (fenAfter != null) ? fenAfter : "";
            this.beforeStateSerialized = beforeStateSerialized;
            this.afterStateSerialized = afterStateSerialized;
            this.evalBefore = evalBefore;
            this.evalAfter = evalAfter;
        }

        public boolean shouldShowBestMoveArrow() {
            boolean isError = "?!" .equals(badgeSymbol) || "?".equals(badgeSymbol) || "??".equals(badgeSymbol);
            if (!isError || bestMoveUci == null || bestMoveUci.length() < 4 || playedMoveUci == null || playedMoveUci.length() < 4) {
                return false;
            }
            return !playedMoveUci.substring(0, 4).equalsIgnoreCase(bestMoveUci.substring(0, 4));
        }

        public String getFormattedEvalText() {
            if (mateAfter != 0) {
                return (mateAfter > 0) ? ("M" + mateAfter) : ("-M" + Math.abs(mateAfter));
            }
            // Position after the move is already checkmate (engine reports "score mate 0")
            if (evalAfter >= MATE_CP_BASE) return "1-0";
            if (evalAfter <= -MATE_CP_BASE) return "0-1";
            float pawns = evalAfter / 100f;
            return String.format(java.util.Locale.US, "%+.1f", pawns);
        }

        public void applyChessComClassification(int bestEvalWhiteCp, int actualEvalWhiteCp,
                                                int mateScoreWhite, String engineBestUci,
                                                boolean isSacrifice, boolean isCriticalOnlyMove) {
            this.evalBefore = bestEvalWhiteCp;
            this.evalAfter = actualEvalWhiteCp;
            this.mateAfter = mateScoreWhite;
            if (engineBestUci != null && engineBestUci.length() >= 4 && !engineBestUci.equals("0000")) {
                this.bestMoveUci = engineBestUci;
            } else if (this.bestMoveUci == null || this.bestMoveUci.isEmpty()) {
                this.bestMoveUci = this.playedMoveUci;
            }

            boolean matchesBestMove = this.bestMoveUci.length() >= 4
                    && this.playedMoveUci.length() >= 4
                    && this.playedMoveUci.substring(0, 4).equalsIgnoreCase(this.bestMoveUci.substring(0, 4));

            // Centipawn loss from the moving player's perspective
            int deltaCp = isWhiteMove
                    ? Math.max(0, bestEvalWhiteCp - actualEvalWhiteCp)
                    : Math.max(0, actualEvalWhiteCp - bestEvalWhiteCp);

            int playerAdvantageAfter = isWhiteMove ? actualEvalWhiteCp : -actualEvalWhiteCp;

            // Detect missed forced mate (had mate for moving side before, lost forced mate after)
            boolean hadForcedMateForMover = isWhiteMove ? (mateBefore > 0) : (mateBefore < 0);
            boolean keptForcedMateForMover = isWhiteMove
                    ? (mateAfter > 0 || actualEvalWhiteCp >= MATE_CP_BASE)
                    : (mateAfter < 0 || actualEvalWhiteCp <= -MATE_CP_BASE);
            boolean walkedIntoOpponentMate = isWhiteMove ? (mateAfter < 0) : (mateAfter > 0);
            boolean missedMateBlunder = (hadForcedMateForMover && !keptForcedMateForMover && playerAdvantageAfter < 450)
                    || (!hadForcedMateForMover && walkedIntoOpponentMate && (isWhiteMove ? mateBefore >= 0 : mateBefore <= 0));

            if (missedMateBlunder) {
                this.badgeSymbol = "??";
                this.classification = "Blunder";
                this.badgeColorHex = "#CA3431";
            } else if ((matchesBestMove || deltaCp <= 18) && isSacrifice && playerAdvantageAfter >= -25) {
                this.badgeSymbol = "!!";
                this.classification = "Brilliant";
                this.badgeColorHex = "#1BACA6";
            } else if ((matchesBestMove || deltaCp <= 15) && isCriticalOnlyMove && playerAdvantageAfter >= -40) {
                this.badgeSymbol = "!";
                this.classification = "Great Move";
                this.badgeColorHex = "#5C8BB0";
            } else if (matchesBestMove || deltaCp <= 10) {
                this.badgeSymbol = "★";
                this.classification = "Best Move";
                this.badgeColorHex = "#81B64C";
            } else if (deltaCp <= 25) {
                this.badgeSymbol = "👍";
                this.classification = "Excellent";
                this.badgeColorHex = "#96BC4B";
            } else if (deltaCp <= 50) {
                this.badgeSymbol = "✓";
                this.classification = "Good";
                this.badgeColorHex = "#95AF8A";
            } else if (deltaCp <= 100) {
                this.badgeSymbol = "?!";
                this.classification = "Inaccuracy";
                this.badgeColorHex = "#F7C631";
            } else if (deltaCp <= 250) {
                this.badgeSymbol = "?";
                this.classification = "Mistake";
                this.badgeColorHex = "#E58F2A";
            } else {
                this.badgeSymbol = "??";
                this.classification = "Blunder";
                this.badgeColorHex = "#CA3431";
            }
        }
    }

    private final List<MoveAnalysisRecord> moveAnalysisLog = new ArrayList<>();

    // Undo Move History Stack & Captured Pieces Tracking
    private final Stack<GameState> historyStack = new Stack<>();
    private final List<Character> whiteCaptured = new ArrayList<>(); // White pieces captured by Black
    private final List<Character> blackCaptured = new ArrayList<>(); // Black pieces captured by White
    private boolean lastMoveWasCapture = false;

    // Snapshot of the complete board & game state for Undo support
    private static class GameState {
        final char[][] boardCopy = new char[8][8];
        final boolean isWhiteTurn;
        final boolean isGameOver;
        final String gameOverReason;
        final boolean whiteKingMoved, blackKingMoved;
        final boolean whiteRookMovedA, whiteRookMovedH;
        final boolean blackRookMovedA, blackRookMovedH;
        final int enPassantTargetCol;
        final int halfMoveClock;
        final int fullMoveNumber;
        final List<Character> whiteCapturedCopy;
        final List<Character> blackCapturedCopy;

        GameState(char[][] srcBoard, boolean isWhiteTurn, boolean isGameOver, String gameOverReason,
                  boolean wk, boolean bk, boolean wra, boolean wrh, boolean bra, boolean brh,
                  int epCol, int halfMoveClock, int fullMoveNumber,
                  List<Character> wCap, List<Character> bCap) {
            for (int r = 0; r < 8; r++) {
                System.arraycopy(srcBoard[r], 0, this.boardCopy[r], 0, 8);
            }
            this.isWhiteTurn = isWhiteTurn;
            this.isGameOver = isGameOver;
            this.gameOverReason = gameOverReason;
            this.whiteKingMoved = wk;
            this.blackKingMoved = bk;
            this.whiteRookMovedA = wra;
            this.whiteRookMovedH = wrh;
            this.blackRookMovedA = bra;
            this.blackRookMovedH = brh;
            this.enPassantTargetCol = epCol;
            this.halfMoveClock = halfMoveClock;
            this.fullMoveNumber = fullMoveNumber;
            this.whiteCapturedCopy = new ArrayList<>(wCap);
            this.blackCapturedCopy = new ArrayList<>(bCap);
        }
    }

    // Default constructor (defaults to "standard" mode)
    public chessGame() {
        this("standard");
    }

    // Overloaded constructor accepting the chosen game mode
    public chessGame(String mode) {
        this.board = new char[8][8];
        setGameMode(mode);
        setupBoard();
        this.positionKeyHistory.add(buildPositionRepetitionKey());
    }

    // Creates an independent deep copy of the current game state for thread-safe background AI search
    public chessGame copy() {
        chessGame cloned = new chessGame(this.gameMode);
        for (int r = 0; r < 8; r++) {
            System.arraycopy(this.board[r], 0, cloned.board[r], 0, 8);
        }
        cloned.isWhiteTurn = this.isWhiteTurn;
        cloned.isGameOver = this.isGameOver;
        cloned.gameOverReason = this.gameOverReason;
        cloned.whiteKingMoved = this.whiteKingMoved;
        cloned.blackKingMoved = this.blackKingMoved;
        cloned.whiteRookMovedA = this.whiteRookMovedA;
        cloned.whiteRookMovedH = this.whiteRookMovedH;
        cloned.blackRookMovedA = this.blackRookMovedA;
        cloned.blackRookMovedH = this.blackRookMovedH;
        cloned.enPassantTargetCol = this.enPassantTargetCol;
        cloned.halfMoveClock = this.halfMoveClock;
        cloned.fullMoveNumber = this.fullMoveNumber;
        return cloned;
    }

    public void setGameMode(String mode) {
        if (mode != null && mode.equalsIgnoreCase("freestyle")) {
            this.gameMode = "freestyle";
        } else if (mode != null && mode.equalsIgnoreCase("pass_and_play")) {
            this.gameMode = "pass_and_play";
        } else if (mode != null && mode.equalsIgnoreCase("online_multiplayer")) {
            this.gameMode = "online_multiplayer";
        } else {
            this.gameMode = "standard";
        }
    }

    public String getGameMode() {
        return this.gameMode;
    }

    public boolean isFreestyleMode() {
        return "freestyle".equalsIgnoreCase(this.gameMode);
    }

    public boolean isPassAndPlayMode() {
        return "pass_and_play".equalsIgnoreCase(this.gameMode);
    }

    public boolean isOnlineMultiplayerMode() {
        return "online_multiplayer".equalsIgnoreCase(this.gameMode);
    }

    public boolean isOnlinePlayerWhite() {
        return onlinePlayerIsWhite;
    }

    public void setOnlinePlayerWhite(boolean isWhite) {
        this.onlinePlayerIsWhite = isWhite;
    }

    public boolean isLocalOnlinePlayerTurn() {
        return isWhiteTurn == onlinePlayerIsWhite;
    }

    /**
     * Returns who played a recorded move from the local user's perspective:
     * "YOU" / "OPP" in Bot and Lichess games, or "W" / "B" in Pass & Play / Freestyle.
     */
    public String resolveMoveActorCode(MoveAnalysisRecord rec) {
        if (rec == null) return "";
        if (isOnlineMultiplayerMode()) {
            return (rec.isWhiteMove == onlinePlayerIsWhite) ? "YOU" : "OPP";
        }
        if (!isFreestyleMode() && !isPassAndPlayMode()) {
            return rec.isWhiteMove ? "YOU" : "OPP";
        }
        return rec.isWhiteMove ? "W" : "B";
    }

    public String getOnlineRoomCode() {
        return onlineRoomCode;
    }

    public void setOnlineRoomCode(String roomCode) {
        this.onlineRoomCode = (roomCode != null) ? roomCode : "";
    }

    public String getOnlineOpponentName() {
        return (onlineOpponentName != null && !onlineOpponentName.isEmpty()) ? onlineOpponentName : "Friend";
    }

    public void setOnlineOpponentName(String opponentName) {
        this.onlineOpponentName = (opponentName != null && !opponentName.isEmpty()) ? opponentName : "Friend";
    }

    private void setupBoard() {
        String[] startingPosition = {
                "rnbqkbnr",
                "pppppppp",
                "........",
                "........",
                "........",
                "........",
                "PPPPPPPP",
                "RNBQKBNR"
        };

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                board[row][col] = startingPosition[row].charAt(col);
            }
        }
    }

    public void printBoard() {
        System.out.println("\n  a b c d e f g h   [Mode: " + gameMode.toUpperCase() + "]");
        System.out.println("  ---------------");
        for (int row = 0; row < 8; row++) {
            System.out.print((8 - row) + "|");
            for (int col = 0; col < 8; col++) {
                System.out.print(board[row][col] + " ");
            }
            System.out.println();
        }
    }

    public char getPieceAt(int row, int col) {
        return board[row][col];
    }

    public boolean isWhiteTurn() {
        return isWhiteTurn;
    }

    public void setWhiteTurn(boolean whiteTurn) {
        this.isWhiteTurn = whiteTurn;
    }

    public boolean isGameOver() {
        return isGameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.isGameOver = gameOver;
    }

    public String getGameOverReason() {
        return gameOverReason;
    }

    public int getHalfMoveClock() {
        return halfMoveClock;
    }

    public int getFullMoveNumber() {
        return fullMoveNumber;
    }

    public List<MoveAnalysisRecord> getMoveAnalysisLog() {
        return Collections.unmodifiableList(moveAnalysisLog);
    }

    /**
     * Loads a saved list of MoveAnalysisRecords into the current session (e.g., when opening a previous game for review).
     */
    public void replaceMoveAnalysisLog(List<MoveAnalysisRecord> records) {
        moveAnalysisLog.clear();
        if (records != null) {
            moveAnalysisLog.addAll(records);
        }
    }

    /**
     * Resumes live play from a historical move index (-1 = start of game, 0..N-1 = specific move).
     * Cleanly trims move history and restores the exact board snapshot without corrupting earlier moves.
     */
    public boolean resumeFromHistoricalPly(int targetPlyIndex) {
        if (moveAnalysisLog.isEmpty()) return false;
        if (targetPlyIndex < -1 || targetPlyIndex >= moveAnalysisLog.size()) return false;

        int targetCount = targetPlyIndex + 1; // 0 for start-of-game (-1), 1..N for ply index
        if (historyStack.size() >= moveAnalysisLog.size()) {
            while (moveAnalysisLog.size() > targetCount && !historyStack.isEmpty()) {
                undoMove();
            }
            return true;
        }

        // Fallback when loaded from serialized history without in-memory undo stack:
        List<MoveAnalysisRecord> kept = new ArrayList<>();
        for (int i = 0; i < targetCount; i++) {
            kept.add(moveAnalysisLog.get(i));
        }
        String targetSerialized = (targetPlyIndex == -1)
                ? moveAnalysisLog.get(0).beforeStateSerialized
                : moveAnalysisLog.get(targetPlyIndex).afterStateSerialized;
        if (!deserializeState(targetSerialized)) {
            return false;
        }
        this.moveAnalysisLog.clear();
        this.moveAnalysisLog.addAll(kept);
        return true;
    }

    /**
     * Checks whether moving the piece at (startRow, startCol) to (endRow, endCol) is a legal pawn promotion move.
     */
    public boolean isPawnPromotionMove(int startRow, int startCol, int endRow, int endCol) {
        if (isFreestyleMode()) return false;
        if (startRow < 0 || startRow > 7 || startCol < 0 || startCol > 7 ||
                endRow < 0 || endRow > 7 || endCol < 0 || endCol > 7) {
            return false;
        }
        char piece = board[startRow][startCol];
        if (!((piece == 'P' && endRow == 0) || (piece == 'p' && endRow == 7))) {
            return false;
        }
        if (!isValidMove(startRow, startCol, endRow, endCol)) {
            return false;
        }
        // Verify move does not leave own King in check
        char captured = board[endRow][endCol];
        board[endRow][endCol] = piece;
        board[startRow][startCol] = '.';
        boolean illegalCheck = isKingInCheck(Character.isUpperCase(piece));
        board[startRow][startCol] = piece;
        board[endRow][endCol] = captured;
        return !illegalCheck;
    }

    /**
     * Evaluates a single MoveAnalysisRecord using tactical search to detect:
     * - Engine best move (`bestMoveUci`)
     * - Whether the move is a material sacrifice (`isSacrifice`) -> Brilliant (!!)
     * - Whether it's the only good move in a critical position (`isCriticalOnlyMove`) -> Great Move (!)
     * - Full 8-tier Chess.com classification (`!!`, `!`, `★`, `👍`, `✓`, `?!`, `?`, `??`)
     */
    public static void analyzeSingleRecordFast(MoveAnalysisRecord rec) {
        chessGame snapshot = new chessGame("standard");
        if (!snapshot.deserializeState(rec.beforeStateSerialized)) {
            rec.applyChessComClassification(rec.evalBefore, rec.evalAfter, 0, rec.playedMoveUci, false, false);
            return;
        }

        List<String> legalMoves = snapshot.getAllLegalMoves(rec.isWhiteMove);
        if (legalMoves.isEmpty()) {
            rec.applyChessComClassification(rec.evalBefore, rec.evalAfter, 0, rec.playedMoveUci, false, false);
            return;
        }

        String bestMove = (rec.bestMoveUci != null && !rec.bestMoveUci.isEmpty()) ? rec.bestMoveUci : legalMoves.get(0);
        int bestEvalWhite = rec.isWhiteMove ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int secondBestEvalWhite = rec.isWhiteMove ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (String mv : legalMoves) {
            int evalW = snapshot.simulateMoveAndSearch(mv, 1, Integer.MIN_VALUE, Integer.MAX_VALUE, !rec.isWhiteMove);
            if (rec.isWhiteMove) {
                if (evalW > bestEvalWhite) {
                    secondBestEvalWhite = bestEvalWhite;
                    bestEvalWhite = evalW;
                    if (!rec.stockfishAnalyzed) bestMove = mv;
                } else if (evalW > secondBestEvalWhite) {
                    secondBestEvalWhite = evalW;
                }
            } else {
                if (evalW < bestEvalWhite) {
                    secondBestEvalWhite = bestEvalWhite;
                    bestEvalWhite = evalW;
                    if (!rec.stockfishAnalyzed) bestMove = mv;
                } else if (evalW < secondBestEvalWhite) {
                    secondBestEvalWhite = evalW;
                }
            }
        }

        if (bestEvalWhite == Integer.MIN_VALUE || bestEvalWhite == Integer.MAX_VALUE) {
            bestEvalWhite = rec.evalBefore;
        }
        int secondGap = 0;
        if (secondBestEvalWhite != Integer.MIN_VALUE && secondBestEvalWhite != Integer.MAX_VALUE) {
            secondGap = Math.abs(bestEvalWhite - secondBestEvalWhite);
        }

        // Check if the moved piece is left en prise (a real material sacrifice)
        boolean isSacrifice = detectMaterialSacrifice(rec);

        boolean isCriticalOnlyMove = (secondGap >= 115 && legalMoves.size() >= 3);
        int effectiveBestEval = rec.stockfishAnalyzed ? rec.evalBefore : bestEvalWhite;

        rec.applyChessComClassification(
                effectiveBestEval,
                rec.evalAfter,
                rec.mateAfter,
                bestMove,
                isSacrifice,
                isCriticalOnlyMove
        );
    }

    public static List<MoveAnalysisRecord> computeAnalysisForRecords(List<MoveAnalysisRecord> records) {
        for (MoveAnalysisRecord rec : records) {
            if (!rec.stockfishAnalyzed) {
                analyzeSingleRecordFast(rec);
            }
        }
        return records;
    }

    /**
     * A move is a material sacrifice when the moved piece (minor piece or better) lands on a square
     * where the opponent can win at least 2 points of material by capturing it.
     */
    public static boolean detectMaterialSacrifice(MoveAnalysisRecord rec) {
        if (rec == null || rec.playedMoveUci == null || rec.playedMoveUci.length() < 4) return false;
        chessGame after = new chessGame("standard");
        if (!after.deserializeState(rec.afterStateSerialized)) return false;
        int toCol = rec.playedMoveUci.charAt(2) - 'a';
        int toRow = 8 - Character.getNumericValue(rec.playedMoveUci.charAt(3));
        if (toRow < 0 || toRow > 7 || toCol < 0 || toCol > 7) return false;
        char landed = after.board[toRow][toCol];
        if (landed == '.') return false;

        int movedVal = after.getStandardPointValue(landed);
        int capVal = after.getStandardPointValue(rec.capturedPiece);
        if (movedVal < 3) return false;

        boolean moverWhite = rec.isWhiteMove;
        boolean defended = after.isSquareAttacked(toRow, toCol, moverWhite);
        int lowestAttacker = after.lowestAttackerValue(toRow, toCol, !moverWhite, defended);
        if (lowestAttacker < 0) return false; // Piece is not actually capturable

        int netLoss = defended ? (movedVal - capVal - lowestAttacker) : (movedVal - capVal);
        return netLoss >= 2;
    }

    /** Lowest standard point value of a piece of the given colour attacking (row, col); -1 if none. */
    private int lowestAttackerValue(int row, int col, boolean byWhite, boolean targetDefended) {
        int lowest = Integer.MAX_VALUE;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char piece = board[r][c];
                if (piece == '.' || Character.isUpperCase(piece) != byWhite) continue;
                char type = Character.toLowerCase(piece);
                int rowDiff = Math.abs(row - r);
                int colDiff = Math.abs(col - c);
                boolean attacks = false;
                if (type == 'p') {
                    attacks = (row == r + (byWhite ? -1 : 1)) && colDiff == 1;
                } else if (type == 'n') {
                    attacks = (rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2);
                } else if (type == 'k') {
                    // A king can only capture an undefended piece
                    attacks = !targetDefended && rowDiff <= 1 && colDiff <= 1 && (rowDiff + colDiff) > 0;
                } else {
                    boolean straight = (r == row || c == col) && !(r == row && c == col);
                    boolean diagonal = rowDiff == colDiff && rowDiff > 0;
                    if ((type == 'r' || type == 'q') && straight && isStraightPathClear(r, c, row, col)) {
                        attacks = true;
                    }
                    if ((type == 'b' || type == 'q') && diagonal && isDiagonalPathClear(r, c, row, col)) {
                        attacks = true;
                    }
                }
                if (attacks) {
                    int val = (type == 'k') ? 50 : getStandardPointValue(piece);
                    lowest = Math.min(lowest, val);
                }
            }
        }
        return lowest == Integer.MAX_VALUE ? -1 : lowest;
    }

    /** Result of the built-in fallback search used when Stockfish is unavailable. */
    public static final class QuickEval {
        public final int cpWhite;
        public final String bestMoveUci;

        QuickEval(int cpWhite, String bestMoveUci) {
            this.cpWhite = cpWhite;
            this.bestMoveUci = bestMoveUci;
        }
    }

    /**
     * Fallback evaluation (White's perspective, centipawns) plus best move for a serialized position,
     * using the built-in alpha-beta search. Safe to call from a background thread.
     */
    public static QuickEval quickEvaluatePosition(String serializedState, int depth) {
        chessGame g = new chessGame("standard");
        if (!g.deserializeState(serializedState)) return new QuickEval(0, "");
        g.setGameMode("standard");
        boolean white = g.isWhiteTurn;
        List<String> legal = g.getAllLegalMoves(white);
        if (legal.isEmpty()) {
            if (g.isKingInCheck(white)) {
                return new QuickEval(white ? -MATE_CP_BASE : MATE_CP_BASE, "");
            }
            return new QuickEval(0, "");
        }
        String best = legal.get(0);
        int bestVal = white ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int searchDepth = Math.max(1, depth);
        for (String mv : legal) {
            int v = g.simulateMoveAndSearch(mv, searchDepth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, !white);
            if (white ? v > bestVal : v < bestVal) {
                bestVal = v;
                best = mv;
            }
        }
        if (Math.abs(bestVal) >= 90000) {
            bestVal = (bestVal > 0) ? (MATE_CP_BASE - 100) : -(MATE_CP_BASE - 100);
        }
        return new QuickEval(bestVal, best);
    }

    /** Lichess / Chess.com style win probability (0..100) for the side whose centipawn score is given. */
    private static double winPercent(int cp) {
        int clamped = Math.max(-1500, Math.min(1500, cp));
        return 50.0 + 50.0 * (2.0 / (1.0 + Math.exp(-0.00368208 * clamped)) - 1.0);
    }

    /**
     * Computes Chess.com-style Accuracy % (0..100) for either White or Black.
     * Engine-analyzed moves use the win-percentage-loss formula; unanalyzed moves fall back to their badge.
     */
    public static int computePlayerAccuracy(List<MoveAnalysisRecord> records, boolean forWhite) {
        if (records == null || records.isEmpty()) return 100;
        double totalScore = 0.0;
        int count = 0;
        for (MoveAnalysisRecord rec : records) {
            if (rec.isWhiteMove != forWhite) continue;
            count++;
            if (rec.stockfishAnalyzed) {
                int sign = rec.isWhiteMove ? 1 : -1;
                double wpBefore = winPercent(sign * rec.evalBefore);
                double wpAfter = winPercent(sign * rec.evalAfter);
                double loss = Math.max(0.0, wpBefore - wpAfter);
                double moveAcc = 103.1668 * Math.exp(-0.04354 * loss) - 3.1669;
                totalScore += Math.max(0.0, Math.min(100.0, moveAcc));
                continue;
            }
            switch (rec.badgeSymbol) {
                case "!!":
                case "!":
                case "★":
                    totalScore += 100.0;
                    break;
                case "👍":
                    totalScore += 93.0;
                    break;
                case "✓":
                    totalScore += 84.0;
                    break;
                case "?!":
                    totalScore += 64.0;
                    break;
                case "?":
                    totalScore += 38.0;
                    break;
                case "??":
                default:
                    totalScore += 12.0;
                    break;
            }
        }
        if (count == 0) return 100;
        return (int) Math.round(totalScore / count);
    }

    public String serializeAnalysisLog() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < moveAnalysisLog.size(); i++) {
            MoveAnalysisRecord r = moveAnalysisLog.get(i);
            if (i > 0) sb.append("@@");
            sb.append(r.plyNumber).append("^")
              .append(r.isWhiteMove ? "1" : "0").append("^")
              .append(r.playedMoveUci).append("^")
              .append(r.sanNotation).append("^")
              .append(r.movingPiece).append("^")
              .append(r.capturedPiece).append("^")
              .append(r.fenBefore).append("^")
              .append(r.fenAfter).append("^")
              .append(r.beforeStateSerialized).append("^")
              .append(r.afterStateSerialized).append("^")
              .append(r.evalBefore).append("^")
              .append(r.evalAfter).append("^")
              .append(r.mateAfter).append("^")
              .append(r.bestMoveUci != null && !r.bestMoveUci.isEmpty() ? r.bestMoveUci : r.playedMoveUci).append("^")
              .append(r.badgeSymbol).append("^")
              .append(r.classification).append("^")
              .append(r.badgeColorHex);
        }
        return sb.toString();
    }

    public static List<MoveAnalysisRecord> deserializeAnalysisLog(String raw) {
        List<MoveAnalysisRecord> list = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return list;
        String[] items = raw.split("@@");
        for (String item : items) {
            String[] f = item.split("\\^");
            if (f.length >= 17) {
                try {
                    MoveAnalysisRecord rec = new MoveAnalysisRecord(
                            Integer.parseInt(f[0]),
                            "1".equals(f[1]),
                            f[2],
                            f[3],
                            f[4].charAt(0),
                            f[5].charAt(0),
                            f[6],
                            f[7],
                            f[8],
                            f[9],
                            Integer.parseInt(f[10]),
                            Integer.parseInt(f[11])
                    );
                    rec.mateAfter = Integer.parseInt(f[12]);
                    rec.bestMoveUci = f[13];
                    rec.badgeSymbol = f[14];
                    rec.classification = f[15];
                    rec.badgeColorHex = f[16];
                    list.add(rec);
                } catch (Exception ignored) {
                }
            } else if (f.length >= 9) {
                try {
                    MoveAnalysisRecord rec = new MoveAnalysisRecord(
                            Integer.parseInt(f[0]),
                            "1".equals(f[1]),
                            f[2],
                            f[2],
                            f[3].charAt(0),
                            f[4].charAt(0),
                            "",
                            "",
                            f[5],
                            f[6],
                            Integer.parseInt(f[7]),
                            Integer.parseInt(f[8])
                    );
                    analyzeSingleRecordFast(rec);
                    list.add(rec);
                } catch (Exception ignored) {
                }
            }
        }
        return list;
    }

    /**
     * Serializes the entire chessGame state into a compact string for Save Game & Auto-Save.
     */
    public String serializeState() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                sb.append(board[r][c]);
            }
        }
        sb.append("|").append(gameMode);
        sb.append("|").append(isWhiteTurn ? "1" : "0");
        sb.append("|").append(isGameOver ? "1" : "0");
        sb.append("|").append(whiteKingMoved ? "1" : "0")
          .append(blackKingMoved ? "1" : "0")
          .append(whiteRookMovedA ? "1" : "0")
          .append(whiteRookMovedH ? "1" : "0")
          .append(blackRookMovedA ? "1" : "0")
          .append(blackRookMovedH ? "1" : "0");
        sb.append("|").append(enPassantTargetCol);
        return sb.toString();
    }

    /**
     * Restores the chessGame state from a serialized save string.
     */
    public boolean deserializeState(String serialized) {
        if (serialized == null || serialized.isEmpty()) return false;
        try {
            String[] parts = serialized.split("\\|");
            if (parts.length < 6 || parts[0].length() != 64) return false;

            String boardChars = parts[0];
            for (int r = 0; r < 8; r++) {
                for (int c = 0; c < 8; c++) {
                    board[r][c] = boardChars.charAt(r * 8 + c);
                }
            }
            setGameMode(parts[1]);
            this.isWhiteTurn = "1".equals(parts[2]);
            this.isGameOver = "1".equals(parts[3]);

            String flags = parts[4];
            if (flags.length() >= 6) {
                this.whiteKingMoved = flags.charAt(0) == '1';
                this.blackKingMoved = flags.charAt(1) == '1';
                this.whiteRookMovedA = flags.charAt(2) == '1';
                this.whiteRookMovedH = flags.charAt(3) == '1';
                this.blackRookMovedA = flags.charAt(4) == '1';
                this.blackRookMovedH = flags.charAt(5) == '1';
            }
            this.enPassantTargetCol = Integer.parseInt(parts[5]);
            this.halfMoveClock = 0;
            this.fullMoveNumber = 1;
            this.gameOverReason = "";
            this.historyStack.clear();
            this.positionKeyHistory.clear();
            this.positionKeyHistory.add(buildPositionRepetitionKey());
            this.moveAnalysisLog.clear();
            this.whiteCaptured.clear();
            this.blackCaptured.clear();
            this.lastMoveWasCapture = false;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean didLastMoveCapture() {
        return lastMoveWasCapture;
    }

    public boolean canUndo() {
        return !historyStack.isEmpty();
    }

    // Undo a single half-move (ply) by popping the previous GameState from historyStack
    public boolean undoMove() {
        if (historyStack.isEmpty()) {
            return false;
        }
        GameState prev = historyStack.pop();
        for (int r = 0; r < 8; r++) {
            System.arraycopy(prev.boardCopy[r], 0, this.board[r], 0, 8);
        }
        this.isWhiteTurn = prev.isWhiteTurn;
        this.isGameOver = prev.isGameOver;
        this.gameOverReason = prev.gameOverReason;
        this.whiteKingMoved = prev.whiteKingMoved;
        this.blackKingMoved = prev.blackKingMoved;
        this.whiteRookMovedA = prev.whiteRookMovedA;
        this.whiteRookMovedH = prev.whiteRookMovedH;
        this.blackRookMovedA = prev.blackRookMovedA;
        this.blackRookMovedH = prev.blackRookMovedH;
        this.enPassantTargetCol = prev.enPassantTargetCol;
        this.halfMoveClock = prev.halfMoveClock;
        this.fullMoveNumber = prev.fullMoveNumber;

        if (!this.positionKeyHistory.isEmpty()) {
            this.positionKeyHistory.remove(this.positionKeyHistory.size() - 1);
        }
        if (!this.moveAnalysisLog.isEmpty()) {
            this.moveAnalysisLog.remove(this.moveAnalysisLog.size() - 1);
        }

        this.whiteCaptured.clear();
        this.whiteCaptured.addAll(prev.whiteCapturedCopy);
        this.blackCaptured.clear();
        this.blackCaptured.addAll(prev.blackCapturedCopy);
        this.lastMoveWasCapture = false;
        return true;
    }

    // If playing vs AI, undoes both the AI's reply and the player's move so it returns to the player's turn
    public boolean undoLastTurn(boolean vsAI) {
        if (historyStack.isEmpty()) {
            return false;
        }
        if (vsAI && !isFreestyleMode() && !isPassAndPlayMode()) {
            // If it is currently White's turn and at least 2 moves exist, pop AI move + White move
            if (isWhiteTurn && historyStack.size() >= 2) {
                undoMove();
                return undoMove();
            }
        }
        return undoMove();
    }

    public List<Character> getWhiteCaptured() {
        return Collections.unmodifiableList(whiteCaptured);
    }

    public List<Character> getBlackCaptured() {
        return Collections.unmodifiableList(blackCaptured);
    }

    // Standard material values: P=1, N=3, B=3, R=5, Q=9
    // Returns net score difference (e.g. +3 means White is ahead by 3 points, -2 means Black is ahead by 2)
    public int getMaterialAdvantage() {
        int whiteMaterial = 0;
        int blackMaterial = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char p = board[r][c];
                if (p == '.') continue;
                int pts = getStandardPointValue(p);
                if (Character.isUpperCase(p)) {
                    whiteMaterial += pts;
                } else {
                    blackMaterial += pts;
                }
            }
        }
        return whiteMaterial - blackMaterial;
    }

    private int getStandardPointValue(char piece) {
        switch (Character.toLowerCase(piece)) {
            case 'p': return 1;
            case 'n': return 3;
            case 'b': return 3;
            case 'r': return 5;
            case 'q': return 9;
            default:  return 0;
        }
    }

    // =========================================================================
    // MAKE MOVE (Supports both Android Touch Coordinates & Algebraic Strings)
    // =========================================================================

    // 1. String overload (for Console, UCI & Swing GUI e.g. "e2e4" or "e7e8q")
    public boolean makeMove(String move) {
        if (move == null || (move.length() != 4 && move.length() != 5)) {
            System.out.println("Invalid input! Format: e2e4 or e7e8q");
            return false;
        }

        int startcol = move.charAt(0) - 'a';
        int startrow = 8 - Character.getNumericValue(move.charAt(1));
        int endcol = move.charAt(2) - 'a';
        int endRow = 8 - Character.getNumericValue(move.charAt(3));
        char promoChar = (move.length() == 5) ? move.charAt(4) : 'q';

        return makeMove(startrow, startcol, endRow, endcol, promoChar);
    }

    // 2. Direct Coordinate overload for Android Touch Events: makeMove(startRow, startCol, endRow, endCol)
    public boolean makeMove(int startrow, int startcol, int endRow, int endcol) {
        return makeMove(startrow, startcol, endRow, endcol, 'q');
    }

    // 3. Core Coordinate-based makeMove with optional promotion piece
    public boolean makeMove(int startrow, int startcol, int endRow, int endcol, char promotionPiece) {
        // Boundary check (0 to 7)
        if (startrow < 0 || startrow > 7 || startcol < 0 || startcol > 7 ||
                endRow < 0 || endRow > 7 || endcol < 0 || endcol > 7) {
            System.out.println("Invalid coordinates! Board ke andar chalo (a-h aur 1-8).");
            return false;
        }

        char piece = board[startrow][startcol];
        if (piece == '.') {
            System.out.println("Starting square empty hai!");
            return false;
        }

        // In Standard Mode, enforce alternating White/Black turn ownership
        if (!isFreestyleMode()) {
            if (isWhiteTurn && !Character.isUpperCase(piece)) {
                System.out.println("Invalid turn: Abhi White (Capital letters) ki baari hai!");
                return false;
            }
            if (!isWhiteTurn && !Character.isLowerCase(piece)) {
                System.out.println("Invalid turn: Abhi Black (Small letters) ki baari hai!");
                return false;
            }
        }

        // Mode-aware move validation (dispatches to Standard or Freestyle rules)
        if (!isValidMove(startrow, startcol, endRow, endcol)) {
            System.out.println("-- Make a valid move! Try again! --");
            return false;
        }

        char pieceType = Character.toLowerCase(piece);
        char capturedPiece = board[endRow][endcol];

        // Special moves only apply in Standard Mode
        boolean isEnPassantMove = !isFreestyleMode() && (pieceType == 'p' && startcol != endcol && capturedPiece == '.');
        boolean isCastlingMove = !isFreestyleMode() && (pieceType == 'k' && Math.abs(endcol - startcol) == 2);

        // Take a snapshot of the current board state BEFORE modifying the board
        String beforeStateStr = serializeState();
        String fenBeforeStr = toFEN();
        int evalBeforeMove = evaluateBoard();
        boolean wasWhiteTurn = isWhiteTurn;

        GameState preMoveSnapshot = new GameState(
                board, isWhiteTurn, isGameOver, gameOverReason,
                whiteKingMoved, blackKingMoved,
                whiteRookMovedA, whiteRookMovedH,
                blackRookMovedA, blackRookMovedH,
                enPassantTargetCol, halfMoveClock, fullMoveNumber,
                whiteCaptured, blackCaptured
        );

        // --- APPLY / SIMULATE MOVE ON BOARD ---
        board[endRow][endcol] = piece;
        board[startrow][startcol] = '.';

        char enPassantCapturedPawn = '.';
        if (isEnPassantMove) {
            enPassantCapturedPawn = board[startrow][endcol];
            board[startrow][endcol] = '.';
        }

        // King Safety Check (Bypassed in Freestyle Mode!)
        if (!isFreestyleMode() && isKingInCheck(isWhiteTurn)) {
            board[startrow][startcol] = piece;
            board[endRow][endcol] = capturedPiece;
            if (isEnPassantMove) {
                board[startrow][endcol] = enPassantCapturedPawn;
            }
            System.out.println("Illegal move: Apna Raja Check (khatre) mein nahi chod sakte!");
            return false;
        }

        // Move is 100% legal! Push snapshot onto Undo history stack
        historyStack.push(preMoveSnapshot);

        // Record captured piece (normal capture or En Passant capture)
        char actualCaptured = isEnPassantMove ? enPassantCapturedPawn : capturedPiece;
        if (actualCaptured != '.') {
            lastMoveWasCapture = true;
            if (Character.isUpperCase(actualCaptured)) {
                whiteCaptured.add(actualCaptured);
            } else {
                blackCaptured.add(actualCaptured);
            }
        } else {
            lastMoveWasCapture = false;
        }

        // --- 1. EXECUTE CASTLING ROOK MOVEMENT (Standard Mode) ---
        if (isCastlingMove) {
            if (endcol == 6) {
                board[startrow][5] = board[startrow][7];
                board[startrow][7] = '.';
                System.out.println("Castling: Kingside (O-O)!");
            } else if (endcol == 2) {
                board[startrow][3] = board[startrow][0];
                board[startrow][0] = '.';
                System.out.println("Castling: Queenside (O-O-O)!");
            }
        }

        if (isEnPassantMove) {
            System.out.println("En Passant capture!");
        }

        // --- 2. PAWN PROMOTION ---
        boolean isPromotion = ((piece == 'P' && endRow == 0) || (piece == 'p' && endRow == 7));
        if (isPromotion) {
            char requested = Character.toLowerCase(promotionPiece);
            if (requested != 'q' && requested != 'r' && requested != 'b' && requested != 'n') {
                requested = 'q';
            }
            boolean isWhitePiece = Character.isUpperCase(piece);
            char promotedPiece = isWhitePiece ? Character.toUpperCase(requested) : requested;
            board[endRow][endcol] = promotedPiece;
            System.out.println("Pawn Promoted to '" + promotedPiece + "'!");
        }

        // --- UPDATE STATE FLAGS, 50-MOVE CLOCK & FULL-MOVE NUMBER ---
        updateCastlingFlags(piece, startrow, startcol, endRow, endcol);
        if (pieceType == 'p' && Math.abs(endRow - startrow) == 2) {
            enPassantTargetCol = startcol;
        } else {
            enPassantTargetCol = -1;
        }

        if (pieceType == 'p' || actualCaptured != '.') {
            halfMoveClock = 0;
        } else {
            halfMoveClock++;
        }
        if (!wasWhiteTurn) {
            fullMoveNumber++;
        }

        // Switch turn
        isWhiteTurn = !isWhiteTurn;

        // Record position key for Threefold Repetition rule
        String currentPosKey = buildPositionRepetitionKey();
        positionKeyHistory.add(currentPosKey);

        // --- OFFICIAL FIDE GAME OVER / CHECK / DRAW RULES (Bypassed in Freestyle Mode) ---
        boolean givesCheck = false;
        boolean givesCheckmate = false;
        if (!isFreestyleMode()) {
            boolean inCheck = isKingInCheck(isWhiteTurn);
            givesCheck = inCheck;
            List<String> legalMoves = getAllLegalMoves(isWhiteTurn);

            if (legalMoves.isEmpty()) {
                printBoard();
                if (inCheck) {
                    givesCheckmate = true;
                    gameOverReason = "Checkmate";
                    String winner = isWhiteTurn ? "Black" : "White";
                    System.out.println("CHECKMATE! " + winner + " wins the game!");
                } else {
                    gameOverReason = "Stalemate";
                    System.out.println("STALEMATE! Game Draw!");
                }
                isGameOver = true;
            } else if (isInsufficientMaterial()) {
                gameOverReason = "Draw by Insufficient Material";
                isGameOver = true;
            } else if (countPositionRepetitions(currentPosKey) >= 3) {
                gameOverReason = "Draw by Threefold Repetition";
                isGameOver = true;
            } else if (halfMoveClock >= 100) {
                gameOverReason = "Draw by 50-Move Rule";
                isGameOver = true;
            } else if (inCheck) {
                String playerInCheck = isWhiteTurn ? "White" : "Black";
                System.out.println("WARNING: CHECK! " + playerInCheck + " ka Raja khatre mein hai!");
            }
        }

        // Record MoveAnalysisRecord with SAN Notation, FEN, & Chess.com Classification
        String uciPlayed = "" + (char) ('a' + startcol) + (8 - startrow)
                + (char) ('a' + endcol) + (8 - endRow)
                + (isPromotion ? Character.toLowerCase(promotionPiece) : "");
        String sanStr = buildSanNotation(
                startrow, startcol, endRow, endcol,
                piece, actualCaptured, isCastlingMove, isPromotion,
                promotionPiece, givesCheck, givesCheckmate,
                computeSanDisambiguation(beforeStateStr, piece, startrow, startcol, endRow, endcol)
        );
        String afterStateStr = serializeState();
        String fenAfterStr = toFEN();
        int evalAfterMove = evaluateBoard();
        MoveAnalysisRecord record = new MoveAnalysisRecord(
                moveAnalysisLog.size() + 1,
                wasWhiteTurn,
                uciPlayed,
                sanStr,
                piece,
                actualCaptured,
                fenBeforeStr,
                fenAfterStr,
                beforeStateStr,
                afterStateStr,
                evalBeforeMove,
                evalAfterMove
        );
        if (givesCheckmate) {
            // Position after the move is checkmate: show "1-0" / "0-1" on the evaluation bar
            record.mateAfter = 0;
            record.evalAfter = wasWhiteTurn ? MATE_CP_BASE : -MATE_CP_BASE;
            record.badgeSymbol = "★";
            record.classification = "Best Move";
            record.badgeColorHex = "#81B64C";
        } else {
            // Instant O(1) provisional badge during live play (no blocking minimax on UI thread!)
            int movedVal = getStandardPointValue(piece);
            int capVal = getStandardPointValue(actualCaptured);
            boolean attacked = isSquareAttacked(endRow, endcol, !wasWhiteTurn);
            boolean defended = isSquareAttacked(endRow, endcol, wasWhiteTurn);
            int deltaForMover = wasWhiteTurn ? (evalAfterMove - evalBeforeMove) : (evalBeforeMove - evalAfterMove);
            if (attacked && !defended && movedVal > capVal + 2) {
                record.badgeSymbol = "??";
                record.classification = "Blunder";
                record.badgeColorHex = "#CA3431";
            } else if (attacked && !defended && movedVal > capVal) {
                record.badgeSymbol = "?";
                record.classification = "Mistake";
                record.badgeColorHex = "#E58F2A";
            } else if (deltaForMover >= 20 || capVal > 0 || givesCheck) {
                record.badgeSymbol = "★";
                record.classification = "Best Move";
                record.badgeColorHex = "#81B64C";
            } else if (deltaForMover >= 0) {
                record.badgeSymbol = "👍";
                record.classification = "Excellent";
                record.badgeColorHex = "#96BC4B";
            } else {
                record.badgeSymbol = "✓";
                record.classification = "Good";
                record.badgeColorHex = "#95AF8A";
            }
        }
        moveAnalysisLog.add(record);

        return true;
    }

    /**
     * SAN disambiguation: when two identical pieces can reach the same square, add the origin file
     * (Nbd2), rank (R1e1), or both (Qh4e1).
     */
    private String computeSanDisambiguation(String beforeState, char piece,
                                            int startRow, int startCol, int endRow, int endCol) {
        char type = Character.toLowerCase(piece);
        if (type == 'p' || type == 'k' || isFreestyleMode()) return "";
        chessGame before = new chessGame("standard");
        if (!before.deserializeState(beforeState)) return "";
        before.setGameMode("standard");
        String target = "" + (char) ('a' + endCol) + (8 - endRow);
        boolean ambiguous = false, sameFile = false, sameRank = false;
        for (String mv : before.getAllLegalMoves(Character.isUpperCase(piece))) {
            if (mv.length() < 4 || !mv.substring(2, 4).equals(target)) continue;
            int fc = mv.charAt(0) - 'a';
            int fr = 8 - Character.getNumericValue(mv.charAt(1));
            if (fr == startRow && fc == startCol) continue;
            if (before.board[fr][fc] != piece) continue;
            ambiguous = true;
            if (fc == startCol) sameFile = true;
            if (fr == startRow) sameRank = true;
        }
        if (!ambiguous) return "";
        String file = String.valueOf((char) ('a' + startCol));
        String rank = String.valueOf(8 - startRow);
        if (!sameFile) return file;
        if (!sameRank) return rank;
        return file + rank;
    }

    private String buildSanNotation(int startRow, int startCol, int endRow, int endCol,
                                    char piece, char captured, boolean isCastling,
                                    boolean isPromotion, char promoChar,
                                    boolean givesCheck, boolean givesCheckmate,
                                    String disambiguation) {
        if (isCastling) {
            String castle = (endCol == 6) ? "O-O" : "O-O-O";
            return castle + (givesCheckmate ? "#" : (givesCheck ? "+" : ""));
        }
        StringBuilder san = new StringBuilder();
        char pType = Character.toLowerCase(piece);
        char fromFile = (char) ('a' + startCol);
        char toFile = (char) ('a' + endCol);
        int toRank = 8 - endRow;

        if (pType == 'p') {
            if (captured != '.') {
                san.append(fromFile).append('x');
            }
            san.append(toFile).append(toRank);
            if (isPromotion) {
                san.append('=').append(Character.toUpperCase(promoChar));
            }
        } else {
            san.append(Character.toUpperCase(pType));
            if (disambiguation != null) {
                san.append(disambiguation);
            }
            if (captured != '.') {
                san.append('x');
            }
            san.append(toFile).append(toRank);
        }
        if (givesCheckmate) {
            san.append('#');
        } else if (givesCheck) {
            san.append('+');
        }
        return san.toString();
    }

    public MoveAnalysisRecord getLastMoveRecord() {
        if (moveAnalysisLog.isEmpty()) return null;
        return moveAnalysisLog.get(moveAnalysisLog.size() - 1);
    }

    /**
     * FIDE Article 5.2.2 Dead Position / Insufficient Material Check:
     * Detects K vs K, K+N vs K, K+B vs K, and K+B vs K+B (same square color bishops).
     */
    public boolean isInsufficientMaterial() {
        int whiteKnights = 0, blackKnights = 0;
        int whiteLightBishops = 0, whiteDarkBishops = 0;
        int blackLightBishops = 0, blackDarkBishops = 0;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char p = board[r][c];
                if (p == '.' || p == 'K' || p == 'k') continue;
                char low = Character.toLowerCase(p);
                // Any Pawn, Rook, or Queen on the board is sufficient mating material
                if (low == 'p' || low == 'r' || low == 'q') {
                    return false;
                }
                boolean isWhite = Character.isUpperCase(p);
                boolean isLightSquare = ((r + c) % 2 == 0);
                if (low == 'n') {
                    if (isWhite) whiteKnights++;
                    else blackKnights++;
                } else if (low == 'b') {
                    if (isWhite) {
                        if (isLightSquare) whiteLightBishops++;
                        else whiteDarkBishops++;
                    } else {
                        if (isLightSquare) blackLightBishops++;
                        else blackDarkBishops++;
                    }
                }
            }
        }

        int totalKnights = whiteKnights + blackKnights;
        int totalLightBishops = whiteLightBishops + blackLightBishops;
        int totalDarkBishops = whiteDarkBishops + blackDarkBishops;
        int totalMinor = totalKnights + totalLightBishops + totalDarkBishops;

        // 1. King vs King
        if (totalMinor == 0) return true;
        // 2. King + Single Minor Piece (Knight or Bishop) vs King
        if (totalMinor == 1) return true;
        // 3. Only Bishops remaining, all on the same square color
        if (totalKnights == 0 && (totalLightBishops == 0 || totalDarkBishops == 0)) {
            return true;
        }
        return false;
    }

    private String buildPositionRepetitionKey() {
        StringBuilder sb = new StringBuilder(76);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                sb.append(board[r][c]);
            }
        }
        sb.append(isWhiteTurn ? 'w' : 'b');
        sb.append(whiteKingMoved ? '1' : '0')
          .append(blackKingMoved ? '1' : '0')
          .append(whiteRookMovedA ? '1' : '0')
          .append(whiteRookMovedH ? '1' : '0')
          .append(blackRookMovedA ? '1' : '0')
          .append(blackRookMovedH ? '1' : '0')
          .append(enPassantTargetCol);
        return sb.toString();
    }

    private int countPositionRepetitions(String key) {
        int count = 0;
        for (String past : positionKeyHistory) {
            if (past.equals(key)) {
                count++;
            }
        }
        return count;
    }

    private void updateCastlingFlags(char piece, int startrow, int startcol, int endRow, int endcol) {
        if (piece == 'K') {
            whiteKingMoved = true;
        } else if (piece == 'k') {
            blackKingMoved = true;
        }

        if ((startrow == 7 && startcol == 0) || (endRow == 7 && endcol == 0)) {
            whiteRookMovedA = true;
        }
        if ((startrow == 7 && startcol == 7) || (endRow == 7 && endcol == 7)) {
            whiteRookMovedH = true;
        }
        if ((startrow == 0 && startcol == 0) || (endRow == 0 && endcol == 0)) {
            blackRookMovedA = true;
        }
        if ((startrow == 0 && startcol == 7) || (endRow == 0 && endcol == 7)) {
            blackRookMovedH = true;
        }
    }

    // =========================================================================
    // KING SAFETY: isSquareAttacked & isKingInCheck
    // =========================================================================
    public boolean isSquareAttacked(int row, int col, boolean byWhite) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char piece = board[r][c];
                if (piece == '.' || Character.isUpperCase(piece) != byWhite) {
                    continue;
                }

                char pieceType = Character.toLowerCase(piece);
                int rowDiff = Math.abs(row - r);
                int colDiff = Math.abs(col - c);

                if (pieceType == 'p') {
                    int direction = byWhite ? -1 : 1;
                    if (row == r + direction && colDiff == 1) {
                        return true;
                    }
                } else if (pieceType == 'k') {
                    if (rowDiff <= 1 && colDiff <= 1 && !(row == r && col == c)) {
                        return true;
                    }
                } else if (pieceType == 'n') {
                    if ((rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2)) {
                        return true;
                    }
                } else if (pieceType == 'r' || pieceType == 'q') {
                    if ((r == row || c == col) && !(r == row && c == col)) {
                        if (isStraightPathClear(r, c, row, col)) {
                            return true;
                        }
                    }
                    if (pieceType == 'q' && rowDiff == colDiff && rowDiff > 0) {
                        if (isDiagonalPathClear(r, c, row, col)) {
                            return true;
                        }
                    }
                } else if (pieceType == 'b') {
                    if (rowDiff == colDiff && rowDiff > 0) {
                        if (isDiagonalPathClear(r, c, row, col)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean isKingInCheck(boolean isWhite) {
        if (isFreestyleMode()) {
            return false; // No check rules in Freestyle mode
        }

        char targetKing = isWhite ? 'K' : 'k';
        int kingRow = -1;
        int kingCol = -1;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board[r][c] == targetKing) {
                    kingRow = r;
                    kingCol = c;
                    break;
                }
            }
        }

        if (kingRow == -1) {
            return false;
        }

        return isSquareAttacked(kingRow, kingCol, !isWhite);
    }

    // Generate all legal moves for a player
    public List<String> getAllLegalMoves(boolean isWhite) {
        List<String> legalMoves = new ArrayList<>();

        for (int startrow = 0; startrow < 8; startrow++) {
            for (int startcol = 0; startcol < 8; startcol++) {
                char piece = board[startrow][startcol];
                if (piece == '.') {
                    continue;
                }
                // In Standard mode, only generate moves for the active color;
                // in Freestyle mode, any piece on the board can move!
                if (!isFreestyleMode() && Character.isUpperCase(piece) != isWhite) {
                    continue;
                }

                char pieceType = Character.toLowerCase(piece);

                for (int endRow = 0; endRow < 8; endRow++) {
                    for (int endcol = 0; endcol < 8; endcol++) {
                        if (isValidMove(startrow, startcol, endRow, endcol)) {
                            if (isFreestyleMode()) {
                                String moveStr = "" + (char) ('a' + startcol) + (8 - startrow)
                                        + (char) ('a' + endcol) + (8 - endRow);
                                legalMoves.add(moveStr);
                                continue;
                            }

                            // Standard Mode: Simulate move temporarily to verify King safety
                            char capturedPiece = board[endRow][endcol];
                            boolean isEP = (pieceType == 'p' && startcol != endcol && capturedPiece == '.');

                            board[endRow][endcol] = piece;
                            board[startrow][startcol] = '.';

                            char epPawn = '.';
                            if (isEP) {
                                epPawn = board[startrow][endcol];
                                board[startrow][endcol] = '.';
                            }

                            boolean leavesKingInCheck = isKingInCheck(isWhite);

                            // Undo move
                            board[startrow][startcol] = piece;
                            board[endRow][endcol] = capturedPiece;
                            if (isEP) {
                                board[startrow][endcol] = epPawn;
                            }

                            if (!leavesKingInCheck) {
                                String moveStr = "" + (char) ('a' + startcol) + (8 - startrow)
                                        + (char) ('a' + endcol) + (8 - endRow);
                                legalMoves.add(moveStr);
                            }
                        }
                    }
                }
            }
        }

        return legalMoves;
    }

    // =========================================================================
    // MODULAR MOVE VALIDATION ARCHITECTURE (Mode Dispatcher)
    // =========================================================================
    private boolean isValidMove(int startrow, int startcol, int endRow, int endcol) {
        char piece = board[startrow][startcol];

        // 1. Universal check: Starting square must not be empty, and destination must be a different square
        if (piece == '.') {
            return false;
        }
        if (startrow == endRow && startcol == endcol) {
            return false;
        }

        // 2. Dispatch based on current gameMode (Easy to plug in "atomic" or "antichess" later!)
        switch (gameMode.toLowerCase()) {
            case "freestyle":
                return isFreestyleMoveValid(startrow, startcol, endRow, endcol);

            // Future mode examples:
            // case "atomic":
            //     return isAtomicMoveValid(startrow, startcol, endRow, endcol);
            // case "antichess":
            //     return isAntiChessMoveValid(startrow, startcol, endRow, endcol);

            case "standard":
            default:
                return isStandardMoveValid(startrow, startcol, endRow, endcol);
        }
    }

    // Freestyle Mode (Sandbox / God Mode):
    // Bypasses all piece movement rules, path collisions, and friendly-fire checks!
    private boolean isFreestyleMoveValid(int startrow, int startcol, int endRow, int endcol) {
        return true;
    }

    // Standard Competitive Chess Rules (Piece geometry, path collision, Castling & En Passant)
    private boolean isStandardMoveValid(int startrow, int startcol, int endRow, int endcol) {
        char piece = board[startrow][startcol];

        // Friendly fire check (cannot capture own piece in Standard Chess)
        char targetPiece = board[endRow][endcol];
        boolean isWhitePiece = Character.isUpperCase(piece);
        boolean isTargetWhite = Character.isUpperCase(targetPiece);

        if (targetPiece != '.' && (isWhitePiece == isTargetWhite)) {
            return false;
        }

        char pieceType = Character.toLowerCase(piece);
        int rowDiff = Math.abs(endRow - startrow);
        int colDiff = Math.abs(endcol - startcol);

        // --- SPECIFIC PIECE RULES ---

        // 3. ROOK (Hathi)
        if (pieceType == 'r') {
            if (startrow != endRow && startcol != endcol) {
                return false;
            }
            if (!isStraightPathClear(startrow, startcol, endRow, endcol)) {
                return false;
            }
        }

        // 4. BISHOP (Oont)
        else if (pieceType == 'b') {
            if (rowDiff != colDiff) {
                return false;
            }
            if (!isDiagonalPathClear(startrow, startcol, endRow, endcol)) {
                return false;
            }
        }

        // 5. QUEEN (Wazir) = Rook + Bishop
        else if (pieceType == 'q') {
            boolean isStraight = (startrow == endRow || startcol == endcol);
            boolean isDiagonal = (rowDiff == colDiff);

            if (!isStraight && !isDiagonal) {
                return false;
            }
            if (isStraight && !isStraightPathClear(startrow, startcol, endRow, endcol)) {
                return false;
            }
            if (isDiagonal && !isDiagonalPathClear(startrow, startcol, endRow, endcol)) {
                return false;
            }
        }

        // 6. KNIGHT (Ghoda) - L-Shape Move
        else if (pieceType == 'n') {
            if (!((rowDiff == 2 && colDiff == 1) || (rowDiff == 1 && colDiff == 2))) {
                return false;
            }
        }

        // 7. KING (Raja) - 1 Step OR Castling (2 Steps Horizontally)
        else if (pieceType == 'k') {
            if (rowDiff <= 1 && colDiff <= 1) {
                return true;
            }
            if (rowDiff == 0 && colDiff == 2) {
                return canCastle(startrow, startcol, endRow, endcol, isWhitePiece);
            }
            return false;
        }

        // 8. PAWN (Pyada) - 1 Step, 2 Steps, Diagonal Capture, or En Passant
        else if (pieceType == 'p') {
            int direction = isWhitePiece ? -1 : 1;
            int pawnStartRow = isWhitePiece ? 6 : 1;

            // Seedha 1 kadam
            if (startcol == endcol && endRow == startrow + direction) {
                return board[endRow][endcol] == '.';
            }
            // Pehli chaal mein 2 kadam
            else if (startcol == endcol && startrow == pawnStartRow && endRow == startrow + (2 * direction)) {
                return board[startrow + direction][startcol] == '.' && board[endRow][endcol] == '.';
            }
            // Tircha maarna (Normal Capture OR En Passant)
            else if (colDiff == 1 && endRow == startrow + direction) {
                if (board[endRow][endcol] != '.') {
                    return true;
                }
                int epSourceRow = isWhitePiece ? 3 : 4;
                char enemyPawn = isWhitePiece ? 'p' : 'P';
                if (startrow == epSourceRow && endcol == enPassantTargetCol && board[startrow][endcol] == enemyPawn) {
                    return true;
                }
                return false;
            } else {
                return false;
            }
        }

        return true;
    }

    // Helper Method: Validate all Castling conditions (Kingside & Queenside)
    private boolean canCastle(int startrow, int startcol, int endRow, int endcol, boolean isWhite) {
        int homeRow = isWhite ? 7 : 0;
        if (startrow != homeRow || startcol != 4 || endRow != homeRow) {
            return false;
        }

        if (isWhite && whiteKingMoved) return false;
        if (!isWhite && blackKingMoved) return false;
        if (isSquareAttacked(homeRow, 4, !isWhite)) return false;

        char expectedRook = isWhite ? 'R' : 'r';

        if (endcol == 6) {
            if (isWhite && whiteRookMovedH) return false;
            if (!isWhite && blackRookMovedH) return false;
            if (board[homeRow][7] != expectedRook) return false;
            if (board[homeRow][5] != '.' || board[homeRow][6] != '.') return false;
            if (isSquareAttacked(homeRow, 5, !isWhite) || isSquareAttacked(homeRow, 6, !isWhite)) {
                return false;
            }
            return true;
        }

        if (endcol == 2) {
            if (isWhite && whiteRookMovedA) return false;
            if (!isWhite && blackRookMovedA) return false;
            if (board[homeRow][0] != expectedRook) return false;
            if (board[homeRow][1] != '.' || board[homeRow][2] != '.' || board[homeRow][3] != '.') return false;
            if (isSquareAttacked(homeRow, 3, !isWhite) || isSquareAttacked(homeRow, 2, !isWhite)) {
                return false;
            }
            return true;
        }

        return false;
    }

    // Helper Method 1: Straight rasta check karne ke liye
    private boolean isStraightPathClear(int startrow, int startcol, int endRow, int endcol) {
        if (startrow == endRow) {
            int mincol = Math.min(startcol, endcol);
            int maxcol = Math.max(startcol, endcol);
            for (int c = mincol + 1; c < maxcol; c++) {
                if (board[startrow][c] != '.') {
                    return false;
                }
            }
        } else {
            int minrow = Math.min(startrow, endRow);
            int maxrow = Math.max(startrow, endRow);
            for (int r = minrow + 1; r < maxrow; r++) {
                if (board[r][startcol] != '.') {
                    return false;
                }
            }
        }
        return true;
    }

    // Helper Method 2: Diagonal rasta check karne ke liye
    private boolean isDiagonalPathClear(int startrow, int startcol, int endRow, int endcol) {
        int rowStep = (endRow > startrow) ? 1 : -1;
        int colStep = (endcol > startcol) ? 1 : -1;
        int steps = Math.abs(startrow - endRow);

        for (int i = 1; i < steps; i++) {
            int r = startrow + (i * rowStep);
            int c = startcol + (i * colStep);
            if (board[r][c] != '.') {
                return false;
            }
        }
        return true;
    }

    // =========================================================================
    // PHASE 3: CHESS AI (Board Evaluation + Minimax with Alpha-Beta Pruning)
    // =========================================================================

    private static final int AI_DEPTH = 3;

    private static final int[][] CENTER_BONUS = {
            { -20, -10, -10,  -5,  -5, -10, -10, -20 },
            { -10,   0,   0,   0,   0,   0,   0, -10 },
            { -10,   0,  10,  15,  15,  10,   0, -10 },
            {  -5,   5,  15,  25,  25,  15,   5,  -5 },
            {  -5,   5,  15,  25,  25,  15,   5,  -5 },
            { -10,   5,  10,  15,  15,  10,   5, -10 },
            { -10,   0,   5,   0,   0,   5,   0, -10 },
            { -20, -10, -10,  -5,  -5, -10, -10, -20 }
    };

    public int evaluateBoard() {
        int totalScore = 0;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char piece = board[r][c];
                if (piece == '.') {
                    continue;
                }

                boolean isWhitePiece = Character.isUpperCase(piece);
                int pieceValue = getPieceMaterialValue(piece) + getPositionalBonus(piece, r, c);

                if (isWhitePiece) {
                    totalScore += pieceValue;
                } else {
                    totalScore -= pieceValue;
                }
            }
        }

        return totalScore;
    }

    private int getPieceMaterialValue(char piece) {
        char type = Character.toLowerCase(piece);
        switch (type) {
            case 'p': return 100;
            case 'n': return 300;
            case 'b': return 300;
            case 'r': return 500;
            case 'q': return 900;
            case 'k': return 10000;
            default:  return 0;
        }
    }

    private int getPositionalBonus(char piece, int r, int c) {
        char type = Character.toLowerCase(piece);
        boolean isWhite = Character.isUpperCase(piece);

        if (type == 'p') {
            int advancement = isWhite ? (6 - r) : (r - 1);
            int centerFileBonus = (c == 3 || c == 4) ? 10 : 0;
            return (advancement * 10) + centerFileBonus;
        }

        if (type == 'n' || type == 'b' || type == 'q') {
            return CENTER_BONUS[r][c];
        }

        return 0;
    }

    /**
     * Multi-engine built-in AI move generator supporting Easy & varied thinking styles:
     * - novice_buddy: Very Easy beginner bot (shallow vision + natural randomness)
     * - casual_club: Easy–Medium balanced positional club player
     * - tactician_ai: Medium sharp attacking style favoring captures, checks, and aggression
     */
    public String findBestMoveForEngine(String engineId, int thinkingLevel) {
        String savedMode = this.gameMode;
        this.gameMode = "standard";

        List<String> legalMoves = getAllLegalMoves(isWhiteTurn);
        if (legalMoves.isEmpty()) {
            this.gameMode = savedMode;
            return null;
        }

        java.util.Random rng = new java.util.Random();
        boolean white = isWhiteTurn;
        int level = Math.max(1, Math.min(6, thinkingLevel));

        if (EngineDownloader.ENGINE_ID_NOVICE.equals(engineId)) {
            // Very Easy Beginner Bot: shallow eval + friendly randomness so beginners can win & learn
            List<String> scoredMoves = new ArrayList<>(legalMoves);
            final java.util.Map<String, Integer> scores = new java.util.HashMap<>();
            for (String mv : scoredMoves) {
                int eval = simulateMoveAndSearch(mv, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, !white);
                int moverScore = white ? eval : -eval;
                // Add friendly beginner noise (more noise at lower thinking levels)
                int noiseRange = Math.max(80, 420 - level * 55);
                moverScore += rng.nextInt(noiseRange) - (noiseRange / 2);
                scores.put(mv, moverScore);
            }
            Collections.sort(scoredMoves, (a, b) -> Integer.compare(scores.get(b), scores.get(a)));
            int pool = Math.min(scoredMoves.size(), Math.max(1, 5 - (level / 2)));
            String chosen = scoredMoves.get(rng.nextInt(pool));
            this.gameMode = savedMode;
            return chosen;
        }

        if (EngineDownloader.ENGINE_ID_CASUAL.equals(engineId)) {
            // Easy–Medium Club Player: 1–2 ply positional search with light variety among top moves
            int searchDepth = (level <= 2) ? 1 : 2;
            List<String> scoredMoves = new ArrayList<>(legalMoves);
            final java.util.Map<String, Integer> scores = new java.util.HashMap<>();
            for (String mv : scoredMoves) {
                int eval = simulateMoveAndSearch(mv, searchDepth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, !white);
                scores.put(mv, white ? eval : -eval);
            }
            Collections.sort(scoredMoves, (a, b) -> Integer.compare(scores.get(b), scores.get(a)));
            int bestScore = scores.get(scoredMoves.get(0));
            int threshold = Math.max(15, 75 - level * 10);
            List<String> topChoices = new ArrayList<>();
            for (String mv : scoredMoves) {
                if (bestScore - scores.get(mv) <= threshold && topChoices.size() < 3) {
                    topChoices.add(mv);
                }
            }
            String chosen = topChoices.isEmpty() ? scoredMoves.get(0) : topChoices.get(rng.nextInt(topChoices.size()));
            this.gameMode = savedMode;
            return chosen;
        }

        if (EngineDownloader.ENGINE_ID_TACTICIAN.equals(engineId)) {
            // Sharp Attacking Tactician: deeper search + aggressive bonus for captures & forward attacks
            int searchDepth = (level <= 2) ? 2 : 3;
            String bestMove = legalMoves.get(0);
            int bestMoverScore = Integer.MIN_VALUE;
            for (String mv : legalMoves) {
                int toCol = mv.charAt(2) - 'a';
                int toRow = 8 - Character.getNumericValue(mv.charAt(3));
                boolean isCapture = board[toRow][toCol] != '.';
                int eval = simulateMoveAndSearch(mv, searchDepth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, !white);
                int moverScore = (white ? eval : -eval) + (isCapture ? 24 : 0);
                // Reward pushing pieces toward enemy half
                int forwardBonus = white ? (7 - toRow) * 4 : toRow * 4;
                moverScore += forwardBonus;
                if (moverScore > bestMoverScore) {
                    bestMoverScore = moverScore;
                    bestMove = mv;
                }
            }
            this.gameMode = savedMode;
            return bestMove;
        }

        this.gameMode = savedMode;
        int fallbackDepth = (level <= 1) ? 1 : (level <= 3 ? 2 : 3);
        return findBestMove(fallbackDepth);
    }

    public String findBestMove(int depth) {
        // Always use standard rules for AI search so AI plays sensible chess moves
        String savedMode = this.gameMode;
        this.gameMode = "standard";

        List<String> legalMoves = getAllLegalMoves(isWhiteTurn);
        if (legalMoves.isEmpty()) {
            this.gameMode = savedMode;
            return null;
        }

        String bestMove = legalMoves.get(0);
        int bestValue = isWhiteTurn ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int alpha = Integer.MIN_VALUE;
        int beta = Integer.MAX_VALUE;

        for (String move : legalMoves) {
            int moveValue = simulateMoveAndSearch(move, depth - 1, alpha, beta, !isWhiteTurn);

            if (isWhiteTurn) {
                if (moveValue > bestValue) {
                    bestValue = moveValue;
                    bestMove = move;
                }
                alpha = Math.max(alpha, bestValue);
            } else {
                if (moveValue < bestValue) {
                    bestValue = moveValue;
                    bestMove = move;
                }
                beta = Math.min(beta, bestValue);
            }
        }

        this.gameMode = savedMode;
        return bestMove;
    }

    private int minimax(int depth, int alpha, int beta, boolean isMaximizingPlayer) {
        List<String> legalMoves = getAllLegalMoves(isMaximizingPlayer);

        if (legalMoves.isEmpty()) {
            if (isKingInCheck(isMaximizingPlayer)) {
                return isMaximizingPlayer ? (-100000 - depth) : (100000 + depth);
            }
            return 0;
        }

        if (depth == 0) {
            return evaluateBoard();
        }

        if (isMaximizingPlayer) {
            int maxEval = Integer.MIN_VALUE;
            for (String move : legalMoves) {
                int eval = simulateMoveAndSearch(move, depth - 1, alpha, beta, false);
                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);
                if (beta <= alpha) {
                    break;
                }
            }
            return maxEval;
        } else {
            int minEval = Integer.MAX_VALUE;
            for (String move : legalMoves) {
                int eval = simulateMoveAndSearch(move, depth - 1, alpha, beta, true);
                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);
                if (beta <= alpha) {
                    break;
                }
            }
            return minEval;
        }
    }

    private int simulateMoveAndSearch(String move, int nextDepth, int alpha, int beta, boolean nextTurnWhite) {
        int startcol = move.charAt(0) - 'a';
        int startrow = 8 - Character.getNumericValue(move.charAt(1));
        int endcol = move.charAt(2) - 'a';
        int endRow = 8 - Character.getNumericValue(move.charAt(3));

        char movingPiece = board[startrow][startcol];
        char capturedPiece = board[endRow][endcol];
        char pieceType = Character.toLowerCase(movingPiece);

        boolean isEP = (pieceType == 'p' && startcol != endcol && capturedPiece == '.');
        boolean isCastling = (pieceType == 'k' && Math.abs(endcol - startcol) == 2);

        boolean prevWK = whiteKingMoved, prevBK = blackKingMoved;
        boolean prevWRA = whiteRookMovedA, prevWRH = whiteRookMovedH;
        boolean prevBRA = blackRookMovedA, prevBRH = blackRookMovedH;
        int prevEP = enPassantTargetCol;

        board[endRow][endcol] = movingPiece;
        board[startrow][startcol] = '.';

        char epCapturedPawn = '.';
        if (isEP) {
            epCapturedPawn = board[startrow][endcol];
            board[startrow][endcol] = '.';
        }

        if (isCastling) {
            if (endcol == 6) {
                board[startrow][5] = board[startrow][7];
                board[startrow][7] = '.';
            } else if (endcol == 2) {
                board[startrow][3] = board[startrow][0];
                board[startrow][0] = '.';
            }
        }

        if (movingPiece == 'P' && endRow == 0) {
            board[endRow][endcol] = 'Q';
        } else if (movingPiece == 'p' && endRow == 7) {
            board[endRow][endcol] = 'q';
        }

        updateCastlingFlags(movingPiece, startrow, startcol, endRow, endcol);
        enPassantTargetCol = (pieceType == 'p' && Math.abs(endRow - startrow) == 2) ? startcol : -1;

        int eval = minimax(nextDepth, alpha, beta, nextTurnWhite);

        board[startrow][startcol] = movingPiece;
        board[endRow][endcol] = capturedPiece;

        if (isEP) {
            board[startrow][endcol] = epCapturedPawn;
        }
        if (isCastling) {
            if (endcol == 6) {
                board[startrow][7] = board[startrow][5];
                board[startrow][5] = '.';
            } else if (endcol == 2) {
                board[startrow][0] = board[startrow][3];
                board[startrow][3] = '.';
            }
        }

        whiteKingMoved = prevWK;
        blackKingMoved = prevBK;
        whiteRookMovedA = prevWRA;
        whiteRookMovedH = prevWRH;
        blackRookMovedA = prevBRA;
        blackRookMovedH = prevBRH;
        enPassantTargetCol = prevEP;

        return eval;
    }

    // =========================================================================
    // PHASE 4: UCI PROTOCOL & GUI CONNECTIVITY
    // =========================================================================

    public void resetBoard() {
        setupBoard();
        isWhiteTurn = true;
        isGameOver = false;
        gameOverReason = "";
        whiteKingMoved = false;
        blackKingMoved = false;
        whiteRookMovedA = false;
        whiteRookMovedH = false;
        blackRookMovedA = false;
        blackRookMovedH = false;
        enPassantTargetCol = -1;
        halfMoveClock = 0;
        fullMoveNumber = 1;
        historyStack.clear();
        positionKeyHistory.clear();
        positionKeyHistory.add(buildPositionRepetitionKey());
        moveAnalysisLog.clear();
        whiteCaptured.clear();
        blackCaptured.clear();
        lastMoveWasCapture = false;
    }

    // Generate standard FEN string of current board state (used by LocalStockfishRunner)
    public String toFEN() {
        StringBuilder fen = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            int emptyCount = 0;
            for (int c = 0; c < 8; c++) {
                char p = board[r][c];
                if (p == '.') {
                    emptyCount++;
                } else {
                    if (emptyCount > 0) {
                        fen.append(emptyCount);
                        emptyCount = 0;
                    }
                    fen.append(p);
                }
            }
            if (emptyCount > 0) {
                fen.append(emptyCount);
            }
            if (r < 7) {
                fen.append('/');
            }
        }

        // Active color
        fen.append(isWhiteTurn ? " w " : " b ");

        // Castling availability
        StringBuilder castling = new StringBuilder();
        if (!whiteKingMoved) {
            if (!whiteRookMovedH && board[7][7] == 'R') castling.append('K');
            if (!whiteRookMovedA && board[7][0] == 'R') castling.append('Q');
        }
        if (!blackKingMoved) {
            if (!blackRookMovedH && board[0][7] == 'r') castling.append('k');
            if (!blackRookMovedA && board[0][0] == 'r') castling.append('q');
        }
        fen.append(castling.length() > 0 ? castling.toString() : "-");

        // En Passant target square
        if (enPassantTargetCol >= 0 && enPassantTargetCol <= 7) {
            char file = (char) ('a' + enPassantTargetCol);
            // If it is now White's turn, Black just double-stepped to row 3 (skipped rank 6)
            // If it is now Black's turn, White just double-stepped to row 4 (skipped rank 3)
            int epRank = isWhiteTurn ? 6 : 3;
            fen.append(" ").append(file).append(epRank);
        } else {
            fen.append(" -");
        }

        // Halfmove clock and fullmove number
        fen.append(" ").append(halfMoveClock).append(" ").append(fullMoveNumber);
        return fen.toString();
    }

    public void applyUCIMove(String move) {
        if (move.length() < 4) {
            return;
        }

        int startcol = move.charAt(0) - 'a';
        int startrow = 8 - Character.getNumericValue(move.charAt(1));
        int endcol = move.charAt(2) - 'a';
        int endRow = 8 - Character.getNumericValue(move.charAt(3));

        if (startrow < 0 || startrow > 7 || startcol < 0 || startcol > 7 ||
                endRow < 0 || endRow > 7 || endcol < 0 || endcol > 7) {
            return;
        }

        char piece = board[startrow][startcol];
        if (piece == '.') {
            return;
        }

        char pieceType = Character.toLowerCase(piece);
        char capturedPiece = board[endRow][endcol];
        boolean isEP = (pieceType == 'p' && startcol != endcol && capturedPiece == '.');
        boolean isCastling = (pieceType == 'k' && Math.abs(endcol - startcol) == 2);

        board[endRow][endcol] = piece;
        board[startrow][startcol] = '.';

        if (isEP) {
            board[startrow][endcol] = '.';
        }
        if (isCastling) {
            if (endcol == 6) {
                board[startrow][5] = board[startrow][7];
                board[startrow][7] = '.';
            } else if (endcol == 2) {
                board[startrow][3] = board[startrow][0];
                board[startrow][0] = '.';
            }
        }

        if (move.length() == 5) {
            char promo = move.charAt(4);
            board[endRow][endcol] = isWhiteTurn ? Character.toUpperCase(promo) : Character.toLowerCase(promo);
        } else if (piece == 'P' && endRow == 0) {
            board[endRow][endcol] = 'Q';
        } else if (piece == 'p' && endRow == 7) {
            board[endRow][endcol] = 'q';
        }

        updateCastlingFlags(piece, startrow, startcol, endRow, endcol);
        enPassantTargetCol = (pieceType == 'p' && Math.abs(endRow - startrow) == 2) ? startcol : -1;
        isWhiteTurn = !isWhiteTurn;
    }

    public void runUCILoop(Scanner scanner, boolean alreadyReceivedUci) {
        if (alreadyReceivedUci) {
            System.out.println("id name JavaChessEngine 1.0");
            System.out.println("id author JavaChessDeveloper");
            System.out.println("uciok");
        }

        while (scanner.hasNextLine()) {
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.equals("uci")) {
                System.out.println("id name JavaChessEngine 1.0");
                System.out.println("id author JavaChessDeveloper");
                System.out.println("uciok");
            } else if (line.equals("isready")) {
                System.out.println("readyok");
            } else if (line.equals("ucinewgame")) {
                resetBoard();
            } else if (line.startsWith("position")) {
                handlePositionCommand(line);
            } else if (line.startsWith("go")) {
                handleGoCommand(line);
            } else if (line.equals("d") || line.equals("print")) {
                printBoard();
            } else if (line.equals("quit") || line.equals("exit")) {
                break;
            }
        }
    }

    private void handlePositionCommand(String command) {
        String[] tokens = command.split("\\s+");
        int index = 1;

        if (index < tokens.length && tokens[index].equals("startpos")) {
            resetBoard();
            index++;
        }

        if (index < tokens.length && tokens[index].equals("moves")) {
            index++;
            while (index < tokens.length) {
                applyUCIMove(tokens[index]);
                index++;
            }
        }
    }

    private void handleGoCommand(String command) {
        int depth = AI_DEPTH;
        String[] tokens = command.split("\\s+");

        for (int i = 0; i < tokens.length - 1; i++) {
            if (tokens[i].equals("depth")) {
                try {
                    depth = Integer.parseInt(tokens[i + 1]);
                } catch (NumberFormatException e) {
                    depth = AI_DEPTH;
                }
            }
        }

        String bestMove = findBestMove(depth);
        if (bestMove == null) {
            System.out.println("bestmove 0000");
        } else {
            System.out.println("bestmove " + bestMove);
        }
    }

    // =========================================================================
    // MAIN MENU & GAME LOOP
    // =========================================================================
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        if (args.length > 0 && args[0].equalsIgnoreCase("uci")) {
            chessGame uciGame = new chessGame("standard");
            uciGame.runUCILoop(scanner, false);
            scanner.close();
            return;
        }

        // Welcome Menu: Ask user to select a Game Mode
        System.out.println("=========================================");
        System.out.println("     WELCOME TO JAVA CHESS ENGINE        ");
        System.out.println("=========================================");
        System.out.println("Select a Game Mode:");
        System.out.println("  1. Standard Chess");
        System.out.println("  2. Freestyle Chess (No rules / Sandbox)");
        System.out.print("Enter choice (1 or 2): ");

        String selectedMode = "standard";
        if (scanner.hasNextLine()) {
            String choice = scanner.nextLine().trim();
            if (choice.equals("2") || choice.equalsIgnoreCase("freestyle")) {
                selectedMode = "freestyle";
                System.out.println(">> Freestyle Mode Activated! Any piece can move anywhere!");
            } else if (choice.equalsIgnoreCase("uci")) {
                chessGame uciGame = new chessGame("standard");
                uciGame.runUCILoop(scanner, true);
                scanner.close();
                return;
            } else {
                System.out.println(">> Standard Chess Mode Activated!");
            }
        }

        chessGame game = new chessGame(selectedMode);

        while (!game.isGameOver) {
            game.printBoard();

            // In Freestyle Sandbox mode, let the user freely move any piece on every turn
            if (game.isFreestyleMode() || game.isWhiteTurn) {
                String prompt = game.isFreestyleMode()
                        ? "[Freestyle Sandbox] Enter any move (or 'exit'): "
                        : "[White (You)] Enter move (e.g. e2e4, e1g1, e7e8q, or 'exit'): ";
                System.out.print(prompt);

                if (!scanner.hasNextLine()) {
                    break;
                }
                String move = scanner.nextLine().trim().toLowerCase();

                if (move.equals("exit") || move.equals("quit")) {
                    System.out.println("GAME OVER!");
                    break;
                }
                if (move.equals("uci")) {
                    game.runUCILoop(scanner, true);
                    break;
                }
                game.makeMove(move);
            } else {
                System.out.println("[Black (AI)] Thinking (Depth " + AI_DEPTH + ")...");
                String aiMove = game.findBestMove(AI_DEPTH);
                if (aiMove == null) {
                    break;
                }
                System.out.println("[Black (AI)] Plays: " + aiMove);
                game.makeMove(aiMove);
            }
        }
        scanner.close();
    }
}
