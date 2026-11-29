package com.bannerclaim;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * EXPERIMENTAL local-only bridge for a Chromium-based Ledger.
 *
 * This is deliberately a soft integration: WebGUI is an optional client mod.
 * The embedded Ledger is available in singleplayer with WebGUI installed.
 * The local HTTP endpoint is NOT exposed to LAN or remote servers. It requires a
 * fresh per-open bearer token (in the URL fragment, never in an HTTP request URL).
 * Every action is performed on the game server thread and is passed to the
 * existing validated Realmforge action methods.
 */
public final class LedgerWebBridge {
    private static final Gson GSON = new Gson();
    private static volatile LedgerWebBridge instance;
    private final Object lock = new Object();
    private HttpServer http;
    private ExecutorService workers;
    private MinecraftServer activeServer;
    private String origin;
    private Session session;

    /** One browser-open attempt. Browser readiness is acknowledged only after JS renders. */
    private record Session(UUID playerId, String token, LedgerPayload initial,
                           AtomicBoolean ready, AtomicBoolean pageRequested,
                           long startedTick, AtomicBoolean diagnosticSent) {}

    public LedgerWebBridge() { instance = this; }

    /** Client-side pause protection: only while this integrated server owns a Ledger session. */
    public static boolean hasActiveSession() {
        LedgerWebBridge bridge = instance;
        if (bridge == null) return false;
        synchronized (bridge.lock) {
            return bridge.activeServer != null && bridge.session != null;
        }
    }


    static boolean tryOpen(ServerPlayer player, LedgerPayload initial) {
        return tryOpen(player, initial, "");
    }

    static boolean tryOpen(ServerPlayer player, LedgerPayload initial, String calling) {
        if (FMLEnvironment.dist != Dist.CLIENT || !player.server.isSingleplayer()
                || !ModList.get().isLoaded("webgui")) return false;
        LedgerWebBridge bridge = instance;
        if (bridge == null) return false;
        try {
            String url = bridge.start(player, initial, calling);
            // Browser runtime selection is handled by the installed WebGUI version.
            Class<?> api = Class.forName("land.webgui.api.WebviewApi");
            int protocol = (int) api.getMethod("protocolVersion").invoke(null);
            if (protocol != 1) throw new IllegalStateException("Unsupported WebGUI protocol " + protocol);
            api.getMethod("openGui", ServerPlayer.class, String.class).invoke(null, player, url);
            BannerClaim.LOGGER.info("WebGUI embedded Ledger open request sent for {} (protocol {}, awaiting browser page request)",
                    player.getGameProfile().getName(), protocol);
            return true;
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError error) {
            Throwable cause = error instanceof InvocationTargetException wrapped && wrapped.getCause() != null
                    ? wrapped.getCause() : error;
            BannerClaim.LOGGER.warn("Unable to open the Web Ledger", cause);
            return false;
        }
    }

    private String start(ServerPlayer player, LedgerPayload initial, String calling) throws IOException {
        synchronized (lock) {
            if (http == null || activeServer != player.server) {
                shutdown();
                activeServer = player.server;
                http = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8);
                origin = "http://127.0.0.1:" + http.getAddress().getPort();
                http.createContext("/", this::serve);
                workers = Executors.newFixedThreadPool(2, task -> {
                    Thread thread = new Thread(task, "BannerClaims-embedded-ledger");
                    thread.setDaemon(true);
                    return thread;
                });
                http.setExecutor(workers);
                http.start();
            }
            // Invalidate old browser sessions when the Ledger is reopened.
            String token = UUID.randomUUID().toString().replace("-", "")
                    + UUID.randomUUID().toString().replace("-", "");
            session = new Session(player.getUUID(), token, initial,
                    new AtomicBoolean(false), new AtomicBoolean(false),
                    player.server.overworld().getGameTime(), new AtomicBoolean(false));
            // Keep an explicit HTTP loopback address; old and new integrations can use it.
            // Do not log the URL: the fragment contains a bearer token.
            BannerClaim.LOGGER.info("Embedded Ledger local page listening at {} (session token omitted)", origin);
            return origin + "/index.html" + (calling.isEmpty() ? "" : "?calling=" + calling) + "#" + token;
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        synchronized (lock) {
            if (activeServer == event.getServer()) shutdown();
        }
    }

    /**
     * A WebviewApi.openGui call means the server handed WebGUI a payload; it
     * does NOT prove Chromium displayed the page. Report a missing browser GET
     * or an unacknowledged render only once per opening attempt. No tokens or
     * URLs are emitted to the game log or chat.
     */
    @SubscribeEvent
    public void onLedgerBrowserDiagnostic(ServerTickEvent.Post event) {
        UUID playerId;
        String message;
        synchronized (lock) {
            if (activeServer != event.getServer() || session == null || session.ready().get()) return;
            Session current = session;
            long age = event.getServer().overworld().getGameTime() - current.startedTick();
            boolean missingRequest = !current.pageRequested().get() && age >= 100L;
            boolean missingReady = current.pageRequested().get() && age >= 200L;
            if ((!missingRequest && !missingReady) || !current.diagnosticSent().compareAndSet(false, true)) return;
            playerId = current.playerId();
            if (missingRequest) {
                message = "Web Ledger: WebGUI received an open request, but its browser did not request the page. "
                        + "Check WebGUI/Rinku and Java 21; test /webgui gui @s https://example.com";
                BannerClaim.LOGGER.warn("Web Ledger browser did not request the local page within 5 seconds; "
                        + "check client WebGUI/Rinku startup and Java version");
            } else {
                message = "Web Ledger: the browser requested the page but never confirmed rendering. "
                        + "Enable WebGUI page developer tools and inspect the client log.";
                BannerClaim.LOGGER.warn("Web Ledger page was requested but did not acknowledge readiness within 10 seconds");
            }
        }
        ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
        if (player != null) player.sendSystemMessage(Component.literal(message));
    }

    private void shutdown() {
        if (http != null) http.stop(0);
        http = null;
        if (workers != null) workers.shutdownNow();
        workers = null;
        activeServer = null;
        origin = null;
        session = null;
    }

