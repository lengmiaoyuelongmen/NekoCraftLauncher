package com.example.demo;

import javafx.application.Application;

import com.example.demo.core.app.LauncherConfig;
import com.example.demo.ui.shell.HelloApplication;
public class Launcher {

    /** 进程启动时刻，用来量「到首帧」的真实耗时。 */
    private static final long START_NANOS = System.nanoTime();

    /** 配置加载耗时（毫秒），由 main 在启动时写入。 */
    private static long configLoadMs = -1L;

    public static long configLoadMs() {
        return configLoadMs;
    }

    /** 当前进程从启动到现在的毫秒数（性能日志用）。 */
    public static long sinceStartMs() {
        return (System.nanoTime() - START_NANOS) / 1_000_000L;
    }

    /**
     * 让 JVM 走系统代理，并把 HTTPS_PROXY / HTTP_PROXY 环境变量也认下来。
     *
     * <p>国内机器上「正版登录连不上微软」绝大多数是没走代理：Java 默认只用直连，
     * 而浏览器走的是系统代理，于是浏览器打得开登录页、启动器却超时。
     */
    private static void applyProxySettings() {
        String host = System.getProperty("https.proxyHost");
        if (host == null || host.isBlank()) {
            String env = System.getenv("HTTPS_PROXY");
            if (env == null || env.isBlank()) {
                env = System.getenv("https_proxy");
            }
            if (env != null && !env.isBlank()) {
                try {
                    java.net.URI uri = java.net.URI.create(env.contains("://") ? env : "http://" + env);
                    if (uri.getHost() != null) {
                        System.setProperty("https.proxyHost", uri.getHost());
                        System.setProperty("https.proxyPort", String.valueOf(
                                uri.getPort() > 0 ? uri.getPort() : 8080));
                        System.setProperty("http.proxyHost", uri.getHost());
                        System.setProperty("http.proxyPort", String.valueOf(
                                uri.getPort() > 0 ? uri.getPort() : 8080));
                        for (String scheme : new String[] {"https", "http"}) {
                            if (uri.getUserInfo() != null) {
                                String[] parts = uri.getUserInfo().split(":", 2);
                                System.setProperty(scheme + ".proxyUser", parts[0]);
                                if (parts.length > 1) {
                                    System.setProperty(scheme + ".proxyPassword", parts[1]);
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // 环境变量写错就退回系统代理
                }
            }
        }
        if (System.getProperty("https.proxyHost") == null
                || System.getProperty("https.proxyHost").isBlank()) {
            // 没有显式代理时使用 Windows 系统代理（设置里配了 Clash / v2rayN 就能直接用）
            System.setProperty("java.net.useSystemProxies", "true");
        }
    }
    public static void main(String[] args) {
        // 这些属性必须在 JavaFX 工具包初始化之前设置，否则会被忽略。
        System.setProperty("prism.lcdtext", "true");
        if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            // 使用 Windows 系统证书库，避免 Java 自带 cacerts 缺失导致更新下载 SSL 失败
            System.setProperty("javax.net.ssl.trustStoreType", "WINDOWS-ROOT");
        }
        applyProxySettings();
        long configStart = System.nanoTime();
        LauncherConfig config = LauncherConfig.load();
        configLoadMs = (System.nanoTime() - configStart) / 1_000_000L;
        if (!config.isHardwareAcceleration()) {
            // 软件渲染：显卡驱动有问题 / 远程桌面 / 花屏时的兜底方案
            System.setProperty("prism.order", "sw");
            System.setProperty("prism.verbose", "false");
        }
        Application.launch(HelloApplication.class, args);
    }
}
