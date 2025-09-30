package com.example.bubbles.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Verwaltet Top-5-Highscores in SharedPreferences. */
public final class HighscoreStore {
    private static final String PREFS_NAME = "bubbles_prefs";
    private static final String KEY_TOP5 = "top5_scores_v1";
    private static final int MAX = 5;

    private final SharedPreferences prefs;

    public HighscoreStore(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Gibt eine abwärts sortierte Liste (max. 5 Einträge) zurück. */
    public List<Integer> getTop5() {
        String json = prefs.getString(KEY_TOP5, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            List<Integer> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) out.add(arr.getInt(i));
            return out;
        } catch (JSONException e) {
            return Collections.emptyList();
        }
    }

    /** Fügt Score ein, hält abwärts sortiert, schneidet auf 5.
     *  @return Rang (0-basiert) wenn in Top-5, sonst -1.
     */
    public int addScoreAndReturnRank(int score) {
        List<Integer> top = new ArrayList<>(getTop5());
        int pos = 0;
        while (pos < top.size() && score < top.get(pos)) pos++; // abwärts sortiert
        if (pos < MAX) {
            top.add(pos, score);
            if (top.size() > MAX) top = top.subList(0, MAX);
            save(top);
            return pos;
        } else if (top.size() < MAX) { // Liste kleiner als 5 → anhängen
            top.add(score);
            save(top);
            return top.size() - 1;
        }
        return -1;
    }

    public void clear() { save(new ArrayList<>()); }

    private void save(List<Integer> list) {
        JSONArray arr = new JSONArray();
        for (Integer v : list) arr.put(v);
        prefs.edit().putString(KEY_TOP5, arr.toString()).apply();
    }
}
