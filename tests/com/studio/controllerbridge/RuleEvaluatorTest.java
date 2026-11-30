package com.studio.controllerbridge;

public class RuleEvaluatorTest {
    public void testThresholdHoldAndRelease() {
        RuleEvaluator ev = new RuleEvaluator();
        PatchRule r = PatchRule.defaultThreshold();
        r.threshold = 5f;
        r.holdMs = 300;
        r.sensor = "ACCEL"; r.axis = "x";
        SensorFrame f1 = frame(0, 6f);
        RuleState s1 = ev.evaluate(r, f1);
        TestRunner.assertTrue(!s1.thresholdActive, "should not fire immediately");
        RuleState s2 = ev.evaluate(r, frame(200, 6f));
        TestRunner.assertTrue(!s2.thresholdActive, "should not fire before hold");
        RuleState s3 = ev.evaluate(r, frame(350, 6f));
        TestRunner.assertTrue(s3.thresholdActive, "should fire after hold");
        RuleState s4 = ev.evaluate(r, frame(500, 1f));
        TestRunner.assertTrue(!s4.thresholdActive, "should clear when below threshold");
    }

    public void testRangeMappingClampAndDeadzone() {
        float outCenter = RuleEvaluator.mapRange(2f, -10f, 10f, 3f, 0f, 180f);
        TestRunner.assertEquals(90f, outCenter, 0.01f, "deadzone should map to center");

        float outHigh = RuleEvaluator.mapRange(20f, -10f, 10f, 0f, 0f, 180f);
        TestRunner.assertEquals(180f, outHigh, 0.01f, "should clamp high");

        float outLow = RuleEvaluator.mapRange(-20f, -10f, 10f, 0f, 0f, 180f);
        TestRunner.assertEquals(0f, outLow, 0.01f, "should clamp low");

        float outMid = RuleEvaluator.mapRange(0f, -10f, 10f, 0f, 0f, 180f);
        TestRunner.assertEquals(90f, outMid, 0.01f, "mid should map to mid");
    }

    public void testRangeStateChangeDetection() {
        RuleEvaluator ev = new RuleEvaluator();
        PatchRule r = PatchRule.defaultRange();
        r.sensor = "ACCEL"; r.axis = "x";
        r.inMin = -10; r.inMax = 10; r.outMin = 0; r.outMax = 100; r.deadzone = 0;
        RuleState s1 = ev.evaluate(r, frame(0, 0f));
        TestRunner.assertTrue(s1.changedNow, "first eval should change");
        RuleState s2 = ev.evaluate(r, frame(50, 0f));
        TestRunner.assertTrue(!s2.changedNow, "same input should not change");
        RuleState s3 = ev.evaluate(r, frame(100, 5f));
        TestRunner.assertTrue(s3.changedNow, "different input should change");
    }

    private static SensorFrame frame(long ts, float ax) {
        return new SensorFrame(ts, ax, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, true);
    }
}
