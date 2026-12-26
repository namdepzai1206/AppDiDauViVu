package com.didauvivu;

import com.didauvivu.service.GeminiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-key-for-didauvivu-unit-tests-32chars"
})
class TripControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GeminiClient geminiClient;

    private String registerAndGetToken(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"email":"%s","password":"password123","fullName":"Trip Tester"}
                                """, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void tripJoinItineraryCrudAndOwnership_succeeds() throws Exception {
        String ownerToken = registerAndGetToken("owner@didauvivu.vn");
        String memberToken = registerAndGetToken("member@didauvivu.vn");
        String outsiderToken = registerAndGetToken("outsider2@didauvivu.vn");

        when(geminiClient.generateStructuredJson(anyString(), anyString(), any()))
                .thenReturn("""
                        {
                          "title": "Nha Trang 2N1Đ",
                          "destinationLat": 12.2388,
                          "destinationLon": 109.1967,
                          "items": [
                            {"dayNumber": 1, "timeSlot": "MORNING", "placeName": "Tháp Bà Ponagar", "estimatedCost": 30000}
                          ]
                        }
                        """);

        MvcResult created = mockMvc.perform(post("/api/ai/generate-itinerary")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"destination": "Nha Trang", "days": 2, "budget": 4000000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode tripJson = objectMapper.readTree(created.getResponse().getContentAsString());
        long tripId = tripJson.get("id").asLong();
        String inviteCode = tripJson.get("inviteCode").asText();

        // Outsider cannot view trip detail (403)
        mockMvc.perform(get("/api/trips/" + tripId)
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        // Member joins using inviteCode
        mockMvc.perform(post("/api/trips/join")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"inviteCode\": \"%s\"}", inviteCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("MEMBER"));

        // Member lists trips and sees joined trip
        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Member adds itinerary item (201)
        MvcResult itemRes = mockMvc.perform(post("/api/trips/" + tripId + "/itinerary")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dayNumber": 1, "timeSlot": "AFTERNOON", "placeName": "VinWonders", "estimatedCost": 800000}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.placeName").value("VinWonders"))
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asLong();

        // Member updates itinerary item (200)
        mockMvc.perform(put("/api/trips/" + tripId + "/itinerary/" + itemId)
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dayNumber": 2, "timeSlot": "MORNING", "placeName": "Hòn Mun", "estimatedCost": 500000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placeName").value("Hòn Mun"));

        // Member cannot delete trip (403)
        mockMvc.perform(delete("/api/trips/" + tripId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());

        // Member deletes itinerary item (204)
        mockMvc.perform(delete("/api/trips/" + tripId + "/itinerary/" + itemId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isNoContent());

        // Owner deletes trip (204)
        mockMvc.perform(delete("/api/trips/" + tripId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNoContent());
    }
}
