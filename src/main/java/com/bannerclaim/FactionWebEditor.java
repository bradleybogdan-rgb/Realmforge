package com.bannerclaim;

import com.google.gson.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * Experimental, clean-room Realmforge faction editor. NOT the Armed Mobs Warfare editor.
 * Bound to loopback only; a short-lived admin bearer token never enters the HTTP request URL.
 * All NBT/state mutations are dispatched to the Minecraft server thread.
 */
public final class FactionWebEditor {
    private static volatile FactionWebEditor instance;
    public FactionWebEditor() { instance = this; }

    /** Only called from the integrated server after operator permissions are verified. */
    static String embeddedWorkshopUrl(MinecraftServer server) throws IOException {
        FactionWebEditor editor = instance;
        if (editor == null) throw new IOException("Faction editor not initialized");
        return editor.start(server);
    }

    private static final Gson GSON=new Gson();
    private final Object lock=new Object();
    private HttpServer http;
    private ExecutorService workers;
    private MinecraftServer activeServer;
    private String token;
    private String doctrineToken;
    private java.util.UUID doctrinePlayer;
    private String origin;

    static String embeddedDoctrineUrl(MinecraftServer server,java.util.UUID playerId) throws IOException {
        FactionWebEditor editor=instance;
        if(editor==null)throw new IOException("Workshop is not initialized");
        synchronized(editor.lock){
            editor.start(server);
            editor.doctrinePlayer=playerId;
            editor.doctrineToken=UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","");
            return editor.origin+"/?embedded=1&doctrine=1#"+editor.doctrineToken;
        }
    }

