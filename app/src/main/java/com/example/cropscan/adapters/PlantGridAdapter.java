package com.example.cropscan.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.cropscan.R;

import java.util.List;

public class PlantGridAdapter extends RecyclerView.Adapter<PlantGridAdapter.PlantViewHolder> {

    public static class PlantModel {
        public String name;
        public int iconRes;

        public PlantModel(String name, int iconRes) {
            this.name = name;
            this.iconRes = iconRes;
        }
    }

    public interface OnPlantClickListener {
        void onPlantClick(PlantModel plant);
    }

    private List<PlantModel> plantList;
    private OnPlantClickListener listener;

    public PlantGridAdapter(List<PlantModel> plantList, OnPlantClickListener listener) {
        this.plantList = plantList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public PlantViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_plant_grid, parent, false);
        return new PlantViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PlantViewHolder holder, int position) {
        PlantModel item = plantList.get(position);
        holder.tvPlantNameGrid.setText(item.name);
        holder.ivPlantIconGrid.setImageResource(item.iconRes);
        holder.itemView.setOnClickListener(v -> listener.onPlantClick(item));
    }

    @Override
    public int getItemCount() {
        return plantList == null ? 0 : plantList.size();
    }

    static class PlantViewHolder extends RecyclerView.ViewHolder {
        ImageView ivPlantIconGrid;
        TextView tvPlantNameGrid;

        public PlantViewHolder(@NonNull View itemView) {
            super(itemView);
            ivPlantIconGrid = itemView.findViewById(R.id.ivPlantIconGrid);
            tvPlantNameGrid = itemView.findViewById(R.id.tvPlantNameGrid);
        }
    }
}