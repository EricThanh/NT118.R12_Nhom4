package com.example.nt118r12;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.example.nt118r12.models.CartItem;
import com.example.nt118r12.network.Network;
import com.example.nt118r12.network.Requests;
import java.util.HashMap;
import java.util.Map;

public class WriteReviewActivity extends AppCompatActivity {
    private static final String[] LABELS = {"Rất tệ","Tệ","Bình thường","Tốt","Tuyệt vời"};
    private int rating;
    private boolean sending;
    private ViewGroup stars;
    private TextView label, send;
    private EditText content;

    static Intent intent(Context context, CartItem item) {
        return new Intent(context,WriteReviewActivity.class).putExtra("id",item.id).putExtra("name",item.name)
                .putExtra("size",item.size).putExtra("image",item.imageUrl).putExtra("category",item.categoryName)
                .putExtra("rating",item.reviewRating==null ? 0 : item.reviewRating).putExtra("text",item.reviewText);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_write_review);
        SystemBars.lightBars(this);
        SystemBars.padAll(findViewById(R.id.root),true);
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        Intent data = getIntent();
        CartItem item = new CartItem();
        item.name = data.getStringExtra("name");
        item.size = data.getStringExtra("size");
        item.imageUrl = data.getStringExtra("image");
        item.categoryName = data.getStringExtra("category");
        Catalog.photo(findViewById(R.id.ivReviewProduct),item.product());
        ((TextView)findViewById(R.id.tvReviewProduct)).setText(item.name);
        ((TextView)findViewById(R.id.tvReviewSize)).setText("Phân loại: Cỡ "+item.size);
        int previous = data.getIntExtra("rating",0);
        if (previous>0) ((TextView)findViewById(R.id.tvHeaderTitle)).setText("Sửa đánh giá");
        label = findViewById(R.id.tvRatingLabel);
        send = findViewById(R.id.btnSendReview);
        stars = findViewById(R.id.starRow);
        for (int i=0;i<stars.getChildCount();i++) {
            int value = i+1;
            stars.getChildAt(i).setContentDescription(value+" sao, "+LABELS[i]);
            stars.getChildAt(i).setOnClickListener(v -> {
                if (!sending) choose(value);
            });
        }
        TextView count = findViewById(R.id.tvReviewCount);
        content = findViewById(R.id.etReview);
        content.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int before,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int after) {}
            public void afterTextChanged(Editable s) {count.setText(s.length()+"/500");}
        });
        if (state==null) content.setText(data.getStringExtra("text"));
        choose(state==null ? previous : state.getInt("rating"));
        send.setOnClickListener(v -> submit());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt("rating",rating);
        super.onSaveInstanceState(state);
    }

    private void choose(int value) {
        rating = value;
        for (int i=0;i<stars.getChildCount();i++) {
            ((ImageView)stars.getChildAt(i)).setImageTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this,i<value ? R.color.star : R.color.border)));
            stars.getChildAt(i).setSelected(i==value-1);
        }
        label.setText(value==0 ? "Chạm để chọn số sao" : LABELS[value-1]);
        send.setEnabled(value>0);
    }

    private void lock(boolean value) {
        sending = value;
        content.setEnabled(!value);
    }

    private void submit() {
        if (rating==0 || sending) return;
        Map<String,Object> body = new HashMap<>();
        body.put("reviewRating",rating);
        body.put("reviewText",content.getText().toString().trim());
        lock(true);
        Requests.send(this,send,send,Network.get(this).api.review(getIntent().getLongExtra("id",0),body),result -> {
            Toast.makeText(this,"Cảm ơn bạn đã đánh giá",Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        },send::performClick,() -> lock(false));
    }
}
