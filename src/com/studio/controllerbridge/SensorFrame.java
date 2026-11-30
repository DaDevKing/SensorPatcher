package com.studio.controllerbridge;

public class SensorFrame {
    public final long timestampMs;
    public final float ax, ay, az;
    public final float gx, gy, gz;
    public final float pitch, roll, tilt;
    public final boolean simulated;

    public SensorFrame(long timestampMs, float ax, float ay, float az,
                       float gx, float gy, float gz,
                       float pitch, float roll, float tilt, boolean simulated) {
        this.timestampMs = timestampMs;
        this.ax = ax; this.ay = ay; this.az = az;
        this.gx = gx; this.gy = gy; this.gz = gz;
        this.pitch = pitch; this.roll = roll; this.tilt = tilt;
        this.simulated = simulated;
    }

    public float getValue(String sensor, String axis) {
        if ("ACCEL".equals(sensor)) {
            if ("x".equals(axis)) return ax;
            if ("y".equals(axis)) return ay;
            return az;
        }
        if ("GYRO".equals(sensor)) {
            if ("x".equals(axis)) return gx;
            if ("y".equals(axis)) return gy;
            return gz;
        }
        if ("ORIENT".equals(sensor)) {
            if ("pitch".equals(axis)) return pitch;
            if ("roll".equals(axis)) return roll;
            return tilt;
        }
        if ("WAVE".equals(sensor)) return ax;
        return 0f;
    }
}
