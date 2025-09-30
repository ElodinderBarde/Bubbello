package com.example.bubbles.core;

import android.annotation.SuppressLint;

import java.util.*;

public final class BubbleBreakerEngine {
    private static final double SPECIAL_SPAWN_PROB = 0.06; // 6% pro Zelle (tune nach Bedarf)
    private final java.util.Random rng = new java.util.Random();

    public static final int EMPTY = -1;
    public enum ShiftDirection { LEFT, RIGHT }

    public static final class Board {
        private final int width, height, colors;
        private final int[][] cells; // [y][x]
        private final Random rng;
        private final boolean[][] specials; // [y][x]

        public Board(int width, int height, int colors, long seed) {
            if (width <= 0 || height <= 0 || colors < 2) throw new IllegalArgumentException();
            this.width = width;
            this.height = height;
            this.colors = colors;
            this.cells = new int[height][width];
            this.rng = new Random(seed);
            this.specials = new boolean[height][width];

            fillRandom();
        }


        @SuppressLint("SuspiciousIndentation")
        private void fillRandom() {
            for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
            cells[y][x] = rng.nextInt(colors);
        }
        public boolean isSpecial(int x, int y) { return specials[y][x]; }
        public void setSpecial(int x, int y, boolean val) { specials[y][x] = val; }

        public int getWidth() { return width; }
        public int getHeight() { return height; }
        public int getColors() { return colors; }
        public int get(int x, int y) { return cells[y][x]; }
        public void set(int x, int y, int v) { cells[y][x] = v; }

        /** Tiefe Kopie für UI/Tests (Snapshot). */
        public Board copyDeep() {
            Board b = new Board(width, height, colors, 0L);
            for (int y = 0; y < height; y++) {
                System.arraycopy(this.cells[y], 0, b.cells[y], 0, width);
            }
            return b;
        }
    }

    /** Fügt links so viele Spalten hinzu, wie komplett leer sind. Liefert Anzahl neu gefüllter Spalten. */
    public int addColumnsLeftFillAll() {
        int toAdd = countLeadingEmptyColumnsLeft();
        if (toAdd <= 0) return 0;

        int w = board.getWidth(), h = board.getHeight();
        for (int x = 0; x < toAdd; x++) {
            for (int y = 0; y < h; y++) {
                int color = rng.nextInt(board.getColors());
                board.set(x, y, color);
                // Optional: beim Einfügen Specials sparsam streuen
                board.setSpecial(x, y, rng.nextDouble() < SPECIAL_SPAWN_PROB);
            }
        }
        // Keine Gravitation/Shift nötig; wir füllen ja die zuvor leeren linken Spalten.
        return toAdd;
    }

    private int countLeadingEmptyColumnsLeft() {
        int w = board.getWidth(), h = board.getHeight();
        int count = 0;
        for (int x = 0; x < w; x++) {
            boolean empty = true;
            for (int y = 0; y < h; y++) {
                if (board.get(x, y) != EMPTY) { empty = false; break; }
            }
            if (empty) count++; else break;
        }
        return count;
    }

    public interface ScoringStrategy {
        int scoreOfGroup(int groupSize);
        int boardClearBonus(Board b);
    }

    public static final class QuadraticScoring implements ScoringStrategy {
        public int scoreOfGroup(int n) { return n * (n - 1); }
        public int boardClearBonus(Board b) { return 0; }
    }

    public static final class MoveResult {
        public final int gainedScore;
        public final boolean boardCleared;
        public final int removedCount;
        public final int removedSpecialCount;
        public MoveResult(int gainedScore, boolean boardCleared, int removedCount, int removedSpecialCount) {
            this.gainedScore = gainedScore;
            this.boardCleared = boardCleared;
            this.removedCount = removedCount;
            this.removedSpecialCount = removedSpecialCount;
        }
    }


    private final Board board;
    private final ScoringStrategy scoring;
    private int score = 0;

    public BubbleBreakerEngine(Board board, ScoringStrategy scoring) {
        this.board = Objects.requireNonNull(board);
        this.scoring = Objects.requireNonNull(scoring);
    }

    public Board board() { return board; }
    public int score() { return score; }

    /** Gruppe (4-Nachbarschaft) als Liste linearer Indizes (y*W + x); leere Liste wenn <2. */
    public List<Integer> findGroup(int sx, int sy) {
        if (!inBounds(sx, sy)) return new ArrayList<>();
        int color = board.get(sx, sy);
        if (color == EMPTY) return new ArrayList<>();

        int w = board.getWidth(), h = board.getHeight();
        boolean[][] seen = new boolean[h][w];
        ArrayDeque<int[]> dq = new ArrayDeque<>();
        ArrayList<Integer> out = new ArrayList<>(32);

        seen[sy][sx] = true;
        dq.add(new int[]{sx, sy});

        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};

