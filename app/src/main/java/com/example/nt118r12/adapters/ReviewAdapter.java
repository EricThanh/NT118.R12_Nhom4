package com.example.nt118r12.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Order;
import com.example.nt118r12.models.Product;
import java.util.List;
import java.util.Locale;

public class ReviewAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final List<Product.Review> reviews;

    public ReviewAdapter(List<Product.Review> reviews) {
        this.reviews = reviews;
    }

    public static String average(Double rating) {
        return rating == null ? "—" : String.format(new Locale("vi", "VN"), "%.1f", rating);
    }

    public static void stars(TextView view, double rating) {
        int full = (int) Math.max(0, Math.min(5, Math.round(rating)));
        view.setText("★★★★★".substring(0, full) + "☆☆☆☆☆".substring(full));
        view.setContentDescription(average(rating) + " trên 5 sao");
    }

    public static View card(ViewGroup parent) {
        View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_review, parent, false);
        ((ViewGroup.MarginLayoutParams) card.getLayoutParams()).bottomMargin =
                Math.round(parent.getResources().getDisplayMetrics().density * 10);
        return card;
    }

    public static void bind(View card, Product.Review review) {
        String name = review.fullName == null ? "" : review.fullName.trim();
        String last = name.substring(name.lastIndexOf(' ') + 1);
        ((TextView) card.findViewById(R.id.tv_review_avatar))
                .setText(last.isEmpty() ? "?" : last.substring(0, 1).toUpperCase(new Locale("vi", "VN")));
        ((TextView) card.findViewById(R.id.tv_review_user)).setText(name);
        stars(card.findViewById(R.id.tv_review_stars), review.reviewRating);
        ((TextView) card.findViewById(R.id.tv_review_variant)).setText("Phân loại: Cỡ " + review.size);
        TextView content = card.findViewById(R.id.tv_review_content);
        content.setText(review.reviewText);
        content.setVisibility(review.reviewText == null || review.reviewText.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) card.findViewById(R.id.tv_review_time)).setText(Order.time(review.reviewedAt));
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new RecyclerView.ViewHolder(card(parent)) {};
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        bind(holder.itemView, reviews.get(position));
    }

    @Override
    public int getItemCount() {
        return reviews.size();
    }
}
