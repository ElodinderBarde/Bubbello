package com.example.bubbles.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Path;
import com.example.bubbles.core.BubbleBreakerEngine;

import java.util.HashSet;
import java.util.Set;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;

public class BoardView extends View {

    public interface OnCellTapListener { void onCellTapped(int x, int y); }
    private @ColorInt int symbolColor = Color.WHITE;

    private GameState state;
    private OnCellTapListener listener;

    // Settings
    private AppSettings.VisualMode visualMode = AppSettings.VisualMode.COLOR;

    // Layout
    private int cellSizePx;
    private int gapPx;
    private int leftPx;
    private int topPx;

    // Paints
    private final Paint bubblePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint symbolPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Palette (nur Modus COLOR)
    private final int[] palette = new int[]{
            Color.parseColor("#E74C3C"),
            Color.parseColor("#3498DB"),
            Color.parseColor("#2ECC71"),
            Color.parseColor("#F1C40F"),
            Color.parseColor("#9B59B6"),
            Color.parseColor("#1ABC9C"),
            Color.parseColor("#95A5A6")
    };
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Symbole (Modus SYMBOLS)
    private final String[] symbols = new String[]{"●","■","▲","◆","★","✚","✖","⬟","⬢"};
    private void drawSpecularHighlight(Canvas c, RectF r, boolean dimmed) {
        float radius = r.width() * 0.5f;
        // Position des Highlights (leicht nach rechts/oben versetzt)
        float cx = r.right - radius * 0.35f;
        float cy = r.top   + radius * 0.35f;
        // Größe des Highlights
        float hr = radius * 0.55f;

        int baseAlpha = dimmed ? 60 : 140; // bei gedimmten Zellen schwächer

        RadialGradient g = new RadialGradient(
                cx, cy, hr,
                new int[] { Color.argb(baseAlpha, 255,255,255), Color.argb(0, 255,255,255) },
                new float[] { 0f, 1f },
                Shader.TileMode.CLAMP
        );
        highlightPaint.setShader(g);

        int save = c.save();
        // Nur innerhalb der Bubble zeichnen (Crescent-Effekt am Rand)
        Path clip = new Path();
        clip.addOval(r, Path.Direction.CW);
        c.clipPath(clip);
        c.drawCircle(cx, cy, hr, highlightPaint);
        c.restoreToCount(save);

        // Shader zurücksetzen, damit er nicht die nächste Zelle beeinflusst
        highlightPaint.setShader(null);
    }
    public BoardView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }
    public BoardView(Context ctx) { super(ctx); init(); }

    private void init() {
        setWillNotDraw(false);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(2));
        borderPaint.setColor(Color.WHITE);

        symbolPaint.setColor(Color.WHITE);
        symbolPaint.setTextAlign(Paint.Align.CENTER);
        highlightPaint.setStyle(Paint.Style.FILL);
        gapPx = dp(2);
    }
    public void setSymbolColor(@ColorInt int color) {
        this.symbolColor = color;
        invalidate();
    }
    public void setOnCellTapListener(OnCellTapListener l) { this.listener = l; }

    public void setState(GameState s) {
        this.state = s;
        computeLayout(getWidth(), getHeight());
        requestLayout();
        invalidate();
    }

    public void setVisualMode(AppSettings.VisualMode mode) {
        this.visualMode = mode;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeLayout(w, h);
    }

    private void computeLayout(int w, int h) {
        if (state == null || state.boardSnapshot == null) return;
        int cols = state.boardSnapshot.getWidth();
        int rows = state.boardSnapshot.getHeight();

        int margin = dp(12);
        int availW = w - 2 * margin - (cols - 1) * gapPx;
        int availH = h - 2 * margin - (rows - 1) * gapPx;
        int byW = availW / cols;
        int byH = availH / rows;

        cellSizePx = Math.max(18, Math.min(Math.min(byW, byH), 80));
        leftPx = (w - (cols * cellSizePx + (cols - 1) * gapPx)) / 2;
        topPx  = (h - (rows * cellSizePx + (rows - 1) * gapPx)) / 2;

        // Symbol-Textgröße passend zur Blase
        symbolPaint.setTextSize(cellSizePx * 0.6f);
    }

    @Override
    protected void onDraw(@NonNull Canvas c) {
        super.onDraw(c);
        if (state == null || state.boardSnapshot == null) return;
        if (cellSizePx <= 0) computeLayout(getWidth(), getHeight());

        int cols = state.boardSnapshot.getWidth();
        int rows = state.boardSnapshot.getHeight();

        // Auswahl als Set
        @SuppressLint("DrawAllocation") Set<Integer> sel = new HashSet<>();
        for (int v : state.selected) sel.add(v);

        // Hintergrund
        c.drawColor(Color.parseColor("#121212"));

        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                int v = state.boardSnapshot.get(x, y);
                int cx = leftPx + x * (cellSizePx + gapPx);
                int cy = topPx + y * (cellSizePx + gapPx);
                @SuppressLint("DrawAllocation") RectF r = new RectF(cx, cy, cx + cellSizePx, cy + cellSizePx);

                if (v != BubbleBreakerEngine.EMPTY) {
                    boolean isSelected = sel.contains(y * cols + x);

                    switch (visualMode) {
                        case COLOR: {
                            int color = palette[Math.floorMod(v, palette.length)];
                            bubblePaint.setStyle(Paint.Style.FILL);
                            bubblePaint.setColor(color);

                            boolean dimmed = (state.selected.length > 0 && !isSelected);
                            bubblePaint.setAlpha(dimmed ? 100 : 255);

                            // Basis-Bubble
                            c.drawOval(r, bubblePaint);

                            // Glanz oben rechts
                            drawSpecularHighlight(c, r, dimmed);
                            break;
                        }

                        case SYMBOLS: {
                            // neutraler Grauton, symbolische Kennzeichnung
                            bubblePaint.setStyle(Paint.Style.FILL);
                            bubblePaint.setColor(Color.parseColor("#DDDDDD"));
                            bubblePaint.setAlpha((state.selected.length > 0 && !isSelected) ? 100 : 255);
                            c.drawOval(r, bubblePaint);

                            // Symbol mittig
                            String sym = symbols[Math.floorMod(v, symbols.length)];
                            Paint.FontMetrics fm = symbolPaint.getFontMetrics();
                            float tx = r.centerX();
                            float ty = r.centerY() - (fm.ascent + fm.descent) / 2f;
                            symbolPaint.setColor(symbolColor);
                            symbolPaint.setAlpha((state.selected.length > 0 && !isSelected) ? 100 : 255);

                            c.drawText(sym, tx, ty, symbolPaint);
                            break;
                        }
                        case PATTERNS: {
                            // dunkler Hintergrund für Kontrast
                            bubblePaint.setStyle(Paint.Style.FILL);
                            bubblePaint.setColor(Color.parseColor("#BBBBBB"));
                            bubblePaint.setAlpha((state.selected.length > 0 && !isSelected) ? 100 : 255);
                            c.drawOval(r, bubblePaint);

                            // Muster weiß zeichnen
                            drawPattern(c, r, Math.floorMod(v, 5));
                            break;
                        }
                    }

                    // Selektionsrahmen
                    if (isSelected) c.drawOval(r, borderPaint);
// SPECIAL-Overlay: kleiner Stern oben links in der Bubble
                    // SPECIAL-Overlay: kleiner Stern oben links in der Bubble
                    if (state.boardSnapshot.isSpecial(x, y)) {
                        @SuppressLint("DrawAllocation") Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(Color.WHITE);
                        p.setAlpha(200);

                        float rad   = r.width()  * 0.18f;                 // Radius des Sterns
                        float cxStar = r.left + r.width()  * 0.28f;       // Position in der Bubble
                        float cyStar = r.top  + r.height() * 0.30f;

                        @SuppressLint("DrawAllocation") Path star = new Path();
                        int spikes = 5;
                        double rot = Math.PI / 2 * 3;
                        float step = (float) Math.PI / spikes;

                        star.moveTo(cxStar, cyStar - rad);
                        for (int i = 0; i < spikes; i++) {
                            star.lineTo((float)(cxStar + Math.cos(rot) * rad),        (float)(cyStar + Math.sin(rot) * rad));
                            rot += step;
                            star.lineTo((float)(cxStar + Math.cos(rot) * (rad * 0.5f)), (float)(cyStar + Math.sin(rot) * (rad * 0.5f)));
                            rot += step;
                        }
                        star.close();
                        c.drawPath(star, p);
                    }



                } else {
                    // leerer Slot leicht sichtbar
                    bubblePaint.setStyle(Paint.Style.FILL);
                    bubblePaint.setColor(Color.argb(20, 255, 255, 255));
                    c.drawOval(r, bubblePaint);
                }
            }
        }
    }

    private void drawPattern(Canvas c, RectF r, int kind) {
        // Oval clippen, dann Linien zeichnen
        Path clip = new Path();
        clip.addOval(r, Path.Direction.CW);
        int save = c.save();
        c.clipPath(clip);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2));
        p.setColor(Color.BLACK);
        float step = dp(6);

        switch (kind) {
            case 0: // /
                for (float x = r.left - r.height(); x < r.right + r.height(); x += step) {
                    c.drawLine(x, r.bottom, x + r.height(), r.top, p);
                }
                break;
            case 1: // \
                for (float x = r.left; x < r.right + r.height(); x += step) {
                    c.drawLine(x, r.top, x - r.height(), r.bottom, p);
                }
                break;
            case 2: // horizontal
                for (float y = r.top; y <= r.bottom; y += step) {
                    c.drawLine(r.left, y, r.right, y, p);
                }
                break;
            case 3: // vertikal
                for (float x = r.left; x <= r.right; x += step) {
                    c.drawLine(x, r.top, x, r.bottom, p);
                }
                break;
            case 4: // Kreuzschraffur (kombiniert)
                for (float x = r.left - r.height(); x < r.right + r.height(); x += step) {
                    c.drawLine(x, r.bottom, x + r.height(), r.top, p);
                }
                for (float x = r.left; x < r.right + r.height(); x += step) {
                    c.drawLine(x, r.top, x - r.height(), r.bottom, p);
                }
                break;
        }
        c.restoreToCount(save);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        if (state == null || state.boardSnapshot == null) return true;
        if (cellSizePx <= 0) return true;

        int cols = state.boardSnapshot.getWidth();
        int rows = state.boardSnapshot.getHeight();

        float x = event.getX(), y = event.getY();
        int gridW = cols * cellSizePx + (cols - 1) * gapPx;
        int gridH = rows * cellSizePx + (rows - 1) * gapPx;

        if (x < leftPx || y < topPx || x > leftPx + gridW || y > topPx + gridH) return true;

        int col = (int) ((x - leftPx) / (cellSizePx + gapPx));
        int row = (int) ((y - topPx) / (cellSizePx + gapPx));
        if (col >= 0 && col < cols && row >= 0 && row < rows) {
            if (listener != null) listener.onCellTapped(col, row);
        }
        return true;
    }

    private int dp(int dp) {
        float d = getResources().getDisplayMetrics().density;
        return Math.round(dp * d);
    }
}
