package com.example.nt118r12.network;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import com.example.nt118r12.LoginActivity;
import com.example.nt118r12.alerts.OrderAlerts;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;

public final class Session {
    private final Context app;
    private final SharedPreferences prefs;

    Session(Context context) {
        app = context.getApplicationContext();
        prefs = app.getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    public synchronized String token() {
        return prefs.getString("token", "");
    }

    public synchronized void save(String token) {
        prefs.edit().putString("token", token).apply();
        OrderAlerts.get(app).start();
    }

    public synchronized void clear() {
        prefs.edit().clear().apply();
        OrderAlerts.get(app).stop();
    }

    public static long userId(String token) {
        try {
            String body = new String(Base64.decode(token.split("\\.")[1], Base64.URL_SAFE), StandardCharsets.UTF_8);
            return JsonParser.parseString(body).getAsJsonObject().get("sub").getAsLong();
        } catch (RuntimeException error) {
            return 0;
        }
    }

    synchronized void expire(String sent) {
        if (sent.isEmpty() || !sent.equals(token())) return;
        clear();
        new Handler(Looper.getMainLooper()).post(() -> {
            if (token().isEmpty() && OrderAlerts.get(app).isForeground()) {
                app.startActivity(new Intent(app, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            }
        });
    }
}
