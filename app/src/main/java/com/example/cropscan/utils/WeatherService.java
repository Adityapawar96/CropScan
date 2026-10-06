package com.example.cropscan.utils;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WeatherService {

    public interface WeatherCallback {
        void onSuccess(String location, String currentTemp, List<ForecastDay> forecast);
        void onError(String error);
    }

    public static class ForecastDay {
        public String date;
        public String maxTemp;
        public String minTemp;
        public int weatherCode;
    }

    public static String cachedAreaName = null;
    public static String cachedCurrentTemp = null;
    public static java.util.List<ForecastDay> cachedForecast = null;

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler handler = new Handler(Looper.getMainLooper());

    public static void fetchWeather(android.content.Context context, double lat, double lon, WeatherCallback callback) {
        executor.execute(() -> {
            try {
                String areaName = "Your Location";
                try {
                    android.location.Geocoder geocoder = new android.location.Geocoder(context, java.util.Locale.getDefault());
                    java.util.List<android.location.Address> addresses = geocoder.getFromLocation(lat, lon, 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        android.location.Address address = addresses.get(0);
                        if (address.getLocality() != null) areaName = address.getLocality();
                        else if (address.getSubAdminArea() != null) areaName = address.getSubAdminArea();
                        else if (address.getAdminArea() != null) areaName = address.getAdminArea();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Get Weather via Open-Meteo using actual GPS location
                String weatherUrlStr = String.format(java.util.Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%f&longitude=%f&current_weather=true&daily=temperature_2m_max,temperature_2m_min,weathercode&timezone=auto", lat, lon);
                URL weatherUrl = new URL(weatherUrlStr);
                HttpURLConnection weatherConn = (HttpURLConnection) weatherUrl.openConnection();
                weatherConn.setRequestMethod("GET");
                BufferedReader weatherReader = new BufferedReader(new InputStreamReader(weatherConn.getInputStream()));
                StringBuilder weatherResponse = new StringBuilder();
                String line;
                while ((line = weatherReader.readLine()) != null) weatherResponse.append(line);
                weatherReader.close();

                JSONObject weatherJson = new JSONObject(weatherResponse.toString());
                
                JSONObject current = weatherJson.getJSONObject("current_weather");
                String currentTemp = current.getDouble("temperature") + "°C";

                JSONObject daily = weatherJson.getJSONObject("daily");
                JSONArray times = daily.getJSONArray("time");
                JSONArray maxTemps = daily.getJSONArray("temperature_2m_max");
                JSONArray minTemps = daily.getJSONArray("temperature_2m_min");
                JSONArray weatherCodes = daily.getJSONArray("weathercode");

                List<ForecastDay> forecast = new ArrayList<>();
                for (int i = 0; i < Math.min(7, times.length()); i++) {
                    ForecastDay day = new ForecastDay();
                    day.date = times.getString(i).substring(5); // MM-DD
                    day.maxTemp = Math.round(maxTemps.getDouble(i)) + "°";
                    day.minTemp = Math.round(minTemps.getDouble(i)) + "°";
                    day.weatherCode = weatherCodes.getInt(i);
                    forecast.add(day);
                }

                final String finalAreaName = areaName;
                
                cachedAreaName = finalAreaName;
                cachedCurrentTemp = currentTemp;
                cachedForecast = forecast;
                
                handler.post(() -> callback.onSuccess(finalAreaName, currentTemp, forecast));

            } catch (Exception e) {
                e.printStackTrace();
                handler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }
}
