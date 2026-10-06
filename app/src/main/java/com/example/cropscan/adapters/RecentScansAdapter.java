package com.example.cropscan.adapters;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.database.ScanRecord;

import java.util.ArrayList;
import java.util.List;

public class RecentScansAdapter extends RecyclerView.Adapter<RecentScansAdapter.ScanVH> {

    private final Context context;
    private final List<ScanRecord> records = new ArrayList<>();

    public RecentScansAdapter(Context context) {
        this.context = context;
    }

    public void submit(List<ScanRecord> data) {
        records.clear();
        if (data != null) records.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ScanVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recent_scan, parent, false);
        return new ScanVH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ScanVH holder, int position) {
        ScanRecord item = records.get(position);
        holder.tvDisease.setText(item.diseaseName);
        holder.tvDate.setText(item.date);
        Glide.with(context).load(Uri.parse(item.imagePath)).placeholder(R.drawable.ic_leaf_magnifier).into(holder.ivThumb);
        
        holder.itemView.setOnClickListener(v -> {
            android.content.Intent intent = new android.content.Intent(context, com.example.cropscan.activities.ResultActivity.class);
            intent.putExtra("image_uri", item.imagePath);
            intent.putExtra("from_history", true);
            context.startActivity(intent);
        });
    }


    @Override
    public int getItemCount() {
        return records.size();
    }

    static class ScanVH extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvDisease;
        TextView tvDate;

        public ScanVH(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivThumb);
            tvDisease = itemView.findViewById(R.id.tvDisease);
            tvDate = itemView.findViewById(R.id.tvDate);
        }
    }
}
