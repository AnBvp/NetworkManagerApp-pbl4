package com.example.networkmanagerapp_pbl_4;

import android.annotation.SuppressLint;
import android.net.TrafficStats;

public class NetworkSpeedMonitor {

    private long lastTotalRxBytes = 0;
    private long lastTotalTxBytes = 0;
    private long lastUpdateTime = 0;

    public interface SpeedListener {
        void onSpeedUpdate(String downloadSpeed, String uploadSpeed);
    }

    public void startMonitoring(final SpeedListener ignoredListener) {
        lastTotalRxBytes = TrafficStats.getTotalRxBytes();
        lastTotalTxBytes = TrafficStats.getTotalTxBytes();
        lastUpdateTime = System.currentTimeMillis();
    }

    public void updateSpeed(final SpeedListener listener) {
        long currentTotalRxBytes = TrafficStats.getTotalRxBytes();
        long currentTotalTxBytes = TrafficStats.getTotalTxBytes();
        long currentTime = System.currentTimeMillis();

        long timeDelta = currentTime - lastUpdateTime;
        if (timeDelta < 1000) {
            timeDelta = 1000;
        }

        long rxBytesDelta = currentTotalRxBytes - lastTotalRxBytes;
        double downloadSpeed = (rxBytesDelta * 1000.0) / timeDelta;

        long txBytesDelta = currentTotalTxBytes - lastTotalTxBytes;
        double uploadSpeed = (txBytesDelta * 1000.0) / timeDelta;

        String downloadText = formatSpeed(downloadSpeed);
        String uploadText = formatSpeed(uploadSpeed);

        listener.onSpeedUpdate(downloadText, uploadText);

        lastTotalRxBytes = currentTotalRxBytes;
        lastTotalTxBytes = currentTotalTxBytes;
        lastUpdateTime = currentTime;
    }

    @SuppressLint("DefaultLocale")
    private String formatSpeed(double speed) {
        if (speed < 1024) {
            return String.format("%.1f B/s", speed);
        } else if (speed < 1024 * 1024) {
            return String.format("%.1f KB/s", speed / 1024);
        } else {
            return String.format("%.1f MB/s", speed / (1024 * 1024));
        }
    }
}