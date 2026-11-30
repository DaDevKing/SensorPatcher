package com.studio.controllerbridge;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class PresetStore {
    private static final String PREF = "sensor_patcher";
    private static final String KEY_RULES = "rules_json";
    private final SharedPreferences prefs;

    public PresetStore(Context ctx) {
        prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public void saveRules(List<PatchRule> rules) {
        JSONArray arr = new JSONArray();
        try {
            for (int i = 0; i < rules.size(); i++) arr.put(rules.get(i).toJson());
        } catch (JSONException ignored) { }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply();
    }

    public List<PatchRule> loadRules() {
        String json = prefs.getString(KEY_RULES, "");
        List<PatchRule> out = new ArrayList<PatchRule>();
        if (json == null || json.trim().length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                out.add(PatchRule.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) { }
        return out;
    }
}
