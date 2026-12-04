package com.example.demo.core.auth;

import com.example.demo.core.model.UserSession;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * 微软账号登录（设备码流程）。
 *
 * <p>六步：申请设备码 → 轮询令牌 → Xbox Live → XSTS → Minecraft → 获取档案。
 * 报文格式与解析都在 {@link MicrosoftAuthProtocol}，选线路与失败切换在
 * {@link ResilientAuthClient}，这里只负责把六步串起来。
 *
 * <p>线路策略：微软 OAuth 有三个公开主机别名，登录前并行探测一次，用手测最快的那条；
 * 任何一步的连接失败 / 5xx / 应用身份不匹配都会自动换下一条，并写进日志。
 */
public final class MicrosoftAuth {

    /** 单次请求超时（秒）。登录链路的每一步都不该拖过这个时间。 */
    private static final int TIMEOUT_SECONDS = 20;

    /** 设备码的默认有效期上限，防止用户在别处授权后进程一直轮询。 */
    private static final long DEVICE_CODE_MAX_WAIT_MS = 15 * 60_000L;

    private MicrosoftAuth() {
    }

    /** 每次登录最多自动换几次设备码（微软的验证页偶发 1086，换个码往往就好了）。 */
    private static final int MAX_DEVICE_CODE_ATTEMPTS = 3;

