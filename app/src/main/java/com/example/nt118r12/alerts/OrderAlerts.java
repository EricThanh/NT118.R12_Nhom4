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
    private static final String CHAT_CHANNEL = "messages";
    private static final String WORK = "order_alerts";
    private static final long INTERVAL = 15000;
    private static final int LIMIT = 3;
    private static final int SUMMARY = -1;
    private static final int PLACED = -2;
    private static final int CHAT_SUMMARY = -3;
    private static final int CHAT_ID_BASE = 1000000;
    private static OrderAlerts instance;
    private final Context app;
    private final SharedPreferences shown;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::poll;
    private volatile boolean foreground;
    private Call<Api.PendingNotices> request;
    private Call<Api.PendingMessages> chatRequest;
    private String visible;
    private Runnable reload;
    private long visibleChatPartner;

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
            NotificationManager manager = app.getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Đơn hàng", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Đặt hàng thành công, đơn mới và thay đổi trạng thái đơn hàng");
            manager.createNotificationChannel(channel);

            NotificationChannel chatChannel = new NotificationChannel(CHAT_CHANNEL, "Tin nhắn", NotificationManager.IMPORTANCE_HIGH);
            chatChannel.setDescription("Tin nhắn mới giữa người mua và cửa hàng");
            manager.createNotificationChannel(chatChannel);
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

    public void watchChat(long partnerId) {
        visibleChatPartner = partnerId;
        if (partnerId > 0) {
            NotificationManagerCompat.from(app).cancel(chatNotifyId(partnerId));
        }
    }

    public void unwatchChat(long partnerId) {
        if (visibleChatPartner == partnerId) {
            visibleChatPartner = 0;
        }
    }

    private static int chatNotifyId(long senderId) {
        return CHAT_ID_BASE + (int) senderId;
    }

    public boolean enabled() {
        return (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && NotificationManagerCompat.from(app).areNotificationsEnabled();
    }

    private void cancelRequest() {
        if (request != null) request.cancel();
        if (chatRequest != null) chatRequest.cancel();
        request = null;
        chatRequest = null;
    }

    private void poll() {
        main.removeCallbacks(tick);
        if (!foreground) return;
        String token = Network.get(app).session.token();
        if (token.isEmpty()) return;
        main.postDelayed(tick, INTERVAL);
        if (!enabled()) return;
        if (request == null) {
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
        if (chatRequest == null) {
            Call<Api.PendingMessages> currentChat = pendingMessages(token);
            chatRequest = currentChat;
            currentChat.enqueue(new Callback<Api.PendingMessages>() {
                @Override
                public void onResponse(@NonNull Call<Api.PendingMessages> call, @NonNull Response<Api.PendingMessages> response) {
                    if (chatRequest == currentChat) chatRequest = null;
                    if (!call.isCanceled() && response.isSuccessful() && response.body() != null) deliverMessages(token, response.body());
                }

                @Override
                public void onFailure(@NonNull Call<Api.PendingMessages> call, @NonNull Throwable error) {
                    if (chatRequest == currentChat) chatRequest = null;
                }
            });
        }
    }

    Call<Api.PendingNotices> pending(String token) {
        return Network.get(app).api.pendingNotices(shown.getLong(key(token), 0));
    }

    Call<Api.PendingMessages> pendingMessages(String token) {
        return Network.get(app).api.pendingMessages(shown.getLong(chatKey(token), 0));
    }

    private static String key(String token) {
        return "last_" + Session.userId(token);
    }

    private static String chatKey(String token) {
        return "last_msg_" + Session.userId(token);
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
            show(CHANNEL, notice.orderId.intValue(), notice.title, notice.content, target(user, notice.orderRole, notice.orderId));
        if (refresh && reload != null) reload.run();
    }

    void deliverMessages(String token, Api.PendingMessages data) {
        if (!token.equals(Network.get(app).session.token()) || !enabled()) return;
        String key = chatKey(token);
        long last = shown.getLong(key, 0);
        if (data.latestId < last) {
            shown.edit().remove(key).apply();
            return;
        }
        long top = last;
        Map<Long, Api.PendingMessage> fresh = new LinkedHashMap<>();
        if (data.items != null) {
            for (Api.PendingMessage msg : data.items) {
                if (msg.id <= last || msg.senderId <= 0) continue;
                top = Math.max(top, msg.id);
                if (msg.senderId == visibleChatPartner) continue;
                fresh.remove(msg.senderId);
                fresh.put(msg.senderId, msg);
            }
        }
        if (!data.hasMore) top = Math.max(top, data.latestId);
        if (top > last) shown.edit().putLong(key, top).apply();
        if (fresh.isEmpty()) return;
        long user = Session.userId(token);
        if (fresh.size() > LIMIT) {
            show(CHAT_CHANNEL, CHAT_SUMMARY, "Tin nhắn mới",
                    "Bạn có tin nhắn mới từ " + fresh.size() + " cuộc trò chuyện",
                    chatTarget(user, -1, null, null, 0, null));
            return;
        }
        for (Api.PendingMessage msg : fresh.values()) {
            String sender = msg.senderName == null || msg.senderName.isEmpty() ? "Người dùng" : msg.senderName;
            show(CHAT_CHANNEL, chatNotifyId(msg.senderId),
                    "Tin nhắn mới từ " + sender,
                    shorten(msg.content),
                    chatTarget(user, msg.senderId, sender, msg.senderAvatar,
                            msg.productId == null ? 0 : msg.productId, msg.productName));
        }
    }

    private static String shorten(String raw) {
        if (raw == null) return "";
        String clean = raw.replace('\n', ' ').trim();
        return clean.length() <= 80 ? clean : clean.substring(0, 80).trim() + "…";
    }

    private void summary(long user, Map<Long, Api.Notice> notices) {
        boolean buyer = false;
        boolean seller = false;
        for (Api.Notice notice : notices.values()) {
            if (SELLER.equals(notice.orderRole)) seller = true;
            else buyer = true;
        }
        String role = buyer && seller ? "" : seller ? SELLER : BUYER;
        show(CHANNEL, SUMMARY, "Đơn hàng", "Bạn có " + notices.size() + (seller && !buyer ? " đơn hàng mới" : " cập nhật đơn hàng chưa đọc"),
                target(user, role, 0));
    }

    public void placed(long[] orders, long total) {
        long user = Session.userId(Network.get(app).session.token());
        String money = "Tổng tiền " + MoneyUtil.vnd(total);
        if (orders.length == 1) {
            show(CHANNEL, (int) orders[0], "Đặt hàng thành công", "Đơn #" + orders[0] + " · " + money, target(user, BUYER, orders[0]));
            return;
        }
        StringBuilder codes = new StringBuilder();
        for (long order : orders) codes.append(codes.length() == 0 ? "#" : ", #").append(order);
        show(CHANNEL, PLACED, "Đặt hàng thành công", "Đã tạo " + orders.length + " đơn hàng (" + codes + ") · " + money,
                target(user, BUYER, 0));
    }

    private Intent target(long user, String role, long order) {
        return new Intent(app, AlertActivity.class).putExtra(AlertActivity.USER, user)
                .putExtra(AlertActivity.ROLE, role).putExtra(AlertActivity.ORDER, order);
    }

    private Intent chatTarget(long user, long partnerId, String partnerName, String partnerAvatar,
                              long productId, String productName) {
        Intent intent = new Intent(app, AlertActivity.class)
                .putExtra(AlertActivity.USER, user)
                .putExtra(AlertActivity.CHAT_PARTNER, partnerId);
        if (partnerName != null) intent.putExtra(AlertActivity.CHAT_NAME, partnerName);
        if (partnerAvatar != null) intent.putExtra(AlertActivity.CHAT_AVATAR, partnerAvatar);
        if (productId > 0) intent.putExtra(AlertActivity.CHAT_PRODUCT, productId);
        if (productName != null) intent.putExtra(AlertActivity.CHAT_PRODUCT_NAME, productName);
        return intent;
    }

    private void show(String channelId, int id, String title, String content, Intent target) {
        if (!enabled()) return;
        PendingIntent open = PendingIntent.getActivity(app, id, target,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(app, channelId)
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
