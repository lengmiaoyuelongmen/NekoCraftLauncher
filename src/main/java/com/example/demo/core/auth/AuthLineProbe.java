package com.example.demo.core.auth;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 登录线路自检：把微软 OAuth 的几条主机挨个探一次，告诉用户「是代理没开还是线路挂了」。
 *
 * <p>只发一个很轻的 GET（discovery 文档），5 秒超时；不会触发登录，也不需要账号。
 */
public final class AuthLineProbe {

    private AuthLineProbe() {
    }

    /** 一条线路的结果。{@code ok=false} 时 {@code detail} 写原因。 */
    public record LineResult(String host, boolean ok, long ms, String detail) {
    }

    /** 当前 JVM 实际用的代理描述（给用户看，确认是否真的走了代理）。 */
    public static String proxySummary() {
        String https = System.getProperty("https.proxyHost");
        if (https != null && !https.isBlank()) {
            return https + ":" + System.getProperty("https.proxyPort", "80");
        }
        if ("true".equalsIgnoreCase(System.getProperty("java.net.useSystemProxies"))) {
            return "跟随 Windows 系统代理";
        }
        return "直连（未使用代理）";
    }

    public static List<LineResult> probe() {
        List<String> hosts = AuthEndpoints.microsoftHosts();
        List<LineResult> results = new ArrayList<>();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        for (String host : hosts) {
            String url = "https://" + host
                    + "/consumer/oauth2/v2.0/devicecode".replace("devicecode", "discovery");
            long start = System.nanoTime();
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(6))
                        .GET()
                        .build();
                HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
                long ms = (System.nanoTime() - start) / 1_000_000L;
                // 404/400 也算「连得上」，只是路径不对；只有连接层失败才算不通
                results.add(new LineResult(host, true, ms, "HTTP " + response.statusCode()));
            } catch (Exception e) {
                long ms = (System.nanoTime() - start) / 1_000_000L;
                results.add(new LineResult(host, false, ms, e.getClass().getSimpleName()
                        + (e.getMessage() == null ? "" : "：" + e.getMessage())));
            }
        }
        return results;
    }
}
