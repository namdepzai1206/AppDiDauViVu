package com.didauvivu.data.remote;

import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.AuthDtos;
import com.didauvivu.data.remote.dto.Phase4Dtos;
import com.didauvivu.data.remote.dto.TripDtos;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ApiService {

    @POST("api/auth/register")
    Call<AuthDtos.AuthResponse> register(@Body AuthDtos.RegisterRequest request);

    @POST("api/auth/login")
    Call<AuthDtos.AuthResponse> login(@Body AuthDtos.LoginRequest request);

    @GET("api/users/me")
    Call<AuthDtos.UserProfile> getProfile();

    @PUT("api/users/me")
    Call<AuthDtos.UserProfile> updateProfile(@Body AuthDtos.UpdateProfileRequest request);

    @POST("api/ai/generate-itinerary")
    Call<AiDtos.TripDetailResponse> generateItinerary(@Body AiDtos.GenerateItineraryRequest request);

    @POST("api/ai/chat")
    Call<AiDtos.ChatMessageResponse> chat(@Body AiDtos.ChatRequest request);

    @GET("api/ai/chat")
    Call<List<AiDtos.ChatMessageResponse>> getChatHistory(@Query("tripId") Long tripId);

    @GET("api/trips")
    Call<List<TripDtos.TripSummaryResponse>> listMyTrips();

    @GET("api/trips/{tripId}")
    Call<AiDtos.TripDetailResponse> getTripDetail(@Path("tripId") long tripId);

    @POST("api/trips/join")
    Call<AiDtos.TripDetailResponse> joinTrip(@Body TripDtos.JoinTripRequest request);

    @DELETE("api/trips/{tripId}")
    Call<Void> deleteTrip(@Path("tripId") long tripId);

    @POST("api/trips/{tripId}/itinerary")
    Call<AiDtos.ItineraryItemResponse> addItineraryItem(
            @Path("tripId") long tripId,
            @Body TripDtos.CreateItineraryItemRequest request);

    @PUT("api/trips/{tripId}/itinerary/{itemId}")
    Call<AiDtos.ItineraryItemResponse> updateItineraryItem(
            @Path("tripId") long tripId,
            @Path("itemId") long itemId,
            @Body TripDtos.CreateItineraryItemRequest request);

    @DELETE("api/trips/{tripId}/itinerary/{itemId}")
    Call<Void> deleteItineraryItem(
            @Path("tripId") long tripId,
            @Path("itemId") long itemId);

    @GET("api/weather")
    Call<Phase4Dtos.WeatherResponse> getWeather(@Query("city") String city);

    @GET("api/trips/{tripId}/expenses")
    Call<Phase4Dtos.BudgetSummaryResponse> getBudgetSummary(@Path("tripId") long tripId);

    @POST("api/trips/{tripId}/expenses")
    Call<Phase4Dtos.ExpenseResponse> addExpense(
            @Path("tripId") long tripId,
            @Body Phase4Dtos.CreateExpenseRequest request);

    @DELETE("api/trips/{tripId}/expenses/{expenseId}")
    Call<Void> deleteExpense(
            @Path("tripId") long tripId,
            @Path("expenseId") long expenseId);

    @GET("api/trips/{tripId}/checklist")
    Call<List<Phase4Dtos.ChecklistItemResponse>> getChecklist(@Path("tripId") long tripId);

    @POST("api/trips/{tripId}/checklist")
    Call<Phase4Dtos.ChecklistItemResponse> addChecklistItem(
            @Path("tripId") long tripId,
            @Body Phase4Dtos.CreateChecklistRequest request);

    @PATCH("api/trips/{tripId}/checklist/{itemId}/toggle")
    Call<Phase4Dtos.ChecklistItemResponse> toggleChecklistItem(
            @Path("tripId") long tripId,
            @Path("itemId") long itemId);

    @DELETE("api/trips/{tripId}/checklist/{itemId}")
    Call<Void> deleteChecklistItem(
            @Path("tripId") long tripId,
            @Path("itemId") long itemId);
}
