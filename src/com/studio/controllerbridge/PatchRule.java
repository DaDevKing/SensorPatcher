package com.studio.controllerbridge;

import org.json.JSONException;
import org.json.JSONObject;

public class PatchRule {
    public static final String TYPE_THRESHOLD = "THRESHOLD";
    public static final String TYPE_RANGE = "RANGE";

    public String id;
    public String name;
    public String type;
    public String sensor;
    public String axis;
    public float threshold;
    public int holdMs;
    public float inMin;
    public float inMax;
    public float deadzone;
    public float outMin;
    public float outMax;
    public String targetVar;
    public boolean enabled;

    public PatchRule() {
        id = Long.toString(System.currentTimeMillis());
        name = "Rule";
        type = TYPE_THRESHOLD;
        sensor = "ACCEL";
        axis = "x";
        threshold = 5.0f;
        holdMs = 500;
        inMin = -10f;
        inMax = 10f;
        deadzone = 0f;
        outMin = 0f;
        outMax = 180f;
        targetVar = "servoPin9";
        enabled = true;
    }

    public static PatchRule defaultThreshold() {
        PatchRule r = new PatchRule();
        r.name = "Shake Trigger";
        r.type = TYPE_THRESHOLD;
        r.sensor = "ACCEL";
        r.axis = "x";
        r.threshold = 6.0f;
        r.holdMs = 300;
        r.targetVar = "trigger";
        return r;
    }

    public static PatchRule defaultRange() {
        PatchRule r = new PatchRule();
        r.name = "Tilt Servo";
        r.type = TYPE_RANGE;
        r.sensor = "ORIENT";
        r.axis = "pitch";
        r.inMin = -45f;
        r.inMax = 45f;
        r.deadzone = 2f;
        r.outMin = 0f;
        r.outMax = 180f;
        r.targetVar = "servoPin9";
        return r;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("type", type);
        o.put("sensor", sensor);
        o.put("axis", axis);
        o.put("threshold", threshold);
        o.put("holdMs", holdMs);
        o.put("inMin", inMin);
        o.put("inMax", inMax);
        o.put("deadzone", deadzone);
        o.put("outMin", outMin);
        o.put("outMax", outMax);
        o.put("targetVar", targetVar);
        o.put("enabled", enabled);
        return o;
    }

    public static PatchRule fromJson(JSONObject o) {
        PatchRule r = new PatchRule();
        r.id = o.optString("id", r.id);
        r.name = o.optString("name", r.name);
        r.type = o.optString("type", r.type);
        r.sensor = o.optString("sensor", r.sensor);
        r.axis = o.optString("axis", r.axis);
        r.threshold = (float) o.optDouble("threshold", r.threshold);
        r.holdMs = o.optInt("holdMs", r.holdMs);
        r.inMin = (float) o.optDouble("inMin", r.inMin);
        r.inMax = (float) o.optDouble("inMax", r.inMax);
        r.deadzone = (float) o.optDouble("deadzone", r.deadzone);
        r.outMin = (float) o.optDouble("outMin", r.outMin);
        r.outMax = (float) o.optDouble("outMax", r.outMax);
        r.targetVar = o.optString("targetVar", r.targetVar);
        r.enabled = o.optBoolean("enabled", r.enabled);
        return r;
    }

    public PatchRule copy() {
        try {
            return fromJson(toJson());
        } catch (JSONException e) {
            return defaultThreshold();
        }
    }
}
