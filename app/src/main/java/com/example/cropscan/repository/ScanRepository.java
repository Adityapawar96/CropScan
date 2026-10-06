package com.example.cropscan.repository;

import android.content.Context;

import com.example.cropscan.database.AppDatabase;
import com.example.cropscan.database.ScanRecord;
import com.example.cropscan.firebase.FirebaseHelper;
import com.example.cropscan.utils.NetworkUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScanRepository {
    private final AppDatabase db;
    private final ExecutorService executorService;

    public interface DataCallback<T> {
        void onData(T data);
    }

    public interface EmptyCallback {
        void onComplete();
    }

    public ScanRepository(Context context) {
        this.db = AppDatabase.getInstance(context);
        this.executorService = Executors.newSingleThreadExecutor();
    }

    public void insert(ScanRecord record, DataCallback<Long> callback) {
        executorService.execute(() -> {
            long id = db.scanDao().insert(record);
            if (callback != null) callback.onData(id);
        });
    }

    public void getAll(DataCallback<List<ScanRecord>> callback) {
        executorService.execute(() -> callback.onData(db.scanDao().getAll()));
    }

    public void getRecentScans(int limit, DataCallback<List<ScanRecord>> callback) {
        executorService.execute(() -> callback.onData(db.scanDao().getRecentScans(limit)));
    }

    public void deleteById(long id, EmptyCallback callback) {
        executorService.execute(() -> {
            db.scanDao().deleteById(id);
            if (callback != null) callback.onComplete();
        });
    }

    public void deleteAll(EmptyCallback callback) {
        executorService.execute(() -> {
            db.scanDao().deleteAll();
            if (callback != null) callback.onComplete();
        });
    }

    public void getStats(DataCallback<int[]> callback) {
        executorService.execute(() -> {
            int[] stats = new int[]{
                    db.scanDao().getTotalScansCount(),
                    db.scanDao().getDiseasesFoundCount(),
                    db.scanDao().getHealthyCount()
            };
            callback.onData(stats);
        });
    }

    public void syncUnsynced(Context context) {
        if (!NetworkUtils.isOnline(context)) return;
        executorService.execute(() -> {
            List<ScanRecord> unsynced = db.scanDao().getUnsyncedScans();
            for (ScanRecord scan : unsynced) {
                FirebaseHelper.pushScanToCloud(scan, success -> {
                    if (success) {
                        executorService.execute(() -> db.scanDao().markSynced(scan.id));
                    }
                });
            }
        });
    }
}
