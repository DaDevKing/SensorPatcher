# SensorPatcher

**SensorPatcher** is an Android app that turns your phone's motion sensors into ready-to-use **Arduino (`.ino`)** and **Python (`.py`)** code. Instead of constantly editing, flashing, and guessing sensor values by hand, you can test motion triggers and range mappings visually on your phone and export the working code when it feels right.

## Why I Built This

Tuning motion controls like deadzones, tilt ranges, or shake thresholds takes forever when you have to keep tweaking numbers in code and re-uploading to a microcontroller.

SensorPatcher gives you a quick visual sandbox on your phone:
* **See your sensors live:** Watch real-time accelerometer, gyroscope, and tilt/pitch/roll readings on a scrolling waveform graph.
* **Test rules on the spot:** Set up simple trigger or range-mapping rules and see them react immediately as you move your phone (or use the built-in wave simulator if your phone is sitting on your desk).
* **Export clean code:** As you tweak sliders, the app automatically writes matching Arduino or Python code that you can copy or save right away.

## What You Can Use It For

* **Robotics & RC Controls:** Map phone tilt (`pitch` or `roll`) to a servo angle (`0`–`180`), test deadzones so small jitters don't twitch your motors, and export the Arduino sketch.
* **Gesture & Shake Triggers:** Set a threshold and hold time (like shaking the phone for `300 ms`) to trigger an action without false positives.
* **Quick Prototyping Without Hardware:** Use **Simulated Wave Mode** to test and generate starter Python or Arduino sensor loops even before wiring anything up.

## How to Use It

### 1. Pick a Sensor Source
* **Move your phone:** By default, the app reads your phone's accelerometer (`ax`, `ay`, `az`) and gyroscope (`gx`, `gy`, `gz`), and calculates `pitch`, `roll`, and `tilt`.
* **Or use Simulated Wave Mode:** Flip on **Simulated Wave Mode** if you want a steady, automatic test wave without having to wave your phone around.
* **Watch the graph:** Use the **Active sensor** dropdown to switch the live waveform view between Accelerometer, Gyroscope, Orientation, and Simulated Wave.

### 2. Create & Tweak Rules
1. Tap **Add Threshold** (for on/off triggers) or **Add Range** (for smooth value mapping).
2. Tap a rule in the list to edit it:
   * **Name & Target:** Name your rule and set a **Target** (like `trigger` or `servoPin9`). This becomes the variable name in your exported code.
   * **Threshold Rules:** Fires (`true` / `1`) when a sensor stays above your **Threshold** for the **Hold ms** duration.
   * **Range Rules:** Converts a sensor range (`inMin` to `inMax`) into an output range (`outMin` to `outMax`), with a center **Deadzone** to ignore tiny movements.
   * **Sensor & Axis:** Pick which sensor (`ACCEL`, `GYRO`, `ORIENT`, or `WAVE`) and axis (`x`, `y`, `z`, `pitch`, `roll`, or `tilt`) drives the rule.
3. Move the sliders to tune your rule—everything updates live and saves automatically.

### 3. Save Presets
* Tap **Save Preset** to store your current rule setup on your phone.
* Tap **Load Preset** anytime to bring your saved rules back.

### 4. Export Your Code
1. Under **Live Code Generator**, pick **Arduino .ino** or **Python .py**.
2. Tap **Copy Code** to copy it to your clipboard, or **Export File** to save it as `sensor_patcher.ino` or `sensor_patcher.py`.
3. Drop the file into your project and plug in your actual hardware sensor readings where marked.

## What's Inside the Repo

```text
AppSourceCode/
├── AndroidManifest.xml          # App setup and storage permissions
├── build.sh                     # Build script
├── test.sh                      # Test script
├── res/                         # App resources
├── src/
│   └── com/studio/controllerbridge/
│       ├── MainActivity.java          # Main screen, sensor tracking, UI, and export buttons
│       ├── SensorFrame.java           # Holds a single snapshot of sensor readings
│       ├── PatchRule.java             # Defines threshold & range rules and JSON saving
│       ├── RuleEvaluator.java         # Runs the math and timers for each rule
│       ├── RuleState.java             # Tracks whether a rule is currently active or changed
│       ├── PresetStore.java           # Saves and loads rule presets on the device
│       ├── WaveformView.java          # Draws the live scrolling sensor graph
│       ├── ArduinoCodeGenerator.java  # Turns your rules into an Arduino .ino sketch
│       └── PythonCodeGenerator.java   # Turns your rules into a runnable Python script
└── tests/                       # Unit tests