    private static final java.util.concurrent.ConcurrentHashMap<String, byte[]> STATIC_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.ConcurrentHashMap<String, byte[]> GZIP_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile long foreignRelationsCachedAt = 0L;
    private static volatile int foreignRelationsRealmCount = -1;
    private static volatile JsonArray foreignRelationsCache = null;

    private byte[] loadCachedResource(String resourcePath) throws IOException {
        byte[] cached = STATIC_CACHE.get(resourcePath);
        if (cached != null) return cached;
        try (InputStream stream = getClass().getResourceAsStream(resourcePath)) {
            if (stream == null) return null;
            byte[] bytes = stream.readAllBytes();
            STATIC_CACHE.put(resourcePath, bytes);
            return bytes;
        }
    }

    private void respondStatic(HttpExchange exchange, String resourcePath, String mime, boolean compressible) throws IOException {
        byte[] raw = loadCachedResource(resourcePath);
        if (raw == null) { respond(exchange, 404, "text/plain", "Not found"); return; }
        if (!resourcePath.endsWith("/index.html")) {
            exchange.getResponseHeaders().set("Cache-Control", "public, max-age=3600, immutable");
        }
        String acceptEnc = exchange.getRequestHeaders().getFirst("Accept-Encoding");
        if (compressible && raw.length >= 512 * 1024 && acceptEnc != null && acceptEnc.contains("gzip")) {
            byte[] gz = GZIP_CACHE.get(resourcePath);
            if (gz == null) {
                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream(raw.length / 4);
                try (java.util.zip.GZIPOutputStream gzos = new java.util.zip.GZIPOutputStream(baos)) {
                    gzos.write(raw);
                }
                gz = baos.toByteArray();
                GZIP_CACHE.put(resourcePath, gz);
            }
            exchange.getResponseHeaders().set("Content-Encoding", "gzip");
            respondBytes(exchange, 200, mime, gz);
            return;
        }
        respondBytes(exchange, 200, mime, raw);
    }

