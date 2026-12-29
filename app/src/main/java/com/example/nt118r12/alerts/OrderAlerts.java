package com.example.nt118r12.alerts;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Session;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class OrderAlerts {
    public static final String BUYER = "buyer";
    public static final String SELLER = "seller";
    private static final String CHANNEL = "orders";
    private static final String WORK = "order_alerts";
    private static final long INTERVAL = 15000;
    private static final int LIMIT = 3;
    private static final int SUMMARY = -1;
    private static final int PLACED = -2;
    private static OrderAlerts instance;
    private final Context app;
    private final SharedPreferences shown;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::poll;
    private volatile boolean foreground;
    private Call<Api.PendingNotices> request;
    private String visible;
    private Runnable reload;

    public static synchronized OrderAlerts get(Context context) {
        if (instance == null) instance = new OrderAlerts(context.getApplicationContext());
        return instance;
    }

    private OrderAlerts(Context context) {
        app = context;
        shown = app.getSharedPreferences("order_alerts", Context.MODE_PRIVATE);
    }

    public void prepare() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Đơn hàng", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Đặt hàng thành công, đơn mới và thay đổi trạng thái đơn hàng");
            app.getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
        start();
    }

    public void start() {
        main.post(() -> {
            if (Network.get(app).session.token().isEmpty()) return;
            PeriodicWorkRequest work = new PeriodicWorkRequest.Builder(OrderAlertWorker.class, 15, TimeUnit.MINUTES)
                    .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build();
            WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, work);
            poll();
        });
    }

    public void stop() {
        main.post(() -> {
            main.removeCallbacks(tick);
            cancelRequest();
            WorkManager.getInstance(app).cancelUniqueWork(WORK);
            NotificationManagerCompat.from(app).cancelAll();
        });
    }

    public void foreground(boolean active) {
        foreground = active;
        main.removeCallbacks(tick);
        if (active) main.post(tick);
        else cancelRequest();
    }

    public boolean isForeground() {
        return foreground;
    }

    public void watch(String role, long order, Runnable refresh) {
        visible = role + order;
        reload = refresh;
        NotificationManagerCompat.from(app).cancel((int) order);
    }

    public void unwatch(String role, long order) {
        if (!(role + order).equals(visible)) return;
        visible = null;
        reload = null;
    }

    public boolean enabled() {
        return (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && NotificationManagerCompat.from(app).areNotificationsEnabled();
    }

    private void cancelRequest() {
        if (request != null) request.cancel();
        request = null;
    }

    private void poll() {
        main.removeCallbacks(tick);
        if (!foreground) return;
        String token = Network.get(app).session.token();
        if (token.isEmpty()) return;
        main.postDelayed(tick, INTERVAL);
        if (request != null || !enabled()) return;
        Call<Api.PendingNotices> current = pending(token);
        request = current;
        current.enqueue(new Callback<Api.PendingNotices>() {
            @Override
            public void onResponse(@NonNull Call<Api.PendingNotices> call, @NonNull Response<Api.PendingNotices> response) {
                if (request == current) request = null;
                if (!call.isCanceled() && response.isSuccessful() && response.body() != null) deliver(token, response.body());
            }

            @Override
            public void onFailure(@NonNull Call<Api.PendingNotices> call, @NonNull Throwable error) {
                if (request == current) request = null;
            }
        });
    }

    Call<Api.PendingNotices> pending(String token) {
        return Network.get(app).api.pendingNotices(shown.getLong(key(token), 0));
    }

    private static String key(String token) {
        return "last_" + Session.userId(token);
    }

    void deliver(String token, Api.PendingNotices data) {
        if (!token.equals(Network.get(app).session.token()) || !enabled()) return;
        String key = key(token);
        long last = shown.getLong(key, 0);
        if (data.latestId < last) {
            shown.edit().remove(key).apply();
            return;
        }
        long top = last;
        boolean refresh = false;
        Map<Long, Api.Notice> fresh = new LinkedHashMap<>();
        for (Api.Notice notice : data.items) {
            if (notice.id <= last || notice.orderId == null) continue;
            top = Math.max(top, notice.id);
            if ((notice.orderRole + notice.orderId).equals(visible)) {
                refresh = true;
                continue;
            }
            fresh.remove(notice.orderId);
            fresh.put(notice.orderId, notice);
        }
        if (!data.hasMore) top = Math.max(top, data.latestId);
        if (top > last) shown.edit().putLong(key, top).apply();
        long user = Session.userId(token);
        if (fresh.size() > LIMIT) summary(user, fresh);
        else for (Api.Notice notice : fresh.values())
            show(notice.orderId.intValue(), notice.title, notice.content, target(user, notice.orderRole, notice.orderId));
        if (refresh && reload != null) reload.run();
    }

    private void summary(long user, Map<Long, Api.Notice> notices) {
        boolean buyer = false;
        boolean seller = false;
        for (Api.Notice notice : notices.values()) {
            if (SELLER.equals(notice.orderRole)) seller = true;
            else buyer = true;
        }
        String role = buyer && seller ? "" : seller ? SELLER : BUYER;
        show(SUMMARY, "Đơn hàng", "Bạn có " + notices.size() + (seller && !buyer ? " đơn hàng mới" : " cập nhật đơn hàng chưa đọc"),
                target(user, role, 0));
    }

    public void placed(long[] orders, long total) {
        long user = Session.userId(Network.get(app).session.token());
        String money = "Tổng tiền " + MoneyUtil.vnd(total);
        if (orders.length == 1) {
            show((int) orders[0], "Đặt hàng thành công", "Đơn #" + orders[0] + " · " + money, target(user, BUYER, orders[0]));
            return;
        }
        StringBuilder codes = new StringBuilder();
        for (long order : orders) codes.append(codes.length() == 0 ? "#" : ", #").append(order);
        show(PLACED, "Đặt hàng thành công", "Đã tạo " + orders.length + " đơn hàng (" + codes + ") · " + money,
                target(user, BUYER, 0));
    }

    private Intent target(long user, String role, long order) {
        return new Intent(app, AlertActivity.class).putExtra(AlertActivity.USER, user)
                .putExtra(AlertActivity.ROLE, role).putExtra(AlertActivity.ORDER, order);
    }

    private void show(int id, String title, String content, Intent target) {
        if (!enabled()) return;
        PendingIntent open = PendingIntent.getActivity(app, id, target,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(app, R.color.primary))
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .setAutoCancel(true);
        try {
            NotificationManagerCompat.from(app).notify(id, builder.build());
        } catch (SecurityException ignored) {
            NotificationManagerCompat.from(app).cancel(id);
        }
    }
}
