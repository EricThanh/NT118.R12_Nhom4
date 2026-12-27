package com.example.nt118r12.seller;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.example.nt118r12.AccountDialog;
import com.example.nt118r12.Catalog;
import com.example.nt118r12.R;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Call;

public class AddProductActivity extends SellerScreen {
    private EditText name, category, price, stock, descriptionInput;
    private TextView draft, publish, title, addPhotoLabel, photoHint, photoUrlBtn, clearPhotoBtn;
    private ImageView photoPreview;
    private View addPhotoBtn;
    private final Set<String> sizes = new LinkedHashSet<>();
    private final List<LinearLayout> rows = new ArrayList<>();
    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();
    private List<Api.Category> categories;
    private long id;
    private int expectedStock;
    private String image = "";
    private Uri pickedUri;
    private boolean ready, saving;
    private Bundle restored;

    private final ActivityResultLauncher<String[]> photoPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onPhotoPicked);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(R.layout.activity_add_product, 0);
        id = getIntent().getLongExtra("id", 0);
        restored = state;
        View back = findViewById(R.id.btn_back);
        title = text((View) back.getParent(), 1);
        back.setOnClickListener(v -> { if (!saving) finish(); });

        name = findViewById(R.id.et_product_name);
        category = findViewById(R.id.et_category);
        price = findViewById(R.id.et_price);
        stock = findViewById(R.id.et_stock);
        descriptionInput = findViewById(R.id.et_description);
        draft = findViewById(R.id.btn_save_draft);
        publish = findViewById(R.id.btn_publish);

        addPhotoBtn = findViewById(R.id.btn_add_photo);
        addPhotoLabel = findViewById(R.id.tv_add_photo_label);
        photoPreview = findViewById(R.id.iv_photo_preview);
        clearPhotoBtn = findViewById(R.id.btn_clear_photo);
        photoHint = findViewById(R.id.tv_photo_hint);
        photoUrlBtn = findViewById(R.id.tv_photo_url);

        category.setFocusable(false);
        category.setHint("Chọn danh mục");
        category.setOnClickListener(v -> pickCategory());

        addPhotoBtn.setOnClickListener(v -> pickPhotoFromFolder());
        photoPreview.setOnClickListener(v -> pickPhotoFromFolder());
        clearPhotoBtn.setOnClickListener(v -> {
            if (saving || !ready) return;
            pickedUri = null;
            image = "";
            renderPhotoPreview();
        });
        photoUrlBtn.setOnClickListener(v -> promptPhotoUrl());

        LinearLayout first = (LinearLayout) findViewById(R.id.size_38).getParent();
        rows.add(first);
        first.setVisibility(View.GONE);
        LinearLayout panel = (LinearLayout) first.getParent();
        for (int n = 1; n < 3; n++) {
            LinearLayout row = new LinearLayout(this);
            row.setVisibility(View.GONE);
            panel.addView(row, panel.indexOfChild(first) + n, new LinearLayout.LayoutParams(first.getLayoutParams()));
            rows.add(row);
            for (int i = 0; i < 4; i++) {
                TextView template = text(first, i);
                TextView chip = new TextView(this);
                chip.setGravity(template.getGravity());
                chip.setIncludeFontPadding(false);
                chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, template.getTextSize());
                chip.setTypeface(template.getTypeface());
                row.addView(chip, new LinearLayout.LayoutParams((LinearLayout.LayoutParams) template.getLayoutParams()));
            }
        }
        draft.setOnClickListener(v -> save(false));
        publish.setOnClickListener(v -> save(true));
        enable(false);
    }

    @Override
    protected void onDestroy() {
        imageExecutor.shutdownNow();
        super.onDestroy();
    }

    void load() {
        if (ready || saving) return;
        fetch(api.categories(), title, data -> {
            categories = data;
            if (restored != null && restored.getBoolean("ready")) {
                ArrayList<String> savedSizes = restored.getStringArrayList("sizes");
                if (savedSizes != null) sizes.addAll(savedSizes);
                expectedStock = restored.getInt("expected");
                image = restored.getString("image", "");
                String uriStr = restored.getString("pickedUri", "");
                pickedUri = uriStr.isEmpty() ? null : Uri.parse(uriStr);
                finishLoading();
            } else if (id == 0) {
                finishLoading();
            } else {
                fetch(api.sellerProduct(id), title, this::edit);
            }
        });
    }

    private void edit(Product p) {
        name.setText(p.getName());
        price.setText(String.valueOf((long) p.getPrice()));
        stock.setText(String.valueOf(p.stockQuantity));
        category.setText(p.categoryName);
        if (p.sizes != null && !p.sizes.isEmpty()) {
            sizes.addAll(Arrays.asList(p.sizes.split(",")));
        }
        image = p.imageUrl == null ? "" : p.imageUrl;
        descriptionInput.setText(p.description == null ? "" : p.description);
        expectedStock = p.stockQuantity;
        finishLoading();
    }

    private void finishLoading() {
        ready = true;
        title.setText(id == 0 ? "Thêm sản phẩm" : "Sửa sản phẩm");
        if (categories != null) {
            for (Api.Category c : categories) {
                if (c.categoryName.equals(category.getText().toString())) bindSizes(c);
            }
        }
        renderPhotoPreview();
        enable(true);
    }

    private void enable(boolean enabled) {
        for (View v : new View[]{name, category, price, stock, descriptionInput, draft, publish,
                addPhotoBtn, photoPreview, clearPhotoBtn, photoUrlBtn}) {
            v.setEnabled(enabled);
        }
        for (LinearLayout row : rows) {
            for (int i = 0; i < 4; i++) row.getChildAt(i).setEnabled(enabled);
        }
    }

    private void pickPhotoFromFolder() {
        if (saving || !ready) return;
        try {
            photoPicker.launch(new String[]{"image/*"});
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Không mở được trình chọn tệp trên thiết bị.", Toast.LENGTH_SHORT).show();
        }
    }

    private void onPhotoPicked(Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (RuntimeException ignored) {}
        pickedUri = uri;
        renderPhotoPreview();
    }

    private void promptPhotoUrl() {
        if (saving || !ready) return;
        AccountDialog form = dialog("Đường dẫn ảnh sản phẩm");
        String currentUrl = (pickedUri == null && image.startsWith("https://")) ? image : "";
        form.field("image", "Đường dẫn ảnh HTTPS", currentUrl);
        form.action("Áp dụng", true, () -> {
            String entered = form.value("image");
            if (!entered.isEmpty() && !entered.startsWith("https://")) {
                Toast.makeText(this, "Đường dẫn ảnh phải bắt đầu bằng https://", Toast.LENGTH_SHORT).show();
                return;
            }
            pickedUri = null;
            image = entered;
            renderPhotoPreview();
            form.dismiss();
        });
        form.show();
    }

    private void renderPhotoPreview() {
        boolean hasPhoto = pickedUri != null || !image.isEmpty();
        addPhotoLabel.setText(hasPhoto ? "Đổi ảnh" : "Chọn ảnh");
        clearPhotoBtn.setVisibility(hasPhoto ? View.VISIBLE : View.GONE);
        if (pickedUri != null) {
            photoHint.setText("Đã chọn ảnh từ thư mục trên máy");
            Glide.with(this).load(pickedUri).centerCrop().into(photoPreview);
        } else if (!image.isEmpty()) {
            photoHint.setText("Đã gắn ảnh sản phẩm");
            Glide.with(this).load(Catalog.resolveUrl(image)).centerCrop().into(photoPreview);
        } else {
            photoHint.setText("Chọn ảnh JPG, PNG hoặc WEBP từ thư mục trên máy");
            Glide.with(this).clear(photoPreview);
            photoPreview.setImageDrawable(null);
        }
    }

    private void pickCategory() {
        if (categories == null) return;
        PopupMenu menu = new PopupMenu(this, category);
        for (int i = 0; i < categories.size(); i++) menu.getMenu().add(0, i, 0, categories.get(i).categoryName);
        menu.setOnMenuItemClickListener(item -> {
            Api.Category c = categories.get(item.getItemId());
            category.setText(c.categoryName);
            category.setError(null);
            sizes.retainAll(c.sizes);
            if (c.sizes.size() == 1) sizes.add(c.sizes.get(0));
            bindSizes(c);
            return true;
        });
        menu.show();
    }

    private void bindSizes(Api.Category c) {
        for (int i = 0; i < 12; i++) {
            LinearLayout row = rows.get(i / 4);
            if (i % 4 == 0) row.setVisibility(i < c.sizes.size() ? View.VISIBLE : View.GONE);
            TextView chip = text(row, i % 4);
            chip.setVisibility(i < c.sizes.size() ? View.VISIBLE : View.INVISIBLE);
            if (i >= c.sizes.size()) continue;
            String value = c.sizes.get(i);
            chip.setText(value);
            style(chip, sizes.contains(value));
            chip.setOnClickListener(v -> {
                if (!sizes.add(value) && c.sizes.size() > 1) sizes.remove(value);
                style(chip, sizes.contains(value));
            });
        }
    }

    private void style(TextView chip, boolean selected) {
        chip.setSelected(selected);
        chip.setBackgroundResource(selected ? R.drawable.seller_bg_size_chip_selected : R.drawable.seller_bg_size_chip);
        chip.setTextColor(ContextCompat.getColor(this, selected ? R.color.white : R.color.seller_ink_filter));
    }

    private static final class EncodedImage {
        final byte[] bytes;
        final String mime;
        EncodedImage(byte[] bytes, String mime) {
            this.bytes = bytes;
            this.mime = mime;
        }
    }

    private EncodedImage encodePickedImage(Uri uri) throws Exception {
        Bitmap bitmap = null;
        try {
            bitmap = Glide.with(getApplicationContext())
                    .asBitmap()
                    .load(uri)
                    .override(1080, 1080)
                    .fitCenter()
                    .submit()
                    .get();
        } catch (Exception ignored) {}

        if (bitmap == null) {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in != null) bitmap = BitmapFactory.decodeStream(in);
            }
        }
        if (bitmap == null) throw new IllegalArgumentException("Không đọc được ảnh");

        boolean hasAlpha = bitmap.hasAlpha();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String mime;
        if (hasAlpha) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            mime = "image/png";
            if (out.size() > 4 * 1024 * 1024) {
                out.reset();
                bitmap.compress(Bitmap.CompressFormat.WEBP, 85, out);
                mime = "image/webp";
            }
        } else {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out);
            mime = "image/jpeg";
        }
        return new EncodedImage(out.toByteArray(), mime);
    }

    private void save(boolean active) {
        if (saving || !ready) return;
        String productName = name.getText().toString().trim();
        if (productName.isEmpty()) {
            name.setError("Nhập tên sản phẩm.");
            return;
        }
        if (sizes.isEmpty()) {
            category.setError("Chọn danh mục và ít nhất một cỡ.");
            return;
        }
        Map<String, Object> body = new HashMap<>();
        try {
            body.put("price", Long.parseLong(price.getText().toString().trim()));
            body.put("stockQuantity", Integer.parseInt(stock.getText().toString().trim()));
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Nhập giá và tồn kho bằng số nguyên hợp lệ.", Toast.LENGTH_SHORT).show();
            return;
        }
        body.put("categoryName", category.getText().toString());
        body.put("name", productName);
        body.put("isActive", active);
        body.put("sizes", new ArrayList<>(sizes));
        body.put("description", descriptionInput.getText().toString().trim());
        if (id != 0) body.put("expectedStock", expectedStock);

        saving = true;
        enable(false);

        if (pickedUri != null) {
            final Uri targetUri = pickedUri;
            title.setText("Đang tải ảnh…");
            imageExecutor.execute(() -> {
                try {
                    EncodedImage encoded = encodePickedImage(targetUri);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        RequestBody reqBody = RequestBody.create(MediaType.parse(encoded.mime), encoded.bytes);
                        Catalog.request(this, root, api.uploadProductImage(reqBody), uploaded -> {
                            image = uploaded.imageUrl == null ? "" : uploaded.imageUrl;
                            pickedUri = null;
                            submitProduct(active, body);
                        }, () -> {
                            saving = false;
                            finishLoading();
                        }, () -> save(active));
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        saving = false;
                        finishLoading();
                        Toast.makeText(this, "Không đọc được tệp ảnh đã chọn.", Toast.LENGTH_LONG).show();
                    });
                }
            });
        } else {
            submitProduct(active, body);
        }
    }

    private void submitProduct(boolean active, Map<String, Object> body) {
        body.put("imageUrl", image);
        Call<Product> call = id == 0 ? api.createProduct(body) : api.editProduct(id, body);
        title.setText("Đang lưu…");
        Catalog.request(this, root, call, p -> {
            Toast.makeText(this, active ? "Đã đăng bán" : "Đã lưu trong mục Đã ẩn", Toast.LENGTH_SHORT).show();
            finish();
        }, () -> {
            saving = false;
            finishLoading();
        }, () -> save(active));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("ready", ready);
        state.putInt("expected", expectedStock);
        state.putStringArrayList("sizes", new ArrayList<>(sizes));
        state.putString("image", image);
        state.putString("pickedUri", pickedUri == null ? "" : pickedUri.toString());
        super.onSaveInstanceState(state);
    }
}