    @SubscribeEvent
    public void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("bannerclaimfactions")
            .requires(source->source.hasPermission(2))
            .executes(context->{
                try{
                    String link=start(context.getSource().getServer());
                    context.getSource().sendSuccess(()->Component.literal("[Realmforge] Open the experimental faction editor: ")
                        .append(Component.literal(link).withStyle(style->style
                            .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL,link))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Local browser editor; admin access only"))))),false);
                    context.getSource().sendSuccess(()->Component.literal("Only a browser on the Minecraft server's own computer can reach this address. Keep this private link secret."),false);
                    return 1;
                }catch(Exception error){
                    BannerClaim.LOGGER.error("Unable to start faction web editor",error);
                    context.getSource().sendFailure(Component.literal("Unable to start faction editor: "+error.getMessage()));
                    return 0;
                }
            }));
    }

    private String start(MinecraftServer server) throws IOException {
        synchronized(lock){
            if(http!=null&&activeServer==server)return origin+"/#"+token;
            shutdown();
            activeServer=server;
            token=UUID.randomUUID().toString().replace("-","")+UUID.randomUUID().toString().replace("-","");
            http=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),8);
            origin="http://127.0.0.1:"+http.getAddress().getPort();
            http.createContext("/",this::serve);
            workers=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"BannerClaim-faction-editor-http");t.setDaemon(true);return t;});
            http.setExecutor(workers);
            http.start();
            return origin+"/#"+token;
        }
    }

    @SubscribeEvent
    public void stopped(ServerStoppedEvent event){
        synchronized(lock){if(activeServer==event.getServer())shutdown();}
    }

    private void shutdown(){
        if(http!=null)http.stop(0);
        http=null;
        if(workers!=null)workers.shutdownNow();
        workers=null;activeServer=null;token=null;doctrineToken=null;doctrinePlayer=null;origin=null;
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

    private void serve(HttpExchange exchange) throws IOException {
        try{
            String path=exchange.getRequestURI().getPath();
            exchange.getResponseHeaders().set("Cache-Control","no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy","no-referrer");
            exchange.getResponseHeaders().set("Content-Security-Policy","default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self' blob:; connect-src 'self'; base-uri 'none'; form-action 'none'");
            if(!"GET".equals(exchange.getRequestMethod())&&!"POST".equals(exchange.getRequestMethod())&&!"OPTIONS".equals(exchange.getRequestMethod())){
                respond(exchange,405,"application/json", "{\"error\":\"Method not allowed\"}");return;
            }
            String host=exchange.getRequestHeaders().getFirst("Host");
            String expected;
            synchronized(lock){expected=origin;}
            if(expected==null||host==null||!host.equals(expected.substring("http://".length()))){
                respond(exchange,403,"application/json","{\"error\":\"Invalid host\"}");return;
            }
            if("OPTIONS".equals(exchange.getRequestMethod())){
                if(!allowBrowserOrigin(exchange,expected)){
                    respond(exchange,403,"application/json","{\"error\":\"Cross-origin request denied\"}");return;
                }
                String requestedMethod=exchange.getRequestHeaders().getFirst("Access-Control-Request-Method");
                if(!"GET".equals(requestedMethod)&&!"POST".equals(requestedMethod)){
                    respond(exchange,405,"application/json","{\"error\":\"Method not allowed\"}");return;
                }
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods","GET, POST");
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers","X-BC-Token, Content-Type");
                exchange.getResponseHeaders().set("Access-Control-Max-Age","300");
                if("true".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Access-Control-Request-Private-Network")))
                    exchange.getResponseHeaders().set("Access-Control-Allow-Private-Network","true");
                exchange.sendResponseHeaders(204,-1);return;
            }
            if("GET".equals(exchange.getRequestMethod())&&(path.equals("/")||path.equals("/app.js")||path.equals("/style.css"))){
                String resource="/assets/bannerclaim/faction-editor/"+(path.equals("/")?"index.html":path.substring(1));
                try(InputStream stream=getClass().getResourceAsStream(resource)){
                    if(stream==null){respond(exchange,404,"text/plain","Not found");return;}
                    respond(exchange,200,path.endsWith(".js")?"text/javascript":path.endsWith(".css")?"text/css":"text/html",new String(stream.readAllBytes(),StandardCharsets.UTF_8));
                }
                return;
            }
            String auth=exchange.getRequestHeaders().getFirst("X-BC-Token");
            String requestOrigin=exchange.getRequestHeaders().getFirst("Origin");
            boolean doctrineSession;
            java.util.UUID doctrineOwner;
            synchronized(lock){
                doctrineSession=auth!=null&&doctrineToken!=null&&constantTimeMatch(doctrineToken,auth);
                doctrineOwner=doctrinePlayer;
                if(!doctrineSession&&(token==null||auth==null||!constantTimeMatch(token,auth))){
                    respond(exchange,403,"application/json","{\"error\":\"Editor session expired or unauthorized\"}");return;
                }
            }
            if(!allowBrowserOrigin(exchange,expected)){
                BannerClaim.LOGGER.warn("Faction Workshop rejected browser origin {}",requestOrigin);
                respond(exchange,403,"application/json","{\"error\":\"Cross-origin request denied\"}");return;
            }
            if(path.equals("/api/state")&&"GET".equals(exchange.getRequestMethod())){
                respond(exchange,200,"application/json",onServerThread(()->
                    doctrineSession?doctrineSnapshot(activeServer,doctrineOwner):snapshot(activeServer)));return;
            }
            if(path.equals("/api/previewmesh")&&"POST".equals(exchange.getRequestMethod())){
                String type=exchange.getRequestHeaders().getFirst("Content-Type");
                if(type==null||!type.toLowerCase(Locale.ROOT).startsWith("application/json"))
                    throw new IllegalArgumentException("JSON required");
                byte[] body=exchange.getRequestBody().readNBytes(8193);
                if(body.length>8192)throw new IllegalArgumentException("Preview request too large");
                JsonObject request=JsonParser.parseString(new String(body,StandardCharsets.UTF_8)).getAsJsonObject();
                if(!request.has("entity")||request.get("entity").getAsString().length()>150)
                    throw new IllegalArgumentException("Invalid preview entity");
                // Only an integrated (single-player/LAN-host) game has a client renderer
                // in the same process as this loopback-only HTTP editor.
                MinecraftServer game;
                synchronized(lock){game=activeServer;}
                if(game==null)throw new IllegalStateException("Server stopped");
                // NeoForge 1.21 removed DistExecutor. Keep the reference to the
                // client-only renderer behind the physical-client check, so the
                // common editor can still load on a dedicated server.
                if(FMLEnvironment.dist!=Dist.CLIENT)
                    throw new IllegalStateException("Real previews require the local Minecraft client; dedicated server is not supported yet");
                CompletableFuture<String> frame=FactionMeshCaptureClient.capture(game,request);
                String model;
                try{model=frame.get(25,TimeUnit.SECONDS);}
                catch(ExecutionException e){throw new IllegalStateException(e.getCause()==null?"Entity preview failed":e.getCause().getMessage(),e.getCause());}
                respond(exchange,200,"application/json",model);return;
            }
            if(doctrineSession && path.equals("/api/doctrine/save") && "POST".equals(exchange.getRequestMethod())){
                byte[] body=exchange.getRequestBody().readNBytes(65537);
                if(body.length>65536)throw new IllegalArgumentException("Doctrine too large");
                JsonObject payload=JsonParser.parseString(new String(body,StandardCharsets.UTF_8)).getAsJsonObject();
                respond(exchange,200,"application/json",onServerThread(()->{
                    net.minecraft.server.level.ServerPlayer player=activeServer.getPlayerList().getPlayer(doctrineOwner);
                    if(player==null)throw new IllegalArgumentException("Player disconnected");
                    String name=payload.get("name").getAsString();
                    String operation=payload.get("operation").getAsString();
                    JsonArray roster=payload.has("roster")?payload.getAsJsonArray("roster"):null;
                    return ok(DiplomacyManager.companyPlanActionForWeb(player,operation,name,roster));
                }));return;
            }
            if(doctrineSession && path.equals("/api/company/refit") && "POST".equals(exchange.getRequestMethod())){
                byte[] body=exchange.getRequestBody().readNBytes(65537);
                if(body.length>65536)throw new IllegalArgumentException("Refit too large");
                JsonObject payload=JsonParser.parseString(new String(body,StandardCharsets.UTF_8)).getAsJsonObject();
                respond(exchange,200,"application/json",onServerThread(()->{
                    net.minecraft.server.level.ServerPlayer player=activeServer.getPlayerList().getPlayer(doctrineOwner);
                    if(player==null)throw new IllegalArgumentException("Player disconnected");
                    return ok(PatrolManager.refitCompany(player,payload.get("name").getAsString(),payload.getAsJsonArray("roster")));
                }));return;
            }
            if(doctrineSession){respond(exchange,403,"application/json","{\"error\":\"Player workshop cannot modify NPC factions\"}");return;}
            if(path.startsWith("/api/")&&"POST".equals(exchange.getRequestMethod())){
                String type=exchange.getRequestHeaders().getFirst("Content-Type");
                if(type==null||!type.toLowerCase(Locale.ROOT).startsWith("application/json"))throw new IllegalArgumentException("JSON required");
                byte[] body=exchange.getRequestBody().readNBytes(131073);
                if(body.length>131072)throw new IllegalArgumentException("Request too large");
                JsonObject payload=JsonParser.parseString(new String(body,StandardCharsets.UTF_8)).getAsJsonObject();
                String result=onServerThread(()->edit(activeServer,path,payload));
                respond(exchange,200,"application/json",result);return;
            }
            respond(exchange,404,"application/json","{\"error\":\"Not found\"}");
        }catch(IllegalArgumentException | JsonParseException e){
            respond(exchange,400,"application/json",error(e.getMessage()));
        }catch(Exception e){
            BannerClaim.LOGGER.warn("Faction editor request failed",e);
            respond(exchange,503,"application/json",error("Editor not available: "+e.getClass().getSimpleName()));
        }finally{exchange.close();}
    }

    private static boolean constantTimeMatch(String a,String b){
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));
    }
    private static void respond(HttpExchange exchange,int status,String mime,String content) throws IOException {
        byte[] data=content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type",mime+"; charset=utf-8");
        exchange.sendResponseHeaders(status,data.length);
        try(var stream=exchange.getResponseBody()){stream.write(data);}
    }
    private static void respondBytes(HttpExchange exchange,int status,String mime,byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type",mime);
        exchange.sendResponseHeaders(status,data.length);
        try(var stream=exchange.getResponseBody()){stream.write(data);}
    }
    private static String error(String message){JsonObject o=new JsonObject();o.addProperty("error",message);return GSON.toJson(o);}
    private static String ok(String message){JsonObject o=new JsonObject();o.addProperty("message",message);return GSON.toJson(o);}
    private String onServerThread(Callable<String> job) throws Exception {
        MinecraftServer server;
        synchronized(lock){server=activeServer;}
        if(server==null)throw new IllegalStateException("Server is stopped");
        CompletableFuture<String> future=new CompletableFuture<>();
        server.execute(()->{
            try{future.complete(job.call());}
            catch(Exception e){future.completeExceptionally(e);}
        });
        try{return future.get(8,TimeUnit.SECONDS);}
        catch(ExecutionException e){
            Throwable cause=e.getCause();
            if(cause instanceof IllegalArgumentException invalid)throw invalid;
            throw new IllegalStateException("Game-server task failed",cause);
        }
    }

    /** Internal, integrated-server-only entry points for the in-game ledger workshop.
     * Identical snapshots and validators to the browser editor; no unauthenticated
     * HTTP token is transferred to the client. Invoke on the server thread ONLY. */
    static String snapshotForLedger(MinecraftServer server, java.util.UUID playerId) {
        requireLedgerOperator(server, playerId);
        return snapshot(server);
    }
    static String editForLedger(MinecraftServer server, java.util.UUID playerId,
                                String path, JsonObject data) {
        requireLedgerOperator(server, playerId);
        if (path == null || !path.startsWith("/api/") || path.length() > 64)
            throw new IllegalArgumentException("Invalid editor operation");
        return edit(server, path, data);
    }
    private static void requireLedgerOperator(MinecraftServer server, java.util.UUID playerId) {
        net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player == null || !player.hasPermissions(2))
            throw new SecurityException("Faction Workshop requires a level-two operator");
    }

    /** Player-scoped data: only their kingdom doctrines, never operator NPC controls. */
    private static String doctrineSnapshot(MinecraftServer server,java.util.UUID playerId){
        net.minecraft.server.level.ServerPlayer player=server.getPlayerList().getPlayer(playerId);
        if(player==null)throw new IllegalArgumentException("Player disconnected");
        JsonObject response=new JsonObject();
        response.add("doctrines",DiplomacyManager.companyPlansForWeb(player));
        response.add("refitCompanies",PatrolManager.refitRosterForWeb(player));
        JsonArray unitItems=new JsonArray();
        BuiltInRegistries.ITEM.keySet().stream().filter(id->"hundred_years_war".equals(id.getNamespace()))
            .sorted(Comparator.comparing(ResourceLocation::toString)).forEach(id->{
                if(HywTroopItems.isUnit(new ItemStack(BuiltInRegistries.ITEM.get(id))))unitItems.add(id.toString());
            });
        BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(id->"minecraft".equals(id.getNamespace()))
            .sorted(Comparator.comparing(ResourceLocation::toString)).forEach(id->{
                if(MobUnitCatalog.isVanillaMob(id,server.overworld()))unitItems.add(id.toString());
            });
        response.add("unitItems",unitItems);
        JsonObject unitEntities=new JsonObject();
        for(JsonElement element:unitItems){
            String id=element.getAsString();
            if(id.startsWith("minecraft:")){
                unitEntities.addProperty(id,id);
                continue;
            }
            try{
                Object entity=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getClass()
                    .getMethod("getEntityType").invoke(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                if(entity instanceof net.minecraft.world.entity.EntityType<?> type)
                    unitEntities.addProperty(id,BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            }catch(ReflectiveOperationException ignored){}
        }
        response.add("unitEntityTypes",unitEntities);
        JsonArray entities=new JsonArray();
        BuiltInRegistries.ENTITY_TYPE.keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString))
            .forEach(id->entities.add(id.toString()));
        response.add("previewEntityTypes",entities);
        response.add("equipment",FactionBlueprints.equipmentChoices());
        response.add("compositions",GSON.toJsonTree(FactionBlueprints.COMPOSITIONS));
        JsonObject defaults=new JsonObject();
        for(String composition:FactionBlueprints.COMPOSITIONS)
            defaults.add(composition,GSON.toJsonTree(NpcKingdomManager.editorDefaultRoster(composition)));
        response.add("defaultRosters",defaults);
        response.add("unitPresets",new JsonObject());
        response.add("companyPresets",new JsonObject());
        response.add("kingdoms",new JsonArray());
        return GSON.toJson(response);
    }

    private static String snapshot(MinecraftServer server){
        NpcKingdomManager.State state=NpcKingdomManager.state(server);
        JsonObject response=new JsonObject();
        response.add("cultures",GSON.toJsonTree(NpcKingdomManager.CULTURES));
        response.add("compositions",GSON.toJsonTree(new String[]{"MILITIA","INFANTRY","ARCHERS","CAVALRY","HEAVY","ARTILLERY","MIXED","ELITE"}));
        response.add("primary",kinds(KingdomIdentity.PRIMARY));
        response.add("secondary",kinds(KingdomIdentity.SECONDARY));
        response.add("personalities",kinds(KingdomIdentity.PERSONALITY));
        JsonArray availableItems=new JsonArray();
        BuiltInRegistries.ITEM.keySet().stream().filter(id->"hundred_years_war".equals(id.getNamespace()))
            .sorted(Comparator.comparing(ResourceLocation::toString)).forEach(id->{
                Item item=BuiltInRegistries.ITEM.get(id);
                if(HywTroopItems.isUnit(new ItemStack(item)))availableItems.add(id.toString());
            });
        response.add("unitItems",availableItems);
        // A recruitment scroll is not an entity id. Resolve its actual entity type
        // through the same HYW getEntityType() API already used by recruitment.
        JsonObject unitEntities=new JsonObject();
        for(JsonElement element:availableItems){
            String itemId=element.getAsString();
            try{
                Item item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
                Object result=item.getClass().getMethod("getEntityType").invoke(item);
                if(result instanceof net.minecraft.world.entity.EntityType<?> entityType){
                    ResourceLocation actual = BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
                    // Prefer an exact registered entity name for same-named scrolls;
                    // avoid previewing e.g. a war hound for the scroll_warrior slot.
                    String plain = ResourceLocation.parse(itemId).getPath().replaceFirst("^scroll_", "");
                    ResourceLocation matching = ResourceLocation.fromNamespaceAndPath(actual.getNamespace(), plain);
                    if(!actual.getPath().contains(plain) && BuiltInRegistries.ENTITY_TYPE.containsKey(matching))
                        actual = matching;
                    unitEntities.addProperty(itemId, actual.toString());
                }
            }catch(ReflectiveOperationException | RuntimeException ignored){}
        }
        response.add("unitEntityTypes",unitEntities);
        JsonArray entityTypes=new JsonArray();
        BuiltInRegistries.ENTITY_TYPE.keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString))
            .forEach(id->entityTypes.add(id.toString()));
        response.add("previewEntityTypes",entityTypes);
        JsonObject defaults=new JsonObject();
        for(String composition:FactionBlueprints.COMPOSITIONS)
            defaults.add(composition,GSON.toJsonTree(NpcKingdomManager.editorDefaultRoster(composition)));
        response.add("defaultRosters",defaults);
        response.add("equipment",FactionBlueprints.equipmentChoices());
        JsonObject draftData=new JsonObject();
        state.editorDrafts.forEach((name,json)->{
            try{draftData.add(name,JsonParser.parseString(json));}catch(JsonParseException ignored){}
        });
        response.add("drafts",draftData);
        JsonObject unitPresets=new JsonObject();
        state.editorUnitPresets.forEach((name,json)->{
            try{unitPresets.add(name,JsonParser.parseString(json));}catch(JsonParseException ignored){}
        });
        response.add("unitPresets",unitPresets);
        JsonObject companyPresets=new JsonObject();
        state.editorCompanyPresets.forEach((name,json)->{
            try{companyPresets.add(name,JsonParser.parseString(json));}catch(JsonParseException ignored){}
        });
        response.add("companyPresets",companyPresets);
        JsonArray kingdoms=new JsonArray();
        for(NpcKingdomManager.Kingdom k:state.kingdoms.values()){
            JsonObject obj=new JsonObject();
            obj.addProperty("name",k.name);obj.addProperty("culture",k.culture);
            obj.addProperty("primaryType",k.primaryType);obj.addProperty("secondaryType",k.secondaryType);
            obj.addProperty("personality",k.personality);obj.addProperty("ai",k.ai);
            obj.addProperty("holdings",k.territories.size());obj.addProperty("treasury",k.treasury);
            obj.add("companyTemplates",GSON.toJsonTree(k.companyTemplates));
            obj.add("companyDesigns",GSON.toJsonTree(k.editorCompanyDesigns));
            JsonArray companies=new JsonArray();
            for(NpcKingdomManager.NpcPatrol p:k.patrols){
                JsonObject company=new JsonObject();company.addProperty("id",p.id);
                company.addProperty("composition",p.composition);company.addProperty("strength",p.strength);
                company.addProperty("order",p.order);company.addProperty("deployed",p.deployed);
                company.add("roster",GSON.toJsonTree(p.roster));
                company.add("unitSettings",GSON.toJsonTree(p.unitSpecs));
                company.addProperty("designName",p.designName);
                companies.add(company);
            }
            obj.add("companies",companies);kingdoms.add(obj);
        }
        response.add("kingdoms",kingdoms);
        return GSON.toJson(response);
    }
    private static JsonArray kinds(KingdomIdentity.Kind[] pool){
        JsonArray result=new JsonArray();for(KingdomIdentity.Kind kind:pool){
            JsonObject o=new JsonObject();o.addProperty("id",kind.id());o.addProperty("name",kind.name());
            o.addProperty("description",kind.description());o.addProperty("rules",kind.rules());result.add(o);
        }return result;
    }
    private static String require(JsonObject data,String key,int max){
        if(!data.has(key)||!data.get(key).isJsonPrimitive())throw new IllegalArgumentException("Missing "+key);
        String value=data.get(key).getAsString().trim();
        if(value.isEmpty()||value.length()>max)throw new IllegalArgumentException("Invalid "+key);
        return value;
    }
    private static boolean valid( String s,KingdomIdentity.Kind[] values){
        for(KingdomIdentity.Kind kind:values)if(kind.id().equals(s))return true;return false;
    }
    private static NpcKingdomManager.Kingdom kingdom(NpcKingdomManager.State state,String key){
        NpcKingdomManager.Kingdom k=state.kingdoms.get(key.toLowerCase(Locale.ROOT));
        if(k==null)throw new IllegalArgumentException("Unknown kingdom");return k;
    }
    private static boolean cultureAvailable(NpcKingdomManager.State state,String culture){
        if(!NpcKingdomManager.validCulture(culture))return false;
        for(NpcKingdomManager.Kingdom k:state.kingdoms.values())if(k.culture.equals(culture))return false;
        return true;
    }
    private static String edit(MinecraftServer server,String path,JsonObject data){
        NpcKingdomManager.State state=NpcKingdomManager.state(server);
        // Drafts do not create world actors, spend treasury, or claim land.
        if(path.equals("/api/draft/save")){
            FactionBlueprints.Draft draft=validateDraft(data);
            String key=draft.name.toLowerCase(Locale.ROOT);
            if(state.kingdoms.containsKey(key))throw new IllegalArgumentException("That kingdom already exists. Use active kingdom designs instead.");
            if(!state.editorDrafts.containsKey(key)&&state.editorDrafts.size()>=32)
                throw new IllegalArgumentException("Maximum 32 saved kingdom drafts");
            state.editorDrafts.put(key,FactionBlueprints.GSON.toJson(draft));
            state.setDirty();return ok("Saved unspawned kingdom blueprint "+draft.name+" with "+draft.companies.size()+" regiment designs");
        }
        if(path.equals("/api/draft/delete")){
            String key=require(data,"name",40).toLowerCase(Locale.ROOT);
            if(state.editorDrafts.remove(key)==null)throw new IllegalArgumentException("Draft not found");
            state.setDirty();return ok("Deleted saved draft (no existing kingdoms changed)");
        }
        if(path.equals("/api/draft/finalize")){
            String key=require(data,"name",40).toLowerCase(Locale.ROOT);
            String saved=state.editorDrafts.get(key);
            if(saved==null)throw new IllegalArgumentException("Draft not found; save it first");
            FactionBlueprints.Draft draft=validateDraft(JsonParser.parseString(saved).getAsJsonObject());
            if(state.kingdoms.containsKey(key))throw new IllegalArgumentException("Kingdom already exists");
            if(!cultureAvailable(state,draft.culture))throw new IllegalArgumentException("Culture is already occupied; change draft culture before finalizing");
            NpcKingdomManager.Kingdom created=new NpcKingdomManager.Kingdom(draft.name);
            created.culture=draft.culture;created.primaryType=draft.primaryType;
            created.secondaryType=draft.secondaryType;created.personality=draft.personality;
            for(FactionBlueprints.CompanySpec c:draft.companies)created.editorCompanyDesigns.add(c.copy());
            state.kingdoms.put(key,created);
            state.editorDrafts.remove(key);
            state.setDirty();
            return ok("Finalized "+created.name+" with "+created.editorCompanyDesigns.size()+" regiment designs. No territory or free soldiers were spawned.");
        }
        if(path.equals("/api/kingdom/designs")){
            NpcKingdomManager.Kingdom k=kingdom(state,require(data,"name",40));
            if(!data.has("companies")||!data.get("companies").isJsonArray())throw new IllegalArgumentException("Missing regiment designs");
            List<FactionBlueprints.CompanySpec> designs=FactionBlueprints.validateCompanies(data.getAsJsonArray("companies"));
            k.editorCompanyDesigns.clear();
            for(FactionBlueprints.CompanySpec c:designs)k.editorCompanyDesigns.add(c.copy());
            k.editorDesignCycles.clear();
            state.setDirty();return ok("Updated "+k.name+" designs. Future recruited regiments use matching designs; existing troops remain unchanged.");
        }
        if(path.equals("/api/preset/save")){
            String kind=require(data,"kind",16),name=require(data,"name",40);
            if(!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{0,39}"))throw new IllegalArgumentException("Invalid preset name");
            if(!data.has("value")||!data.get("value").isJsonObject())throw new IllegalArgumentException("Missing preset contents");
            Map<String,String> target;
            String json;
            if(kind.equals("unit")){
                target=state.editorUnitPresets;
                json=GSON.toJson(FactionBlueprints.validateUnit(data.getAsJsonObject("value")));
            }else if(kind.equals("company")){
                target=state.editorCompanyPresets;
                json=GSON.toJson(FactionBlueprints.validateCompany(data.getAsJsonObject("value")));
            }else throw new IllegalArgumentException("Unknown preset category");
            String key=name.toLowerCase(Locale.ROOT);
            if(!target.containsKey(key)&&target.size()>=64)throw new IllegalArgumentException("Preset limit reached (64 per category)");
            target.put(key,json);state.setDirty();return ok("Saved reusable "+kind+" preset: "+name);
        }
        if(path.equals("/api/preset/delete")){
            String kind=require(data,"kind",16),key=require(data,"name",40).toLowerCase(Locale.ROOT);
            Map<String,String> target=kind.equals("unit")?state.editorUnitPresets:
                kind.equals("company")?state.editorCompanyPresets:null;
            if(target==null||target.remove(key)==null)throw new IllegalArgumentException("Preset not found");
            state.setDirty();return ok("Deleted preset; saved regiment and kingdom designs remain unchanged");
        }
        if(path.equals("/api/kingdom/create")){
            String name=require(data,"name",40),culture=require(data,"culture",40);
            if(!name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{1,39}"))throw new IllegalArgumentException("Invalid kingdom name");
            if(state.kingdoms.containsKey(name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Kingdom name already exists");
            if(!cultureAvailable(state,culture))throw new IllegalArgumentException("Culture already assigned or unavailable (one kingdom per culture)");
            String primary=require(data,"primaryType",64),secondary=require(data,"secondaryType",64),personality=require(data,"personality",64);
            validateIdentity(primary,secondary,personality);
            NpcKingdomManager.Kingdom created=new NpcKingdomManager.Kingdom(name);
            created.culture=culture;created.primaryType=primary;created.secondaryType=secondary;created.personality=personality;
            state.kingdoms.put(name.toLowerCase(Locale.ROOT),created);state.setDirty();
            // No holdings are spawned: existing outpost/quickstart systems retain world-placement authority.
            return ok("Created "+name+" without a holding. Use the existing outpost commands to establish territory.");
        }
        if(path.equals("/api/kingdom/update")){
            NpcKingdomManager.Kingdom k=kingdom(state,require(data,"name",40));
            String primary=require(data,"primaryType",64),secondary=require(data,"secondaryType",64),personality=require(data,"personality",64);
            validateIdentity(primary,secondary,personality);
            k.primaryType=primary;k.secondaryType=secondary;k.personality=personality;
            // Existing cultures are immutable because other culture/world simulation logic relies on them.
            state.setDirty();return ok("Updated kingdom identity and AI modifiers for "+k.name);
        }
        if(path.equals("/api/company/update")){
            NpcKingdomManager.Kingdom k=kingdom(state,require(data,"kingdom",40));
            String id=require(data,"id",100),composition=require(data,"composition",20);
            requireComposition(composition);
            NpcKingdomManager.NpcPatrol p=k.patrols.stream().filter(x->x.id.equals(id)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Unknown regiment"));
            if(p.deployed||!p.deployedUnits.isEmpty())throw new IllegalArgumentException("Regiment is physically deployed. Move away until it virtualizes before editing.");
            if(p.roster.size()>50||p.roster.isEmpty())throw new IllegalArgumentException("Invalid regiment roster size");
            List<String> roster=parseUnits(data,"roster",true);
            if(roster.size()!=p.roster.size())throw new IllegalArgumentException("Roster size cannot change while editing a regiment");
            for(int i=0;i<p.roster.size();i++){
                // A casualty is a persistent empty slot; editor must not resurrect casualties or delete living soldiers.
                if(p.roster.get(i).isEmpty()!=roster.get(i).isEmpty())
                    throw new IllegalArgumentException("Cannot add/remove soldiers through editor; modify only surviving troop types");
            }
            p.roster.clear();p.roster.addAll(roster);p.unitSpecs.clear();p.designName="";p.composition=composition;
            state.setDirty();return ok("Updated composition and surviving unit types for "+p.id);
        }
        if(path.equals("/api/template/update")){
            NpcKingdomManager.Kingdom k=kingdom(state,require(data,"kingdom",40));
            String composition=require(data,"composition",20);requireComposition(composition);
            List<String> roster=parseUnits(data,"roster",false);
            if(roster.size()!=10&&roster.size()!=50)throw new IllegalArgumentException("Recruitment templates require 50 slots (or 10 legacy slots)");
            k.companyTemplates.put(composition,List.copyOf(roster));state.setDirty();
            return ok("Saved "+composition+" recruitment preset. New regiments use it; existing regiments remain unchanged.");
        }
        if(path.equals("/api/template/reset")){
            NpcKingdomManager.Kingdom k=kingdom(state,require(data,"kingdom",40));
            String composition=require(data,"composition",20);requireComposition(composition);
            k.companyTemplates.remove(composition);state.setDirty();
            return ok("Removed legacy "+composition+" preset. Named regiment blueprints, if any, still take priority; otherwise original generator is used.");
        }
        throw new IllegalArgumentException("Unknown operation");
    }
    private static FactionBlueprints.Draft validateDraft(JsonObject json){
        FactionBlueprints.Draft draft=new FactionBlueprints.Draft();
        draft.name=require(json,"name",40);
        if(!draft.name.matches("[A-Za-z0-9][A-Za-z0-9 _'-]{1,39}"))throw new IllegalArgumentException("Invalid kingdom name");
        draft.culture=require(json,"culture",40);
        if(!NpcKingdomManager.validCulture(draft.culture))throw new IllegalArgumentException("Unknown Realmforge culture");
        draft.primaryType=require(json,"primaryType",64);
        draft.secondaryType=require(json,"secondaryType",64);
        draft.personality=require(json,"personality",64);
        validateIdentity(draft.primaryType,draft.secondaryType,draft.personality);
        if(!json.has("companies")||!json.get("companies").isJsonArray())throw new IllegalArgumentException("Missing regiment designs");
        draft.companies=FactionBlueprints.validateCompanies(json.getAsJsonArray("companies"));
        return draft;
    }
    private static void validateIdentity(String primary,String secondary,String personality){
        if(!valid(primary,KingdomIdentity.PRIMARY)||!valid(secondary,KingdomIdentity.SECONDARY)||!valid(personality,KingdomIdentity.PERSONALITY))
            throw new IllegalArgumentException("Only existing Realmforge type and personality IDs are permitted");
    }
    private static void requireComposition(String value){
        if(!Set.of("MILITIA","INFANTRY","ARCHERS","CAVALRY","HEAVY","ARTILLERY","MIXED","ELITE").contains(value))
            throw new IllegalArgumentException("Unknown Realmforge regiment composition");
    }
    private static List<String> parseUnits(JsonObject data,String key,boolean acceptCasualties){
        if(!data.has(key)||!data.get(key).isJsonArray())throw new IllegalArgumentException("Missing roster array");
        JsonArray arr=data.getAsJsonArray(key);
        if(arr.size()==0||arr.size()>50)throw new IllegalArgumentException("A regiment roster must have 1–50 slots");
        List<String> items=new ArrayList<>();
        for(JsonElement element:arr){
            if(!element.isJsonPrimitive())throw new IllegalArgumentException("Invalid unit item");
            String unit=element.getAsString();
            if(acceptCasualties&&unit.isEmpty()){items.add("");continue;}
            ResourceLocation id=ResourceLocation.tryParse(unit);
            if(id==null||!"hundred_years_war".equals(id.getNamespace())||
                !BuiltInRegistries.ITEM.containsKey(id)||
                !HywTroopItems.isUnit(new ItemStack(BuiltInRegistries.ITEM.get(id))))
                throw new IllegalArgumentException("Unit must be an installed Hundred Years War recruitment item: "+unit);
            items.add(unit);
        }
        // Artillery requires engineers. The original HYW roster migration assumes enough crew.
        int guns=(int)items.stream().filter(NpcStrategicMath::siegeWeapon).count();
        int engineers=(int)items.stream().filter(NpcStrategicMath::siegeEngineer).count();
        if(guns>engineers)throw new IllegalArgumentException("Each siege weapon needs its own siege engineer");
        return items;
    }
}
