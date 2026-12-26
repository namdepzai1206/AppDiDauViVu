package com.didauvivu.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "trips")
public class TripEntity {
    @PrimaryKey
    public long id;
    public String title;
    public String destination;
    public Double latitude;
    public Double longitude;
    public String startDate;
    public String endDate;
    public String totalBudget;
    public String inviteCode;
    public Long ownerId;
    public String myRole;
}
