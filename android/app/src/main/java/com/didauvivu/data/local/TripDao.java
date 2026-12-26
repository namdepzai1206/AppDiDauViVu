package com.didauvivu.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

@Dao
public interface TripDao {

    @Query("SELECT * FROM trips ORDER BY id DESC")
    LiveData<List<TripEntity>> observeAllTrips();

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    LiveData<TripEntity> observeTrip(long tripId);

    @Query("SELECT * FROM itinerary_items WHERE tripId = :tripId ORDER BY dayNumber ASC, sortOrder ASC")
    LiveData<List<ItineraryItemEntity>> observeItinerary(long tripId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTrips(List<TripEntity> trips);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTrip(TripEntity trip);

    @Query("DELETE FROM trips")
    void clearTrips();

    @Query("DELETE FROM trips WHERE id = :tripId")
    void deleteTripById(long tripId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertItineraryItems(List<ItineraryItemEntity> items);

    @Query("DELETE FROM itinerary_items WHERE tripId = :tripId")
    void deleteItineraryForTrip(long tripId);

    @Transaction
    default void replaceAllTrips(List<TripEntity> trips) {
        clearTrips();
        upsertTrips(trips);
    }

    @Transaction
    default void replaceTripAndItinerary(TripEntity trip, List<ItineraryItemEntity> items) {
        upsertTrip(trip);
        deleteItineraryForTrip(trip.id);
        upsertItineraryItems(items);
    }
}
