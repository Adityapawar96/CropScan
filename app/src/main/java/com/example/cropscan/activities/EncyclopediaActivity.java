package com.example.cropscan.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.cropscan.R;
import com.example.cropscan.adapters.DiseaseAdapter;

import java.util.ArrayList;
import java.util.List;

public class EncyclopediaActivity extends AppCompatActivity {

    private RecyclerView rvEncyclopedia;
    private android.widget.TextView tvTitle;

    @Override
    protected void onCreate(Bundle savedBundleState) {
        super.onCreate(savedBundleState);
        setContentView(R.layout.activity_encyclopedia);

        rvEncyclopedia = findViewById(R.id.rvEncyclopedia);
        tvTitle = findViewById(R.id.tvEncyclopediaTitle);

        setupRecyclerView();
    }

    private void setupRecyclerView() {
        rvEncyclopedia.setLayoutManager(new LinearLayoutManager(this));
        
        String filterPlant = getIntent().getStringExtra("PLANT_NAME");
        if (filterPlant != null && tvTitle != null) {
            tvTitle.setText(filterPlant + " Information");
        }
        
        List<DiseaseAdapter.DiseaseItem> allItems = new ArrayList<>();
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Banana Healthy",
                "A healthy banana plant with large, vibrant green leaves.",
                "Maintain proper watering, adequate sunlight, and routine fertilization."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Banana Sigatoka",
                "Fungal disease causing yellow or brown spots and streaks on banana leaves.",
                "Apply appropriate fungicides, remove and destroy infected leaves, and improve field drainage."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Brinjal Healthy",
                "A healthy eggplant (brinjal) with vibrant, unblemished leaves.",
                "Ensure adequate fertilization, consistent watering, and regular pest monitoring."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Brinjal Leaf Spot",
                "Circular or irregular brown spots on eggplant leaves, often leading to defoliation.",
                "Use copper-based fungicides, avoid overhead watering, and remove diseased plant debris."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Cotton Bacterial Blight",
                "Water-soaked angular spots on cotton leaves that turn dark brown or black.",
                "Plant resistant varieties, use certified disease-free seeds, and practice crop rotation."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Cotton Healthy",
                "A healthy cotton plant showing vigorous growth.",
                "Maintain standard pest control practices and balanced soil nutrition."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Maize Common Rust",
                "Reddish-brown, elongated pustules appearing on both upper and lower corn leaf surfaces.",
                "Plant rust-resistant hybrids and apply foliar fungicides early in the season if infection is severe."
        ));
        allItems.add(new DiseaseAdapter.DiseaseItem(
                "Maize Healthy",
                "Healthy corn stalks and leaves with deep green coloration.",
                "Maintain optimal soil moisture and ensure adequate nitrogen levels for continued growth."
        ));
        
        List<DiseaseAdapter.DiseaseItem> filteredItems = new ArrayList<>();
        for (DiseaseAdapter.DiseaseItem item : allItems) {
            if (filterPlant == null || item.name.toLowerCase().contains(filterPlant.toLowerCase())) {
                filteredItems.add(item);
            }
        }
        
        DiseaseAdapter adapter = new DiseaseAdapter(filteredItems);
        rvEncyclopedia.setAdapter(adapter);
    }
}
