package com.example.bubbles.ui;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.bubbles.R;
import com.example.bubbles.data.HighscoreStore;

public class MainActivity extends AppCompatActivity {
    private Button btnSpecial;
    private android.widget.ProgressBar pbSpecial;
    private HighscoreStore highscoreStore;
    private GameSessionViewModel vm;

    private TextView tvScore;
    private BoardView boardView;
    private Button btnUndo, btnMode, btnNew, btnScores;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        highscoreStore = new HighscoreStore(this);
        vm = new ViewModelProvider(this).get(GameSessionViewModel.class);
        vm.initIfNeeded();

        tvScore   = findViewById(R.id.tvScore);
        boardView = findViewById(R.id.boardView);
        btnNew    = findViewById(R.id.btnNew);
        btnMode   = findViewById(R.id.btnMode);
        btnScores = findViewById(R.id.btnScores);
        btnUndo   = findViewById(R.id.btnUndo);
        pbSpecial  = findViewById(R.id.pbSpecial);
        btnSpecial = findViewById(R.id.btnSpecial);


        // Undo-Button sicher oben
        btnUndo.bringToFront();
        btnUndo.setTranslationZ(8f);
        btnUndo.setEnabled(vm.canUndo());
        btnUndo.setOnClickListener(v -> {
            if (vm.undo()) {
                render();
                btnUndo.setEnabled(vm.canUndo());
            }
        });
        pbSpecial.setMax(vm.getSpecialMax());
        pbSpecial.setProgress(vm.getSpecialCharge());
        btnSpecial.setEnabled(vm.canActivateSpecial());

        btnSpecial.setOnClickListener(v -> {
            if (vm.activateSpecialAddLineLeft()) {
                render();
                // Meter zurückgesetzt
                pbSpecial.setProgress(vm.getSpecialCharge());
                btnSpecial.setEnabled(vm.canActivateSpecial());
            } else {
                // optional Toast: kein Platz oder nicht geladen
                android.widget.Toast.makeText(this, "Kein Platz zum Einfügen.", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        // Initial render
        render();

        // Mode Toggle
        btnMode.setOnClickListener(v -> {
            vm.cycleVisualMode();
            boardView.setVisualMode(vm.getSettings().getVisualMode());
            btnMode.setText(modeLabel(vm.getSettings().getVisualMode()));
        });
        btnMode.setText(modeLabel(vm.getSettings().getVisualMode()));

        // Neues Spiel
        btnNew.setOnClickListener(v -> {
            vm.newGame();
            render();
            btnUndo.setEnabled(vm.canUndo());
        });

        // Scores
        btnScores.setOnClickListener(v -> showHighscoresDialog(-1));

        // Board-Taps
        boardView.setOnCellTapListener((x, y) -> {
            GameSessionViewModel.TapOutcome out = vm.tapAt(x, y);
            render();
            btnUndo.setEnabled(vm.canUndo());
            if (out.gameOver) {
                int rank = highscoreStore.addScoreAndReturnRank(vm.getState().score);
                if (rank >= 0) showHighscoresDialog(rank);
            }
        });
    }

    private void render() {
        GameState s = vm.getState();
        tvScore.setText("Score: " + s.score + (s.gameOver ? "  (Keine Züge mehr)" : ""));
        boardView.setState(s);
        boardView.setVisualMode(vm.getSettings().getVisualMode());
        pbSpecial.setProgress(vm.getSpecialCharge());
        btnSpecial.setEnabled(vm.canActivateSpecial());

    }

    private void showHighscoresDialog(int highlightRank) {
        var top = highscoreStore.getTop5();
        String msg;
        if (top.isEmpty()) {
            msg = "Noch keine Highscores gespeichert.";
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < top.size(); i++) {
                sb.append(i + 1).append(". ").append(top.get(i)).append(" Punkte");
                if (i == highlightRank) sb.append("  ◀ neu");
                sb.append('\n');
            }
            msg = sb.toString();
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Highscores")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private String modeLabel(AppSettings.VisualMode m) {
        switch (m) {
            case COLOR:   return "Modus ";
            case SYMBOLS: return "Modus ";
            case PATTERNS:return "Modus";
            default:      return "Modus";
        }
    }
}
