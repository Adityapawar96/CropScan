package com.example.cropscan.activities;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.cropscan.R;
import com.example.cropscan.adapters.HistoryAdapter;
import com.example.cropscan.database.ScanRecord;
import com.example.cropscan.repository.ScanRepository;
import com.example.cropscan.utils.BottomNavHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    private ScanRepository repository;
    private HistoryAdapter adapter;
    private List<ScanRecord> currentData = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        RecyclerView rvHistory = findViewById(R.id.rvHistory);
        View emptyState = findViewById(R.id.emptyState);
        View btnClearHistory = findViewById(R.id.btnClearHistory);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        repository = new ScanRepository(this);
        adapter = new HistoryAdapter(this);

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        rvHistory.setAdapter(adapter);

        ItemTouchHelper helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                ScanRecord removed = adapter.getItem(position);
                repository.deleteById(removed.id, () -> runOnUiThread(() -> {
                    Snackbar.make(findViewById(android.R.id.content), R.string.deleted, Snackbar.LENGTH_LONG)
                            .setAction(R.string.undo, v -> repository.insert(removed, null))
                            .show();
                    loadHistory(emptyState);
                }));
            }
        });
        helper.attachToRecyclerView(rvHistory);

        btnClearHistory.setOnClickListener(v -> repository.deleteAll(() -> runOnUiThread(() -> {
            Snackbar.make(findViewById(android.R.id.content), R.string.history_cleared, Snackbar.LENGTH_LONG).show();
            loadHistory(emptyState);
        })));

        loadHistory(emptyState);
        BottomNavHelper.setup(this, bottomNav, R.id.nav_history);
    }

    private void loadHistory(View emptyState) {
        repository.getAll(records -> runOnUiThread(() -> {
            currentData = records;
            adapter.submit(records);
            emptyState.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
        }));
    }
}
