package com.example.nt118r12;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.network.Network;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

public class MainActivity extends AppCompatActivity {

    private ImageView navHome, navWishlist, navCart, navAccount;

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

        navHome = findViewById(R.id.nav_home);
        navWishlist = findViewById(R.id.nav_wishlist);
        navCart = findViewById(R.id.nav_cart);
        navAccount = findViewById(R.id.nav_account);

        navHome.setOnClickListener(v -> switchFragment(new HomeFragment(), navHome));
        navWishlist.setOnClickListener(v -> switchFragment(new WishlistFragment(), navWishlist));
        navCart.setOnClickListener(v -> switchFragment(new CartFragment(), navCart));
        navAccount.setOnClickListener(v -> switchFragment(new AccountFragment(), navAccount));


        if (savedInstanceState == null) {
            switchFragment(new HomeFragment(), navHome);
        }
    }

    private void switchFragment(Fragment fragment, ImageView selectedNav) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();

        updateBottomNav(selectedNav);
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