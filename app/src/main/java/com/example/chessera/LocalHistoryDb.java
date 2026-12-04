package com.example.chessera;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lightweight local SQLite database storing completed offline and Lichess games
 * so the player can inspect and replay any finished match for post-game Stockfish review.
 */
public class LocalHistoryDb extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "chessera_local_history.db";
    public static final int DATABASE_VERSION = 1;

    public static final String TABLE_GAMES = "games";
    public static final String COL_ID = "id";
    public static final String COL_WHITE_NAME = "whiteName";
    public static final String COL_BLACK_NAME = "blackName";
    public static final String COL_MODE = "mode";
    public static final String COL_RESULT = "result";
    public static final String COL_UCI_MOVES = "uciMoves";
    public static final String COL_FINAL_FEN = "finalFen";
    public static final String COL_TIMESTAMP = "timestamp";

    public static final class GameRecord {
        public final long id;
        public final String whiteName;
        public final String blackName;
        public final String mode;
        public final String result;
        public final String uciMoves;
        public final String finalFen;
        public final long timestamp;

        public GameRecord(
                long id,
                String whiteName,
                String blackName,
                String mode,
                String result,
                String uciMoves,
                String finalFen,
                long timestamp
        ) {
            this.id = id;
            this.whiteName = whiteName;
            this.blackName = blackName;
            this.mode = mode;
            this.result = result;
            this.uciMoves = uciMoves;
            this.finalFen = finalFen;
            this.timestamp = timestamp;
        }

        public List<String> getMoveList() {
            return parseUciMoves(uciMoves);
        }

        public int getMoveCount() {
            return getMoveList().size();
        }
    }

    public LocalHistoryDb(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE IF NOT EXISTS " + TABLE_GAMES + " ("
                        + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + COL_WHITE_NAME + " TEXT NOT NULL, "
                        + COL_BLACK_NAME + " TEXT NOT NULL, "
                        + COL_MODE + " TEXT NOT NULL, "
                        + COL_RESULT + " TEXT NOT NULL, "
                        + COL_UCI_MOVES + " TEXT NOT NULL, "
                        + COL_FINAL_FEN + " TEXT NOT NULL, "
                        + COL_TIMESTAMP + " INTEGER NOT NULL"
                        + ")"
        );
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future schema migrations can be added cleanly without dropping existing history.
    }

    public synchronized long insertGame(
            String whiteName,
            String blackName,
            String mode,
            String result,
            String uciMoves,
            String finalFen,
            long timestamp
    ) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_WHITE_NAME, safeText(whiteName, "White"));
        values.put(COL_BLACK_NAME, safeText(blackName, "Black"));
        values.put(COL_MODE, normalizeStorageMode(mode));
        values.put(COL_RESULT, safeText(result, "1/2-1/2"));
        values.put(COL_UCI_MOVES, normalizeUciMovesString(uciMoves));
        values.put(COL_FINAL_FEN, safeText(finalFen, ""));
        values.put(COL_TIMESTAMP, timestamp > 0L ? timestamp : System.currentTimeMillis());
        return db.insert(TABLE_GAMES, null, values);
    }

    public synchronized List<GameRecord> getAllGames() {
        List<GameRecord> items = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_GAMES,
                null,
                null,
                null,
                null,
                null,
                COL_TIMESTAMP + " DESC, " + COL_ID + " DESC"
        )) {
            while (cursor.moveToNext()) {
                items.add(readCursorRow(cursor));
            }
        }
        return items;
    }

    public synchronized GameRecord getGameById(long id) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_GAMES,
                null,
                COL_ID + " = ?",
                new String[] {String.valueOf(id)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return readCursorRow(cursor);
            }
        }
        return null;
    }

    public synchronized int deleteGame(long id) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(TABLE_GAMES, COL_ID + " = ?", new String[] {String.valueOf(id)});
    }

    public synchronized void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_GAMES, null, null);
    }

    private static GameRecord readCursorRow(Cursor cursor) {
        return new GameRecord(
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_WHITE_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_BLACK_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MODE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_RESULT)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_UCI_MOVES)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_FINAL_FEN)),
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_TIMESTAMP))
        );
    }

    public static List<String> parseUciMoves(String uciMoves) {
        if (uciMoves == null) return Collections.emptyList();
        String trimmed = uciMoves.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        String[] parts = trimmed.split("\\s+");
        List<String> out = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (part != null && !part.isEmpty()) {
                out.add(part);
            }
        }
        return out;
    }

    public static String normalizeUciMovesString(String uciMoves) {
        List<String> parsed = parseUciMoves(uciMoves);
        if (parsed.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parsed.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(parsed.get(i));
        }
        return sb.toString();
    }

    public static String normalizeStorageMode(String rawMode) {
        return LocalProfileManager.normalizeModeKey(rawMode);
    }

    private static String safeText(String val, String fallback) {
        if (val == null) return fallback;
        String t = val.trim();
        return t.isEmpty() ? fallback : t;
    }
}
