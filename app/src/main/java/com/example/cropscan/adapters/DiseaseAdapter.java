package com.example.cropscan.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.cropscan.R;

import java.util.List;

public class DiseaseAdapter extends RecyclerView.Adapter<DiseaseAdapter.DiseaseViewHolder> {

    public static class DiseaseItem {
        public String name;
        public String description;
        public String treatment;
        public boolean isExpanded = false;

        public DiseaseItem(String name, String description, String treatment) {
            this.name = name;
            this.description = description;
            this.treatment = treatment;
        }
    }

    private List<DiseaseItem> diseaseList;

    public DiseaseAdapter(List<DiseaseItem> diseaseList) {
        this.diseaseList = diseaseList;
    }

    @NonNull
    @Override
    public DiseaseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_disease, parent, false);
        return new DiseaseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DiseaseViewHolder holder, int position) {
        DiseaseItem item = diseaseList.get(position);
        holder.tvDiseaseName.setText(item.name);
        holder.tvDiseaseDesc.setText(item.description);
        holder.tvDiseaseTreatment.setText(item.treatment);
        
        // Handle Expand/Collapse for Encyclopedia items on Home Screen
        holder.detailsLayout.setVisibility(item.isExpanded ? View.VISIBLE : View.GONE);
        
        holder.itemView.setOnClickListener(v -> {
            item.isExpanded = !item.isExpanded;
            notifyItemChanged(position);
        });

        int iconRes = R.drawable.ic_plant_banana;
        String nameLower = item.name.toLowerCase();
        if (nameLower.contains("brinjal")) {
            iconRes = R.drawable.ic_plant_brinjal;
        } else if (nameLower.contains("cotton")) {
            iconRes = R.drawable.ic_plant_cotton;
        } else if (nameLower.contains("maize") || nameLower.contains("corn")) {
            iconRes = R.drawable.ic_plant_maize;
        }
        holder.ivPlantIcon.setImageResource(iconRes);
    }

    @Override
    public int getItemCount() {
        return diseaseList == null ? 0 : diseaseList.size();
    }

    static class DiseaseViewHolder extends RecyclerView.ViewHolder {
        TextView tvDiseaseName, tvDiseaseDesc, tvDiseaseTreatment;
        ImageView ivPlantIcon;
        LinearLayout detailsLayout;

        public DiseaseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDiseaseName = itemView.findViewById(R.id.tvDiseaseName);
            tvDiseaseDesc = itemView.findViewById(R.id.tvDiseaseDesc);
            tvDiseaseTreatment = itemView.findViewById(R.id.tvDiseaseTreatment);
            ivPlantIcon = itemView.findViewById(R.id.ivPlantIcon);
            
            // Assume the description and treatment are wrapped in a layout for expanding
            // Since we need to modify item_disease.xml to support this properly
            detailsLayout = itemView.findViewById(R.id.detailsLayout);
        }
    }
}
