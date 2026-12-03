package com.pfpt.tv.server;

import com.pfpt.tv.App;
import com.pfpt.tv.service.PlaybackService;
import com.pfpt.tv.utils.Task;
import com.github.catvod.Proxy;
import com.github.catvod.utils.Util;

import java.io.File;

public class Server {

    private volatile String token;
    private volatile PlaybackService service;
    private volatile Nano nano;

    private static class Loader {
        static volatile Server INSTANCE = new Server();
    }

    public static Server get() {
        return Loader.INSTANCE;
    }

    public PlaybackService getService() {
        return service;
    }

    public void setService(PlaybackService service) {
        this.service = service;
    }

    public String getToken() {
        String current = token;
        if (current != null) return current;
        synchronized (this) {
            if (token != null) return token;
            String saved = LanToken.read(file());
            if (saved == null) {
                saved = LanToken.generate();
                LanToken.write(file(), saved);
            }
            token = saved;
            return token;
        }
    }

    public synchronized void resetToken() {
        String next = LanToken.generate();
        LanToken.write(file(), next);
        token = next;
    }

    private static File file() {
        App app = App.get();
        if (app == null) return null;
        return new File(app.getFilesDir(), "lan-token");
    }

    public String getAddress() {
        return getAddress(false);
    }

    public String getAddress(int tab) {
        return LanToken.with(getAddress(false) + "?tab=" + tab, getToken());
    }

    public String getAddress(String path) {
        return getAddress(true) + path;
    }

    public String getAddress(boolean local) {
        return "http://" + (local ? "127.0.0.1" : Util.getIp()) + ":" + Proxy.getPort();
    }

    public String share(String path) {
        return LanToken.with(getAddress(false) + path, getToken());
    }

    public synchronized void start() {
        if (nano != null) return;
        for (int i = 9978; i < 9999; i++) {
            try {
                nano = new Nano(i);
                nano.start(500);
                Proxy.set(i);
                break;
            } catch (Throwable e) {
                nano = null;
            }
        }
    }

    public void stop() {
        Task.execute(() -> {
            if (nano != null) nano.stop();
            service = null;
            nano = null;
        });
    }
}
