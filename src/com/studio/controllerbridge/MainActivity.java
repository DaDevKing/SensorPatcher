package com.studio.controllerbridge;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener {
    private static final int REQ_STORAGE = 1001;
    private SensorManager sensorManager;
    private Sensor accelSensor;
    private Sensor gyroSensor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final RuleEvaluator evaluator = new RuleEvaluator();
    private final ArduinoCodeGenerator arduinoGen = new ArduinoCodeGenerator();
    private final PythonCodeGenerator pythonGen = new PythonCodeGenerator();
    private PresetStore presetStore;

    private final float[] accel = new float[]{0f, 0f, 0f};
    private final float[] gyro = new float[]{0f, 0f, 0f};
    private float pitch, roll, tilt;
    private boolean simMode = false;
    private long lastEmitMs = 0;
    private long simStartMs = 0;

    private final List<PatchRule> rules = new ArrayList<PatchRule>();
    private int selectedRuleIndex = -1;

    private TextView sensorValuesText;
    private TextView ruleStatusText;
    private WaveformView waveformView;
    private Spinner sensorSpinner;
    private Switch simSwitch;
    private LinearLayout rulesContainer;
    private TextView codeText;
    private TextView codeTitle;
    private boolean showArduino = true;
    private boolean suppressEditorApply = false;

    // Rule editor views
    private EditText nameEdit;
    private Spinner typeSpinner;
    private Spinner ruleSensorSpinner;
    private Spinner axisSpinner;
    private TextView thresholdLabel, holdLabel, inMinLabel, inMaxLabel, deadzoneLabel, outMinLabel, outMaxLabel;
    private SeekBar thresholdSeek, holdSeek, inMinSeek, inMaxSeek, deadzoneSeek, outMinSeek, outMaxSeek;
    private EditText targetEdit;
    private LinearLayout thresholdBlock;
    private LinearLayout rangeBlock;

    private final Runnable simRunnable = new Runnable() {
        @Override
        public void run() {
            if (simMode) {
                long now = System.currentTimeMillis();
                float t = (now - simStartMs) / 1000f;
                accel[0] = (float) (Math.sin(t * 1.4f) * 8f);
                accel[1] = (float) (Math.cos(t * 1.1f) * 4f);
                accel[2] = 9.8f + (float) (Math.sin(t * 0.7f) * 1.5f);
                gyro[0] = (float) Math.sin(t * 1.3f);
                gyro[1] = (float) Math.cos(t * 0.9f);
                gyro[2] = (float) (Math.sin(t * 0.4f) * 0.5f);
                updateOrientationFromAccel();
                emitFrame(now, true);
                handler.postDelayed(this, 40);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            // Set root view immediately so launch never shows a blank screen.
            LinearLayout bootRoot = new LinearLayout(this);
            bootRoot.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(12);
            bootRoot.setPadding(pad, pad, pad, pad);
            TextView bootText = new TextView(this);
            bootText.setText("Loading SensorPatcher...");
            bootRoot.addView(bootText);
            setContentView(bootRoot);

            setTitle("SensorPatcher");
            presetStore = new PresetStore(this);
            try {
                sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
                if (sensorManager != null) {
                    accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                    gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
                }
            } catch (Exception se) {
                sensorManager = null; accelSensor = null; gyroSensor = null;
            }
            buildUi();
            loadOrSeedRules();
            refreshRuleList();
            selectRule(rules.isEmpty() ? -1 : 0);
            updateCode();
            ensureStoragePermission();
        } catch (Throwable t) {
            showFatalError(t);
        }
    }

    private void showFatalError(Throwable t) {
        try {
            LinearLayout err = new LinearLayout(this);
            err.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(16);
            err.setPadding(pad, pad, pad, pad);
            TextView title = new TextView(this);
            title.setText("SensorPatcher startup error");
            title.setTextSize(20f);
            err.addView(title);
            TextView msg = new TextView(this);
            msg.setText(String.valueOf(t) + "\n\n" + android.util.Log.getStackTraceString(t));
            msg.setTextSize(12f);
            msg.setTextIsSelectable(true);
            ScrollView sv = new ScrollView(this);
            sv.addView(msg);
            err.addView(sv);
            setContentView(err);
        } catch (Throwable ignored) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerSensors();
        if (simMode) startSim();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) sensorManager.unregisterListener(this);
        handler.removeCallbacks(simRunnable);
    }

    private void registerSensors() {
        if (sensorManager == null) return;
        sensorManager.unregisterListener(this);
        if (accelSensor != null) sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME);
        if (gyroSensor != null) sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
    }

    private void startSim() {
        simStartMs = System.currentTimeMillis();
        handler.removeCallbacks(simRunnable);
        handler.post(simRunnable);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(12);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        root.addView(sectionTitle("Live Sensor Engine"));
        simSwitch = new Switch(this);
        simSwitch.setText("Simulated Wave Mode");
        simSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                simMode = isChecked;
                if (simMode) startSim(); else handler.removeCallbacks(simRunnable);
            }
        });
        root.addView(simSwitch);

        sensorSpinner = spinner(new String[]{"Accelerometer", "Gyroscope", "Orientation", "Simulated Wave"}, new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { updateWaveRange(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        root.addView(labeledRow("Active sensor", sensorSpinner));

        sensorValuesText = new TextView(this);
        sensorValuesText.setTextSize(14f);
        sensorValuesText.setTypeface(android.graphics.Typeface.MONOSPACE);
        sensorValuesText.setText("ax=0 ay=0 az=0\ngx=0 gy=0 gz=0\npitch=0 roll=0 tilt=0");
        root.addView(sensorValuesText);

        waveformView = new WaveformView(this);
        LinearLayout.LayoutParams waveLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(140));
        waveLp.topMargin = dp(8);
        waveformView.setLayoutParams(waveLp);
        waveformView.setBackgroundColor(0xFF111111);
        root.addView(waveformView);
        updateWaveRange();

        root.addView(sectionTitle("Patch Rules"));
        ruleStatusText = new TextView(this);
        ruleStatusText.setText("No rule events yet.");
        ruleStatusText.setTextColor(0xFF00695C);
        root.addView(ruleStatusText);

        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        Button addThr = new Button(this); addThr.setText("Add Threshold");
        Button addRange = new Button(this); addRange.setText("Add Range");
        addThr.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { addRule(PatchRule.defaultThreshold()); } });
        addRange.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { addRule(PatchRule.defaultRange()); } });
        addRow.addView(addThr, rowLp(1f)); addRow.addView(addRange, rowLp(1f));
        root.addView(addRow);

        Button savePreset = new Button(this); savePreset.setText("Save Preset");
        Button loadPreset = new Button(this); loadPreset.setText("Load Preset");
        LinearLayout presetRow = new LinearLayout(this); presetRow.setOrientation(LinearLayout.HORIZONTAL);
        savePreset.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { presetStore.saveRules(rules); toast("Preset saved"); } });
        loadPreset.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { loadPreset(); } });
        presetRow.addView(savePreset, rowLp(1f)); presetRow.addView(loadPreset, rowLp(1f));
        root.addView(presetRow);

        rulesContainer = new LinearLayout(this);
        rulesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(rulesContainer);

        root.addView(sectionTitle("Edit Selected Rule"));
        nameEdit = new EditText(this); nameEdit.setHint("Rule name");
        root.addView(labeledRow("Name", nameEdit));
        typeSpinner = spinner(new String[]{"THRESHOLD", "RANGE"}, new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { updateEditorVisibility(); applyEditorToRule(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        root.addView(labeledRow("Type", typeSpinner));
        ruleSensorSpinner = spinner(new String[]{"ACCEL", "GYRO", "ORIENT", "WAVE"}, new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { updateAxisSpinner(); applyEditorToRule(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        root.addView(labeledRow("Sensor", ruleSensorSpinner));
        axisSpinner = spinner(new String[]{"x", "y", "z"}, null);
        axisSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { applyEditorToRule(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        root.addView(labeledRow("Axis", axisSpinner));

        thresholdBlock = new LinearLayout(this); thresholdBlock.setOrientation(LinearLayout.VERTICAL);
        thresholdLabel = new TextView(this); thresholdSeek = makeSeek(2000, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        holdLabel = new TextView(this); holdSeek = makeSeek(3000, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        thresholdBlock.addView(thresholdLabel); thresholdBlock.addView(thresholdSeek);
        thresholdBlock.addView(holdLabel); thresholdBlock.addView(holdSeek);
        root.addView(thresholdBlock);

        rangeBlock = new LinearLayout(this); rangeBlock.setOrientation(LinearLayout.VERTICAL);
        inMinLabel = new TextView(this); inMinSeek = makeSeek(2000, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        inMaxLabel = new TextView(this); inMaxSeek = makeSeek(2000, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        deadzoneLabel = new TextView(this); deadzoneSeek = makeSeek(500, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        outMinLabel = new TextView(this); outMinSeek = makeSeek(4095, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        outMaxLabel = new TextView(this); outMaxSeek = makeSeek(4095, new Runnable() { @Override public void run() { refreshEditorLabels(); if (!suppressEditorApply) applyEditorToRule(); } });
        rangeBlock.addView(inMinLabel); rangeBlock.addView(inMinSeek);
        rangeBlock.addView(inMaxLabel); rangeBlock.addView(inMaxSeek);
        rangeBlock.addView(deadzoneLabel); rangeBlock.addView(deadzoneSeek);
        rangeBlock.addView(outMinLabel); rangeBlock.addView(outMinSeek);
        rangeBlock.addView(outMaxLabel); rangeBlock.addView(outMaxSeek);
        root.addView(rangeBlock);
        refreshEditorLabels();

        targetEdit = new EditText(this); targetEdit.setHint("target variable / pin name");
        targetEdit.setSingleLine(true);
        root.addView(labeledRow("Target", targetEdit));

        LinearLayout ruleActionRow = new LinearLayout(this); ruleActionRow.setOrientation(LinearLayout.HORIZONTAL);
        Button applyBtn = new Button(this); applyBtn.setText("Apply");
        Button deleteBtn = new Button(this); deleteBtn.setText("Delete");
        applyBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { applyEditorToRule(); toast("Rule applied"); } });
        deleteBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { deleteSelectedRule(); } });
        ruleActionRow.addView(applyBtn, rowLp(1f)); ruleActionRow.addView(deleteBtn, rowLp(1f));
        root.addView(ruleActionRow);

        root.addView(sectionTitle("Live Code Generator"));
        LinearLayout codeModeRow = new LinearLayout(this); codeModeRow.setOrientation(LinearLayout.HORIZONTAL);
        Button arduinoBtn = new Button(this); arduinoBtn.setText("Arduino .ino");
        Button pythonBtn = new Button(this); pythonBtn.setText("Python .py");
        arduinoBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showArduino = true; updateCode(); } });
        pythonBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showArduino = false; updateCode(); } });
        codeModeRow.addView(arduinoBtn, rowLp(1f)); codeModeRow.addView(pythonBtn, rowLp(1f));
        root.addView(codeModeRow);

        LinearLayout exportRow = new LinearLayout(this); exportRow.setOrientation(LinearLayout.HORIZONTAL);
        Button copyBtn = new Button(this); copyBtn.setText("Copy Code");
        Button exportBtn = new Button(this); exportBtn.setText("Export File");
        copyBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { copyCode(); } });
        exportBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { exportCode(); } });
        exportRow.addView(copyBtn, rowLp(1f)); exportRow.addView(exportBtn, rowLp(1f));
        root.addView(exportRow);

        codeTitle = new TextView(this); codeTitle.setText("Arduino C++ (.ino)");
        codeTitle.setTextSize(16f);
        root.addView(codeTitle);
        codeText = new TextView(this);
        codeText.setTypeface(android.graphics.Typeface.MONOSPACE);
        codeText.setTextSize(12f);
        codeText.setTextIsSelectable(true);
        codeText.setBackgroundColor(0xFFEFEFEF);
        codeText.setPadding(dp(8), dp(8), dp(8), dp(8));
        root.addView(codeText);

        TextView footer = new TextView(this);
        footer.setText("Made by Jett Shoffeitt");
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setTextSize(12f);
        footer.setTextColor(0xFF666666);
        footer.setPadding(0, dp(16), 0, dp(8));
        root.addView(footer);

        setContentView(scroll);
    }

    private void addRule(PatchRule rule) {
        rule.id = Long.toString(System.currentTimeMillis()) + "_" + rules.size();
        rules.add(rule);
        presetStore.saveRules(rules);
        refreshRuleList();
        selectRule(rules.size() - 1);
        updateCode();
    }

    private void loadOrSeedRules() {
        List<PatchRule> loaded = presetStore.loadRules();
        rules.clear();
        if (loaded.isEmpty()) {
            rules.add(PatchRule.defaultThreshold());
            rules.add(PatchRule.defaultRange());
            presetStore.saveRules(rules);
        } else {
            rules.addAll(loaded);
        }
    }

    private void loadPreset() {
        List<PatchRule> loaded = presetStore.loadRules();
        if (loaded.isEmpty()) { toast("No saved preset"); return; }
        rules.clear();
        rules.addAll(loaded);
        evaluator.clear();
        refreshRuleList();
        selectRule(rules.isEmpty() ? -1 : 0);
        updateCode();
        toast("Preset loaded");
    }

    private void refreshRuleList() {
        if (rulesContainer == null) return;
        rulesContainer.removeAllViews();
        for (int i = 0; i < rules.size(); i++) {
            final int idx = i;
            final PatchRule r = rules.get(i);
            if (r == null) continue;
            RuleState st = evaluator != null ? evaluator.getState(r) : new RuleState();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(8), dp(8), dp(8), dp(8));
            boolean active = (PatchRule.TYPE_THRESHOLD.equals(r.type) && st.thresholdActive) || (PatchRule.TYPE_RANGE.equals(r.type) && st.changedNow);
            row.setBackgroundColor(idx == selectedRuleIndex ? 0xFFBBDEFB : (active ? 0xFFFFF9C4 : 0xFFF5F5F5));
            TextView tv = new TextView(this);
            String status = PatchRule.TYPE_THRESHOLD.equals(r.type)
                    ? (st.thresholdActive ? "ACTIVE" : "inactive") + " in=" + fmt(st.lastInput)
                    : "out=" + fmt(st.mappedValue) + " in=" + fmt(st.lastInput);
            tv.setText(r.name + " [" + r.type + "] " + r.sensor + "." + r.axis + " -> " + r.targetVar + " | " + status);
            row.addView(tv);
            row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { selectRule(idx); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            rulesContainer.addView(row, lp);
        }
    }

    private void selectRule(int index) {
        selectedRuleIndex = index;
        if (index < 0 || index >= rules.size()) return;
        PatchRule r = rules.get(index);
        if (r == null) return;
        suppressEditorApply = true;
        try {
            if (nameEdit != null) nameEdit.setText(r.name);
            setSpinnerSelection(typeSpinner, r.type);
            setSpinnerSelection(ruleSensorSpinner, r.sensor);
            updateAxisSpinner();
            setSpinnerSelection(axisSpinner, r.axis);
            if (thresholdSeek != null) thresholdSeek.setProgress(floatToSeek(r.threshold, -20f, 20f, thresholdSeek.getMax()));
            if (holdSeek != null) holdSeek.setProgress(Math.max(0, Math.min(r.holdMs, holdSeek.getMax())));
            if (inMinSeek != null) inMinSeek.setProgress(floatToSeek(r.inMin, -180f, 180f, inMinSeek.getMax()));
            if (inMaxSeek != null) inMaxSeek.setProgress(floatToSeek(r.inMax, -180f, 180f, inMaxSeek.getMax()));
            if (deadzoneSeek != null) deadzoneSeek.setProgress(floatToSeek(r.deadzone, 0f, 50f, deadzoneSeek.getMax()));
            if (outMinSeek != null) outMinSeek.setProgress(floatToSeek(r.outMin, -1024f, 4095f, outMinSeek.getMax()));
            if (outMaxSeek != null) outMaxSeek.setProgress(floatToSeek(r.outMax, -1024f, 4095f, outMaxSeek.getMax()));
            if (targetEdit != null) targetEdit.setText(r.targetVar);
            updateEditorVisibility();
            refreshEditorLabels();
        } finally {
            suppressEditorApply = false;
        }
        refreshRuleList();
    }

    private void refreshEditorLabels() {
        if (thresholdLabel != null) thresholdLabel.setText(String.format(Locale.US, "Threshold: %.2f", seekToFloat(thresholdSeek, -20f, 20f)));
        if (holdLabel != null && holdSeek != null) holdLabel.setText("Hold ms: " + holdSeek.getProgress());
        if (inMinLabel != null) inMinLabel.setText(String.format(Locale.US, "inMin: %.2f", seekToFloat(inMinSeek, -180f, 180f)));
        if (inMaxLabel != null) inMaxLabel.setText(String.format(Locale.US, "inMax: %.2f", seekToFloat(inMaxSeek, -180f, 180f)));
        if (deadzoneLabel != null) deadzoneLabel.setText(String.format(Locale.US, "Deadzone: %.2f", seekToFloat(deadzoneSeek, 0f, 50f)));
        if (outMinLabel != null) outMinLabel.setText(String.format(Locale.US, "outMin: %.2f", seekToFloat(outMinSeek, -1024f, 4095f)));
        if (outMaxLabel != null) outMaxLabel.setText(String.format(Locale.US, "outMax: %.2f", seekToFloat(outMaxSeek, -1024f, 4095f)));
    }

    private void updateAxisSpinner() {
        if (ruleSensorSpinner == null || axisSpinner == null) return;
        String sensor = ruleSensorSpinner.getSelectedItem() == null ? "ACCEL" : String.valueOf(ruleSensorSpinner.getSelectedItem());
        String[] axes;
        if ("ORIENT".equals(sensor)) axes = new String[]{"pitch", "roll", "tilt"};
        else if ("WAVE".equals(sensor)) axes = new String[]{"wave"};
        else axes = new String[]{"x", "y", "z"};
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, axes);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        String prev = axisSpinner.getSelectedItem() == null ? "x" : String.valueOf(axisSpinner.getSelectedItem());
        axisSpinner.setAdapter(ad);
        setSpinnerSelection(axisSpinner, prev);
    }

    private void updateEditorVisibility() {
        boolean thr = typeSpinner != null && "THRESHOLD".equals(String.valueOf(typeSpinner.getSelectedItem()));
        if (thresholdBlock != null) thresholdBlock.setVisibility(thr ? View.VISIBLE : View.GONE);
        if (rangeBlock != null) rangeBlock.setVisibility(thr ? View.GONE : View.VISIBLE);
    }

    private void applyEditorToRule() {
        if (selectedRuleIndex < 0 || selectedRuleIndex >= rules.size()) return;
        PatchRule r = rules.get(selectedRuleIndex);
        if (r == null) return;
        if (nameEdit != null) r.name = safeText(nameEdit.getText().toString(), r.name);
        if (typeSpinner != null && typeSpinner.getSelectedItem() != null) r.type = String.valueOf(typeSpinner.getSelectedItem());
        if (ruleSensorSpinner != null && ruleSensorSpinner.getSelectedItem() != null) r.sensor = String.valueOf(ruleSensorSpinner.getSelectedItem());
        if (axisSpinner != null && axisSpinner.getSelectedItem() != null) r.axis = String.valueOf(axisSpinner.getSelectedItem());
        if (thresholdSeek != null) r.threshold = seekToFloat(thresholdSeek, -20f, 20f);
        if (holdSeek != null) r.holdMs = holdSeek.getProgress();
        if (inMinSeek != null) r.inMin = seekToFloat(inMinSeek, -180f, 180f);
        if (inMaxSeek != null) r.inMax = seekToFloat(inMaxSeek, -180f, 180f);
        if (deadzoneSeek != null) r.deadzone = seekToFloat(deadzoneSeek, 0f, 50f);
        if (outMinSeek != null) r.outMin = seekToFloat(outMinSeek, -1024f, 4095f);
        if (outMaxSeek != null) r.outMax = seekToFloat(outMaxSeek, -1024f, 4095f);
        if (targetEdit != null) r.targetVar = safeText(targetEdit.getText().toString(), r.targetVar);
        if (presetStore != null) presetStore.saveRules(rules);
        updateCode();
        refreshRuleList();
    }

    private void deleteSelectedRule() {
        if (selectedRuleIndex < 0 || selectedRuleIndex >= rules.size()) return;
        rules.remove(selectedRuleIndex);
        evaluator.clear();
        if (rules.isEmpty()) selectedRuleIndex = -1; else selectedRuleIndex = Math.min(selectedRuleIndex, rules.size() - 1);
        presetStore.saveRules(rules);
        refreshRuleList();
        if (selectedRuleIndex >= 0) selectRule(selectedRuleIndex);
        updateCode();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            accel[0] = event.values[0]; accel[1] = event.values[1]; accel[2] = event.values[2];
            updateOrientationFromAccel();
        } else if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            gyro[0] = event.values[0]; gyro[1] = event.values[1]; gyro[2] = event.values[2];
        }
        long now = System.currentTimeMillis();
        if (!simMode) emitFrame(now, false);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    private void updateOrientationFromAccel() {
        float ax = accel[0], ay = accel[1], az = accel[2];
        pitch = (float) Math.toDegrees(Math.atan2(-ax, Math.sqrt(ay * ay + az * az)));
        roll = (float) Math.toDegrees(Math.atan2(ay, az));
        tilt = (float) Math.toDegrees(Math.acos(Math.max(-1f, Math.min(1f, az / (float) Math.sqrt(ax * ax + ay * ay + az * az + 0.00001f)))));
    }

    private void emitFrame(long nowMs, boolean simulated) {
        if (nowMs - lastEmitMs < 40) return;
        lastEmitMs = nowMs;
        try {
            SensorFrame frame = new SensorFrame(nowMs, accel[0], accel[1], accel[2], gyro[0], gyro[1], gyro[2], pitch, roll, tilt, simulated);
            if (evaluator != null) evaluator.evaluateAll(rules, frame);
            updateLiveUi(frame);
        } catch (Throwable t) {
            if (ruleStatusText != null) ruleStatusText.setText("Frame error: " + t);
        }
    }

    private void updateLiveUi(SensorFrame frame) {
        if (frame == null) return;
        if (sensorValuesText != null) {
            sensorValuesText.setText(String.format(Locale.US,
                    "ax=%+.2f ay=%+.2f az=%+.2f\ngx=%+.2f gy=%+.2f gz=%+.2f\npitch=%+.1f roll=%+.1f tilt=%+.1f %s",
                    frame.ax, frame.ay, frame.az, frame.gx, frame.gy, frame.gz, frame.pitch, frame.roll, frame.tilt, frame.simulated ? "[SIM]" : ""));
        }
        String activeSensor = sensorSpinner != null && sensorSpinner.getSelectedItem() != null ? String.valueOf(sensorSpinner.getSelectedItem()) : "Accelerometer";
        float waveVal = 0f;
        if ("Accelerometer".equals(activeSensor)) waveVal = frame.ax;
        else if ("Gyroscope".equals(activeSensor)) waveVal = frame.gx;
        else if ("Orientation".equals(activeSensor)) waveVal = frame.pitch;
        else waveVal = frame.ax;
        if (waveformView != null) waveformView.addSample(waveVal);
        StringBuilder events = new StringBuilder();
        for (int i = 0; i < rules.size(); i++) {
            PatchRule r = rules.get(i);
            if (r == null) continue;
            RuleState st = evaluator != null ? evaluator.getState(r) : null;
            if (st == null) continue;
            if (PatchRule.TYPE_THRESHOLD.equals(r.type) && (st.firedNow || st.changedNow)) {
                events.append(r.name).append(st.thresholdActive ? " FIRED " : " cleared ").append("[").append(r.targetVar).append("] ");
            } else if (PatchRule.TYPE_RANGE.equals(r.type) && st.changedNow) {
                events.append(r.name).append(" -> ").append(fmt(st.mappedValue)).append(" ");
            }
        }
        if (ruleStatusText != null) {
            if (events.length() > 0) {
                ruleStatusText.setText("Events: " + events.toString());
                ruleStatusText.setTextColor(0xFFC62828);
            } else {
                ruleStatusText.setTextColor(0xFF00695C);
            }
        }
        refreshRuleList();
    }

    private void updateCode() {
        try {
            String code = showArduino ? arduinoGen.generate(rules) : pythonGen.generate(rules);
            if (codeTitle != null) codeTitle.setText(showArduino ? "Arduino C++ (.ino)" : "Python (.py)");
            if (codeText != null) codeText.setText(code);
        } catch (Throwable t) {
            if (codeText != null) codeText.setText("Code generation error: " + t);
        }
    }

    private void copyCode() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && codeText != null) {
                cm.setPrimaryClip(ClipData.newPlainText("SensorPatcherCode", codeText.getText().toString()));
                toast("Code copied");
            }
        } catch (Throwable t) { toast("Copy failed: " + t.getMessage()); }
    }

    private void exportCode() {
        ensureStoragePermission();
        String name = showArduino ? "sensor_patcher.ino" : "sensor_patcher.py";
        String content = codeText.getText().toString();
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) dir = getExternalFilesDir(null);
        if (dir == null) { toast("No export directory"); return; }
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        try {
            FileOutputStream fos = new FileOutputStream(out);
            fos.write(content.getBytes("UTF-8"));
            fos.close();
            toast("Exported: " + out.getAbsolutePath());
        } catch (Exception e) {
            toast("Export failed: " + e.getMessage());
        }
    }

    private void ensureStoragePermission() {
        try {
            if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28) {
                if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
                }
            }
        } catch (Throwable ignored) { }
    }

    private void updateWaveRange() {
        String s = String.valueOf(sensorSpinner.getSelectedItem());
        if ("Accelerometer".equals(s)) waveformView.setRange(-20f, 20f);
        else if ("Gyroscope".equals(s)) waveformView.setRange(-10f, 10f);
        else if ("Orientation".equals(s)) waveformView.setRange(-180f, 180f);
        else waveformView.setRange(-20f, 20f);
    }

    // UI helpers
    private TextView sectionTitle(String t) { TextView tv = new TextView(this); tv.setText(t); tv.setTextSize(20f); tv.setPadding(0, dp(12), 0, dp(6)); return tv; }
    private LinearLayout labeledRow(String label, View v) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(this); tv.setText(label); row.addView(tv); row.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6); row.setLayoutParams(lp); return row;
    }
    private Spinner spinner(String[] items, AdapterView.OnItemSelectedListener l) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        if (l != null) sp.setOnItemSelectedListener(l);
        return sp;
    }
    private SeekBar makeSeek(int max, final Runnable onChange) {
        SeekBar sb = new SeekBar(this); sb.setMax(max);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { if (onChange != null) onChange.run(); }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        return sb;
    }
    private LinearLayout.LayoutParams rowLp(float weight) { return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight); }
    private int dp(int v) { float d = getResources().getDisplayMetrics().density; return (int) (v * d); }
    private float seekToFloat(SeekBar sb, float min, float max) {
        if (sb == null || sb.getMax() <= 0) return min;
        float t = sb.getProgress() / (float) sb.getMax();
        return min + t * (max - min);
    }
    private int floatToSeek(float value, float min, float max, int seekMax) {
        if (seekMax <= 0 || max == min) return 0;
        float t = (value - min) / (max - min); t = Math.max(0f, Math.min(1f, t)); return Math.round(t * seekMax);
    }
    private void setSpinnerSelection(Spinner sp, String value) {
        ArrayAdapter ad = (ArrayAdapter) sp.getAdapter();
        if (ad == null) return;
        for (int i = 0; i < ad.getCount(); i++) { if (value.equals(String.valueOf(ad.getItem(i)))) { sp.setSelection(i); return; } }
    }
    private String safeText(String v, String fallback) { if (v == null) return fallback; String t = v.trim(); return t.length() == 0 ? fallback : t; }
    private String fmt(float f) { return String.format(Locale.US, "%.2f", f); }
    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
