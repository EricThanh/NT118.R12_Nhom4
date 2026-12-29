package com.example.nt118r12.alerts;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import retrofit2.Response;

public class OrderAlertWorker extends Worker {
    public OrderAlertWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        OrderAlerts alerts = OrderAlerts.get(getApplicationContext());
        String token = Network.get(getApplicationContext()).session.token();
        if (token.isEmpty() || alerts.isForeground() || !alerts.enabled()) return Result.success();
        try {
            Response<Api.PendingNotices> response = alerts.pending(token).execute();
            Api.PendingNotices notices = response.isSuccessful() ? response.body() : null;
            Response<Api.PendingMessages> chatRes = alerts.pendingMessages(token).execute();
            Api.PendingMessages chats = chatRes.isSuccessful() ? chatRes.body() : null;
            if (notices != null || chats != null) {
                CountDownLatch done = new CountDownLatch(1);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!isStopped()) {
                        if (notices != null) alerts.deliver(token, notices);
                        if (chats != null) alerts.deliverMessages(token, chats);
                    }
                    done.countDown();
                });
                done.await(5, TimeUnit.SECONDS);
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException error) {
            return Result.success();
        }
        return Result.success();
    }
}