    public static CompletableFuture<UserSession> loginAsync(Consumer<String> log) {
        return CompletableFuture.supplyAsync(() -> {
            ResilientAuthClient client = ResilientAuthClient.defaults(log);
            try {
                String microsoftToken = acquireMicrosoftToken(client, log);

                // 3. Xbox Live
                ResilientAuthClient.Result xbl = client.postJson(AuthStage.XBOX_LIVE,
                        MicrosoftAuthProtocol.xboxLiveBody(microsoftToken), TIMEOUT_SECONDS);
                requireOk(xbl, "Xbox Live 认证");
                MicrosoftAuthProtocol.XboxLive xboxLive =
                        MicrosoftAuthProtocol.parseXboxLive(xbl.body());
                log.accept("✅ Xbox Live 认证成功（" + xbl.endpoint().label() + " · "
                        + xbl.latencyMs() + "ms）");

                // 4. XSTS
                ResilientAuthClient.Result xsts = client.postJson(AuthStage.XSTS,
                        MicrosoftAuthProtocol.xstsBody(xboxLive.token()), TIMEOUT_SECONDS);
                requireOk(xsts, "XSTS 认证");
                String xstsToken = MicrosoftAuthProtocol.parseXstsToken(xsts.body());
                log.accept("✅ XSTS 认证成功（" + xsts.latencyMs() + "ms）");

                // 5. Minecraft
                ResilientAuthClient.Result mc = client.postJson(AuthStage.MINECRAFT_LOGIN,
                        MicrosoftAuthProtocol.minecraftBody(xboxLive.uhs(), xstsToken), TIMEOUT_SECONDS);
                requireOk(mc, "Minecraft 认证");
                String minecraftToken = MicrosoftAuthProtocol.parseMinecraftToken(mc.body());
                log.accept("✅ Minecraft 认证成功（" + mc.latencyMs() + "ms）");

                // 6. 档案
                ResilientAuthClient.Result profileResult = client.get(AuthStage.PROFILE,
                        "Bearer " + minecraftToken, TIMEOUT_SECONDS);
                requireOk(profileResult, "获取玩家档案");
                MicrosoftAuthProtocol.Profile profile =
                        MicrosoftAuthProtocol.parseProfile(profileResult.body());

                UserSession session = new UserSession();
                session.setType(UserSession.LoginType.MICROSOFT);
                session.setUsername(profile.name());
                session.setUuid(profile.uuid());
                session.setAccessToken(minecraftToken);
                session.setUserType("msa");

                log.accept("🎉 登录成功: " + session.getUsername());
                return session;
            } catch (Exception e) {
                log.accept("❌ 登录失败: " + e.getMessage());
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * 取微软令牌；设备码过期或被吊销时自动换一个新码重试（最多 3 次）。
     *
     * <p>用户在验证页遇到「暂时出现问题（1086）」时，往往重新申请一次码就能过，
     * 所以这里不直接失败，而是换码后继续轮询，并把新码写进日志（界面弹窗会跟着刷新）。
     */
    private static String acquireMicrosoftToken(ResilientAuthClient client, Consumer<String> log) {
        Exception last = null;
        for (int attempt = 1; attempt <= MAX_DEVICE_CODE_ATTEMPTS; attempt++) {
            IssuedDeviceCode issued = requestDeviceCode(client, log);
            try {
                return waitForToken(client, issued, log);
            } catch (DeviceCodeExpired expired) {
                last = expired;
                log.accept("♻ 设备码过期，正在换一个新码（第 " + attempt + "/"
                        + MAX_DEVICE_CODE_ATTEMPTS + " 次）…");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("登录被中断", interrupted);
            }
        }
        throw new IllegalStateException("连续 " + MAX_DEVICE_CODE_ATTEMPTS
                + " 次设备码都过期了，请检查系统时间是否正确，然后重试", last);
    }

    /** 设备码到期（不是授权失败）。 */
    private static final class DeviceCodeExpired extends Exception {
        DeviceCodeExpired(String message) {
            super(message);
        }
    }
    /**
     * 生成「代码已预填」的验证链接。
     *
     * <p>微软设备码页支持 {@code ?otc=CODE} 预填，用户点开就能直接点允许；
     * 比「复制代码 → 打开页面 → 粘贴」少两步，也能避开验证页的旧状态。
     */
    public static String linkWithCode(String userCode, String verificationUri) {
        String base = verificationUri == null || verificationUri.isBlank()
                ? "https://www.microsoft.com/link"
                : verificationUri.trim();
        if (userCode == null || userCode.isBlank()) {
            return base;
        }
        String separator = base.contains("?") ? "&" : "?";
        return base + separator + "otc=" + java.net.URLEncoder.encode(userCode.trim(),
                java.nio.charset.StandardCharsets.UTF_8);
    }
    /** 设备码 + 发码时用的 client id（轮询必须用同一个）。 */
    private record IssuedDeviceCode(MicrosoftAuthProtocol.DeviceCode code, String clientId) {
    }

    /** 第一步：申请设备码。线路由 {@link ResilientAuthClient} 选，client id 与线路成对。 */
    private static IssuedDeviceCode requestDeviceCode(ResilientAuthClient client,
                                                      Consumer<String> log) {
        ResilientAuthClient.Result result = client.postForm(AuthStage.DEVICE_CODE,
                MicrosoftAuthProtocol::deviceCodeBody, null, TIMEOUT_SECONDS);
        if (!result.ok()) {
            throw new IllegalStateException("获取设备码失败（HTTP " + result.status() + "）："
                    + MicrosoftAuthProtocol.pollError(result.body()));
        }
        MicrosoftAuthProtocol.DeviceCode device = MicrosoftAuthProtocol.parseDeviceCode(result.body());
        log.accept("🛰 登录线路：" + result.endpoint().label() + "（" + result.latencyMs() + "ms）");
        log.accept("🔗 请访问: " + device.verificationUri());
        log.accept("🔑 " + com.example.demo.core.i18n.I18n.t("auth.code.label", "输入代码: ") + device.userCode());
        // 带 otc 参数的链接会把代码**预填**进验证页，省掉复制粘贴，也绕开 1086 那种页面状态问题
        String direct = linkWithCode(device.userCode(), device.verificationUri());
        log.accept("🔗 直达链接（代码已预填）: " + direct);
        try {
            java.awt.Desktop.getDesktop().browse(URI.create(direct));
        } catch (Exception ignored) {
            try {
                java.awt.Desktop.getDesktop().browse(URI.create(device.verificationUri()));
            } catch (Exception alsoIgnored) {
                // 浏览器打不开时仍可在日志里手动访问
            }
        }
        return new IssuedDeviceCode(device, result.endpoint().clientId());
    }

    /**
     * 第二步：轮询令牌。
     *
     * <p>设备码是跟 client id 绑定的，所以这里锁定发码时的 client id；主机仍可在别名之间切换，
     * 因为三个别名指向同一套 OAuth 服务。
     */
    private static String waitForToken(ResilientAuthClient client,
                                       IssuedDeviceCode issued,
                                       Consumer<String> log)
            throws InterruptedException, DeviceCodeExpired {
        MicrosoftAuthProtocol.DeviceCode device = issued.code();
        String pinnedClientId = issued.clientId();
        long deadline = System.currentTimeMillis() + DEVICE_CODE_MAX_WAIT_MS;
        long intervalMs = Math.max(1, device.interval()) * 1000L;
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(intervalMs);
            ResilientAuthClient.Result result = client.postForm(AuthStage.TOKEN,
                    clientId -> MicrosoftAuthProtocol.tokenBody(clientId, device.deviceCode()),
                    pinnedClientId, TIMEOUT_SECONDS);
            MicrosoftAuthProtocol.PollResult poll = MicrosoftAuthProtocol.pollResult(result.body());
            if (poll == MicrosoftAuthProtocol.PollResult.TOKEN) {
                log.accept("✅ 微软账号授权成功");
                return MicrosoftAuthProtocol.accessToken(result.body());
            }
            // 先判 slow_down：它同样带 error 字段，但含义是「问得太勤」，不是失败
            if ("slow_down".equals(errorCode(result.body()))) {
                intervalMs += 2000L;
                log.accept("⏳ 授权服务要求放慢轮询，间隔调整为 " + (intervalMs / 1000) + " 秒");
                continue;
            }
            if (poll == MicrosoftAuthProtocol.PollResult.ERROR) {
                throw new IllegalStateException(
                        "微软授权失败: " + MicrosoftAuthProtocol.pollError(result.body()));
            }
        }
        throw new DeviceCodeExpired("设备码已过期（15 分钟）");
    }

    private static String errorCode(String body) {
        if (body == null) {
            return "";
        }
        int index = body.indexOf("\"error\"");
        if (index < 0) {
            return "";
        }
        int colon = body.indexOf(':', index);
        int quote = body.indexOf('"', colon + 1);
        int end = body.indexOf('"', quote + 1);
        return quote > 0 && end > quote ? body.substring(quote + 1, end) : "";
    }

    private static void requireOk(ResilientAuthClient.Result result, String step) {
        if (!result.ok()) {
            throw new IllegalStateException(step + "失败（HTTP " + result.status() + "）：" + result.body());
        }
    }
}
