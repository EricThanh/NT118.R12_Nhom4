package com.example.nt118r12.adapters;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import java.util.List;
import java.util.function.Consumer;

public class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.Holder> {
    private final List<Api.Conversation> items;
    private final long currentUserId;
    private final Consumer<Api.Conversation> onClick;

    public ConversationAdapter(List<Api.Conversation> items, long currentUserId, Consumer<Api.Conversation> onClick) {
        this.items = items;
        this.currentUserId = currentUserId;
        this.onClick = onClick;
    }

    public static void bindAvatar(ImageView view, String url, int fallbackPadDp) {
        String resolved = Catalog.resolveUrl(url);
        int pad = Math.round(view.getResources().getDisplayMetrics().density * fallbackPadDp);
        if (resolved == null) {
            Glide.with(view).clear(view);
            view.setPadding(pad, pad, pad, pad);
            view.setColorFilter(ContextCompat.getColor(view.getContext(), R.color.text_primary));
            view.setImageResource(R.drawable.ic_user);
            return;
        }
        view.setPadding(0, 0, 0, 0);
        view.clearColorFilter();
        Glide.with(view).load(resolved).placeholder(R.drawable.ic_user).error(R.drawable.ic_user).centerCrop().into(view);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Api.Conversation row = items.get(position);
        bindAvatar(holder.avatar, row.partnerAvatar, 10);
        holder.name.setText(row.partnerName);
        holder.time.setText(Order.shortTime(row.lastMessageAt));
        String prefix = row.lastSenderId == currentUserId ? "Bạn: " : "";
        String snippet = row.lastMessage == null ? "" : row.lastMessage.replace('\n', ' ');
        holder.lastMessage.setText(prefix + snippet);
        boolean unread = row.unreadCount > 0;
        holder.lastMessage.setTypeface(null, unread ? Typeface.BOLD : Typeface.NORMAL);
        holder.lastMessage.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                unread ? R.color.text_primary : R.color.text_body));
        holder.badge.setVisibility(unread ? View.VISIBLE : View.GONE);
        if (unread) {
            holder.badge.setText(row.unreadCount > 99 ? "99+" : String.valueOf(row.unreadCount));
        }
        holder.itemView.setOnClickListener(v -> onClick.accept(row));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView avatar;
        final TextView name, time, lastMessage, badge;

        Holder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.ivAvatar);
            name = itemView.findViewById(R.id.tvPartnerName);
            time = itemView.findViewById(R.id.tvTime);
            lastMessage = itemView.findViewById(R.id.tvLastMessage);
            badge = itemView.findViewById(R.id.tvUnreadBadge);
        }
    }
}
