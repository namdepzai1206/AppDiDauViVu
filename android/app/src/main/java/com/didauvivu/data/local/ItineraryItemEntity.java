package com.didauvivu.data.local;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "itinerary_items",
        indices = {@Index(value = {"tripId", "dayNumber", "sortOrder"})}
)
public class ItineraryItemEntity {
    @PrimaryKey
    public long id;
    public long tripId;
    public int dayNumber;
    public String timeSlot;
    public String placeName;
    public String description;
    public String address;
    public Double latitude;
    public Double longitude;
    public String estimatedCost;
    public int sortOrder;
    public String updatedAt;
}
