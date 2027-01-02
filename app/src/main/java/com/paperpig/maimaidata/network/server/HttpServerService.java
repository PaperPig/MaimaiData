package com.paperpig.maimaidata.network.server;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;

import java.io.IOException;

public class HttpServerService extends Service {
    private static final String TAG = "HttpServerService";
    public static volatile boolean IsRunning = false;

    private HttpServer httpServer;
    private HttpRedirectServer httpRedirectServer;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d("HttpService", "Http service on create");
        initServers();
    }

    private synchronized void initServers() {
        try {
            if (this.httpServer != null) {
                this.httpServer.stop();
            }
            if (this.httpRedirectServer != null) {
                this.httpRedirectServer.stop();
            }
            this.httpServer = new HttpServer();
            this.httpRedirectServer = new HttpRedirectServer();
        } catch (IOException e) {
            Log.e(TAG, "Error while creating HttpServerService", e);
            this.httpServer = null;
            this.httpRedirectServer = null;
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public synchronized int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        Log.d("HttpService", "Http service on start command");
        if (IsRunning && httpServer != null && httpServer.isAlive()
                && httpRedirectServer != null && httpRedirectServer.isAlive()) {
            return START_NOT_STICKY;
        }
        if (httpServer == null || httpRedirectServer == null) {
            initServers();
        }
        if (httpServer == null || httpRedirectServer == null) {
            IsRunning = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (!httpServer.isAlive()) {
                this.httpServer.start();
            }
            if (!httpRedirectServer.isAlive()) {
                this.httpRedirectServer.start();
            }
            IsRunning = true;
        } catch (IOException e) {
            Log.e(TAG, "Error while starting HttpServerService", e);
            IsRunning = false;
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public synchronized void onDestroy() {
        IsRunning = false;
        if (this.httpServer != null) {
            this.httpServer.stop();
            this.httpServer = null;
        }
        if (this.httpRedirectServer != null) {
            this.httpRedirectServer.stop();
            this.httpRedirectServer = null;
        }
        super.onDestroy();
    }
}
