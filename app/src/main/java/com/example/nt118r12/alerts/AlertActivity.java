package com.example.nt118r12.alerts;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import com.example.nt118r12.ChatActivity;
import com.example.nt118r12.ConversationsActivity;
import com.example.nt118r12.CustomerOrdersActivity;
import com.example.nt118r12.MainActivity;
import com.example.nt118r12.OrderTrackingActivity;
import com.example.nt118r12.SplashActivity;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Session;
import com.example.nt118r12.seller.OrderDetailsActivity;
import com.example.nt118r12.seller.SellerOrdersActivity;

public class AlertActivity extends Activity {
    static final String USER = "USER";
    static final String ROLE = "ROLE";
    static final String ORDER = "ORDER";
    static final String CHAT_PARTNER = "CHAT_PARTNER";
    static final String CHAT_NAME = "CHAT_NAME";
    static final String CHAT_AVATAR = "CHAT_AVATAR";
    static final String CHAT_PRODUCT = "CHAT_PRODUCT";
    static final String CHAT_PRODUCT_NAME = "CHAT_PRODUCT_NAME";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean fresh = isTaskRoot();
        Intent source = getIntent();
        String token = Network.get(this).session.token();
        finish();
        if (token.isEmpty() || Session.userId(token) != source.getLongExtra(USER, 0)) {
            if (fresh) startActivity(new Intent(this, SplashActivity.class));
            return;
        }
        Intent target = resolveTarget(source);
        if (fresh) {
            if (target.getComponent() != null && MainActivity.class.getName().equals(target.getComponent().getClassName()))
                startActivity(target);
            else startActivities(new Intent[]{new Intent(this, MainActivity.class), target});
        } else startActivity(target);
    }

    private Intent resolveTarget(Intent source) {
        long chatPartner = source.getLongExtra(CHAT_PARTNER, 0);
        if (chatPartner > 0) {
            return ChatActivity.intent(this, chatPartner,
                    source.getStringExtra(CHAT_NAME),
                    source.getStringExtra(CHAT_AVATAR),
                    source.getLongExtra(CHAT_PRODUCT, 0),
                    source.getStringExtra(CHAT_PRODUCT_NAME))
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        if (chatPartner == -1) {
            return new Intent(this, ConversationsActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        return target(source.getStringExtra(ROLE), source.getLongExtra(ORDER, 0));
    }

    private Intent target(String role, long order) {
        boolean seller = OrderAlerts.SELLER.equals(role);
        if (order > 0) {
            Intent details = new Intent(this, seller ? OrderDetailsActivity.class : OrderTrackingActivity.class);
            return details.putExtra(seller ? OrderDetailsActivity.EXTRA_ORDER : OrderTrackingActivity.EXTRA_ORDER_ID, order)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        if (seller) return new Intent(this, SellerOrdersActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (OrderAlerts.BUYER.equals(role))
            return new Intent(this, CustomerOrdersActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return new Intent(this, MainActivity.class).putExtra("tab", "account")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
}
