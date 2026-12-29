package com.example.nt118r12;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import com.example.nt118r12.network.Api;
import com.example.nt118r12.network.Network;


public class LoginActivity extends ComponentActivity {

    private boolean isPasswordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        SystemBars.lightBars(this);
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0 && content.getChildAt(0) instanceof ViewGroup) {
            ViewGroup scroll = (ViewGroup) content.getChildAt(0);
            if (scroll.getChildCount() > 0) SystemBars.padAll(scroll.getChildAt(0), true);
        }

        ImageView btnBack = findViewById(R.id.btnBack);
        ImageView ivTogglePassword = findViewById(R.id.ivTogglePassword);
        EditText etPassword = findViewById(R.id.etPassword);
        TextView tvRegisterLink = findViewById(R.id.tvRegisterLink);

        btnBack.setOnClickListener(v -> finish());

        ivTogglePassword.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            if (isPasswordVisible) {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                ivTogglePassword.setImageResource(R.drawable.ic_eye_on);
            } else {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                ivTogglePassword.setImageResource(R.drawable.ic_eye_off);
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        AuthForm.bind(this, false);

        findViewById(R.id.tvForgotPassword).setOnClickListener(v -> forgotPassword());

        tvRegisterLink.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
            finish();
        });
    }

    private void forgotPassword() {
        Api api = Network.get(this).api;
        AccountDialog form = new AccountDialog(this, this, "Quên mật khẩu");
        form.field("email", "Email đã đăng ký", ((EditText) findViewById(R.id.etEmail)).getText().toString().trim());
        String[] mail = new String[1];
        form.submit("Lấy mã xác nhận", values -> {
            mail[0] = values.get("email");
            return api.forgot(values);
        }, result -> resetPassword(api, mail[0], result.message));
        form.show();
    }

    private void resetPassword(Api api, String mail, String message) {
        AccountDialog form = new AccountDialog(this, this, "Đặt mật khẩu mới");
        form.note(message);
        form.field("code", "Mã xác nhận 6 số", null);
        form.field("password", "Mật khẩu mới", null);
        form.submit("Đổi mật khẩu", values -> {
            values.put("email", mail);
            return api.reset(values);
        }, result -> android.widget.Toast.makeText(this, result.message, android.widget.Toast.LENGTH_LONG).show());
        form.show();
    }
}