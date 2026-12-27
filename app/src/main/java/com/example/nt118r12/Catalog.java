package com.example.nt118r12;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import com.bumptech.glide.Glide;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.ApiCallback;
import com.example.nt118r12.network.Network;
import java.util.function.Consumer;
import retrofit2.Call;

public final class Catalog {
    private Catalog() {}

    public static void open(Context context, Product product) {
        context.startActivity(new Intent(context, ProductDetailActivity.class)
                .putExtra(ProductDetailActivity.PRODUCT_EXTRA, product.id));
    }

    public static String resolveUrl(String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.startsWith("/")) {
            String base = BuildConfig.BASE_URL;
            return (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + trimmed;
        }
        return trimmed;
    }

    public static void photo(ImageView image, Product product) {
        int fallback = product.categoryName != null && product.categoryName.startsWith("Giày")
                ? R.drawable.placeholder_shoe : R.drawable.ic_bag;
        Glide.with(image).load(resolveUrl(product.imageUrl)).placeholder(fallback).error(fallback).fitCenter().into(image);
        image.setContentDescription(product.getName());
    }

    public static void heart(ImageView icon, Product product) {
        boolean liked = product.isFavorite() != product.saving;
        icon.setImageResource(liked ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        icon.setColorFilter(ContextCompat.getColor(icon.getContext(),
                liked ? android.R.color.holo_red_light : R.color.seller_ink));
        icon.setContentDescription(product.isFavorite() ? "Bỏ yêu thích" : "Thêm vào yêu thích");
        icon.setEnabled(!product.saving);
    }

    public static void pop(View icon, Product product) {
        if (product.isFavorite() || product.saving) return;
        icon.animate().cancel();
        icon.setScaleX(0.7f);
        icon.setScaleY(0.7f);
        icon.animate().scaleX(1.35f).scaleY(1.35f).setDuration(160).withEndAction(() ->
                icon.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(new OvershootInterpolator()).start())
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    static void favorite(LifecycleOwner owner, View root, Product product, Runnable refresh) {
        if (product.saving) return;
        Api api = Network.get(root.getContext()).api;
        product.saving = true;
        refresh.run();
        request(owner, root, product.isFavorite() ? api.unlike(product.id) : api.like(product.id), result -> {
            product.saving = false;
            product.setFavorite(result.isFavorite);
            refresh.run();
        }, () -> {
            product.saving = false;
            refresh.run();
        }, () -> favorite(owner, root, product, refresh));
    }

    public static <T> void request(LifecycleOwner owner, View root, Call<T> call, Consumer<T> success,
                            Runnable failed, Runnable retry) {
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) call.cancel();
        };
        owner.getLifecycle().addObserver(observer);
        call.enqueue(new ApiCallback<T>(root, retry) {
            @Override
            protected void success(T result) {
                owner.getLifecycle().removeObserver(observer);
                success.accept(result);
            }

            @Override
            protected void error(String message) {
                owner.getLifecycle().removeObserver(observer);
                failed.run();
                super.error(message);
            }
        });
    }
}
