package com.example.bubbles.ui;

public final class AppSettings {
    public enum VisualMode { COLOR, SYMBOLS, PATTERNS }
    private VisualMode visualMode = VisualMode.COLOR;

    public VisualMode getVisualMode() { return visualMode; }
    public void setVisualMode(VisualMode mode) { this.visualMode = mode; }
}
