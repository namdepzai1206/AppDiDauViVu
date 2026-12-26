package com.didauvivu;

import com.didauvivu.service.GeminiClient;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-key-for-didauvivu-unit-tests-32chars"
})
class AiControllerTest {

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
                                {"email":"%s","password":"password123","fullName":"AI Tester"}
                                """, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void generateItineraryAndChat_succeedsAndPersists() throws Exception {
        String token = registerAndGetToken("ai@didauvivu.vn");

        String fakeGeminiJson = """
                {
                  "title": "Khám phá Đà Lạt 2N1Đ",
                  "destinationLat": 11.9404,
                  "destinationLon": 108.4583,
                  "items": [
                    {
                      "dayNumber": 1,
                      "timeSlot": "MORNING",
                      "placeName": "Hồ Xuân Hương",
                      "description": "Đi dạo buổi sáng",
                      "address": "Phường 1, Đà Lạt",
                      "latitude": 11.9416,
                      "longitude": 108.4422,
                      "estimatedCost": 0
                    },
                    {
                      "dayNumber": 2,
                      "timeSlot": "AFTERNOON",
                      "placeName": "Thung lũng Tình Yêu",
                      "description": "Tham quan",
                      "address": "Mai Anh Đào, Đà Lạt",
                      "latitude": 11.9776,
                      "longitude": 108.4486,
                      "estimatedCost": 250000
                    }
                  ]
                }
                """;
        when(geminiClient.generateStructuredJson(anyString(), anyString(), any()))
                .thenReturn(fakeGeminiJson);
        when(geminiClient.generateText(anyString(), anyString()))
                .thenReturn("Bạn nên mang áo ấm vì Đà Lạt buổi tối khá lạnh.");

        MvcResult tripRes = mockMvc.perform(post("/api/ai/generate-itinerary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destination": "Đà Lạt",
                                  "days": 2,
                                  "budget": 3000000,
                                  "preferences": "Thư giãn, Cà phê"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Khám phá Đà Lạt 2N1Đ"))
                .andExpect(jsonPath("$.myRole").value("OWNER"))
                .andExpect(jsonPath("$.itinerary.length()").value(2))
                .andReturn();

        long tripId = objectMapper.readTree(tripRes.getResponse().getContentAsString()).get("id").asLong();

        // Chat with trip context
        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"tripId": %d, "message": "Nên mặc gì?"}
                                """, tripId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senderRole").value("ASSISTANT"));

        mockMvc.perform(get("/api/ai/chat")
                        .header("Authorization", "Bearer " + token)
                        .param("tripId", String.valueOf(tripId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Non-member accessing trip chat must receive 403 Forbidden
        String outsiderToken = registerAndGetToken("outsider@didauvivu.vn");
        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"tripId": %d, "message": "Xem trộm"}
                                """, tripId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void generateItinerary_rejectsMalformedAiJson() throws Exception {
        String token = registerAndGetToken("badai@didauvivu.vn");
        when(geminiClient.generateStructuredJson(anyString(), anyString(), any()))
                .thenReturn("{\"title\": \"\", \"items\": []}");

        mockMvc.perform(post("/api/ai/generate-itinerary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"destination":"Đà Nẵng","days":2,"budget":2000000}
                                """))
                .andExpect(status().isInternalServerError());
    }
}
