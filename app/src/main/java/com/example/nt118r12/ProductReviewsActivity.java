package com.example.nt118r12;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.nt118r12.adapters.ReviewAdapter;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public class ProductReviewsActivity extends AppCompatActivity {
    static final String EXTRA_PRODUCT = "PRODUCT";
    private final List<Product.Review> reviews = new ArrayList<>();
    private ReviewAdapter adapter;
    private RecyclerView list;
    private TextView status;
    private ViewGroup filters;
    private Call<Api.ReviewPage> pending;
    private int page, stars;
    private boolean more;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_product_reviews);
        SystemBars.lightBars(this);
        SystemBars.padAll(findViewById(R.id.root),false);
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        stars = state==null ? 0 : state.getInt("stars");
        status = findViewById(R.id.tvReviewStatus);
        filters = findViewById(R.id.filterRow);
        list = findViewById(R.id.rvReviews);
        LinearLayoutManager manager = new LinearLayoutManager(this);
        list.setLayoutManager(manager);
        adapter = new ReviewAdapter(reviews);
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView view,int dx,int dy) {
                if (dy>0 && more && pending==null && manager.findLastVisibleItemPosition()>=reviews.size()-3) load(page+1);
            }
        });
        for (int i=0;i<=5;i++) addFilter(i==0 ? 0 : 6-i);
        chips(null);
        status.post(() -> load(1));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt("stars",stars);
        super.onSaveInstanceState(state);
    }

    private void addFilter(int value) {
        float density = getResources().getDisplayMetrics().density;
        AppCompatButton chip = new AppCompatButton(this);
        chip.setStateListAnimator(null);
        chip.setElevation(0);
        chip.setAllCaps(false);
        chip.setTextSize(15);
        chip.setMinWidth(0);
        chip.setMinimumWidth(0);
        chip.setMinHeight(0);
        chip.setMinimumHeight(0);
        chip.setTag(value);
        chip.setOnClickListener(v -> {
            if (stars==value) return;
            stars = value;
            chips(null);
            load(1);
        });
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2,Math.round(40*density));
        size.setMarginEnd(Math.round(8*density));
        filters.addView(chip,size);
        int side = Math.round(14*density);
        chip.setPadding(side,0,side,0);
    }

    private void chips(Api.ReviewPage data) {
        for (int i=0;i<filters.getChildCount();i++) {
            TextView chip = (TextView)filters.getChildAt(i);
            int value = (int)chip.getTag();
            boolean active = value==stars;
            int left = chip.getPaddingLeft();
            chip.setBackgroundResource(active ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
            chip.setPadding(left,0,left,0);
            chip.setTextColor(ContextCompat.getColor(this,active ? R.color.white : R.color.text_body));
            if (data!=null) chip.setText(value==0 ? "Tất cả ("+data.reviewCount+")" : value+" ★ ("+data.counts[value-1]+")");
            else if (chip.length()==0) chip.setText(value==0 ? "Tất cả" : value+" ★");
        }
    }

    private void load(int next) {
        if (isFinishing() || isDestroyed()) return;
        if (pending!=null) pending.cancel();
        if (next==1) {
            page = 0;
            more = false;
            reviews.clear();
            adapter.notifyDataSetChanged();
            status("Đang tải đánh giá…");
        }
        Call<Api.ReviewPage> call = Network.get(this).api.reviews(getIntent().getLongExtra(EXTRA_PRODUCT,0),
                next,10,stars==0 ? null : stars);
        pending = call;
        Catalog.request(this,status,call,data -> {
            pending = null;
            page = data.page;
            more = data.hasMore;
            ((TextView)findViewById(R.id.tvAverage)).setText(ReviewAdapter.average(data.rating));
            ReviewAdapter.stars(findViewById(R.id.tvAverageStars),data.rating==null ? 0 : data.rating);
            ((TextView)findViewById(R.id.tvReviewTotal)).setText(data.reviewCount+" lượt đánh giá");
            chips(data);
            int start = reviews.size();
            for (Product.Review review : data.items) if (!contains(review.id)) reviews.add(review);
            adapter.notifyItemRangeInserted(start,reviews.size()-start);
            status(!reviews.isEmpty() ? "" : stars==0 ? "Chưa có đánh giá nào" : "Chưa có đánh giá "+stars+" sao");
            list.post(() -> {
                if (more && pending==null && !list.canScrollVertically(1)) load(page+1);
            });
        },() -> {
            pending = null;
            if (reviews.isEmpty()) status("Không tải được đánh giá");
        },() -> load(next));
    }

    private boolean contains(long id) {
        for (Product.Review review : reviews) if (review.id==id) return true;
        return false;
    }

    private void status(String message) {
        status.setText(message);
        status.setVisibility(message.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    }
}
