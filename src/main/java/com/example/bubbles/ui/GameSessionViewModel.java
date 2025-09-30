package com.example.bubbles.ui;

import androidx.lifecycle.ViewModel;

import com.example.bubbles.core.BubbleBreakerEngine;
import com.example.bubbles.core.BubbleBreakerEngine.Board;
import com.example.bubbles.core.BubbleBreakerEngine.QuadraticScoring;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

public class GameSessionViewModel extends ViewModel {
    private int specialCharge = 0;
    private final int specialMax = 100;

    public int getSpecialCharge() { return specialCharge; }
    public int getSpecialMax() { return specialMax; }
    public boolean canActivateSpecial() { return specialCharge >= specialMax; }

    private BubbleBreakerEngine engine;
    private GameState state;
    private final Deque<Snapshot> undoStack = new ArrayDeque<>();
    private final AppSettings settings = new AppSettings();

    public static final class Snapshot {
        final Board board;
        final int score;
        Snapshot(Board b, int s) { this.board = b; this.score = s; }
    }

    public static final class TapOutcome {
        public final boolean moved;
        public final boolean gameOver;
        TapOutcome(boolean moved, boolean gameOver) { this.moved = moved; this.gameOver = gameOver; }
    }

    /** Einmalig beim ersten Zugriff initialisieren. */
    public void initIfNeeded() {
        if (engine == null) {
            newGame();
        }
    }

    public AppSettings getSettings() { return settings; }
    public GameState getState() { return state; }
    public boolean canUndo() { return !undoStack.isEmpty(); }

    public void newGame() {
        undoStack.clear();
        Board b = new Board(12, 16, 5, System.currentTimeMillis());
        engine = new BubbleBreakerEngine(b, new QuadraticScoring());
        state = GameState.initial(engine.board().copyDeep());
    }

    /** Tap-Logik (Zwei-Stufen). Liefert, ob ein Zug ausgeführt wurde und ob das Spiel vorbei ist. */
    public TapOutcome tapAt(int x, int y) {
        // 1) Gruppe ermitteln
        List<Integer> group = engine.findGroup(x, y);
        if (group.isEmpty()) {
            state = new GameState(engine.board().copyDeep(), engine.score(), new int[0], !engine.hasAnyMove());
            return new TapOutcome(false, state.gameOver);
        }

        // 2) Preview-Logik (zuerst markieren statt ausführen)
        int[] groupArr = toIntArray(group);
        boolean sameAsPreview = Arrays.equals(sortedCopy(groupArr), sortedCopy(state.selected));
        if (!sameAsPreview) {
            state = new GameState(engine.board().copyDeep(), engine.score(), groupArr, !engine.hasAnyMove());
            return new TapOutcome(false, state.gameOver);
        }

        // 3) Tatsächlichen Zug genau EINMAL ausführen (vorher Snapshot)
        undoStack.push(new Snapshot(engine.board().copyDeep(), engine.score()));
        if (undoStack.size() > 50) undoStack.removeLast();

        BubbleBreakerEngine.MoveResult res = engine.applyMoveAt(x, y);
        if (res == null) {
            // Sollte jetzt nicht mehr passieren, aber zur Sicherheit:
            state = new GameState(engine.board().copyDeep(), engine.score(), new int[0], !engine.hasAnyMove());
            return new TapOutcome(false, state.gameOver);
        }

        // 4) Special-Meter laden
        specialCharge += res.removedCount * 5 + res.removedSpecialCount * 10;
        if (specialCharge > specialMax) specialCharge = specialMax;

        // 5) State aktualisieren
        boolean over = !engine.hasAnyMove();
        state = new GameState(engine.board().copyDeep(), engine.score(), new int[0], over);
        return new TapOutcome(true, over);
    }

    public boolean activateSpecialAddLineLeft() {
        if (!canActivateSpecial()) return false;
        // Snapshot für Undo
        undoStack.push(new Snapshot(engine.board().copyDeep(), engine.score()));
        if (undoStack.size() > 50) undoStack.removeLast();

        int added = engine.addColumnsLeftFillAll();
        // Bei Erfolg Ladung verbrauchen (auch wenn 0 Spalten — dann false zurück)
        if (added > 0) {
            specialCharge = 0;
            // State aktualisieren (kein Score-Änderung)
            state = new GameState(engine.board().copyDeep(), engine.score(), new int[0], !engine.hasAnyMove());
            return true;
        } else {
            // nichts geändert (kein Platz)
            // Snapshot zurücknehmen, damit Undo nicht „leer“ ist
            undoStack.pop();
            return false;
        }
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        Snapshot s = undoStack.pop();
        engine.restoreFrom(s.board, s.score);
        state = new GameState(engine.board().copyDeep(), engine.score(), new int[0], !engine.hasAnyMove());
        return true;
    }

    public void cycleVisualMode() {
        AppSettings.VisualMode m = settings.getVisualMode();
        AppSettings.VisualMode next =
                (m == AppSettings.VisualMode.COLOR)   ? AppSettings.VisualMode.SYMBOLS :
                        (m == AppSettings.VisualMode.SYMBOLS) ? AppSettings.VisualMode.PATTERNS :
                                AppSettings.VisualMode.COLOR;
        settings.setVisualMode(next);
    }

    private static int[] toIntArray(List<Integer> list) {
        int[] a = new int[list.size()];
        for (int i = 0; i < list.size(); i++) a[i] = list.get(i);
        return a;
    }
    private static int[] sortedCopy(int[] arr) {
        int[] copy = Arrays.copyOf(arr, arr.length);
        Arrays.sort(copy);
        return copy;
    }
}
