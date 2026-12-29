package com.example.nt118r12;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.example.nt118r12.alerts.OrderAlerts;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.network.Network;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private ImageView navHome, navWishlist, navCart, navAccount;
    private final ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) OrderAlerts.get(this).start();
            });

    private void askNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || isFinishing() || isDestroyed()) return;
        SharedPreferences prefs = getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (prefs.getBoolean("notifications_asked", false) || Network.get(this).session.token().isEmpty()
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        AccountDialog box = new AccountDialog(this, this, "Nhận thông báo đơn hàng");
        box.note("Cho phép ứng dụng báo trên thanh trạng thái và màn hình khóa khi đặt hàng thành công, khi đơn đổi trạng thái hoặc khi cửa hàng của bạn có đơn mới.");
        box.action("Cho phép", true, () -> {
            prefs.edit().putBoolean("notifications_asked", true).apply();
            box.dismiss();
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
        });
        box.action("Để sau", false, () -> {
            prefs.edit().putBoolean("notifications_asked", true).apply();
            box.dismiss();
        });
        box.modal();
        box.open();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Network.get(this).setCartListener(this::updateCartBadge);
        updateCartBadge();
    }

    @Override
    protected void onStop() {
        Network.get(this).setCartListener(null);
        super.onStop();
    }

    private void updateCartBadge() {
        Network.get(this).api.cart().enqueue(new Callback<List<CartItem>>() {
            @Override
            public void onResponse(Call<List<CartItem>> call, Response<List<CartItem>> response) {
                List<CartItem> rows = response.body();
                if (rows == null || isDestroyed()) return;
                long count = 0;
                for (CartItem item : rows) count += item.quantity;
                TextView badge = findViewById(R.id.tv_cart_badge);
                badge.setText(count > 99 ? "99+" : String.valueOf(count));
                badge.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onFailure(Call<List<CartItem>> call, Throwable error) {}
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBars.lightBars(this);
        SystemBars.padBottom(findViewById(R.id.bottom_nav_layout), false);

        navHome = findViewById(R.id.nav_home);
        navWishlist = findViewById(R.id.nav_wishlist);
        navCart = findViewById(R.id.nav_cart);
        navAccount = findViewById(R.id.nav_account);

        navHome.setOnClickListener(v -> switchFragment(new HomeFragment(), navHome));
        navWishlist.setOnClickListener(v -> switchFragment(new WishlistFragment(), navWishlist));
        navCart.setOnClickListener(v -> switchFragment(new CartFragment(), navCart));
        navAccount.setOnClickListener(v -> switchFragment(new AccountFragment(), navAccount));

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncBottomNav);

        findViewById(android.R.id.content).post(this::askNotifications);

        if (handleTabIntent(getIntent())) {
            return;
        }
        if (savedInstanceState == null) {
            switchFragment(new HomeFragment(), navHome);
        } else {
            findViewById(android.R.id.content).post(this::syncBottomNav);
        }
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleTabIntent(intent);
    }

    private boolean handleTabIntent(Intent intent) {
        if (intent != null && "account".equals(intent.getStringExtra("tab"))) {
            intent.removeExtra("tab");
            switchFragment(new AccountFragment(), navAccount);
            return true;
        }
        return false;
    }

    void returnToHome() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        Fragment current = fm.findFragmentById(R.id.fragment_container);
        if (!(current instanceof HomeFragment)) {
            fm.beginTransaction().replace(R.id.fragment_container, new HomeFragment()).commit();
        }
        updateBottomNav(navHome);
    }

    private void switchFragment(Fragment fragment, ImageView selectedNav) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        fm.beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
        updateBottomNav(selectedNav);
    }

    private void syncBottomNav() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (current instanceof AccountFragment) updateBottomNav(navAccount);
        else if (current instanceof CartFragment) updateBottomNav(navCart);
        else if (current instanceof WishlistFragment) updateBottomNav(navWishlist);
        else updateBottomNav(navHome);
    }

    private void updateBottomNav(ImageView selectedNav) {
        int unselectedColor = ContextCompat.getColor(this, R.color.text_muted);
        navHome.setImageTintList(ColorStateList.valueOf(unselectedColor));
        navWishlist.setImageTintList(ColorStateList.valueOf(unselectedColor));
        navCart.setImageTintList(ColorStateList.valueOf(unselectedColor));
        navAccount.setImageTintList(ColorStateList.valueOf(unselectedColor));

        int selectedColor = ContextCompat.getColor(this, R.color.primary);
        selectedNav.setImageTintList(ColorStateList.valueOf(selectedColor));
    }
}
