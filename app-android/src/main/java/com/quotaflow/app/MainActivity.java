package com.quotaflow.app;

import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.quotaflow.core.MonthSummary;
import com.quotaflow.core.QuotaCalculator;
import com.quotaflow.core.SeedData;
import java.time.LocalDate;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        MonthSummary s = QuotaCalculator.summarize(SeedData.DEFAULT_MONTHLY_INCOME_INR,
                SeedData.defaultItems(), List.of(), LocalDate.now());
        ((TextView) findViewById(R.id.daily)).setText("Daily quota: ₹" + s.dailyQuotaInr());
    }
}
