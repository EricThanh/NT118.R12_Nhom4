package com.example.nt118r12;

import android.content.Intent;
import android.widget.TextView;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import com.example.nt118r12.seller.SellerHomepageActivity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;

public class AccountFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);
        SystemBars.padTop(view);

        view.findViewById(R.id.menu_orders).setOnClickListener(v ->
                startActivity(new Intent(getActivity(), CustomerOrdersActivity.class)));
        view.findViewById(R.id.menu_address).setOnClickListener(v ->
                startActivity(new Intent(getActivity(), DeliveryAddressActivity.class)));
        view.findViewById(R.id.menu_messages).setOnClickListener(v ->
                startActivity(new Intent(getActivity(), ConversationsActivity.class)));

        return view;
    }

    private Api.User user;
    private NotificationCenter inbox;
    private retrofit2.Call<Api.UnreadCount> messageCountCall;

    @Override
    public void onResume() {
        super.onResume();
        if (inbox!=null) inbox.refresh();
        refreshMessageCount();
    }

    @Override
    public void onDestroyView() {
        if (messageCountCall != null) {
            messageCountCall.cancel();
            messageCountCall = null;
        }
        inbox = null;
        super.onDestroyView();
    }

    private void refreshMessageCount() {
        View view = getView();
        if (view == null) return;
        TextView menuMessages = view.findViewById(R.id.menu_messages);
        if (menuMessages == null) return;
        if (messageCountCall != null) messageCountCall.cancel();
        retrofit2.Call<Api.UnreadCount> call = Network.get(requireContext()).api.unreadMessages();
        messageCountCall = call;
        call.enqueue(new retrofit2.Callback<Api.UnreadCount>() {
            @Override
            public void onResponse(@NonNull retrofit2.Call<Api.UnreadCount> c,
                                   @NonNull retrofit2.Response<Api.UnreadCount> response) {
                if (messageCountCall == call) messageCountCall = null;
                Api.UnreadCount body = response.body();
                if (!c.isCanceled() && response.isSuccessful() && body != null && getView() == view) {
                    menuMessages.setText(body.unread > 0
                            ? "Tin nhắn (" + body.unread + " chưa đọc)"
                            : "Tin nhắn");
                }
            }

            @Override
            public void onFailure(@NonNull retrofit2.Call<Api.UnreadCount> c, @NonNull Throwable t) {
                if (messageCountCall == call) messageCountCall = null;
            }
        });
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        user = null;
        inbox = new NotificationCenter(view.findViewById(R.id.menu_notifications),getViewLifecycleOwner(),false);
        view.findViewById(R.id.menu_settings).setOnClickListener(v -> settings());
        TextView name = view.findViewById(R.id.tv_name);
        name.setText("Đang tải…");
        AppCompatButton logout = view.findViewById(R.id.btn_logout);
        logout.setElevation(0);
        Network net = Network.get(requireContext());
        logout.setOnClickListener(v -> Requests.send(getViewLifecycleOwner(), view, logout, net.api.logout(), result -> {
            net.session.clear();
            startActivity(new Intent(requireContext(), LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        }, logout::performClick));
        view.findViewById(R.id.btn_edit_profile).setOnClickListener(v -> {
            if (user == null) load(view);
            else edit(view);
        });
        view.findViewById(R.id.menu_my_shop).setOnClickListener(v -> {
            if (user == null) load(view);
            else if (user.shopName == null || user.shopName.trim().isEmpty()) openShop(view);
            else seller();
        });
        view.post(() -> {
            if (getView() == view) load(view);
        });
    }

    private void settings() {
        android.content.SharedPreferences prefs = requireContext().getSharedPreferences("settings", android.content.Context.MODE_PRIVATE);
        boolean showCount = prefs.getBoolean("unread_count", true);
        AccountDialog box = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Cài đặt");
        box.action("Đổi mật khẩu", false, () -> {
            box.dismiss();
            changePassword();
        });
        box.action("Hiện số thông báo chưa đọc: " + (showCount ? "Bật" : "Tắt"), false, () -> {
            prefs.edit().putBoolean("unread_count", !showCount).apply();
            box.dismiss();
            if (inbox != null) inbox.refresh();
            settings();
        });
        box.action("Giới thiệu ứng dụng", false, () -> {
            box.dismiss();
            about();
        });
        box.show("Đóng");
    }

    private void changePassword() {
        AccountDialog form = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Đổi mật khẩu");
        form.field("currentPassword", "Mật khẩu hiện tại", null);
        form.field("password", "Mật khẩu mới (ít nhất 6 ký tự)", null);
        form.field("confirmPassword", "Nhập lại mật khẩu mới", null);
        form.submit("Đổi mật khẩu", values -> {
            if (!values.get("password").equals(values.remove("confirmPassword")))
                throw new IllegalArgumentException("Mật khẩu nhập lại không khớp.");
            return Network.get(requireContext()).api.changePassword(values);
        }, result -> android.widget.Toast.makeText(requireContext(), result.message, android.widget.Toast.LENGTH_SHORT).show());
        form.show();
    }

    private void about() {
        AccountDialog box = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Giới thiệu ứng dụng");
        box.note(getString(R.string.app_name) + " · phiên bản " + BuildConfig.VERSION_NAME);
        box.note("Ứng dụng mua sắm trực tuyến trên Android: tìm sản phẩm, đặt hàng, theo dõi đơn và đánh giá. Người dùng cũng có thể mở cửa hàng để bán.");
        box.note("Đồ án môn Lập trình Android NT118.R12, nhóm 5.");
        box.show("Đóng");
    }

    private void load(View view) {
        TextView name = view.findViewById(R.id.tv_name);
        Requests.send(getViewLifecycleOwner(), view, name, Network.get(requireContext()).api.me(),
                result -> render(view, result), () -> load(view), () -> name.setText("Không tải được hồ sơ"));
    }

    private void render(View view, Api.User result) {
        user = result;
        TextView name = view.findViewById(R.id.tv_name);
        name.setText(result.fullName);
        ImageView avatar = view.findViewById(R.id.iv_avatar);
        Glide.with(this).load(Catalog.resolveUrl(result.avatarUrl)).centerCrop().into(avatar);
    }

    private void edit(View view) {
        AccountDialog form = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Sửa thông tin");
        form.field("fullName", "Họ tên", user.fullName);
        form.field("email", "Email", user.email);
        form.field("phone", "Số điện thoại", user.phone);
        form.field("avatarUrl", "Đường dẫn ảnh đại diện (HTTPS)", user.avatarUrl);
        form.submit("Lưu", Network.get(requireContext()).api::update, result -> render(view, result));
        form.show();
    }

    private void openShop(View view) {
        AccountDialog form = new AccountDialog(requireContext(), getViewLifecycleOwner(), "Mở cửa hàng");
        form.field("shopName", "Tên cửa hàng", null);
        form.field("shopDescription", "Mô tả cửa hàng", null);
        form.field("shopLogoUrl", "Đường dẫn biểu trưng (HTTPS)", null);
        form.submit("Mở cửa hàng", Network.get(requireContext()).api::openShop, result -> {
            render(view, result);
            seller();
        });
        form.show();
    }

    private void seller() {
        startActivity(new Intent(requireContext(), SellerHomepageActivity.class));
    }
}