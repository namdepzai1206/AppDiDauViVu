package com.didauvivu.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.didauvivu.data.local.AppDatabase;
import com.didauvivu.data.local.ItineraryItemEntity;
import com.didauvivu.data.local.TripDao;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.ApiService;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.TripDtos;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Single Source of Truth Repository backed by Room Database.
 */
public class TripRepository {

    public interface ActionCallback {
        void onSuccess();
        void onUnauthorized();
        void onError(String message);
    }

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor();

    private final TripDao tripDao;
    private final ApiService apiService;

    public TripRepository(Context context) {
        this.tripDao = AppDatabase.getInstance(context).tripDao();
        this.apiService = RetrofitClient.getApiService(context);
    }

    public LiveData<List<TripEntity>> observeAllTrips() {
        return tripDao.observeAllTrips();
    }

    public LiveData<TripEntity> observeTrip(long tripId) {
        return tripDao.observeTrip(tripId);
    }

    public LiveData<List<ItineraryItemEntity>> observeItinerary(long tripId) {
        return tripDao.observeItinerary(tripId);
    }

    public void refreshTrips(ActionCallback callback) {
        apiService.listMyTrips().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<TripDtos.TripSummaryResponse>> call, Response<List<TripDtos.TripSummaryResponse>> response) {
                if (response.code() == 401) {
                    if (callback != null) callback.onUnauthorized();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    List<TripEntity> entities = new ArrayList<>();
                    for (TripDtos.TripSummaryResponse dto : response.body()) {
                        TripEntity e = new TripEntity();
                        e.id = dto.id;
                        e.title = dto.title;
                        e.destination = dto.destination;
                        e.latitude = dto.latitude;
                        e.longitude = dto.longitude;
                        e.startDate = dto.startDate;
                        e.endDate = dto.endDate;
                        e.totalBudget = dto.totalBudget != null ? dto.totalBudget.toPlainString() : "0";
                        e.inviteCode = dto.inviteCode;
                        e.ownerId = dto.ownerId;
                        entities.add(e);
                    }
                    IO_EXECUTOR.execute(() -> {
                        tripDao.replaceAllTrips(entities);
                        if (callback != null) callback.onSuccess();
                    });
                } else if (callback != null) {
                    callback.onError("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<TripDtos.TripSummaryResponse>> call, Throwable t) {
                if (callback != null) callback.onError(t.getMessage());
            }
        });
    }

    public void refreshTripDetail(long tripId, ActionCallback callback) {
        apiService.getTripDetail(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<AiDtos.TripDetailResponse> call, Response<AiDtos.TripDetailResponse> response) {
                if (response.code() == 401) {
                    if (callback != null) callback.onUnauthorized();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    saveTripDetailToRoom(response.body(), callback);
                } else if (callback != null) {
                    callback.onError("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<AiDtos.TripDetailResponse> call, Throwable t) {
                if (callback != null) callback.onError(t.getMessage());
            }
        });
    }

    public void saveTripDetailToRoom(AiDtos.TripDetailResponse dto, ActionCallback callback) {
        TripEntity trip = new TripEntity();
        trip.id = dto.id;
        trip.title = dto.title;
        trip.destination = dto.destination;
        trip.latitude = dto.latitude;
        trip.longitude = dto.longitude;
        trip.startDate = dto.startDate;
        trip.endDate = dto.endDate;
        trip.totalBudget = dto.totalBudget != null ? dto.totalBudget.toPlainString() : "0";
        trip.inviteCode = dto.inviteCode;
        trip.ownerId = dto.ownerId;
        trip.myRole = dto.myRole;

        List<ItineraryItemEntity> items = new ArrayList<>();
        if (dto.itinerary != null) {
            for (AiDtos.ItineraryItemResponse itemDto : dto.itinerary) {
                ItineraryItemEntity item = new ItineraryItemEntity();
                item.id = itemDto.id;
                item.tripId = itemDto.tripId;
                item.dayNumber = itemDto.dayNumber != null ? itemDto.dayNumber : 1;
                item.timeSlot = itemDto.timeSlot;
                item.placeName = itemDto.placeName;
                item.description = itemDto.description;
                item.address = itemDto.address;
                item.latitude = itemDto.latitude;
                item.longitude = itemDto.longitude;
                item.estimatedCost = itemDto.estimatedCost != null ? itemDto.estimatedCost.toPlainString() : "0";
                item.sortOrder = itemDto.sortOrder != null ? itemDto.sortOrder : 0;
                item.updatedAt = itemDto.updatedAt;
                items.add(item);
            }
        }
        IO_EXECUTOR.execute(() -> {
            tripDao.replaceTripAndItinerary(trip, items);
            if (callback != null) callback.onSuccess();
        });
    }
}