        while (!dq.isEmpty()) {
            int[] p = dq.pollFirst();
            assert p != null;
            int x = p[0], y = p[1];
            if (board.get(x, y) != color) continue;
            out.add(y * w + x);
            for (int i = 0; i < 4; i++) {
                int nx = x + dx[i], ny = y + dy[i];
                if (inBounds(nx, ny) && !seen[ny][nx] && board.get(nx, ny) == color) {
                    seen[ny][nx] = true;
                    dq.addLast(new int[]{nx, ny});
                }
            }
        }
        return (out.size() >= 2) ? out : new ArrayList<>();
    }

    /** Führt Zug aus; gibt MoveResult oder null (ungültig) zurück. */
    public MoveResult applyMoveAt(int x, int y) {
        List<Integer> group = findGroup(x, y);
        if (group.isEmpty()) return null;

        int w = board.getWidth();
        int removed = 0, removedSpecial = 0;

        for (int id : group) {
            int gx = id % w, gy = id / w;
            if (board.isSpecial(gx, gy)) removedSpecial++;
            board.set(gx, gy, EMPTY);
            board.setSpecial(gx, gy, false);
            removed++;
        }

        applyGravity();
        shiftColumns(ShiftDirection.RIGHT);

        int gained = scoring.scoreOfGroup(group.size());
        boolean cleared = isBoardEmpty();
        if (cleared) gained += scoring.boardClearBonus(board);

        score += gained;
        return new MoveResult(gained, cleared, removed, removedSpecial);
    }

    public boolean hasAnyMove() {
        int w = board.getWidth(), h = board.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
            int c = board.get(x, y);
            if (c == EMPTY) continue;
            if (x + 1 < w && board.get(x + 1, y) == c) return true;
            if (y + 1 < h && board.get(x, y + 1) == c) return true;
        }
        }
        return false;
    }

    /* --- intern --- */

    private void applyGravity() {
        int w = board.getWidth(), h = board.getHeight();
        for (int x = 0; x < w; x++) {
            int write = h - 1;
            for (int y = h - 1; y >= 0; y--) {
            int v = board.get(x, y);
            if (v != EMPTY) {
                if (y != write) {
                    board.set(x, write, v);
                    board.set(x, y, EMPTY);
                }
                write--;
            }
        }
        }
    }
    public void restoreFrom(Board snapshot, int score) {
        if (snapshot.getWidth() != board.getWidth()
                || snapshot.getHeight() != board.getHeight()
                || snapshot.getColors() != board.getColors()) {
            throw new IllegalArgumentException("Snapshot size/colors mismatch");
        }
        // Zellen zurückkopieren
        for (int y = 0; y < board.getHeight(); y++) {
            for (int x = 0; x < board.getWidth(); x++) {
                board.set(x, y, snapshot.get(x, y));
            }
        }
        this.score = score;
    }
    private void shiftColumns(ShiftDirection dir) {
        int w = board.getWidth(), h = board.getHeight();
        if (dir == ShiftDirection.LEFT) {
            int write = 0;
            for (int x = 0; x < w; x++) {
                boolean empty = true;
                for (int y = 0; y < h; y++) {
                    if (board.get(x, y) != EMPTY) { empty = false; break; }
                }
                if (!empty) {
                    if (x != write) {
                        for (int y = 0; y < h; y++) {
                            board.set(write, y, board.get(x, y));
                            board.set(x, y, EMPTY);
                        }
                    }
                    write++;
                }
            }
        } else { // RIGHT
            int write = w - 1;
            for (int x = w - 1; x >= 0; x--) {
                boolean empty = true;
                for (int y = 0; y < h; y++) {
                    if (board.get(x, y) != EMPTY) { empty = false; break; }
                }
                if (!empty) {
                    if (x != write) {
                        for (int y = 0; y < h; y++) {
                            board.set(write, y, board.get(x, y));
                            board.set(x, y, EMPTY);
                        }
                    }
                    write--;
                }
            }
        }
    }

    private boolean isBoardEmpty() {
        int w = board.getWidth(), h = board.getHeight();
        for (int y = 0; y < h; y++)
        for (int x = 0; x < w; x++)
        if (board.get(x, y) != EMPTY) return false;
        return true;
    }

    private boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < board.getWidth() && y < board.getHeight();
    }
}
