package com.example.bubbles.ui;

import com.example.bubbles.core.BubbleBreakerEngine.Board;


public final class GameState {
    public final Board boardSnapshot;   // unveränderliche Kopie fürs Zeichnen
    public final int score;
    public final int[] selected;        // Indizes der Vorschau-Gruppe (y*W + x)
    public final boolean gameOver;

    public GameState(Board boardSnapshot, int score, int[] selected, boolean gameOver) {
        this.boardSnapshot = boardSnapshot;
        this.score = score;
        this.selected = selected;
        this.gameOver = gameOver;
    }

    public static GameState initial(Board b) {
        return new GameState(b, 0, new int[0], false);
    }
}
