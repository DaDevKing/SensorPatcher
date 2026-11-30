package com.studio.controllerbridge;

import java.util.ArrayList;
import java.util.List;

public class CodeGeneratorTest {
    public void testArduinoGeneratorProducesValidStructure() {
        List<PatchRule> rules = sampleRules();
        String code = new ArduinoCodeGenerator().generate(rules);
        TestRunner.assertContains(code, "void setup()", "arduino setup");
        TestRunner.assertContains(code, "void loop()", "arduino loop");
        TestRunner.assertContains(code, "millis()", "arduino millis");
        TestRunner.assertContains(code, "constrain(", "arduino constrain");
        TestRunner.assertContains(code, "map(", "arduino map");
        TestRunner.assertContains(code, "sp_mapRange", "arduino mapRange");
        TestRunner.assertTrue(code.indexOf("TODO") < 0, "arduino should not contain TODO");
        TestRunner.assertContains(code, "servoPin9", "arduino target var");
    }

    public void testPythonGeneratorProducesRunnableStructure() {
        List<PatchRule> rules = sampleRules();
        String code = new PythonCodeGenerator().generate(rules);
        TestRunner.assertContains(code, "def evaluate_rules", "python eval");
        TestRunner.assertContains(code, "def main():", "python main");
        TestRunner.assertContains(code, "if __name__ == '__main__':", "python entry");
        TestRunner.assertContains(code, "sp_map_range", "python map");
        TestRunner.assertContains(code, "servoPin9", "python target var");
        TestRunner.assertContains(code, "time.sleep(0.05)", "python sampling");
    }

    private static List<PatchRule> sampleRules() {
        List<PatchRule> rules = new ArrayList<PatchRule>();
        PatchRule t = PatchRule.defaultThreshold();
        t.targetVar = "trigger";
        t.holdMs = 250;
        PatchRule r = PatchRule.defaultRange();
        r.targetVar = "servoPin9";
        r.deadzone = 1.5f;
        r.inMin = -45f; r.inMax = 45f; r.outMin = 0f; r.outMax = 180f;
        rules.add(t);
        rules.add(r);
        return rules;
    }
}
