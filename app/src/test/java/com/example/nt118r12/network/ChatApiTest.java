package com.example.nt118r12.network;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class ChatApiTest {
    @Test
    public void messagingRoundTripAndPermissions() throws Exception {
        String port = System.getenv("NT118_TEST_PORT");
        assumeTrue(port != null && port.matches("[0-9]{1,5}"));
        AtomicReference<String> token = new AtomicReference<>();
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (token.get() == null) return chain.proceed(chain.request());
            return chain.proceed(chain.request().newBuilder()
                    .header("Authorization", "Bearer " + token.get()).build());
        }).build();
        Api api = new Retrofit.Builder().baseUrl("http://127.0.0.1:" + port + "/").client(http)
                .addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);

        assertEquals(401, api.conversations().execute().code());
        Api.Auth buyerAuth = api.login(Map.of("email", "buyer@test.com", "password", "123456")).execute().body();
        Api.Auth seller1Auth = api.login(Map.of("email", "seller1@test.com", "password", "123456")).execute().body();
        Api.Auth seller2Auth = api.login(Map.of("email", "seller2@test.com", "password", "123456")).execute().body();

        token.set(buyerAuth.token);
        assertEquals(1, api.unreadMessages().execute().body().unread);
        Api.PendingMessages pending = api.pendingMessages(0).execute().body();
        assertEquals(1, pending.items.size());
        assertEquals("Giày Việt", pending.items.get(0).senderName);
        long seededMsgId = pending.items.get(0).id;

        assertEquals(400, api.sendMessage(Map.of("receiverId", buyerAuth.user.id, "content", "Tự nhắn")).execute().code());

        token.set(seller2Auth.token);
        assertEquals(403, api.message(seededMsgId).execute().code());
        assertTrue(api.conversations().execute().body().isEmpty());

        token.set(buyerAuth.token);
        Api.ChatThread thread = api.chatThread(seller1Auth.user.id, null, null, 20, null).execute().body();
        assertEquals("Giày Việt", thread.partner.name);
        assertEquals(4, thread.items.size());
        assertEquals(0, api.unreadMessages().execute().body().unread);

        Api.ChatMessage sent = api.sendMessage(Map.of(
                "receiverId", seller1Auth.user.id,
                "productId", 1,
                "content", "Mình muốn hỏi thêm về mẫu giày này"
        )).execute().body();
        assertNotNull(sent);
        assertTrue(sent.mine);

        token.set(seller1Auth.token);
        assertEquals(1, api.unreadMessages().execute().body().unread);
        List<Api.Conversation> sellerConvos = api.conversations().execute().body();
        assertEquals(1, sellerConvos.size());
        assertEquals("Nguyễn Minh Anh", sellerConvos.get(0).partnerName);
        assertEquals(1, sellerConvos.get(0).unreadCount);

        Api.ChatThread fast = api.chatThread(buyerAuth.user.id, null, seededMsgId, 20, null).execute().body();
        assertEquals(1, fast.items.size());
        assertEquals(sent.id, fast.items.get(0).id);
        assertEquals(0, api.unreadMessages().execute().body().unread);
    }
}
