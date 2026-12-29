package com.example.nt118r12;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.nt118r12.alerts.OrderAlerts;
import com.example.nt118r12.network.Network;

public class ShopApp extends Application implements Application.ActivityLifecycleCallbacks {
    private int started;

    @Override
    public void onCreate() {
        super.onCreate();
        OrderAlerts.get(this).prepare();
        registerActivityLifecycleCallbacks(this);
    }

    @Override
    public void onActivityStarted(@NonNull Activity screen) {
        if (started++ > 0) return;
        OrderAlerts.get(this).foreground(true);
        boolean open = screen instanceof SplashActivity || screen instanceof LoginActivity || screen instanceof RegisterActivity;
        if (!open && Network.get(this).session.token().isEmpty()) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }
    }

    @Override
    public void onActivityStopped(@NonNull Activity screen) {
        if (--started == 0) OrderAlerts.get(this).foreground(false);
    }

    @Override
    public void onActivityCreated(@NonNull Activity screen, @Nullable Bundle state) {}

    @Override
    public void onActivityResumed(@NonNull Activity screen) {}

    @Override
    public void onActivityPaused(@NonNull Activity screen) {}

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity screen, @NonNull Bundle state) {}

    @Override
    public void onActivityDestroyed(@NonNull Activity screen) {}
}
