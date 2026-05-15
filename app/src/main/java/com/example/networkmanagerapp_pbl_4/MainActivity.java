package com.example.networkmanagerapp_pbl_4;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.format.Formatter;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private TextView tvSsid, tvBssid, tvIpAddress;
    private TextView tvDownloadSpeed, tvUploadSpeed;
    private TextView tvPingResult, tvMobileData;
    private Button btnPing;

    private WifiManager wifiManager;
    private ConnectivityManager connectivityManager;
    private NetworkSpeedMonitor speedMonitor;
    private Handler handler;
    private Runnable speedRunnable;

    private static final int PERMISSIONS_REQUEST_CODE = 100;
    private static final String TAG = "NetworkManagerApp";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();

        // ตรวจสอบและขอ permissions
        checkPermissions();

        // เริ่มต้น services
        wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);

        // เริ่มต้น network speed monitor
        speedMonitor = new NetworkSpeedMonitor();
        speedMonitor.startMonitoring((downloadSpeed, uploadSpeed) -> {
            // Callback สำหรับ speed updates
        });

        // ปุ่ม Ping
        btnPing.setOnClickListener(v -> testPing());

        // Handler สำหรับอัพเดตข้อมูลทุก 1 วินาที
        handler = new Handler();
        speedRunnable = new Runnable() {
            @Override
            public void run() {
                updateNetworkInfo();
                updateNetworkSpeed();
                handler.postDelayed(this, 1000);
            }
        };

        // อัพเดตข้อมูลครั้งแรกหลังจาก delay เล็กน้อย
        new Handler().postDelayed(() -> {
            updateNetworkInfo();
            updateNetworkSpeed();
        }, 1500);
    }

    private void initViews() {
        tvSsid = findViewById(R.id.tvSsid);
        tvBssid = findViewById(R.id.tvBssid);
        tvIpAddress = findViewById(R.id.tvIpAddress);
        tvDownloadSpeed = findViewById(R.id.tvDownloadSpeed);
        tvUploadSpeed = findViewById(R.id.tvUploadSpeed);
        tvPingResult = findViewById(R.id.tvPingResult);
        tvMobileData = findViewById(R.id.tvMobileData);
        btnPing = findViewById(R.id.btnPing);
    }

    private void checkPermissions() {
        List<String> permissionsNeeded = new ArrayList<>();

        // Permissions พื้นฐาน
        String[] basicPermissions = {
                android.Manifest.permission.ACCESS_NETWORK_STATE,
                android.Manifest.permission.ACCESS_WIFI_STATE,
                android.Manifest.permission.INTERNET
        };

        for (String permission : basicPermissions) {
            if (ContextCompat.checkSelfPermission(this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(permission);
            }
        }

        // สำหรับ Android 6.0+ (Marshmallow) ขึ้นไป ต้องการ location permission สำหรับ BSSID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            String[] locationPermissions = {
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
            };

            for (String permission : locationPermissions) {
                if (ContextCompat.checkSelfPermission(this, permission)
                        != PackageManager.PERMISSION_GRANTED) {
                    permissionsNeeded.add(permission);
                }
            }
        }

        // ขอ permissions ถ้าจำเป็น
        if (!permissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(
                    this,
                    permissionsNeeded.toArray(new String[0]),
                    PERMISSIONS_REQUEST_CODE
            );

            // แสดงคำอธิบายถ้าจำเป็น
            if (ActivityCompat.shouldShowRequestPermissionRationale(this,
                    android.Manifest.permission.ACCESS_FINE_LOCATION)) {
                Toast.makeText(this,
                        "Location permission is required to get WiFi BSSID (MAC address)",
                        Toast.LENGTH_LONG).show();
            }
        } else {
            // Permissions ได้รับแล้ว
            Log.d(TAG, "All permissions granted");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            boolean allGranted = true;

            for (int grantResult : grantResults) {
                if (grantResult != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                Toast.makeText(this, "Permissions granted successfully", Toast.LENGTH_SHORT).show();
                Log.d(TAG, "All permissions granted");

                // อัพเดตข้อมูลหลังจากได้รับ permission
                new Handler().postDelayed(() -> {
                    updateNetworkInfo();
                    updateNetworkSpeed();
                }, 500);
            } else {
                Toast.makeText(this,
                        "Some permissions were denied. BSSID and other details may not be available.",
                        Toast.LENGTH_LONG).show();
                Log.w(TAG, "Some permissions were denied");

                // แสดงสถานะ permission ที่ถูกปฏิเสธ
                for (int i = 0; i < permissions.length; i++) {
                    if (grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                        Log.w(TAG, "Permission denied: " + permissions[i]);
                    }
                }
            }
        }
    }

    @SuppressLint({"SetTextI18n", "MissingPermission"})
    private void updateNetworkInfo() {
        // ตรวจสอบว่ามี permission ACCESS_WIFI_STATE หรือไม่
        if (ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_WIFI_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            tvSsid.setText("WiFi permission required");
            tvBssid.setText("Permission needed");
            tvIpAddress.setText("0.0.0.0");
            return;
        }

        if (wifiManager == null) {
            wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                tvSsid.setText("WiFi service unavailable");
                return;
            }
        }

        try {
            WifiInfo wifiInfo = wifiManager.getConnectionInfo();

            // ตรวจสอบ WiFi connection status
            if (connectivityManager != null) {
                NetworkInfo wifiNetworkInfo = connectivityManager.getNetworkInfo(ConnectivityManager.TYPE_WIFI);

                if (wifiNetworkInfo != null && wifiNetworkInfo.isConnected()) {
                    // เชื่อมต่อ WiFi อยู่
                    if (wifiInfo != null) {
                        String ssid = wifiInfo.getSSID();
                        String bssid = wifiInfo.getBSSID();
                        String ipAddress = getWiFiIpAddress();

                        // แสดง SSID
                        if (ssid != null && !ssid.isEmpty() && !ssid.equals("<unknown ssid>")) {
                            tvSsid.setText(ssid.replace("\"", ""));
                        } else {
                            tvSsid.setText("Unknown WiFi");
                        }

                        // แสดง BSSID (MAC address)
                        if (bssid != null && !bssid.isEmpty()) {
                            // ตรวจสอบว่าเป็น MAC address จริงหรือปลอม
                            if (bssid.equals("02:00:00:00:00:00") ||
                                    bssid.equals("00:00:00:00:00:00") ||
                                    bssid.equals("null")) {
                                // Android 10+ มี privacy restriction
                                tvBssid.setText("Restricted (Privacy)");
                                Log.d(TAG, "BSSID is restricted for privacy: " + bssid);
                            } else if (bssid.matches("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$")) {
                                // MAC address ที่ถูกต้อง
                                tvBssid.setText(bssid);
                                Log.d(TAG, "BSSID found: " + bssid);
                            } else {
                                tvBssid.setText("Invalid format");
                                Log.d(TAG, "Invalid BSSID format: " + bssid);
                            }
                        } else {
                            tvBssid.setText("Not available");
                            Log.d(TAG, "BSSID is null or empty");

                            // ตรวจสอบว่าไม่มี location permission หรือไม่
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                                    ContextCompat.checkSelfPermission(this,
                                            android.Manifest.permission.ACCESS_FINE_LOCATION)
                                            != PackageManager.PERMISSION_GRANTED) {
                                tvBssid.setText("Need location permission");
                            }
                        }

                        // แสดง IP Address
                        tvIpAddress.setText(ipAddress != null ? ipAddress : "0.0.0.0");

                        // Debug logging
                        Log.d(TAG, "WiFi Connected - SSID: " + ssid +
                                ", BSSID: " + bssid +
                                ", IP: " + ipAddress);
                    }
                } else {
                    // ไม่ได้เชื่อมต่อ WiFi
                    tvSsid.setText("Not connected to WiFi");
                    tvBssid.setText("Not available");
                    tvIpAddress.setText(getMobileIpAddress());
                    Log.d(TAG, "WiFi not connected, using mobile data IP");
                }
            }
        } catch (SecurityException e) {
            Log.e(TAG, "SecurityException: Missing permission", e);
            tvSsid.setText("Permission error");
            tvBssid.setText("Check permissions");
            tvIpAddress.setText("0.0.0.0");
            Toast.makeText(this, "Permission error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error updating network info: " + e.getMessage(), e);
            tvSsid.setText("Error");
            tvBssid.setText("Error");
            tvIpAddress.setText("0.0.0.0");
        }

        updateMobileDataStatus();
    }

    private String getWiFiIpAddress() {
        try {
            if (wifiManager != null) {
                WifiInfo wifiInfo = wifiManager.getConnectionInfo();
                if (wifiInfo != null) {
                    int ipAddress = wifiInfo.getIpAddress();
                    if (ipAddress == 0) {
                        return "0.0.0.0";
                    }
                    return Formatter.formatIpAddress(ipAddress);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting WiFi IP: " + e.getMessage());
        }
        return "0.0.0.0";
    }

    private String getMobileIpAddress() {
        try {
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface intf : interfaces) {
                // ข้าม WiFi interface
                if (intf.getName().toLowerCase().contains("wlan") ||
                        intf.getName().toLowerCase().contains("wifi") ||
                        intf.getName().toLowerCase().contains("ap")) {
                    continue;
                }

                List<InetAddress> addrs = Collections.list(intf.getInetAddresses());
                for (InetAddress addr : addrs) {
                    if (!addr.isLoopbackAddress()) {
                        String sAddr = addr.getHostAddress();
                        boolean isIPv4 = sAddr.indexOf(':') < 0;

                        if (isIPv4) {
                            return sAddr;
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting mobile IP: " + e.getMessage());
        }
        return "0.0.0.0";
    }

    @SuppressLint({"SetTextI18n", "MissingPermission"})
    private void updateMobileDataStatus() {
        try {
            if (connectivityManager != null) {
                NetworkInfo mobileInfo = connectivityManager.getNetworkInfo(ConnectivityManager.TYPE_MOBILE);
                if (mobileInfo != null && mobileInfo.isConnected()) {
                    tvMobileData.setText("Mobile Data: Connected");
                } else {
                    tvMobileData.setText("Mobile Data: Disconnected");
                }
            }
        } catch (SecurityException e) {
            tvMobileData.setText("Mobile Data: Permission needed");
            Log.e(TAG, "Permission error for mobile data: " + e.getMessage());
        } catch (Exception e) {
            tvMobileData.setText("Mobile Data: Error");
            Log.e(TAG, "Error checking mobile data: " + e.getMessage());
        }
    }

    private void updateNetworkSpeed() {
        try {
            if (speedMonitor != null) {
                speedMonitor.updateSpeed((downloadSpeed, uploadSpeed) -> runOnUiThread(() -> {
                    tvDownloadSpeed.setText(downloadSpeed != null ? downloadSpeed : "0 KB/s");
                    tvUploadSpeed.setText(uploadSpeed != null ? uploadSpeed : "0 KB/s");
                }));
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating network speed: " + e.getMessage());
        }
    }

    @SuppressLint("SetTextI18n")
    private void testPing() {
        btnPing.setEnabled(false);
        tvPingResult.setText("Pinging...");

        // ตรวจสอบการเชื่อมต่ออินเทอร์เน็ตก่อนทำ ping
        if (connectivityManager != null) {
            NetworkInfo activeNetwork = connectivityManager.getActiveNetworkInfo();
            if (activeNetwork == null || !activeNetwork.isConnectedOrConnecting()) {
                tvPingResult.setText("No internet connection");
                btnPing.setEnabled(true);
                Toast.makeText(this, "No internet connection", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        PingUtility.pingGoogle(new PingUtility.PingListener() {
            @Override
            public void onPingResult(final String result) {
                runOnUiThread(() -> {
                    tvPingResult.setText("Ping: " + result);
                    btnPing.setEnabled(true);
                });
            }

            @Override
            public void onPingError(final String error) {
                runOnUiThread(() -> {
                    tvPingResult.setText("Ping Error: " + error);
                    btnPing.setEnabled(true);
                    Toast.makeText(MainActivity.this, "Ping test failed", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // เริ่มอัพเดตข้อมูลเมื่อ app กลับมาทำงาน
        handler.post(speedRunnable);
        // อัพเดตข้อมูลทันที
        updateNetworkInfo();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // หยุดอัพเดตข้อมูลเมื่อ app ถูก pause
        if (handler != null) {
            handler.removeCallbacks(speedRunnable);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // ทำความสะอาด resources
        if (speedMonitor != null) {
            speedMonitor.stopMonitoring();
        }
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
    }
}