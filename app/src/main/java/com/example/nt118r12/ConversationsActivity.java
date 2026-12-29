package com.example.nt118r12;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.ConversationAdapter;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Session;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public class ConversationsActivity extends AppCompatActivity {
    private final List<Api.Conversation> items = new ArrayList<>();
    private ConversationAdapter adapter;
    private View statusLayout;
    private TextView statusText;
    private View retryBtn;
    private Call<List<Api.Conversation>> pending;
    private boolean loadedOnce;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_conversations);
        SystemBars.lightBars(this);
        SystemBars.padTop(findViewById(R.id.headerLayout));
        RecyclerView list = findViewById(R.id.rvConversations);
        SystemBars.padBottom(list, false);
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        statusLayout = findViewById(R.id.layoutStatus);
        statusText = findViewById(R.id.tvStatus);
        retryBtn = findViewById(R.id.btnRetry);
        retryBtn.setOnClickListener(v -> load());

        long myId = Session.userId(Network.get(this).session.token());
        adapter = new ConversationAdapter(items, myId, row -> startActivity(
                ChatActivity.intent(this, row.partnerId, row.partnerName, row.partnerAvatar, 0, null)));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        statusText.post(this::load);
    }

    @Override
    protected void onPause() {
        if (pending != null) {
            pending.cancel();
            pending = null;
        }
        super.onPause();
    }

    private void load() {
        if (isFinishing() || isDestroyed()) return;
        if (pending != null) pending.cancel();
        if (!loadedOnce && items.isEmpty()) showState("Đang tải hội thoại…", false);
        Call<List<Api.Conversation>> call = Network.get(this).api.conversations();
        pending = call;
        Catalog.request(this, statusLayout, call, result -> {
            if (pending == call) pending = null;
            loadedOnce = true;
            items.clear();
            items.addAll(result);
            adapter.notifyDataSetChanged();
            if (items.isEmpty()) showState("Chưa có tin nhắn nào", false);
            else statusLayout.setVisibility(View.GONE);
        }, () -> {
            if (pending == call) pending = null;
            if (items.isEmpty()) showState("Không tải được danh sách tin nhắn", true);
        }, this::load);
    }

    private void showState(String message, boolean canRetry) {
        statusLayout.setVisibility(View.VISIBLE);
        statusText.setText(message);
        retryBtn.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }
}