    private void serve(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
            exchange.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
                    + "font-src 'self'; connect-src 'self'; frame-src http://127.0.0.1:*; "
                    + "base-uri 'none'; form-action 'none'; object-src 'none'");
            String expected;
            synchronized (lock) { expected = origin; }
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (expected == null || host == null || !host.equals(expected.substring(7))) {
                respond(exchange, 403, "application/json", "{\"error\":\"Invalid host\"}");
                return;
            }
            if ("GET".equals(method) && Set.of(
                    "/", "/index.html", "/ledger.js", "/ledger.css", "/heraldry-studio.js",
                    "/heraldry-studio.css", "/bloodweb-v2.js", "/bloodweb-v2.css", "/atlas-flow-data.js",
                    "/atlas-effects.js", "/faith.js", "/faith.css", "/callings.js", "/callings.css",
                    "/ledger-experience.js", "/ledger-experience.css", "/moon-ledger.js", "/moon-ledger.css",
                    "/lich-ledger.js", "/lich-ledger.css", "/dragon-codex.js", "/dragon-codex.css").contains(path)) {
                Session current;
                synchronized (lock) { current = session; }
                if (current != null) current.pageRequested().set(true);
                BannerClaim.LOGGER.info("WebGUI 2 Ledger browser requested {}", path);
                String name = path.equals("/") ? "index.html" : path.substring(1);
                String mime = name.endsWith(".js") ? "text/javascript" :
                        name.endsWith(".css") ? "text/css" : "text/html";
                respondStatic(exchange, "/assets/bannerclaim/web-ledger/" + name, mime, true);
                return;
            }
            // Ledger artwork is served only from packaged resources.
            if ("GET".equals(method) && path.matches("^/ossuary-audio/(ambience|telekinesis|wheel|unlock|pickup-[1-6])\\.ogg$")) {
                respondStatic(exchange, "/assets/bannerclaim/web-ledger" + path, "audio/ogg", false);
                return;
            }
            if ("GET".equals(method) && (path.matches("^/ascendancy/[a-zA-Z0-9_-]+\\.png$")
                    || path.matches("^/culture-art/[a-z0-9_-]+\\.png$")
                    || path.matches("^/faith-art/[a-z]+-(patron|intervention)\\.jpg$")
                    || Set.of("/calling-art/moonrange.png", "/calling-art/moon-rites.png", "/calling-art/moon-constellations-outline.png",
                            "/calling-art/ossuary.png", "/calling-art/ossuary-plinths.png", "/calling-art/ossuary-objects.png",
                            "/calling-art/dragon-codex.png", "/calling-art/dragon-plates.png").contains(path)
                    || path.matches("^/(calling-art|ledger-art)/[a-z]+\\.jpg$"))) {
                respondStatic(exchange, "/assets/bannerclaim/web-ledger" + path,
                        path.endsWith(".jpg") ? "image/jpeg" : "image/png", false);
                return;
            }
            // Only allow known built-in art categories and simple file names.
            // These are packaged PNGs, not filesystem paths or user-supplied URLs.
            if ("GET".equals(method) && path.matches(
                    "^/heraldry-assets/(fabric|trim|trim_strips|damage|effects|stamps|hardware/(poles|hangers|finials|braces))/[a-z_]+\\.png$")) {
                String name=path.substring("/heraldry-assets/".length());
                respondStatic(exchange, "/assets/bannerclaim/textures/heraldry_studio/"+name, "image/png", false);
                return;
            }
            // Chromium/CEF can use an opaque (Origin: null) origin for pages opened
            // through the WebGUI browser bridge. Respond to its narrowly scoped
            // preflight without weakening the authenticated game API.
            if ("OPTIONS".equals(method)) {
                if (!allowBrowserOrigin(exchange, expected)) {
                    respond(exchange, 403, "application/json", "{\"error\":\"Cross-origin request denied\"}");
                    return;
                }
                String requestedMethod = exchange.getRequestHeaders().getFirst("Access-Control-Request-Method");
                if (!"GET".equals(requestedMethod) && !"POST".equals(requestedMethod)) {
                    respond(exchange, 405, "application/json", "{\"error\":\"Method not allowed\"}");
                    return;
                }
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST");
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "X-BC-Token, Content-Type");
                exchange.getResponseHeaders().set("Access-Control-Max-Age", "300");
                if ("true".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Access-Control-Request-Private-Network")))
                    exchange.getResponseHeaders().set("Access-Control-Allow-Private-Network", "true");
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equals(method) && !"POST".equals(method)) {
                respond(exchange, 405, "application/json", "{\"error\":\"Method not allowed\"}");
                return;
            }
            Session authenticated;
            String auth = exchange.getRequestHeaders().getFirst("X-BC-Token");
            String requestOrigin = exchange.getRequestHeaders().getFirst("Origin");
            synchronized (lock) { authenticated = session; }
            if (authenticated == null || auth == null || !MessageDigest.isEqual(
                    authenticated.token().getBytes(StandardCharsets.UTF_8), auth.getBytes(StandardCharsets.UTF_8))) {
                respond(exchange, 403, "application/json", "{\"error\":\"Session expired\"}");
                return;
            }
            if (!allowBrowserOrigin(exchange, expected)) {
                BannerClaim.LOGGER.warn("Embedded Ledger rejected browser origin {} (expected local origin or opaque WebGUI context)", requestOrigin);
                respond(exchange, 403, "application/json", "{\"error\":\"Cross-origin request denied\"}");
                return;
            }
            if (path.equals("/api/ready") && method.equals("POST")) {
                authenticated.ready().set(true);
                BannerClaim.LOGGER.info("WebGUI 2 Ledger rendered and acknowledged browser readiness");
                respond(exchange, 200, "application/json", "{\"ready\":true}");
                return;
            }
            if (path.equals("/api/state") && method.equals("GET")) {
                try {
                    respond(exchange, 200, "application/json", onServerThread(() -> state(authenticated)));
                } catch (java.util.concurrent.TimeoutException error) {
                    // An integrated server can pause while a GUI is open. The initial
                    // player-filtered snapshot still allows the Ledger to render.
                    JsonObject cached = new JsonObject();
                    cached.add("ledger", GSON.toJsonTree(authenticated.initial()));
                    cached.addProperty("paused", true);
                    cached.addProperty("message", "World paused; live data is temporarily unavailable");
                    respond(exchange, 200, "application/json", GSON.toJson(cached));
                }
                return;
            }
            if (path.equals("/api/chronicle") && method.equals("GET")) {
                respond(exchange, 200, "application/json", onServerThread(() ->
                        GSON.toJson(WorldChronicle.journalSnapshotForWeb(requirePlayer(authenticated)))));
                return;
            }
            if (path.equals("/api/catalog") && method.equals("GET")) {
                JsonObject catalog = new JsonObject();
                catalog.add("primary", catalogKinds(KingdomIdentity.PRIMARY));
                catalog.add("secondary", catalogKinds(KingdomIdentity.SECONDARY));
                catalog.add("personalities", catalogKinds(KingdomIdentity.PERSONALITY));
                com.google.gson.JsonArray units = new com.google.gson.JsonArray();
                net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream()
                    .filter(id -> "hundred_years_war".equals(id.getNamespace()))
                    .sorted(java.util.Comparator.comparing(Object::toString)).forEach(id -> {
                        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
                        if (HywTroopItems.isUnit(new net.minecraft.world.item.ItemStack(item))) units.add(id.toString());
                    });
                com.google.gson.JsonObject traits = new com.google.gson.JsonObject();
                traits.add("primary",GSON.toJsonTree(PlayerKingdomIdentity.PRIMARY));
                traits.add("secondary",GSON.toJsonTree(PlayerKingdomIdentity.SECONDARY));
                catalog.add("playerTraits",traits);
                catalog.add("cultures",GSON.toJsonTree(HoldingCatalogue.cultures()));
                catalog.add("units", units);
                com.google.gson.JsonArray mobs=new com.google.gson.JsonArray();
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                    .filter(id->"minecraft".equals(id.getNamespace()))
                    .sorted(java.util.Comparator.comparing(Object::toString))
                    .forEach(id->mobs.add(id.toString()));
                catalog.add("mobs",mobs);
                respond(exchange, 200, "application/json", GSON.toJson(catalog));
                return;
            }
            if (path.equals("/api/doctrines") && method.equals("GET")) {
                respond(exchange, 200, "application/json", onServerThread(() ->
                        GSON.toJson(DiplomacyManager.companyPlansForWeb(requirePlayer(authenticated)))));
                return;
            }
            if (path.equals("/api/admin/state") && method.equals("GET")) {
                respond(exchange, 200, "application/json", onServerThread(() -> {
                    ServerPlayer player = requirePlayer(authenticated);
                    if (!player.hasPermissions(2)) throw new IllegalArgumentException("Operator only");
                    return GSON.toJson(NpcKingdomManager.adminSnapshot(player.server));
                }));
                return;
            }
            if (path.equals("/api/doctrine/workshop") && method.equals("GET")) {
                respond(exchange, 200, "application/json", onServerThread(() -> {
                    ServerPlayer player=requirePlayer(authenticated);
                    JsonObject reply=new JsonObject();
                    reply.addProperty("url",FactionWebEditor.embeddedDoctrineUrl(player.server,player.getUUID()));
                    return GSON.toJson(reply);
                }));return;
            }
            if (path.equals("/api/workshop") && method.equals("GET")) {
                respond(exchange, 200, "application/json", onServerThread(() -> {
                    ServerPlayer player = requirePlayer(authenticated);
                    if (!player.hasPermissions(2)) throw new IllegalArgumentException("Workshop requires operator permission");
                    JsonObject reply = new JsonObject();
                    // Compact, integrated presentation; standalone /bannerclaimfactions stays untouched.
                    String link = FactionWebEditor.embeddedWorkshopUrl(player.server);
                    reply.addProperty("url", link.replace("/#", "/?embedded=1#"));
                    return GSON.toJson(reply);
                }));
                return;
            }
            if ((path.equals("/api/admin/action") || path.equals("/api/doctrine/action")) && method.equals("POST")) {
                String type = exchange.getRequestHeaders().getFirst("Content-Type");
                if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("application/json"))
                    throw new IllegalArgumentException("JSON required");
                byte[] bytes = exchange.getRequestBody().readNBytes(8193);
                if (bytes.length > 8192) throw new IllegalArgumentException("Request too large");
                JsonObject data = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (path.equals("/api/admin/action"))
                    respond(exchange, 200, "application/json", onServerThread(() -> adminAction(authenticated, data)));
                else
                    respond(exchange, 200, "application/json", onServerThread(() -> doctrineAction(authenticated, data)));
                return;
            }
            if (path.equals("/api/action") && method.equals("POST")) {
                String type = exchange.getRequestHeaders().getFirst("Content-Type");
                if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("application/json"))
                    throw new IllegalArgumentException("JSON required");
                byte[] bytes = exchange.getRequestBody().readNBytes(8193);
                if (bytes.length > 8192) throw new IllegalArgumentException("Action too large");
                JsonObject payload = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                String operationName = optional(payload, "type", 32);
                BannerClaim.LOGGER.info("Embedded Ledger action received: {}", operationName);
                String result = onServerThread(() -> action(authenticated, payload));
                BannerClaim.LOGGER.info("Embedded Ledger action completed: {}", operationName);
                respond(exchange, 200, "application/json", result);
                return;
            }
            respond(exchange, 404, "application/json", "{\"error\":\"Not found\"}");
        } catch (IllegalArgumentException e) {
            // Admin controls have historically hidden their actual failure
            // location behind a generic "For input string: \"\"" browser message.
            // Emit the complete exception to the server log so the next report
            // identifies the true failing method without exposing session tokens.
            String failedPath = exchange.getRequestURI().getPath();
            if (failedPath.startsWith("/api/admin/"))
                BannerClaim.LOGGER.error("Embedded Ledger admin request rejected at {}", failedPath, e);
            else BannerClaim.LOGGER.warn("Embedded Ledger rejected request: {}", e.getMessage());
            respond(exchange, 400, "application/json", error(e.getMessage()));
        } catch (Exception e) {
            BannerClaim.LOGGER.warn("Embedded Ledger request failed at {}", exchange.getRequestURI().getPath(), e);
            String reason = e.getMessage();
            respond(exchange, 503, "application/json", error(reason == null ? "Ledger request unavailable" : reason));
        } finally {
            exchange.close();
        }
    }

    /** Only WebGUI loopback proxy origins are accepted in addition to same-origin and opaque origins. */
    private static boolean isWebGuiLoopbackOrigin(String received) {
        // WebGUI may proxy an embedded page through its own localhost server.
        // Only exact loopback hosts are permitted; no public HTTP origins.
        try {
            java.net.URI uri = java.net.URI.create(received);
            return "http".equalsIgnoreCase(uri.getScheme())
                    && ("127.0.0.1".equalsIgnoreCase(uri.getHost())
                        || "localhost".equalsIgnoreCase(uri.getHost()))
                    && uri.getPort() > 0 && uri.getPort() <= 65535
                    && (uri.getRawUserInfo() == null)
                    && (uri.getRawPath() == null || uri.getRawPath().isEmpty())
                    && uri.getRawQuery() == null && uri.getRawFragment() == null;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /**
     * WebGUI's embedded Chromium may report an opaque Origin: null or a
     * loopback proxy origin. Exact Host and bearer-token validation still
     * protect every API operation; arbitrary public origins are rejected.
     * No wildcard CORS policy or cross-origin cookies are enabled.
     */
    private static boolean allowBrowserOrigin(HttpExchange exchange, String expected) {
        String received = exchange.getRequestHeaders().getFirst("Origin");
        if (received == null) return true; // ordinary same-origin GETs may omit it
        if (!received.equals(expected) && !received.equals("null") && !isWebGuiLoopbackOrigin(received)) return false;
        if (!exchange.getRemoteAddress().getAddress().isLoopbackAddress()) return false;
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", received);
        exchange.getResponseHeaders().set("Vary", "Origin");
        return true;
    }

    private ServerPlayer requirePlayer(Session expected) {
        MinecraftServer server;
        synchronized (lock) {
            if (session != expected) throw new IllegalArgumentException("Ledger session expired");
            server = activeServer;
        }
        if (server == null) throw new IllegalArgumentException("Server stopped");
        ServerPlayer player = server.getPlayerList().getPlayer(expected.playerId());
        if (player == null) throw new IllegalArgumentException("Player disconnected");
        return player;
    }

    private String state(Session expected) {
        ServerPlayer player = requirePlayer(expected);
        JsonObject state = new JsonObject();
        state.add("ledger", GSON.toJsonTree(ClaimEvents.ledgerSnapshotForWeb(player.serverLevel(), player)));
        DiplomacySnapshotPayload diplomacy=DiplomacyManager.snapshotForWeb(player);
        state.add("diplomacy", GSON.toJsonTree(diplomacy));
        state.addProperty("playerCulture", LedgerV94Ext.playerCulture(player));
        state.addProperty("playerRgbColor", LedgerV94Ext.playerRgbColor(player));
        state.add("foreignRelations", LedgerV94Ext.foreignRelationsCached(player.server, diplomacy));
        state.add("feudal", FeudalIndependenceV94.buildFeudalSnapshot(player));
        state.add("heraldryStudio",GSON.toJsonTree(HeraldryStudioRecipe.fromHeraldry(diplomacy.heraldry())));
        state.add("ascendancy",ascendancyState(player));
        String bookmark=player.getPersistentData().getString("RealmforgeLedgerBookmark");
        if(!bookmark.isEmpty()) state.add("ledgerBookmark",JsonParser.parseString(bookmark));
        state.add("lycanthrope",GSON.toJsonTree(com.bannerclaim.ascendancy.lycanthrope.Lycanthrope.view(player,com.bannerclaim.ascendancy.progression.Progress.load(player))));
        state.add("lycanDesign",GSON.toJsonTree(com.bannerclaim.ascendancy.lycanthrope.LycanthropeDesign.CATALOGUE));
        state.add("lich",GSON.toJsonTree(com.bannerclaim.ascendancy.lich.Lich.view(player,com.bannerclaim.ascendancy.progression.Progress.load(player))));
        state.add("lichDesign",GSON.toJsonTree(com.bannerclaim.ascendancy.lich.LichDesign.CATALOGUE));
        state.add("dragonborn",GSON.toJsonTree(com.bannerclaim.ascendancy.dragonborn.Dragonborn.view(player,com.bannerclaim.ascendancy.progression.Progress.load(player))));
        state.add("dragonDesign",GSON.toJsonTree(com.bannerclaim.ascendancy.dragonborn.DragonCodex.CHAPTERS));
        state.add("dragonForms",GSON.toJsonTree(com.bannerclaim.ascendancy.dragonborn.DragonCodex.FORMS));
        state.add("dragonRefinements",GSON.toJsonTree(com.bannerclaim.ascendancy.dragonborn.DragonCodex.REFINEMENT_NAMES));
        state.add("dragonNotes",GSON.toJsonTree(com.bannerclaim.ascendancy.dragonborn.DragonCodex.FIELD_NOTES));
        state.add("companies", PatrolManager.webCompanies(player));
        state.add("construction", PlayerHoldingConstruction.forWeb(player));
        state.addProperty("foundingCost", PlayerHoldingConstruction.foundingCost(player));
        state.addProperty("playerEmeralds", ClaimEvents.countEmeralds(player));
        state.add("pendingConquest",GSON.toJsonTree(ClaimEvents.pendingConquestForWeb(player)));
        state.add("worldStandings164",GSON.toJsonTree(NpcKingdomManager.publicStandings(player.server)));
        state.add("infrastructureCatalog",GSON.toJsonTree(HoldingInfrastructure.catalog()));
        var great=GreatWorks164.get(player.server,GreatWorks164.CRUCIBLE);
        JsonObject greatState=new JsonObject();
        greatState.addProperty("occupied",great!=null);
        greatState.addProperty("name","Pestilent Crucible");
        greatState.addProperty("cost",GreatWorks164.COST);
        greatState.addProperty("growth",GreatWorks164.GROWTH);
        greatState.addProperty("upkeep",GreatWorks164.UPKEEP);
        greatState.addProperty("radius",GreatWorks164.RADIUS);
        if(great!=null){greatState.addProperty("dimension",great.dimension());
            greatState.addProperty("x",great.x());greatState.addProperty("z",great.z());}
        state.add("greatWork",greatState);
        state.addProperty("player", player.getName().getString());
        state.addProperty("canEditFactions", player.hasPermissions(2));
        state.addProperty("creative", player.isCreative());
        state.addProperty("paused", false);
        return PlayerWarFatigueV94.injectLedgerWeariness(expected, GSON.toJson(state));
    }

    private static JsonArray foreignRelations(MinecraftServer server, DiplomacySnapshotPayload diplomacy) {
        var realms = diplomacy.kingdoms();
        long now = System.currentTimeMillis();
        JsonArray cached = foreignRelationsCache;
        if (cached != null && realms.size() == foreignRelationsRealmCount && (now - foreignRelationsCachedAt) < 5000L) {
            return cached;
        }
        JsonArray relations = new JsonArray();
        for (int i = 0; i < realms.size(); i++) {
            String first = realms.get(i).id();
            for (int j = i + 1; j < realms.size(); j++) {
                String second = realms.get(j).id();
                String status = DiplomacyManager.kingdomStatus(server, first, second);
                int score = DiplomacyManager.score(server, first, second);
                if ("NEUTRAL".equals(status) && score == 0) continue;
                JsonObject relation = new JsonObject();
                relation.addProperty("first", first);
                relation.addProperty("second", second);
                relation.addProperty("status", status);
                relation.addProperty("score", score);
                relations.add(relation);
            }
        }
        foreignRelationsCache = relations;
        foreignRelationsRealmCount = realms.size();
        foreignRelationsCachedAt = now;
        return relations;
    }

    /** Every browser field is computed from this authenticated player's saved state. */
    private static JsonObject ascendancyState(ServerPlayer player) {
        var p = com.bannerclaim.ascendancy.progression.Progress.load(player);
        JsonObject reply = new JsonObject();
        reply.addProperty("vampireWebVersion",p.vampireWebVersion);
        reply.addProperty("coreSkillsOwned",com.bannerclaim.ascendancy.progression.VampireGraph.sharedPowerCount(p.unlocked));
        reply.addProperty("legacyPurchasesRefunded",p.legacyVampireUnlocks.size());
        reply.addProperty("primary", p.primary);
        reply.addProperty("archetype", p.archetype);
        reply.addProperty("points", p.points);
        reply.addProperty("blood", p.blood);
        reply.addProperty("focus",p.focus);
        reply.addProperty("resolve",p.resolve);
        reply.addProperty("instability",p.instability);
        reply.addProperty("fateDebt",p.fateDebt);
        reply.addProperty("bloodState", com.bannerclaim.ascendancy.ability.VampireBalance.state(p.blood));
        reply.addProperty("sunlight", com.bannerclaim.ascendancy.ability.VampireSurvival.sunlight(player));
        reply.addProperty("bloodlineRank",p.bloodlineRank);
        reply.addProperty("bloodlineExperience",p.bloodlineExperience);
        reply.addProperty("bloodlineNext",p.nextBloodlineThreshold());
        reply.add("unlocked", GSON.toJsonTree(p.unlocked));
        reply.addProperty("feeding", com.bannerclaim.ascendancy.ability.VampireAbilities.isFeeding(player));
        reply.addProperty("bonded", com.bannerclaim.ascendancy.ability.VampireAbilities.isBonded(player));
        reply.addProperty("rushing", com.bannerclaim.ascendancy.ability.VampireForce.rushing(player));
        com.google.gson.JsonArray nodes = new com.google.gson.JsonArray();
        for (var node : com.bannerclaim.ascendancy.progression.VampireGraph.nodes()) {
            JsonObject value = (JsonObject) GSON.toJsonTree(node);
            value.addProperty("reason", com.bannerclaim.ascendancy.progression.VampireGraph.check(p, node.id()));
            value.addProperty("owned", p.unlocked.contains(node.id()));
            value.addProperty("implemented", com.bannerclaim.ascendancy.ability.VampireGameplayCoverage.implemented(node.id()));
            value.addProperty("wheelPower", com.bannerclaim.ascendancy.ability.VampireGameplayCoverage.active(node.id()));
            var capillary = com.bannerclaim.ascendancy.progression.VampireAugments.parse(node.id());
            if (capillary != null) {
                value.addProperty("augmentOwner", capillary.owner());
                value.addProperty("augmentFamily", capillary.family());
                value.addProperty("augmentTier", capillary.tier());
            }
            var advanced = com.bannerclaim.ascendancy.ability.VampireAdvancedBalance.get(node.id());
            if (advanced != null) {
                value.addProperty("bloodCost", advanced.bloodCost());
                value.addProperty("cooldownSeconds", advanced.cooldownTicks() / 20.0);
            }
            nodes.add(value);
        }
        reply.add("nodes", nodes);
        reply.addProperty("ironPresent", ModList.get().isLoaded("irons_spellbooks"));
        return reply;
    }

    /** Browser actions are narrow, server-authoritative and never dispatch arbitrary commands. */
    private String ascendancyAction(ServerPlayer player, JsonObject data, String operation) {
        var p = com.bannerclaim.ascendancy.progression.Progress.load(player);
        String message;
        switch (operation) {
            case "asc_choose" -> {
                if (!p.primary.isEmpty()) throw new IllegalArgumentException("You have already chosen a primary class");
                p.primary = "vampire";
                p.blood = com.bannerclaim.ascendancy.ability.VampireBalance.INITIAL_BLOOD;
                p.points = Math.max(1,p.points);
                message = "Your Vampire bloodline has awakened. One starting skill point awarded.";
            }
            case "asc_unlock" -> {
                String id = string(data,"node",64);
                var n = com.bannerclaim.ascendancy.progression.VampireGraph.get(id);
                if (!"vampire".equals(p.primary) || n == null)
                    throw new IllegalArgumentException("Only authored Vampire skills can be purchased here");
                String reason = com.bannerclaim.ascendancy.progression.VampireGraph.check(p,id);
                if (!reason.isEmpty()) throw new IllegalArgumentException(reason);
                if (!p.unlock(id)) throw new IllegalArgumentException("Unable to unlock this skill");
                message = "Unlocked " + n.title() + ". Remaining skill points: " + p.points;
            }
            case "asc_path" -> {
                String id = string(data,"path",64);
                if (!java.util.Set.of("nightstalker", "blood_sovereign", "dreadlord", "crimson_alchemist", "sanguine_oracle").contains(id))
                    throw new IllegalArgumentException("Unknown Ascendancy path");
                if (!"vampire".equals(p.primary) || !p.selectArchetype(id))
                    throw new IllegalArgumentException("This exclusive Ascendancy needs one selected skill in all five shared branches and no existing specialization");
                message = "You have chosen the " + id.replace('_',' ') + " bloodline.";
            }
            default -> throw new IllegalArgumentException("Unsupported Ascendancy operation");
        }
        p.save(player);
        com.bannerclaim.ascendancy.network.ProgressSync.send(player);
        JsonObject result = new JsonObject();
        result.addProperty("message",message);
        result.add("ascendancy",ascendancyState(player));
        return GSON.toJson(result);
    }

    private static com.google.gson.JsonArray catalogKinds(KingdomIdentity.Kind[] kinds) {
        com.google.gson.JsonArray result = new com.google.gson.JsonArray();
        for (KingdomIdentity.Kind kind : kinds) {
            JsonObject item = new JsonObject();
            item.addProperty("id",kind.id()); item.addProperty("name",kind.name());
            item.addProperty("description",kind.description()); item.addProperty("rules",kind.rules());
            item.add("details",GSON.toJsonTree(KingdomIdentity.effectDetails(kind)));
            result.add(item);
        }
        return result;
    }
    private String adminAction(Session expected, JsonObject data) {
        ServerPlayer player = requirePlayer(expected);
        if (!player.hasPermissions(2)) throw new IllegalArgumentException("Operator only");
        String command = string(data, "action", 64);
        // Never bridge arbitrary Minecraft commands; only existing audited admin operations.
        java.util.Set<String> allowed = java.util.Set.of(
            "force_cycle", "toggle_ai", "upgrade_holding", "upgrade_garrison", "refresh",
            "cycle_primary", "cycle_secondary", "cycle_personality", "simulation",
            "quickstart", "debug_record_start", "debug_record_stop", "debug_dump",
            "debug_sim_start", "debug_sim_cancel", "debug_sim_status");
        java.util.Set<String> allowedCmd = java.util.Set.of(
            "Kingdom info", "Kingdom debug", "Expand outpost", "List patrols",
            "Deploy patrol", "Recall patrol", "Destroy patrol", "Add 100 emeralds",
            "Remove 100 emeralds", "Set growth 30", "AI on", "AI off",
            "Skirmishes on", "Skirmishes off", "Teleport to claim", "End siege",
            "Reset claim cooldown", "Reset player cooldown", "Test mode fast",
            "Test mode normal", "Test mode off", "POI outputs");
        if (!allowed.contains(command) && !(command.startsWith("cmd:") && allowedCmd.contains(command.substring(4))))
            throw new IllegalArgumentException("Unsupported admin operation");
        String kingdom = optional(data, "kingdom", 128);
        // Only two operations address a holding by numeric index. Every other
        // admin action is independent of an index, so never parse any browser
        // value for Quickstart, simulation controls, kingdom commands, etc.
        // This also keeps old WebGUI clients sending a blank index compatible.
        int index = (command.equals("upgrade_holding") || command.equals("upgrade_garrison"))
                ? number(data, "index") : 0;
        if (index < 0 || index > 63) throw new IllegalArgumentException("Invalid holding index");
        String argument = optional(data, "argument", 128);
        JsonObject response = new JsonObject();
        if (command.equals("quickstart")) {
            // Unlike generic admin actions, Quickstart must report a real failure
            // to the browser. The old safe(...) wrapper only sent the failure
            // to Minecraft chat, so the Ledger could incorrectly say "dispatched".
            NpcKingdomManager.quickstart(player.createCommandSourceStack());
            response.addProperty("message", "Quickstart completed. See Minecraft chat for kingdom locations.");
        } else {
            NpcKingdomManager.adminWebAction(player,new AdminActionPayload(command,kingdom,index,argument));
            response.addProperty("message", "Admin command dispatched using the existing simulation rules");
        }
        return GSON.toJson(response);
    }
    private String doctrineAction(Session expected, JsonObject data) {
        ServerPlayer player = requirePlayer(expected);
        String operation = string(data, "operation", 12);
        String name = string(data, "name", 32);
        com.google.gson.JsonArray roster = data.has("roster") && data.get("roster").isJsonArray()
                ? data.getAsJsonArray("roster") : null;
        String message = DiplomacyManager.companyPlanActionForWeb(player,operation,name,roster);
        JsonObject response = new JsonObject();response.addProperty("message",message);
        return GSON.toJson(response);
    }
    private String action(Session expected, JsonObject data) {
        ServerPlayer player = requirePlayer(expected);
        String operation = string(data, "type", 32);
        if(operation.equals("ledger_bookmark")) {
            if(!data.has("bookmark")||!data.get("bookmark").isJsonObject()) throw new IllegalArgumentException("Invalid Ledger bookmark.");
            String bookmark=GSON.toJson(data.getAsJsonObject("bookmark"));
            if(bookmark.length()>2048) throw new IllegalArgumentException("Ledger bookmark too large.");
            player.getPersistentData().putString("RealmforgeLedgerBookmark",bookmark);
            return "{}";
        }
        if(operation.equals("dragon")) {
            String message=com.bannerclaim.ascendancy.dragonborn.Dragonborn.manage(player,string(data,"operation",24),optional(data,"value",48),number(data,"choice"));
            JsonObject reply=new JsonObject();reply.addProperty("message",message);return GSON.toJson(reply);
        }
        if(operation.equals("lich")){
            String message=com.bannerclaim.ascendancy.lich.Lich.manage(player,string(data,"operation",24),optional(data,"value",48),number(data,"choice"));
            JsonObject reply=new JsonObject();reply.addProperty("message",message);return GSON.toJson(reply);
        }
        if(operation.equals("lycan")){
            String message=com.bannerclaim.ascendancy.lycanthrope.Lycanthrope.manage(player,string(data,"operation",24),optional(data,"value",48),number(data,"choice"));
            JsonObject reply=new JsonObject();reply.addProperty("message",message);return GSON.toJson(reply);
        }
        if (operation.equals("asc_choose") || operation.equals("asc_unlock") || operation.equals("asc_path"))
            return ascendancyAction(player, data, operation);
        String dimension = optional(data, "dimension", 128);
        int x = number(data, "x"), y = number(data, "y"), z = number(data, "z");
        // Construction and garrison commands are validated on the server; the
        // browser cannot choose its own kingdom or silently claim territory.
        if(operation.equals("establish_kingdom")) {
            String name=string(data,"name",32);
            String colorHex=optional(data,"color",16);
            int rgb=0xFFFFFF;
            if(colorHex.matches("#?[0-9A-Fa-f]{6}"))rgb=Integer.parseInt(colorHex.startsWith("#")?colorHex.substring(1):colorHex,16)&0xFFFFFF;
            String culture=string(data,"culture",32);
            String primary=string(data,"primary",48);
            String secondary=string(data,"secondary",48);
            String heraldryEncoded="";
            if(data.has("recipe")&&data.get("recipe").isJsonObject()){
                HeraldryStudioRecipe.Recipe recipe=HeraldryStudioWebJson.fromWebJson(data.getAsJsonObject("recipe"));
                heraldryEncoded=HeraldryStudioRecipe.encode(recipe);
            }
            String message=LedgerV94Ext.establishKingdom(player,name,colorHex,culture,primary,secondary,heraldryEncoded);
            JsonObject reply=new JsonObject();reply.addProperty("message",message);
            return GSON.toJson(reply);
        }
        if(operation.equals("establish_hold")) {
            if(!DiplomacyManager.isKingdomLeader(player.server,player.getUUID()))
                throw new IllegalArgumentException("Found a kingdom and become its leader before establishing holdings");
            int cost=PlayerHoldingConstruction.foundingCost(player);
            if(ClaimEvents.countEmeralds(player)<cost)
                throw new IllegalArgumentException("Founding with the initial ten guards costs "+cost+" emeralds");
            String name=optional(data,"name",32);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new HoldSelectionPayload(name,player.serverLevel().dimension().location().toString()));
            JsonObject reply=new JsonObject();reply.addProperty("message","Opening Xaero's World Map — click a location to establish a holding.");
            return GSON.toJson(reply);
        }
        if(operation.equals("regiment_transfer")){
            String result=PatrolManager.transferBetweenRegiments(player,
                string(data,"name",32),string(data,"recipient",32),
                number(data,"count"),number(data,"slot"));
            JsonObject reply=new JsonObject();reply.addProperty("message",result);return GSON.toJson(reply);
        }
        if(operation.equals("regiment_station")||operation.equals("regiment_unstation")
            ||operation.equals("garrison_transfer")){
            String company=string(data,"name",32);
            String result;
            if(operation.equals("regiment_station"))
                result=PatrolManager.stationRegiment(player,company,dimension,x,z);
            else if(operation.equals("regiment_unstation"))
                result=PatrolManager.unstationRegiment(player,company);
            else result=PatrolManager.transferWithGarrison(player,company,dimension,x,z,
                number(data,"tier"),number(data,"count"),
                "deposit".equals(string(data,"direction",12)),number(data,"slot"));
            JsonObject reply=new JsonObject();reply.addProperty("message",result);return GSON.toJson(reply);
        }
        if(operation.equals("garrison_upgrade")||operation.equals("garrison_recruit")||operation.equals("garrison_configure")) {
            String result;
            if(operation.equals("garrison_upgrade")) result=PlayerHoldingConstruction.upgrade(player,dimension,x,z);
            else if(operation.equals("garrison_recruit")) result=PlayerHoldingConstruction.recruit(player,dimension,x,z,number(data,"tier"),number(data,"count"));
            else result=PlayerHoldingConstruction.configure(player,dimension,x,z,number(data,"tier"),string(data,"doctrine",32));
            JsonObject reply=new JsonObject();reply.addProperty("message",result);return GSON.toJson(reply);
        }
        if(operation.equals("great_work")){
            String result=ClaimEvents.constructGreatWork(player,dimension,x,y,z,string(data,"work",48));
            JsonObject reply=new JsonObject();reply.addProperty("message",result);return GSON.toJson(reply);
        }
        if(operation.equals("infrastructure")){
            String result=ClaimEvents.changeInfrastructure(player,dimension,x,y,z,
                string(data,"category",24),string(data,"operation",16),optional(data,"charter",32));
            JsonObject reply=new JsonObject();reply.addProperty("message",result);return GSON.toJson(reply);
        }
        if(operation.equals("feudal")) {
            String message=FeudalIndependenceV94.handlePlayerAction(player,string(data,"operation",24),optional(data,"target",128),number(data,"amount"));
            JsonObject reply=new JsonObject();reply.addProperty("message",message);return GSON.toJson(reply);
        }
        if(operation.equals("muster")) {
            String doctrine=string(data,"doctrine",32);
            String company=optional(data,"name",32);
            String message=PatrolManager.musterDoctrine(player,doctrine,company,dimension,x,y,z);
            JsonObject response=new JsonObject();response.addProperty("message",message);
            return GSON.toJson(response);
        }
        if(operation.equals("troop_transfer"))
            throw new IllegalArgumentException("Regiment scroll inventories are retired; use Regiment Outfit and doctrine recruitment");
        switch (operation) {
            case "conquest" -> player.sendSystemMessage(Component.literal(
                    ClaimEvents.resolvePendingPlayerConquest(player,string(data,"choice",8))));
            case "collect" -> ClaimEvents.collectLedgerForWeb(player,
                    new LedgerCollectPayload(dimension, x, y, z));
            case "travel" -> ClaimEvents.travelFromLedger(player,
                    new LedgerTravelPayload(dimension, x, y, z));
            case "upgrade" -> ClaimEvents.purchaseGarrison(player,
                    new HoldingUpgradePayload(dimension, x, y, z, string(data, "upgrade", 32)));
            case "garrison" -> ClaimEvents.openGarrisonMenu(player,
                    new GarrisonMenuPayload(dimension, x, y, z));
            case "intrigue" -> ClaimEvents.performIntrigue(player,
                    new IntrigueActionPayload(string(data, "operation", 16), dimension, x, y, z));
            case "heraldry_studio" -> {
                if(!data.has("recipe")||!data.get("recipe").isJsonObject())
                    throw new IllegalArgumentException("Missing heraldry design");
                HeraldryStudioRecipe.Recipe recipe=HeraldryStudioWebJson.fromWebJson(data.getAsJsonObject("recipe"));
                if(!DiplomacyManager.saveHeraldryStudio(player,HeraldryStudioRecipe.encode(recipe)))
                    throw new IllegalArgumentException("Only the kingdom leader can save a valid heraldry design");
            }
            case "diplomacy" -> {
                String dipOp = string(data, "operation", 32);
                String dipVal = optional(data, "value", 128);
                if ("color".equals(dipOp)) LedgerV94Ext.setPlayerRgbColor(player, dipVal);
                else DiplomacyManager.act(player, new DiplomacyActionPayload(dipOp, dipVal));
            }
            case "patrol" -> PatrolManager.action(player,
                    new PatrolPacket(string(data, "operation", 24), optional(data, "name", 32), dimension, x, y, z));
            case "chronicle" -> WorldChronicle.openJournal(player);
            case "native" -> ClaimMapNetwork.sendLedger(player,
                    ClaimEvents.ledgerSnapshotForWeb(player.serverLevel(), player));
            default -> throw new IllegalArgumentException("Unsupported Ledger action");
        }
        JsonObject response = new JsonObject();
        response.addProperty("message", "Request handled by Minecraft. Check the updated holding and game messages for the result.");
        return GSON.toJson(response);
    }

    private static String string(JsonObject data, String key, int max) {
        String result = optional(data, key, max);
        if (result.isBlank()) throw new IllegalArgumentException("Missing " + key);
        return result;
    }
    private static String optional(JsonObject data, String key, int max) {
        if (!data.has(key) || data.get(key).isJsonNull()) return "";
        String value = data.get(key).getAsString();
        if (value.length() > max) throw new IllegalArgumentException("Invalid " + key);
        return value;
    }
    private static int number(JsonObject data, String key) {
        // Optional WebGUI integer fields (such as a holding index) may arrive
        // omitted or blank. Treat both as the default rather than calling
        // JsonPrimitive.getAsInt() on "" (NumberFormatException).
        if (!data.has(key) || data.get(key).isJsonNull()) return 0;
        String value = data.get(key).getAsString().trim();
        if (value.isEmpty()) return 0;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid numeric field: " + key, ex);
        }
    }
    private String onServerThread(Callable<String> job) throws Exception {
        MinecraftServer server;
        synchronized (lock) { server = activeServer; }
        if (server == null) throw new IllegalStateException("Server stopped");
        CompletableFuture<String> future = new CompletableFuture<>();
        // If the integrated server is paused and the browser times out, a queued
        // purchase must NOT execute minutes later when the player closes the UI.
        AtomicBoolean expired = new AtomicBoolean(false);
        server.execute(() -> {
            if (expired.get()) return;
            try { future.complete(job.call()); }
            catch (Exception error) { future.completeExceptionally(error); }
        });
        try { return future.get(8, TimeUnit.SECONDS); }
        catch (java.util.concurrent.TimeoutException timeout) {
            expired.set(true);
            BannerClaim.LOGGER.warn("Embedded Ledger action timed out waiting for the Minecraft server thread; "
                    + "check that the WebGUI screen does not pause the integrated server");
            throw new IllegalStateException("Minecraft did not process the request within 8 seconds. "
                    + "A queued action will be skipped; check your holdings before retrying.", timeout);
        }
        catch (ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof IllegalArgumentException invalid) throw invalid;
            throw new IllegalStateException("Server action failed", cause);
        }
    }
    private static String error(String message) {
        JsonObject response = new JsonObject();
        response.addProperty("error", message == null ? "Invalid request" : message);
        return GSON.toJson(response);
    }
    private static void respond(HttpExchange exchange, int status, String mime, String content) throws IOException {
        respondBytes(exchange, status, mime, content.getBytes(StandardCharsets.UTF_8));
    }
    private static void respondBytes(HttpExchange exchange, int status, String mime, byte[] bytes) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", mime + "; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }
}
