package com.studio.controllerbridge;

public class RuleState {
    public boolean thresholdActive;
    public long conditionStartMs = -1;
    public float mappedValue;
    public float lastInput;
    public boolean firedNow;
    public boolean changedNow;

    public void reset() {
        thresholdActive = false;
        conditionStartMs = -1;
        mappedValue = 0f;
        lastInput = 0f;
        firedNow = false;
        changedNow = false;
    }
}
