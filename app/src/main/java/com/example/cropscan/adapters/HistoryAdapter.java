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

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryVH> {

    private final Context context;
    private final List<ScanRecord> items = new ArrayList<>();

    public HistoryAdapter(Context context) {
        this.context = context;
    }

    public void submit(List<ScanRecord> records) {
        items.clear();
        if (records != null) items.addAll(records);
        notifyDataSetChanged();
    }

    public ScanRecord getItem(int position) {
        return items.get(position);
    }

    @NonNull
    @Override
    public HistoryVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new HistoryVH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_scan, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryVH holder, int position) {
        ScanRecord item = items.get(position);
        holder.tvCrop.setText(item.cropType);
        holder.tvDisease.setText(item.diseaseName + " • " + Math.round(item.confidence) + "%");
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
        return items.size();
    }

    static class HistoryVH extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvCrop;
        TextView tvDisease;
        TextView tvDate;

        public HistoryVH(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivThumb);
            tvCrop = itemView.findViewById(R.id.tvCrop);
            tvDisease = itemView.findViewById(R.id.tvDisease);
            tvDate = itemView.findViewById(R.id.tvDate);
        }
    }
}
