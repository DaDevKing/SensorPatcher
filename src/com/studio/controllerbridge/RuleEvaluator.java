package com.studio.controllerbridge;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RuleEvaluator {
    private final Map<String, RuleState> states = new HashMap<String, RuleState>();

    public RuleState getState(PatchRule rule) {
        RuleState s = states.get(rule.id);
        if (s == null) {
            s = new RuleState();
            states.put(rule.id, s);
        }
        return s;
    }

    public void clear() {
        states.clear();
    }

    public void evaluateAll(List<PatchRule> rules, SensorFrame frame) {
        for (int i = 0; i < rules.size(); i++) {
            evaluate(rules.get(i), frame);
        }
    }

    public RuleState evaluate(PatchRule rule, SensorFrame frame) {
        RuleState state = getState(rule);
        state.firedNow = false;
        state.changedNow = false;
        if (rule == null || !rule.enabled || frame == null) return state;
        float value = frame.getValue(rule.sensor, rule.axis);
        state.lastInput = value;
        if (PatchRule.TYPE_THRESHOLD.equals(rule.type)) {
            evaluateThreshold(rule, state, value, frame.timestampMs);
        } else {
            evaluateRange(rule, state, value);
        }
        return state;
    }

    private void evaluateThreshold(PatchRule rule, RuleState state, float value, long nowMs) {
        boolean condition = value > rule.threshold;
        if (condition) {
            if (state.conditionStartMs < 0) state.conditionStartMs = nowMs;
            long elapsed = nowMs - state.conditionStartMs;
            if (!state.thresholdActive && elapsed >= Math.max(0, rule.holdMs)) {
                state.thresholdActive = true;
                state.firedNow = true;
                state.changedNow = true;
            }
        } else {
            if (state.thresholdActive) {
                state.thresholdActive = false;
                state.changedNow = true;
            }
            state.conditionStartMs = -1;
        }
        state.mappedValue = state.thresholdActive ? 1f : 0f;
    }

    private void evaluateRange(PatchRule rule, RuleState state, float value) {
        float mapped = mapRange(value, rule.inMin, rule.inMax, rule.deadzone, rule.outMin, rule.outMax);
        if (Math.abs(mapped - state.mappedValue) > 0.0001f) {
            state.mappedValue = mapped;
            state.changedNow = true;
        }
    }

    public static float mapRange(float value, float inMin, float inMax, float deadzone, float outMin, float outMax) {
        if (inMax == inMin) return outMin;
        float inCenter = (inMin + inMax) / 2f;
        float dz = Math.abs(deadzone);
        if (Math.abs(value - inCenter) <= dz) {
            value = inCenter;
        }
        float clamped = clamp(value, Math.min(inMin, inMax), Math.max(inMin, inMax));
        float normalized = (clamped - inMin) / (inMax - inMin);
        float out = outMin + normalized * (outMax - outMin);
        return clamp(out, Math.min(outMin, outMax), Math.max(outMin, outMax));
    }

    public static float clamp(float v, float min, float max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }
}
