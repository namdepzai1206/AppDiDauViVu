package com.didauvivu;

import com.didauvivu.dto.weather.WeatherResponse;
import com.didauvivu.service.GeminiClient;
import com.didauvivu.service.WeatherService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-key-for-didauvivu-unit-tests-32chars"
})
class Phase4ControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GeminiClient geminiClient;

    @MockitoBean
    private WeatherService weatherService;

    private String registerAndGetToken(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"email":"%s","password":"password123","fullName":"Phase4 Tester"}
                                """, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void weatherBudgetAndChecklist_succeeds() throws Exception {
        String token = registerAndGetToken("p4@didauvivu.vn");
        String outsiderToken = registerAndGetToken("p4outsider@didauvivu.vn");

        when(weatherService.getCurrentWeatherByCity("Đà Lạt"))
                .thenReturn(new WeatherResponse("Đà Lạt", 19.5, "mây rải rác", 78, 2.3));

        mockMvc.perform(get("/api/weather")
                        .header("Authorization", "Bearer " + token)
                        .param("city", "Đà Lạt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Đà Lạt"))
                .andExpect(jsonPath("$.temperatureCelsius").value(19.5));

        when(geminiClient.generateStructuredJson(anyString(), anyString(), any()))
                .thenReturn("""
                        {
                          "title": "Đà Lạt Budget Test",
                          "destinationLat": 11.9404,
                          "destinationLon": 108.4583,
                          "items": [
                            {"dayNumber": 1, "timeSlot": "MORNING", "placeName": "Hồ Xuân Hương", "estimatedCost": 0}
                          ]
                        }
                        """);

        MvcResult created = mockMvc.perform(post("/api/ai/generate-itinerary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"destination": "Đà Lạt", "days": 1, "budget": 500000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long tripId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Outsider forbidden on budget & checklist
        mockMvc.perform(get("/api/trips/" + tripId + "/expenses")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        // Add expense exceeding budget -> overBudget = true
        MvcResult expRes = mockMvc.perform(post("/api/trips/" + tripId + "/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Khách sạn", "amount": 600000, "category": "STAY"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long expId = objectMapper.readTree(expRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/trips/" + tripId + "/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(600000))
                .andExpect(jsonPath("$.overBudget").value(true));

        mockMvc.perform(delete("/api/trips/" + tripId + "/expenses/" + expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Checklist add -> toggle -> list -> delete
        MvcResult chkRes = mockMvc.perform(post("/api/trips/" + tripId + "/checklist")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemName": "Áo khoác ấm"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.checked").value(false))
                .andReturn();
        long chkId = objectMapper.readTree(chkRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/trips/" + tripId + "/checklist/" + chkId + "/toggle")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checked").value(true));

        mockMvc.perform(get("/api/trips/" + tripId + "/checklist")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(delete("/api/trips/" + tripId + "/checklist/" + chkId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }
}
