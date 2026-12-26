package com.example.nt118r12.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.nt118r12.BuildConfig;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class Network {
    private static Network instance;
    public final Session session;
    public final Api api;

    private volatile Runnable cartListener;

    public void setCartListener(Runnable listener) {
        cartListener = listener;
    }

    private void cartChanged() {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (cartListener != null) cartListener.run();
        });
    }

    public static synchronized Network get(Context context) {
        if (instance == null) instance = new Network(context);
        return instance;
    }

    private Network(Context context) {
        session = new Session(context);
        OkHttpClient client = new OkHttpClient.Builder()
                .callTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    String path = chain.request().url().encodedPath();
                    boolean anonymous = path.equals("/auth/login") || path.equals("/auth/register") || path.equals("/health")
                            || path.equals("/auth/forgot") || path.equals("/auth/reset");
                    String token = anonymous ? "" : session.token();
                    Request.Builder request = chain.request().newBuilder();
                    if (!token.isEmpty()) request.header("Authorization", "Bearer " + token);
                    Response response = chain.proceed(request.build());
                    if (response.code() == 401) session.expire(token);
                    if (response.isSuccessful() && !chain.request().method().equals("GET")
                            && (path.startsWith("/cart") || path.startsWith("/orders"))) cartChanged();
                    return response;
                }).build();
        api = new Retrofit.Builder().baseUrl(BuildConfig.BASE_URL).client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);
    }
}
