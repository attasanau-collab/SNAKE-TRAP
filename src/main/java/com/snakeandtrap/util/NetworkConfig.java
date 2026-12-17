package com.snakeandtrap.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * TCP networking parameters, security limits, and LAN IP discovery helpers.
 */
public final class NetworkConfig {

    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 55555;

    public static final int CONNECT_TIMEOUT_MS = 5_000;
    public static final int SOCKET_READ_TIMEOUT_MS = 25_000;
    public static final long HEARTBEAT_INTERVAL_MS = 5_000L;
    public static final long CLIENT_TIMEOUT_MS = 22_000L;

    // Security limit: strictly cap incoming message payload bytes to prevent DoS / memory exhaustion
    public static final int MAX_MESSAGE_BYTES = 262_144; // 256 KB
    public static final int MAX_THREAD_POOL_SIZE = 32;

    private NetworkConfig() {}

    /**
     * Resolves the best local IPv4 LAN/Wi-Fi address for friends to connect to.
     */
    public static String getLocalLanAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return DEFAULT_HOST;
        }
    }
}
