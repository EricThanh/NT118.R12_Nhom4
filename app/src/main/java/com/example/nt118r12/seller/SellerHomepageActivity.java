package com.example.nt118r12.seller;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.MoneyUtil;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;

public class SellerHomepageActivity extends SellerScreen {
    private ViewGroup panel;
    private TextView name, chatBadge;
    private com.example.nt118r12.NotificationCenter inbox;
    private retrofit2.Call<Api.UnreadCount> chatUnreadCall;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_seller_homepage,R.id.nav_home);
        ViewGroup header = (ViewGroup)findViewById(R.id.btn_notification).getParent();
        panel = (ViewGroup)header.getParent();
        findViewById(R.id.btn_back).setOnClickListener(v -> exitToBuyerAccount());
        name = text(header,2);
        text(group(panel,1),1).setText("—");
        TextView vouchers = text(group(panel,1),2);
        vouchers.setText("Quản lý mã giảm giá ›");
        vouchers.setOnClickListener(v -> new VoucherManager(this,vouchers).show());
        for (int i=0;i<3;i++) text(group(panel,2),i).setText("—");
        group(panel,5).setVisibility(View.GONE);
        group(panel,6).setVisibility(View.GONE);
        findViewById(R.id.btn_home_add_product).setOnClickListener(v ->
                startActivity(new Intent(this,AddProductActivity.class)));
        findViewById(R.id.btn_home_view_orders).setOnClickListener(v ->
                startActivity(new Intent(this,SellerOrdersActivity.class)));
        chatBadge = findViewById(R.id.tv_seller_chat_badge);
        findViewById(R.id.btn_seller_messages).setOnClickListener(v ->
                startActivity(new Intent(this, com.example.nt118r12.ConversationsActivity.class)));
        inbox = new com.example.nt118r12.NotificationCenter(findViewById(R.id.btn_notification),this,true);
        text(group(panel,1),1).setOnClickListener(v -> startActivity(new Intent(this,SellerDashboardActivity.class)));
    }

    void load() {
        inbox.refresh();
        refreshChatBadge();
        fetch(api.dashboard(0),name,this::render);
    }

    private void refreshChatBadge() {
        if (chatUnreadCall != null) chatUnreadCall.cancel();
        retrofit2.Call<Api.UnreadCount> call = api.unreadMessages();
        chatUnreadCall = call;
        call.enqueue(new retrofit2.Callback<Api.UnreadCount>() {
            @Override
            public void onResponse(retrofit2.Call<Api.UnreadCount> c, retrofit2.Response<Api.UnreadCount> response) {
                if (chatUnreadCall == call) chatUnreadCall = null;
                Api.UnreadCount body = response.body();
                if (!c.isCanceled() && response.isSuccessful() && body != null && !isFinishing() && !isDestroyed()) {
                    if (body.unread > 0) {
                        chatBadge.setVisibility(View.VISIBLE);
                        chatBadge.setText(body.unread > 99 ? "99+" : String.valueOf(body.unread));
                    } else {
                        chatBadge.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onFailure(retrofit2.Call<Api.UnreadCount> c, Throwable t) {
                if (chatUnreadCall == call) chatUnreadCall = null;
            }
        });
    }

    private void render(Api.Dashboard data) {
        name.setText(data.shopName);
        text(group(panel,1),1).setText(MoneyUtil.vnd(data.todayRevenue));
        int[] counts = {data.pending,data.confirmed,data.outOfStock};
        String[] labels = {"Đơn mới","Cần giao","Hết hàng"};
        for (int i=0;i<counts.length;i++) {
            TextView stat = text(group(panel,2),i);
            String count = String.valueOf(counts[i]);
            SpannableString value = new SpannableString(count+"\n"+labels[i]);
            value.setSpan(new AbsoluteSizeSpan(24,true),0,count.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            stat.setText(value);
            int index = i;
            stat.setOnClickListener(v -> startActivity(new Intent(this,index==2 ? SellerProductActivity.class :
                    SellerOrdersActivity.class).putExtra("tab",index)));
        }
        text(panel,4).setText(data.lifetimeBest.isEmpty() ? "Chưa có sản phẩm bán ra" : "Sản phẩm bán chạy");
        for (int i=0;i<2;i++) {
            ViewGroup card = group(panel,5+i);
            card.setVisibility(i<data.lifetimeBest.size() ? View.VISIBLE : View.GONE);
            if (i>=data.lifetimeBest.size()) continue;
            Product p = data.lifetimeBest.get(i);
            Catalog.photo((ImageView)card.getChildAt(0),p);
            ViewGroup info = group(card,1);
            text(info,0).setText(p.getName());
            text(info,1).setText(MoneyUtil.vnd(p.getPrice()));
            text(info,2).setText("Đã bán "+p.sold+" · Còn "+p.stockQuantity);
            card.setOnClickListener(v -> startActivity(new Intent(this,AddProductActivity.class).putExtra("id",p.id)));
        }
    }
}
