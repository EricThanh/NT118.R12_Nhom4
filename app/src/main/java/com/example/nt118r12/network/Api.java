package com.example.nt118r12.network;

import retrofit2.Call;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.models.Product;
import retrofit2.http.*;
import java.util.List;
import java.util.Map;
import com.google.gson.annotations.SerializedName;

public interface Api {
    class Health {
        @SerializedName("status") public String status;
        @SerializedName("schemaVersion") public int schemaVersion;
    }

    class User {
        public long id;
        public String fullName, email, phone, avatarUrl, shopName, shopDescription, shopLogoUrl, createdAt;
    }

    class Auth {
        public String token;
        public User user;
    }

    class Address {
        public long id;
        public String recipientName, recipientPhone, addressText;
        public int isDefault, inUse;
    }

    class Message {
        public String message;
    }

    @POST("auth/register")
    Call<Auth> register(@Body Map<String, String> data);

    @POST("auth/login")
    Call<Auth> login(@Body Map<String, String> data);

    @POST("auth/forgot")
    Call<Message> forgot(@Body Map<String, String> data);

    @POST("auth/reset")
    Call<Message> reset(@Body Map<String, String> data);

    @POST("auth/logout")
    Call<Message> logout();

    @GET("me")
    Call<User> me();

    @POST("me/password")
    Call<Message> changePassword(@Body Map<String, String> data);

    @PATCH("me")
    Call<User> update(@Body Map<String, String> data);

    @POST("me/shop")
    Call<User> openShop(@Body Map<String, String> data);

    @GET("addresses")
    Call<List<Address>> addresses();

    @POST("addresses")
    Call<Address> add(@Body Map<String, String> data);

    @PATCH("addresses/{id}")
    Call<Address> edit(@Path("id") long id, @Body Map<String, String> data);

    @PATCH("addresses/{id}/default")
    Call<Address> select(@Path("id") long id);

    @DELETE("addresses/{id}")
    Call<Message> delete(@Path("id") long id);

    class Category {
        public String categoryName, group, audience;
        public List<String> sizes;
    }

    class Page {
        public int total, page, limit;
        public List<Product> items;
    }

    class Interaction {
        public boolean isFavorite, following;
    }

    @GET("categories")
    Call<List<Category>> categories();

    @GET("products")
    Call<Page> products(@QueryMap Map<String, String> query);

    @GET("products/{id}")
    Call<Product> product(@Path("id") long id);

    @PUT("favorites/{id}")
    Call<Interaction> like(@Path("id") long id);

    @DELETE("favorites/{id}")
    Call<Interaction> unlike(@Path("id") long id);

    @DELETE("favorites")
    Call<Message> clearFavorites();

    @PUT("shops/{id}/follow")
    Call<Interaction> follow(@Path("id") long id);

    @DELETE("shops/{id}/follow")
    Call<Interaction> unfollow(@Path("id") long id);

    class Purchase {
        public long[] cartItemIds;
        public String[] voucherCodes;
        public Long addressId;
        public String paymentMethod, quoteHash;
    }

    class ShopBill {
        public String shopName, code;
        public long sellerId, subtotal, discount, totalAmount;
        public List<CartItem> items;
    }

    class Bill {
        public Address address;
        public List<ShopBill> shops;
        public long totalAmount;
        public String quoteHash;
    }

    class Voucher {
        public String shopName, code, expiresAt;
        public long sellerId, discountAmount, minOrderAmount;
        public int isActive, used;
        public long id;
    }

    @GET("cart")
    Call<List<CartItem>> cart();

    @POST("cart")
    Call<List<CartItem>> addCart(@Body CartItem.Selection selection);

    @POST("cart/batch")
    Call<List<CartItem>> addBatch(@Body Map<String,List<CartItem.Selection>> batch);

    @PATCH("cart/{id}")
    Call<List<CartItem>> quantity(@Path("id") long id, @Body Map<String,Integer> value);

    @DELETE("cart/{id}")
    Call<List<CartItem>> removeCart(@Path("id") long id);

    @GET("me/vouchers")
    Call<List<Voucher>> vouchers();

    @POST("checkout/preview")
    Call<Bill> preview(@Body Purchase purchase);

    @POST("orders")
    Call<List<Order>> place(@Body Purchase purchase);

    @GET("orders")
    Call<List<Order>> orders();

    @GET("orders/{id}")
    Call<Order> order(@Path("id") long id);

    @POST("orders/{id}/pay")
    Call<Order> pay(@Path("id") long id, @Body Map<String,Boolean> result);

    class Day {
        public String date;
        public long amount;
    }

    class Dashboard {
        public String shopName, shopLogoUrl;
        public long todayRevenue, revenue;
        public int pending, confirmed, weekOrders, outOfStock;
        public List<Day> days;
        public List<Product> best, lifetimeBest;
    }

