package com.example.nt118r12;

import android.app.Dialog;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import com.example.nt118r12.network.Requests;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import retrofit2.Call;

public final class AccountDialog {
    private final Dialog dialog;
    private final LifecycleOwner owner;
    private final LinearLayout panel;
    private final Map<String, EditText> inputs = new LinkedHashMap<>();
    private final int gap;

    public AccountDialog(Context context, LifecycleOwner owner, String title) {
        this.owner = owner;
        gap = Math.round(context.getResources().getDisplayMetrics().density * 12);
        dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(context);
        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(gap * 2, gap, gap * 2, gap * 2);
        scroll.addView(panel);
        dialog.setContentView(scroll);
        TextView heading = new TextView(context);
        heading.setText(title);
        heading.setTextAppearance(android.R.style.TextAppearance_Material_Title);
        add(heading);
        LifecycleEventObserver observer = (source, event) -> {
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss();
        };
        owner.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> owner.getLifecycle().removeObserver(observer));
    }

    private void add(View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = gap;
        panel.addView(view, params);
    }

    public void field(String key, String label, String initial) {
        EditText input = new EditText(panel.getContext());
        input.setHint(label);
        input.setContentDescription(label);
        input.setSingleLine();
        input.setInputType(key.toLowerCase(java.util.Locale.ROOT).contains("phone") ? InputType.TYPE_CLASS_PHONE :
                key.equals("email") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS :
                key.toLowerCase(java.util.Locale.ROOT).contains("password") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD :
                InputType.TYPE_CLASS_TEXT);
        input.setBackgroundResource(R.drawable.bg_input);
        input.setPadding(gap,gap,gap,gap);
        input.setText(initial);
        inputs.put(key, input);
        add(input);
    }

    public String value(String key) {
        return inputs.get(key).getText().toString().trim();
    }

    public void content(View view) {
        add(view);
    }

    public ViewGroup parent() {
        return panel;
    }

    public void note(String value) {
        TextView note = new TextView(panel.getContext());
        note.setText(value);
        add(note);
    }

    public void action(String label, boolean primary, Runnable task) {
        AppCompatButton button = new AppCompatButton(panel.getContext());
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setAllCaps(false);
        button.setBackgroundResource(primary ? R.drawable.bg_btn_primary : R.drawable.bg_btn_outline_primary);
        button.setTextColor(ContextCompat.getColor(panel.getContext(), primary ? R.color.white : R.color.text_primary));
        button.setText(label);
        button.setOnClickListener(v -> task.run());
        add(button);
    }

    public void actionWithIcon(String label, int iconRes, Runnable task) {
        Context ctx = panel.getContext();
        AppCompatButton button = new AppCompatButton(ctx);
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setBackgroundResource(R.drawable.bg_btn_outline_primary);
        int color = ContextCompat.getColor(ctx, R.color.text_primary);
        button.setTextColor(color);
        android.graphics.drawable.Drawable raw = ContextCompat.getDrawable(ctx, iconRes);
        if (raw != null) {
            android.graphics.drawable.Drawable icon = androidx.core.graphics.drawable.DrawableCompat.wrap(raw.mutate());
            int size = Math.round(ctx.getResources().getDisplayMetrics().density * 20);
            icon.setBounds(0, 0, size, size);
            androidx.core.graphics.drawable.DrawableCompat.setTint(icon, color);
            int align = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q
                    ? android.text.style.DynamicDrawableSpan.ALIGN_CENTER
                    : android.text.style.DynamicDrawableSpan.ALIGN_BOTTOM;
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("  " + label);
            sb.setSpan(new android.text.style.ImageSpan(icon, align), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            button.setText(sb);
        } else {
            button.setText(label);
        }
        button.setOnClickListener(v -> task.run());
        add(button);
    }

    public <T> void submit(String label, Function<Map<String,String>, Call<T>> request, Consumer<T> done) {
        action(label, true, () -> {});
        TextView button = (TextView) panel.getChildAt(panel.getChildCount() - 1);
        button.setOnClickListener(v -> {
            Map<String,String> values = new LinkedHashMap<>();
            for (Map.Entry<String,EditText> entry : inputs.entrySet())
                values.put(entry.getKey(), entry.getValue().getText().toString().trim());
            Call<T> call;
            try {
                call = request.apply(values);
            } catch (IllegalArgumentException error) {
                android.widget.Toast.makeText(panel.getContext(),error.getMessage(),android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            dialog.setCancelable(false);
            for (int i = 0; i < panel.getChildCount(); i++) {
                View child = panel.getChildAt(i);
                if (child != button) child.setEnabled(false);
            }
            Requests.send(owner, panel, button, call, result -> {
                dialog.dismiss();
                done.accept(result);
            }, button::performClick, this::unlock);
        });
    }

    private void unlock() {
        dialog.setCancelable(true);
        for (int i = 0; i < panel.getChildCount(); i++) panel.getChildAt(i).setEnabled(true);
    }

    public void modal() {
        dialog.setCancelable(false);
    }

    public void dismiss() {
        dialog.dismiss();
    }

    public void show() {
        show("Hủy");
    }

    public void show(String close) {
        action(close, false, dialog::dismiss);
        open();
    }

    public void open() {
        dialog.show();
        dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
