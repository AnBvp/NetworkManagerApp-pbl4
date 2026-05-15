package com.example.networkmanagerapp_pbl_4; // ← เปลี่ยนเป็น package name ของคุณ

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PingUtility {

    public interface PingListener {
        void onPingResult(String result);
        void onPingError(String error);
    }

    public static void pingGoogle(final PingListener listener) {
        new Thread(() -> {
            try {
                String command = "/system/bin/ping -c 3 8.8.8.8";
                Process process = Runtime.getRuntime().exec(command);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()));

                StringBuilder output = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }

                process.waitFor();

                // Extract average ping time
                String pattern = "min/avg/max/mdev = [\\d.]+/([\\d.]+)/[\\d.]+/[\\d.]+ ms";
                Pattern r = Pattern.compile(pattern);
                Matcher m = r.matcher(output.toString());

                if (m.find()) {
                    final String avgPing = m.group(1);
                    listener.onPingResult(avgPing + " ms");
                } else {
                    listener.onPingResult("Unable to parse ping result");
                }

            } catch (Exception e) {
                listener.onPingError("Ping failed: " + e.getMessage());
            }
        }).start();
    }
}