    class Upload {
        public String imageUrl;
    }

    @GET("seller/dashboard")
    Call<Dashboard> dashboard(@Query("week") int week);

    @POST("seller/uploads")
    Call<Upload> uploadProductImage(@Body okhttp3.RequestBody image);

    @GET("seller/products")
    Call<List<Product>> sellerProducts();

    @GET("seller/products/{id}")
    Call<Product> sellerProduct(@Path("id") long id);

    @POST("seller/products")
    Call<Product> createProduct(@Body Map<String,Object> values);

    @PATCH("seller/products/{id}")
    Call<Product> editProduct(@Path("id") long id,@Body Map<String,Object> values);

    @DELETE("seller/products/{id}")
    Call<Message> deleteProduct(@Path("id") long id);

    @GET("seller/vouchers")
    Call<List<Voucher>> sellerVouchers();

    @POST("seller/vouchers")
    Call<Voucher> createVoucher(@Body Map<String,Object> values);

    @PATCH("seller/vouchers/{id}")
    Call<Voucher> editVoucher(@Path("id") long id,@Body Map<String,Object> values);

    @DELETE("seller/vouchers/{id}")
    Call<Message> deleteVoucher(@Path("id") long id);

    @GET("seller/orders")
    Call<List<Order>> sellerOrders();

    @GET("seller/orders/{id}")
    Call<Order> sellerOrder(@Path("id") long id);

    @PATCH("seller/orders/{id}/status")
    Call<Order> transition(@Path("id") long id,@Body Map<String,String> status);

    class Notice {
        public long id;
        public Long orderId;
        public String type, title, content, createdAt, readAt, shopName, orderRole;
    }

    class Inbox {
        public int page, unread;
        public boolean hasMore;
        public List<Notice> items;
    }

    class PendingNotices {
        public long latestId;
        public boolean hasMore;
        public List<Notice> items;
    }

    class ReviewPage {
        public Double rating;
        public int reviewCount, total, page;
        public int[] counts;
        public boolean hasMore;
        public List<Product.Review> items;
    }

    class Delivery {
        public int sent;
    }

    class ChatPartner {
        public long id;
        public String name, avatarUrl;
        public boolean isShop;
    }

    class ChatMessage {
        public long id, senderId, receiverId;
        public Long productId;
        public String productName, content, createdAt, readAt;
        public boolean mine;
    }

    class Conversation {
        public long partnerId, lastMessageId, lastSenderId;
        public Long productId;
        public String partnerName, partnerAvatar, lastMessage, lastMessageAt, productName;
        public boolean partnerIsShop;
        public int unreadCount;
    }

    class ChatThread {
        public ChatPartner partner;
        public Product product;
        public boolean hasMore;
        public List<ChatMessage> items;
    }

    class UnreadCount {
        public int unread;
    }

    class PendingMessage {
        public long id, senderId;
        public Long productId;
        public String senderName, senderAvatar, productName, content, createdAt;
    }

    class PendingMessages {
        public long latestId;
        public boolean hasMore;
        public List<PendingMessage> items;
    }

    @POST("messages")
    Call<ChatMessage> sendMessage(@Body Map<String,Object> data);

    @GET("messages/conversations")
    Call<List<Conversation>> conversations();

    @GET("messages/with/{userId}")
    Call<ChatThread> chatThread(@Path("userId") long userId, @Query("before") Long before,
                                @Query("after") Long after, @Query("limit") Integer limit,
                                @Query("productId") Long productId);

    @GET("messages/unread-count")
    Call<UnreadCount> unreadMessages();

    @GET("messages/pending")
    Call<PendingMessages> pendingMessages(@Query("after") long after);

    @GET("messages/{id}")
    Call<ChatMessage> message(@Path("id") long id);

    @PUT("order-items/{id}/review")
    Call<CartItem> review(@Path("id") long id,@Body Map<String,Object> data);

    @GET("products/{id}/reviews")
    Call<ReviewPage> reviews(@Path("id") long id, @Query("page") int page, @Query("limit") int limit,
                             @Query("rating") Integer rating);

    @GET("notifications/pending")
    Call<PendingNotices> pendingNotices(@Query("after") long after);

    @GET("notifications")
    Call<Inbox> notifications(@Query("page") int page);

    @GET("notifications/unread-count")
    Call<Inbox> unread();

    @PATCH("notifications/{id}/read")
    Call<Inbox> read(@Path("id") long id);

    @PATCH("notifications/read-all")
    Call<Inbox> readAll();

    @POST("seller/promotions")
    Call<Delivery> promote(@Body Map<String,String> data);

    @GET("health")
    Call<Health> health();
}
