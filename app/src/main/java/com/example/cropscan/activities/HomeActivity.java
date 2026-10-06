package com.example.cropscan.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.cropscan.R;
import com.example.cropscan.adapters.DiseaseAdapter;
import com.example.cropscan.repository.ScanRepository;
import com.example.cropscan.utils.BottomNavHelper;
import com.example.cropscan.utils.NetworkUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

public class HomeActivity extends AppCompatActivity {

    private ScanRepository repository;
    private TextView tvCurrentTemp;
    private TextView tvLocation;
    private android.widget.LinearLayout llForecast;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        TextView tvGreeting = findViewById(R.id.tvGreeting);
        TextView tvOfflineBanner = findViewById(R.id.tvOfflineBanner);
        TextView tvTotalScans = findViewById(R.id.tvTotalScans);
        TextView tvDiseasesFound = findViewById(R.id.tvDiseasesFound);
        TextView tvHealthy = findViewById(R.id.tvHealthyCount);
        RecyclerView rvPlants = findViewById(R.id.rvPlants);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String name = user != null && user.getDisplayName() != null ? user.getDisplayName() : getString(R.string.default_farmer_name);
        tvGreeting.setText(getString(R.string.hello_user, name));

        tvOfflineBanner.setVisibility(NetworkUtils.isOnline(this) ? View.GONE : View.VISIBLE);

        repository = new ScanRepository(this);

        // Setup Plant Library (Encyclopedia) on Home Screen
        setupPlantLibrary(rvPlants);

        repository.getStats(stats -> runOnUiThread(() -> {
            tvTotalScans.setText(String.valueOf(stats[0]));
            tvDiseasesFound.setText(String.valueOf(stats[1]));
            tvHealthy.setText(String.valueOf(stats[2]));
        }));

        repository.syncUnsynced(this);

        tvCurrentTemp = findViewById(R.id.tvCurrentTemp);
        tvLocation = findViewById(R.id.tvLocation);
        llForecast = findViewById(R.id.llForecast);

        if (com.example.cropscan.utils.WeatherService.cachedForecast != null) {
            renderWeatherData(com.example.cropscan.utils.WeatherService.cachedAreaName, com.example.cropscan.utils.WeatherService.cachedCurrentTemp, com.example.cropscan.utils.WeatherService.cachedForecast);
        } else {
            locationPermissionLauncher.launch(new String[]{
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }

        BottomNavHelper.setup(this, bottomNav, R.id.nav_home);
    }

    private void setupPlantLibrary(RecyclerView rv) {
        rv.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
        
        List<com.example.cropscan.adapters.PlantGridAdapter.PlantModel> plants = new ArrayList<>();
        plants.add(new com.example.cropscan.adapters.PlantGridAdapter.PlantModel("Banana", R.drawable.ic_plant_banana));
        plants.add(new com.example.cropscan.adapters.PlantGridAdapter.PlantModel("Brinjal", R.drawable.ic_plant_brinjal));
        plants.add(new com.example.cropscan.adapters.PlantGridAdapter.PlantModel("Cotton", R.drawable.ic_plant_cotton));
        plants.add(new com.example.cropscan.adapters.PlantGridAdapter.PlantModel("Maize", R.drawable.ic_plant_maize));
        
        com.example.cropscan.adapters.PlantGridAdapter adapter = new com.example.cropscan.adapters.PlantGridAdapter(plants, plant -> {
            android.content.Intent intent = new android.content.Intent(HomeActivity.this, EncyclopediaActivity.class);
            intent.putExtra("PLANT_NAME", plant.name);
            startActivity(intent);
        });
        rv.setAdapter(adapter);
    }

    private final androidx.activity.result.ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineLocationGranted = result.getOrDefault(android.Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseLocationGranted = result.getOrDefault(android.Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (fineLocationGranted != null && fineLocationGranted || coarseLocationGranted != null && coarseLocationGranted) {
                    fetchLocationAndWeather();
                } else {
                    tvLocation.setText("Location permission denied");
                }
            });

    private void fetchLocationAndWeather() {
        if (androidx.core.app.ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED && androidx.core.app.ActivityCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        tvLocation.setText("Getting location...");
        com.google.android.gms.location.FusedLocationProviderClient fusedLocationClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this);
        fusedLocationClient.getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        tvLocation.setText("Fetching weather...");
                        com.example.cropscan.utils.WeatherService.fetchWeather(HomeActivity.this, location.getLatitude(), location.getLongitude(), new com.example.cropscan.utils.WeatherService.WeatherCallback() {
                            @Override
                            public void onSuccess(String loc, String currentTemp, java.util.List<com.example.cropscan.utils.WeatherService.ForecastDay> forecast) {
                                renderWeatherData(loc, currentTemp, forecast);
                            }
                            @Override
                            public void onError(String error) {
                                tvLocation.setText("Weather unavailable");
                            }
                        });
                    } else {
                        tvLocation.setText("Location unavailable");
                    }
                })
                .addOnFailureListener(e -> tvLocation.setText("Location failed: " + e.getMessage()));
    }

    private void renderWeatherData(String loc, String currentTemp, java.util.List<com.example.cropscan.utils.WeatherService.ForecastDay> forecast) {
        tvCurrentTemp.setText(currentTemp);
        tvLocation.setText(loc);
        llForecast.removeAllViews();
        for (com.example.cropscan.utils.WeatherService.ForecastDay day : forecast) {
            View item = getLayoutInflater().inflate(R.layout.item_forecast, llForecast, false);
            ((TextView) item.findViewById(R.id.tvDate)).setText(day.date);
            ((TextView) item.findViewById(R.id.tvTemp)).setText(day.maxTemp + " / " + day.minTemp);
            
            android.widget.ImageView ivIcon = item.findViewById(R.id.ivWeatherIcon);
            int iconRes = R.drawable.ic_weather_sunny;
            if (day.weatherCode == 0) iconRes = R.drawable.ic_weather_sunny;
            else if (day.weatherCode >= 1 && day.weatherCode <= 48) iconRes = R.drawable.ic_weather_cloudy;
            else if (day.weatherCode >= 51 && day.weatherCode <= 67 || day.weatherCode >= 80 && day.weatherCode <= 82) iconRes = R.drawable.ic_weather_rainy;
            else if (day.weatherCode >= 71 && day.weatherCode <= 77 || day.weatherCode >= 85 && day.weatherCode <= 86) iconRes = R.drawable.ic_weather_snowy;
            else if (day.weatherCode >= 95 && day.weatherCode <= 99) iconRes = R.drawable.ic_weather_stormy;
            
            ivIcon.setImageResource(iconRes);
            
            llForecast.addView(item);
        }
    }
}
