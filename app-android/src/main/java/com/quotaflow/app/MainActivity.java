package com.quotaflow.app;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.core.MonthSummary;
import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        TextView daily = findViewById(R.id.daily);
        BudgetRepository repo = new BudgetRepository(getApplicationContext());
        io.execute(() -> {
            repo.ensureSeeded();
            MonthSummary s = repo.loadSummary(LocalDate.now());
            runOnUiThread(() -> daily.setText("Daily quota: ₹" + s.dailyQuotaInr()));
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }
}
