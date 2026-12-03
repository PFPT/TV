package com.pfpt.tv.server;

import com.pfpt.tv.api.config.LiveConfig;
import com.pfpt.tv.bean.Device;
import com.pfpt.tv.server.impl.Process;
import com.pfpt.tv.server.process.Action;
import com.pfpt.tv.server.process.Cache;
import com.pfpt.tv.server.process.Local;
import com.pfpt.tv.server.process.Media;
import com.pfpt.tv.server.process.Parse;
import com.pfpt.tv.server.process.Proxy;
import com.github.catvod.utils.Asset;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fi.iki.elonen.NanoHTTPD;

public class Nano extends NanoHTTPD {

    private static final String INDEX = "index.html";

    private List<Process> process;

    public Nano(int port) {
        super(port);
        addProcess();
    }

    private void addProcess() {
        process = new ArrayList<>();
        process.add(new Action());
        process.add(new Cache());
        process.add(new Local());
        process.add(new Media());
        process.add(new Parse());
        process.add(new Proxy());
    }

    public static Response ok() {
        return ok("OK");
    }

    public static Response ok(String text) {
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, text);
    }

    public static Response error(String text) {
        return error(Response.Status.INTERNAL_ERROR, text);
    }

    public static Response error(Response.Status status, String text) {
        return newFixedLengthResponse(status, MIME_PLAINTEXT, text);
    }

    @Override
    public Response serve(IHTTPSession session) {
        String url = session.getUri().trim();
        Map<String, String> files = new HashMap<>();
        if (session.getMethod() == Method.POST) parse(session, files);
        if (needsLoopback(url) && !isLoopback(session)) return error(Response.Status.FORBIDDEN, "Forbidden");
        if (url.startsWith("/tvbus")) return ok(LiveConfig.getResp());
        if (url.startsWith("/device")) return device(session);
        boolean open = isLoopback(session) || LanToken.accept(Server.get().getToken(), session.getParms(), session.getHeaders());
        if (!open && (needsToken(url) || !isProcess(url))) return error(Response.Status.FORBIDDEN, "Forbidden");
        Response response = dispatch(session, url, files);
        return finish(session, response);
    }

    private Response device(IHTTPSession session) {
        Response response = ok(Device.get().toPublicJson());
        String client = session.getHeaders().get(LanToken.CLIENT_HEADER);
        if (LanToken.CLIENT.equals(client)) response.addHeader(LanToken.TOKEN_HEADER, Server.get().getToken());
        return response;
    }

    private Response dispatch(IHTTPSession session, String url, Map<String, String> files) {
        for (Process process : process) if (process.isRequest(session, url)) return process.doResponse(session, url, files);
        return getAssets(url.substring(1));
    }

    private Response finish(IHTTPSession session, Response response) {
        if (response == null || session.getParms() == null) return response;
        String token = Server.get().getToken();
        if (LanToken.matches(token, session.getParms().get(LanToken.QUERY))) response.addHeader("Set-Cookie", LanToken.cookieHeader(token));
        return response;
    }

    private boolean isProcess(String url) {
        for (Process item : process) if (item.isRequest(null, url)) return true;
        return false;
    }

    private void parse(IHTTPSession session, Map<String, String> files) {
        try {
            String ct = session.getHeaders().get("content-type");
            if (ct != null) session.getHeaders().put("content-type", ct.replace("multipart/form-data", "multipart/form-data; charset=utf-8"));
            session.parseBody(files);
        } catch (Exception ignored) {
        }
    }

    private static boolean needsLoopback(String url) {
        return url.startsWith("/proxy") || url.startsWith("/parse") || url.startsWith("/cache") || url.startsWith("/tvbus");
    }

    static boolean needsToken(String url) {
        return url.startsWith("/action") || url.startsWith("/file") || url.startsWith("/upload") || url.startsWith("/newFolder") || url.startsWith("/delFolder") || url.startsWith("/delFile") || url.startsWith("/media");
    }

    private static boolean isLoopback(IHTTPSession session) {
        String host = session.getRemoteIpAddress();
        return "127.0.0.1".equals(host) || "::1".equals(host) || "localhost".equals(host) || "::ffff:127.0.0.1".equals(host);
    }

    private Response getAssets(String path) {
        try {
            if (path.contains("..")) return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_HTML, null, 0);
            if (path.isEmpty()) path = INDEX;
            InputStream is = Asset.open(path);
            return newFixedLengthResponse(Response.Status.OK, getMimeTypeForFile(path), is, -1);
        } catch (Exception e) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_HTML, null, 0);
        }
    }
}
