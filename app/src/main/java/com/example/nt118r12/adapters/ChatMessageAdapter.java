package com.example.nt118r12.adapters;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.network.Api;
import java.util.List;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.Holder> {
    private final List<Api.ChatMessage> items;

    public ChatMessageAdapter(List<Api.ChatMessage> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_message, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Api.ChatMessage msg = items.get(position);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) holder.bubble.getLayoutParams();
        int sideMargin = Math.round(holder.itemView.getResources().getDisplayMetrics().density * 48);
        if (msg.mine) {
            params.gravity = Gravity.END;
            params.setMarginStart(sideMargin);
            params.setMarginEnd(0);
            holder.bubble.setBackgroundResource(R.drawable.bg_chat_bubble_mine);
            holder.bubble.setGravity(Gravity.END);
            int white = ContextCompat.getColor(holder.itemView.getContext(), R.color.white);
            holder.content.setTextColor(white);
            holder.time.setTextColor(white);
        } else {
            params.gravity = Gravity.START;
            params.setMarginStart(0);
            params.setMarginEnd(sideMargin);
            holder.bubble.setBackgroundResource(R.drawable.bg_chat_bubble_peer);
            holder.bubble.setGravity(Gravity.START);
            holder.content.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_primary));
            holder.time.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_body));
        }
        holder.bubble.setLayoutParams(params);
        holder.content.setText(msg.content);
        holder.time.setText(Order.shortTime(msg.createdAt));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final LinearLayout bubble;
        final TextView content, time;

        Holder(@NonNull View itemView) {
            super(itemView);
            bubble = itemView.findViewById(R.id.bubbleContainer);
            content = itemView.findViewById(R.id.tvMessageContent);
            time = itemView.findViewById(R.id.tvMessageTime);
        }
    }
}
