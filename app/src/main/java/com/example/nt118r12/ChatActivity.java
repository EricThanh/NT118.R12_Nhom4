package com.example.nt118r12;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.ChatMessageAdapter;
import com.example.nt118r12.adapters.ConversationAdapter;
import com.example.nt118r12.alerts.OrderAlerts;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.ApiCallback;
import com.example.nt118r12.network.Network;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity {
    public static final String EXTRA_PARTNER_ID = "PARTNER_ID";
    public static final String EXTRA_PARTNER_NAME = "PARTNER_NAME";
    public static final String EXTRA_PARTNER_AVATAR = "PARTNER_AVATAR";
    public static final String EXTRA_PRODUCT_ID = "PRODUCT_ID";
    public static final String EXTRA_PRODUCT_NAME = "PRODUCT_NAME";
    private static final long POLL_MS = 3000;

    private final List<Api.ChatMessage> messages = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = this::pollNewer;

    private Api api;
    private ChatMessageAdapter adapter;
    private RecyclerView list;
    private LinearLayoutManager manager;
    private TextView partnerTitle, statusText, contextText, sendBtn;
    private ImageView partnerAvatar, contextImage;
    private View statusLayout, retryBtn, contextCard;
    private EditText input;

    private long partnerId;
    private long contextProductId;
    private boolean hasMore, loadingInitial, loadingOlder, sending, resumed;
    private Call<Api.ChatThread> initialCall, olderCall, pollCall;
    private Call<Api.ChatMessage> sendCall;

    public static Intent intent(Context context, long partnerId, String partnerName, long productId, String productName) {
        return intent(context, partnerId, partnerName, null, productId, productName);
    }

    public static Intent intent(Context context, long partnerId, String partnerName, String partnerAvatar,
                                long productId, String productName) {
        Intent intent = new Intent(context, ChatActivity.class);
        intent.putExtra(EXTRA_PARTNER_ID, partnerId);
        if (partnerName != null) intent.putExtra(EXTRA_PARTNER_NAME, partnerName);
        if (partnerAvatar != null) intent.putExtra(EXTRA_PARTNER_AVATAR, partnerAvatar);
        if (productId > 0) intent.putExtra(EXTRA_PRODUCT_ID, productId);
        if (productName != null) intent.putExtra(EXTRA_PRODUCT_NAME, productName);
        return intent;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_chat);
        SystemBars.lightBars(this);
        SystemBars.padTop(findViewById(R.id.headerLayout));
        SystemBars.padBottom(findViewById(R.id.bottomInputBar), true);

        api = Network.get(this).api;
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        partnerTitle = findViewById(R.id.tvPartnerName);
        partnerAvatar = findViewById(R.id.ivPartnerAvatar);
        contextCard = findViewById(R.id.cardProductContext);
        contextImage = findViewById(R.id.ivContextProduct);
        contextText = findViewById(R.id.tvContextProduct);
        statusLayout = findViewById(R.id.layoutChatStatus);
        statusText = findViewById(R.id.tvChatStatus);
        retryBtn = findViewById(R.id.btnChatRetry);
        input = findViewById(R.id.etMessage);
        sendBtn = findViewById(R.id.btnSend);
        list = findViewById(R.id.rvMessages);

        manager = new LinearLayoutManager(this);
        list.setLayoutManager(manager);
        adapter = new ChatMessageAdapter(messages);
        list.setAdapter(adapter);

        list.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom < oldBottom && !messages.isEmpty()) {
                list.post(() -> list.scrollToPosition(messages.size() - 1));
            }
        });

        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView view, int dx, int dy) {
                if (dy < 0 && hasMore && !loadingOlder && !loadingInitial && !messages.isEmpty()
                        && manager.findFirstVisibleItemPosition() <= 2) {
                    loadOlder(messages.get(0).id);
                }
            }
        });

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateSendState();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        retryBtn.setOnClickListener(v -> loadInitial());
        sendBtn.setOnClickListener(v -> submitMessage());

        bindFromIntent(getIntent());
        partnerTitle.post(this::loadInitial);
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        OrderAlerts.get(this).unwatchChat(partnerId);
        super.onNewIntent(intent);
        setIntent(intent);
        cancelCalls();
        messages.clear();
        adapter.notifyDataSetChanged();
        hasMore = false;
        bindFromIntent(intent);
        if (resumed) OrderAlerts.get(this).watchChat(partnerId);
        loadInitial();
    }

    private void bindFromIntent(Intent intent) {
        partnerId = intent.getLongExtra(EXTRA_PARTNER_ID, 0);
        String name = intent.getStringExtra(EXTRA_PARTNER_NAME);
        partnerTitle.setText(name == null || name.isEmpty() ? "Trò chuyện" : name);
        ConversationAdapter.bindAvatar(partnerAvatar, intent.getStringExtra(EXTRA_PARTNER_AVATAR), 7);
        contextProductId = intent.getLongExtra(EXTRA_PRODUCT_ID, 0);
        String pName = intent.getStringExtra(EXTRA_PRODUCT_NAME);
        if (contextProductId > 0 && pName != null && !pName.trim().isEmpty()) {
            contextCard.setVisibility(View.VISIBLE);
            contextImage.setVisibility(View.GONE);
            contextText.setText("Đang hỏi về: " + pName.trim());
            long targetPid = contextProductId;
            contextCard.setOnClickListener(v -> startActivity(
                    new Intent(this, ProductDetailActivity.class).putExtra(ProductDetailActivity.PRODUCT_EXTRA, targetPid)));
        } else {
            contextCard.setVisibility(View.GONE);
        }
        updateSendState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        OrderAlerts.get(this).watchChat(partnerId);
        schedulePoll();
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(pollTask);
        if (pollCall != null) {
            pollCall.cancel();
            pollCall = null;
        }
        OrderAlerts.get(this).unwatchChat(partnerId);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        cancelCalls();
        if (sendCall != null) sendCall.cancel();
        super.onDestroy();
    }

    private void cancelCalls() {
        handler.removeCallbacks(pollTask);
        if (initialCall != null) initialCall.cancel();
        if (olderCall != null) olderCall.cancel();
        if (pollCall != null) pollCall.cancel();
        initialCall = null;
        olderCall = null;
        pollCall = null;
        loadingInitial = false;
        loadingOlder = false;
    }

    private void updateSendState() {
        boolean ready = !sending && partnerId > 0 && !input.getText().toString().trim().isEmpty();
        sendBtn.setEnabled(ready);
    }

    private void showState(String message, boolean canRetry) {
        statusLayout.setVisibility(View.VISIBLE);
        statusText.setText(message);
        retryBtn.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    private void bindProductBanner(Product p) {
        if (p == null) return;
        if (contextProductId <= 0) contextProductId = p.id;
        contextCard.setVisibility(View.VISIBLE);
        contextText.setText("Đang hỏi về: " + p.getName());
        contextImage.setVisibility(View.VISIBLE);
        Catalog.photo(contextImage, p);
        contextCard.setOnClickListener(v -> Catalog.open(this, p));
    }

    private void loadInitial() {
        if (isFinishing() || isDestroyed() || partnerId <= 0) return;
        if (initialCall != null) initialCall.cancel();
        loadingInitial = true;
        if (messages.isEmpty()) showState("Đang tải tin nhắn…", false);
        Long pid = contextProductId > 0 ? contextProductId : null;
        Call<Api.ChatThread> call = api.chatThread(partnerId, null, null, 20, pid);
        initialCall = call;
        Catalog.request(this, statusLayout, call, data -> {
            if (initialCall == call) initialCall = null;
            loadingInitial = false;
            if (data.partner != null) {
                partnerTitle.setText(data.partner.name);
                ConversationAdapter.bindAvatar(partnerAvatar, data.partner.avatarUrl, 7);
            }
            if (data.product != null) bindProductBanner(data.product);
            hasMore = data.hasMore;
            messages.clear();
            if (data.items != null) messages.addAll(data.items);
            adapter.notifyDataSetChanged();
            if (messages.isEmpty()) {
                showState("Hãy bắt đầu cuộc trò chuyện", false);
            } else {
                statusLayout.setVisibility(View.GONE);
                list.scrollToPosition(messages.size() - 1);
            }
            schedulePoll();
        }, () -> {
            if (initialCall == call) initialCall = null;
            loadingInitial = false;
            if (messages.isEmpty()) showState("Không tải được tin nhắn", true);
        }, this::loadInitial);
    }

    private void loadOlder(long oldestId) {
        if (isFinishing() || isDestroyed() || loadingOlder || oldestId <= 1) return;
        loadingOlder = true;
        Call<Api.ChatThread> call = api.chatThread(partnerId, oldestId, null, 20, null);
        olderCall = call;
        call.enqueue(new Callback<Api.ChatThread>() {
            @Override
            public void onResponse(@NonNull Call<Api.ChatThread> c, @NonNull Response<Api.ChatThread> response) {
                if (olderCall == call) olderCall = null;
                loadingOlder = false;
                Api.ChatThread data = response.body();
                if (c.isCanceled() || !response.isSuccessful() || data == null) return;
                hasMore = data.hasMore;
                List<Api.ChatMessage> fresh = new ArrayList<>();
                if (data.items != null) {
                    for (Api.ChatMessage m : data.items) {
                        if (!containsMessage(m.id)) fresh.add(m);
                    }
                }
                if (!fresh.isEmpty()) {
                    messages.addAll(0, fresh);
                    adapter.notifyItemRangeInserted(0, fresh.size());
                }
            }

            @Override
            public void onFailure(@NonNull Call<Api.ChatThread> c, @NonNull Throwable t) {
                if (olderCall == call) olderCall = null;
                loadingOlder = false;
            }
        });
    }

    private void schedulePoll() {
        handler.removeCallbacks(pollTask);
        if (resumed && !loadingInitial && partnerId > 0) {
            handler.postDelayed(pollTask, POLL_MS);
        }
    }

    private void pollNewer() {
        handler.removeCallbacks(pollTask);
        if (!resumed || isFinishing() || isDestroyed() || partnerId <= 0) return;
        if (loadingInitial || pollCall != null) {
            schedulePoll();
            return;
        }
        long afterId = messages.isEmpty() ? 0 : messages.get(messages.size() - 1).id;
        Call<Api.ChatThread> call = api.chatThread(partnerId, null, afterId, 50, null);
        pollCall = call;
        call.enqueue(new Callback<Api.ChatThread>() {
            @Override
            public void onResponse(@NonNull Call<Api.ChatThread> c, @NonNull Response<Api.ChatThread> response) {
                if (pollCall == call) pollCall = null;
                Api.ChatThread data = response.body();
                if (!c.isCanceled() && response.isSuccessful() && data != null && data.items != null && !data.items.isEmpty()) {
                    appendNewMessages(data.items, false);
                }
                schedulePoll();
            }

            @Override
            public void onFailure(@NonNull Call<Api.ChatThread> c, @NonNull Throwable t) {
                if (pollCall == call) pollCall = null;
                schedulePoll();
            }
        });
    }

    private void appendNewMessages(List<Api.ChatMessage> incoming, boolean forceScroll) {
        boolean nearBottom = messages.isEmpty() || manager.findLastVisibleItemPosition() >= messages.size() - 2;
        int start = messages.size();
        for (Api.ChatMessage m : incoming) {
            if (!containsMessage(m.id)) messages.add(m);
        }
        int added = messages.size() - start;
        if (added > 0) {
            statusLayout.setVisibility(View.GONE);
            adapter.notifyItemRangeInserted(start, added);
            if (forceScroll || nearBottom) {
                list.smoothScrollToPosition(messages.size() - 1);
            }
        }
    }

    private boolean containsMessage(long id) {
        for (Api.ChatMessage m : messages) {
            if (m.id == id) return true;
        }
        return false;
    }

    private void submitMessage() {
        String text = input.getText().toString().trim();
        if (sending || text.isEmpty() || partnerId <= 0) return;
        sending = true;
        sendBtn.setText("…");
        updateSendState();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("receiverId", partnerId);
        body.put("content", text);
        if (contextProductId > 0) body.put("productId", contextProductId);

        Call<Api.ChatMessage> call = api.sendMessage(body);
        sendCall = call;
        call.enqueue(new ApiCallback<Api.ChatMessage>(findViewById(R.id.root), this::submitMessage) {
            private void done() {
                if (sendCall == call) sendCall = null;
                sending = false;
                sendBtn.setText("Gửi");
                updateSendState();
            }

            @Override
            protected void success(Api.ChatMessage created) {
                input.setText("");
                done();
                List<Api.ChatMessage> single = new ArrayList<>();
                single.add(created);
                appendNewMessages(single, true);
            }

            @Override
            protected void error(String message) {
                done();
                super.error(message);
            }
        });
    }
}
