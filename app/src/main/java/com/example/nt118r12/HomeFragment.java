package com.example.nt118r12;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.nt118r12.models.Product;
import com.example.nt118r12.network.Api;
import java.util.HashMap;
import java.util.Map;

public class HomeFragment extends CatalogFragment {

    public HomeFragment() { super(R.layout.fragment_home); }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        setup(view, R.id.rv_new_products, R.id.tv_new_products, R.layout.item_product_horizontal,
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        SystemBars.padTop(view.findViewById(R.id.header_container));

        EditText search = view.findViewById(R.id.et_search);
        search.setSingleLine();
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && (event == null || event.getKeyCode() != KeyEvent.KEYCODE_ENTER
                    || event.getAction() != KeyEvent.ACTION_DOWN)) return false;
            open("q", v.getText().toString().trim());
            return true;
        });
        view.findViewById(R.id.btn_see_all).setOnClickListener(v -> open("q", search.getText().toString().trim()));
        view.findViewById(R.id.iv_filter).setOnClickListener(v -> {
            Map<String,String> filters = new HashMap<>();
            filters.put("q", search.getText().toString().trim());
            FilterSortBottomSheet.show(this, filters, this::open);
        });
        ViewGroup categories = view.findViewById(R.id.ll_categories);
        String[] groups = {"nam","nữ","trẻ em"};
        for (int i = 0; i < groups.length; i++) {
            String audience = groups[i];
            categories.getChildAt(i).setOnClickListener(v -> open("audience", audience));
        }
        categories.getChildAt(3).setOnClickListener(v -> open("sale", "1"));
        View banner = view.findViewById(R.id.cv_banner);
        banner.setVisibility(View.INVISIBLE);
        view.findViewById(R.id.ll_dots).setVisibility(View.INVISIBLE);
        view.post(() -> { if (getView() == view) banner(view); });
    }

    private void banner(View view) {
        Map<String,String> params = new HashMap<>();
        params.put("sort", "best");
        params.put("limit", "3");
        Catalog.request(getViewLifecycleOwner(), view, api.products(params), result -> {
            if (result.items.isEmpty()) return;
            ViewGroup dots = view.findViewById(R.id.ll_dots);
            dots.setVisibility(View.VISIBLE);
            for (int i = 0; i < dots.getChildCount(); i++) {
                int index = i;
                dots.getChildAt(i).setVisibility(i < result.items.size() ? View.VISIBLE : View.GONE);
                dots.getChildAt(i).setOnClickListener(v -> display(view, result, index));
            }
            display(view,result,0);
        }, () -> {}, () -> { if (getView() == view) banner(view); });
    }

    private void display(View view, Api.Page data, int index) {
        Product p = data.items.get(index);
        View card = view.findViewById(R.id.cv_banner);
        card.setVisibility(View.VISIBLE);
        ((TextView)view.findViewById(R.id.tv_banner_title)).setText(p.getName());
        ((TextView)view.findViewById(R.id.tv_banner_subtitle)).setText(p.sold > 0 ? "Bán chạy" : p.categoryName);
        Catalog.photo(view.findViewById(R.id.iv_banner), p);
        card.setOnClickListener(v -> Catalog.open(requireContext(), p));
        view.findViewById(R.id.btn_buy_now).setOnClickListener(v -> card.performClick());
        ViewGroup dots = view.findViewById(R.id.ll_dots);
        for (int i = 0; i < dots.getChildCount(); i++) {
            dots.getChildAt(i).setBackgroundResource(i == index ? R.drawable.bg_dot_active : R.drawable.bg_dot_inactive);
        }
    }

    private void open(String key, String value) {
        Map<String,String> filters = new HashMap<>();
        filters.put(key, value);
        open(filters);
    }

    private void open(Map<String,String> filters) {
        if (!isAdded() || getParentFragmentManager().isStateSaved()) return;
        ProductListFragment target = new ProductListFragment();
        Bundle args = new Bundle();
        filters.forEach(args::putString);
        target.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(R.id.fragment_container, target)
                .addToBackStack(null).commit();
    }

    @Override
    void loaded(int count) {
        showStatus(count == 0 ? "Chưa có sản phẩm" : "Sản phẩm mới");
    }
}
