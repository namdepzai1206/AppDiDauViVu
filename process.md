# Đi Đâu Vi Vu — Tiến độ & Nhật ký Kỹ thuật (`process.md`)

File này dùng để theo dõi tiến độ từng Phase, ghi nhận các thay đổi, quyết định kỹ thuật và cách chạy dự án khi chuyển sang khung chat mới.

---

## 1. Trạng thái Tổng quan

| Phase | Nội dung | Trạng thái | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Setup & Rules** | Tạo `AGENTS.md` (skill routing) & `implementation_plan.md` | ✅ Done | Đã chốt qua 2 vòng `mattpocock/grilling` |
| **Phase 0** | Hạ tầng DB (`pitchbooking-postgres:5433`), Backend Spring Boot skeleton, Flyway `V1`, Android skeleton | ✅ Done | Flyway `V1` đã migrate 7 bảng + `CHECK` constraints; `/api/health` trả `UP` |
| **Phase 1** | Auth & Profile (JWT, Register/Login, Preferences) | ✅ Done | Backend (`/api/auth/**`, `/api/users/me`) + Android (`LoginActivity`, `RegisterActivity`, `MainActivity` Profile & Logout); `AuthControllerTest` pass |
| **Phase 2** | AI Trip Planner & Chatbot Proxy (`gemini-4-hydrogen`) | ✅ Done | Backend (`/api/ai/generate-itinerary`, `/api/ai/chat`) + Android (`AiPlannerActivity`, `AiChatActivity`, `AiDtos`); `AiControllerTest` & `assembleDebug` pass |
| **Phase 3** | Itinerary, Real-time Collab (STOMP + `ChannelInterceptor`) & Offline Room (Read-only UX) | ✅ Done | Backend (`TripController`, `TripControllerTest`), Room DB (`AppDatabase`, `TripDao`, `TripRepository`), `TripListActivity` & `TripDetailActivity` (STOMP + Offline UX); `mvn test` 4/4 pass, `gemini-3.5-flash-lite` 4.27s + kiểm thử UI thật trên emulator pass |
| **Phase 4** | Google Maps, OpenWeatherMap Cache (`@Cacheable` 30m), Budget & Checklist | ✅ Done | Backend (`WeatherController`, `BudgetController`, `ChecklistController`, `Phase4ControllerTest`) + Android (`TripMapActivity`, `BudgetChecklistActivity`, `Phase4Dtos`); `mvn test` 5/5 pass, `assembleDebug` & emulator UI pass |

---

## 2. Quyết định Kỹ thuật Đã Chốt

- **Gemini Model:** `gemini-4-hydrogen` (đã xác minh từ tài liệu Gemini API chính thức, GA 11/2026). Gọi qua Spring Boot `RestClient` + `GEMINI_API_KEY` từ env.
- **Docker PostgreSQL:** Tận dụng container `pitchbooking-postgres` (`postgis/postgis:16-3.4`, port `5433:5432`, tránh xung đột port `5432` của Postgres local trên Windows) và đã tạo database `didauvivu` bên trong, **không tạo container mới**.
- **STOMP Android:** Dùng **OkHttp WebSocket thuần + STOMP frame helper** tự viết gọn nhẹ (tránh xung đột RxJava/OkHttp của `StompProtocolAndroid` cũ), truyền `Authorization: Bearer <token>` trong frame `CONNECT`.
- **WebSocket Security:** Spring Boot dùng `ChannelInterceptor` trên `clientInboundChannel` để xác thực JWT khi `CONNECT` và kiểm tra quyền thành viên `trip_members` khi `SUBSCRIBE` vào `/topic/trips/{tripId}`.
- **Offline Mode (Room DB):** Single Source of Truth (read-only khi mất mạng). Khi `NetworkUtils` báo offline -> **disable** các nút Thêm/Sửa/Xóa và hiển thị banner `"Đang ở chế độ ngoại tuyến (chỉ xem)"`.
- **DB Integrity:** `V1__init_schema.sql` có đầy đủ `CHECK` constraints (`total_budget >= 0`, `amount >= 0`, `end_date >= start_date`, `char_length(invite_code) BETWEEN 6 AND 8`).

---

## 3. Nhật ký Cập nhật & Thay đổi (Changelog)

- **2026-12-17:**
  - Tạo [AGENTS.md](AGENTS.md) định tuyến toàn bộ skills (`auto-skill`, `mattpocock`, `ponytail`, `springboot-patterns`, `api-and-interface-design`, `supabase-postgres-best-practices`, `security-review`, `gemini-api-dev`, `ui-ux-pro-max`, và các extended skills).
  - Rà soát & cập nhật `implementation_plan.md` với 5 điểm kỹ thuật (xác minh `gemini-4-hydrogen`, OkHttp WebSocket STOMP thuần, UX offline disable edit + banner, `ChannelInterceptor` cho `/ws`, `CHECK` constraints trong `V1`).
  - Tạo `process.md` và hoàn tất **Phase 0**:
    - Tạo DB `didauvivu` trong container `pitchbooking-postgres` (port `5433`).
    - Tạo `.gitignore`, `.env.example`, `backend/` (Spring Boot 3.4.3, `V1__init_schema.sql` với `CHECK` constraints, `GlobalExceptionHandler`, `ApiError`, `SecurityConfig`, `WebSocketConfig`, `CacheConfig`, `RestClientConfig`, `HealthController`).
    - Tạo `android/` (Gradle Java 17, `minSdk 24`, `targetSdk 34`, `NetworkUtils`, `SessionManager`, `AuthInterceptor`, `StompWebSocketClient` trên OkHttp thuần, `AppDatabase` skeleton, `MainActivity` kèm offline banner).
    - Kiểm tra thực tế: `mvn clean compile` thành công, Flyway `V1` migrate thành công, `GET http://localhost:8080/api/health` trả `{"status":"UP","service":"didauvivu-backend"}`.
  - Bổ sung **Vòng lặp Chuẩn Kỹ sư Phần mềm (6 giai đoạn SDLC)** vào `AGENTS.md` kết hợp `superpowers` + `mattpocock` + `ponytail` + các skill chuyên môn để điều phối từ Phase 1 trở đi.
  - Hoàn tất **Phase 1 (Auth & Profile)**:
    - Backend: `AuthController`, `UserController`, `AuthService`, `JwtService`, `JwtAuthFilter`, `CustomUserDetailsService` đã hoạt động; bổ sung test case sai mật khẩu (`401`) và validation (`400`) trong `AuthControllerTest`.
    - Android: Hoàn thiện `MainActivity` & `activity_main.xml` với auth guard, tải/cập nhật hồ sơ & sở thích du lịch (`GET/PUT /api/users/me`), nút Đăng xuất, xử lý `401` tự động quay về `LoginActivity`, tôn trọng chế độ ngoại tuyến (disable nút Lưu khi offline), và giới hạn `HttpLoggingInterceptor.Level.BODY` chỉ bật ở `BuildConfig.DEBUG`.
    - Kiểm tra build Android bằng Gradle 8.7 CLI: sửa `isMinifyEnabled` → `minifyEnabled`, thêm `manifestPlaceholders` cho `MAPS_API_KEY` trong `android/app/build.gradle`, tạo `android/local.properties` (ignored); `compileDebugJavaWithJavac` và `assembleDebug` thành công (`BUILD SUCCESSFUL`).
    - Kiểm thử runtime end-to-end trên Android Emulator (`Medium_Phone`, `emulator-5554`) kết nối Spring Boot (`localhost:8080`) + PostgreSQL (`5433`): Đăng ký (`emu_180944@didauvivu.vn`) → chuyển `MainActivity` (`GET /api/users/me`) → lưu sở thích (`PUT /api/users/me`) → Đăng xuất → Đăng nhập lại (`POST /api/auth/login`) và xác nhận dữ liệu hiển thị lại chính xác, `AndroidRuntime:E` trống (0 crash).
  - Hoàn tất **Phase 2 (AI Trip Planner & Chatbot Proxy)**:
    - Backend: `AiController`, `AiService`, `GeminiClient` (`gemini-4-hydrogen` + structured JSON + Bean Validation trước khi lưu PostgreSQL); bổ sung timeout (`10s` connect / `90s` read) trong `RestClientConfig`, retry lỗi `5xx` và `thinkingConfig.thinkingLevel="LOW"` trong `GeminiClient`, cùng test phân quyền `403` trong `AiControllerTest`.
    - Android: Thêm `AiDtos.java`, các endpoint `/api/ai/*` trong `ApiService.java`, tăng timeout OkHttp trong `RetrofitClient.java` (read `90s`), tạo `AiPlannerActivity` (`activity_ai_planner.xml`) & `AiChatActivity` (`activity_ai_chat.xml`), và gắn nút điều hướng từ `MainActivity` (tự disable khi offline).
    - Kiểm tra thực tế: `mvn test` pass 3/3 tests, Gradle `assembleDebug` thành công; test live với `GEMINI_API_KEY` thật cho thấy `/api/ai/chat` trả lời thành công và hiển thị trên `AiChatActivity` của emulator (0 crash), còn `/api/ai/generate-itinerary` đang gặp quá tải phía Gemini (`503 UNAVAILABLE` / >90s read timeout trên `gemini-4-hydrogen`).
- **2026-12-18:**
  - Chuyển model Gemini mặc định từ `gemini-4-hydrogen` sang `gemini-3.5-flash-lite` trong `application.yml` và `GeminiClient.java` để khắc phục độ trễ >90s khi gọi `/api/ai/generate-itinerary`.
  - Triển khai **Phase 3 (Itinerary, Real-time Collab STOMP & Offline Room)**:
    - Backend: Tạo `TripController.java` (`/api/trips`, `/api/trips/{tripId}`, `/api/trips/join`, `/api/trips/{tripId}/itinerary/**`) và `TripControllerTest.java`.
    - Android: Hoàn thiện Room DB (`TripEntity`, `ItineraryItemEntity`, `TripDao`, `AppDatabase`), `TripDtos`, `ApiService`, `TripRepository` (Single Source of Truth), `TripListActivity` và `TripDetailActivity` (kết nối `StompWebSocketClient` tới `/topic/trips/{tripId}` + banner ngoại tuyến & disable nút sửa khi offline).
    - Kiểm tra build & runtime thật:
      - `mvn test` pass **4/4 tests** (`AiControllerTest`, `AuthControllerTest`, `TripControllerTest`).
      - Live `gemini-3.5-flash-lite` `/api/ai/generate-itinerary` phản hồi trong **4.27s** (tạo trip `Khám phá Đà Lạt 2 ngày ngập tràn ẩm thực và trải nghiệm`, 8 địa điểm, mã mời `VV4TC6YH`).
      - Kiểm thử UI thật trên `emulator-5554`: đăng nhập → `MainActivity` → `TripListActivity` → `TripDetailActivity` hiển thị đầy đủ lịch trình từ Room + Backend, `AndroidRuntime:E` trống (0 crash).
      - Sửa `inputType` (`textCapSentences|textMultiLine`, `textCapWords`) cho tiếng Việt, dùng `IO_EXECUTOR` static dùng chung trong `TripRepository`, thêm `isRefreshing` guard ở `TripDetailActivity` và text trạng thái đang tải ở `LoginActivity` / `AiChatActivity`.
  - Hoàn tất **Phase 4 (Google Maps, OpenWeatherMap Cache, Budget & Checklist)**:
    - Backend: Tạo `WeatherController` (`/api/weather`, `@Cacheable("weather")` 30 phút qua Caffeine), `BudgetController` (`/api/trips/{tripId}/expenses/**`), `ChecklistController` (`/api/trips/{tripId}/checklist/**`), và `Phase4ControllerTest`.
    - Android: Thêm `Phase4Dtos.java`, các endpoint Phase 4 trong `ApiService.java`, `TripMapActivity` (`MapLibre GL Native` + tile vector miễn phí `OpenFreeMap` + nút `Chỉ đường` mở `geo:` Intent ngoài app, không cần `MAPS_API_KEY` hay thẻ thanh toán + thẻ thời tiết), `BudgetChecklistActivity` (tổng chi tiêu, cảnh báo vượt ngân sách, checklist toggle + STOMP real-time + offline read-only), và nút điều hướng từ `TripDetailActivity`.
    - Kiểm tra thực tế: `mvn test` pass **5/5 tests**, `assembleDebug` thành công, và kiểm thử UI thật trên `emulator-5554` (`BudgetChecklistActivity` tải đúng ngân sách `0 / 3000000.00 VND`, `TripMapActivity` render `MapLibre` + `Chợ Đà Lạt & Dạo quanh trung tâm` + nút `Chỉ đường` + thẻ thời tiết thật từ OpenWeatherMap `16.1°C • mây đen u ám • Độ ẩm 97% • Gió 1.2 m/s` với 0 crash; `@Cacheable("weather")` giảm thời gian phản hồi từ `980ms` xuống `18ms`).
- **2026-12-21:**
  - Tinh chỉnh toàn bộ giao diện Android theo **Apple Style Reference** kết hợp `ui-ux-pro-max`:
    - Tạo hệ thống Design Tokens (`colors.xml`, `themes.xml`, `styles.xml`, `text_pill_blue.xml`, `drawable/bg_card_apple`, `bg_input_apple`, `bg_input_multiline_apple`, `bg_pill_blue`, `bg_pill_outlined`).
    - Áp dụng đồng bộ cho cả 9 layout XML và các card/bubble tạo động trong `AiChatActivity`, `TripListActivity`, `TripDetailActivity`, `BudgetChecklistActivity` (nền `Studio Mist #F5F5F7`, card `Gallery White #FFFFFF` bo `28dp` không đổ bóng, nút chính `Pricing Blue #0071E3` bo tròn pill, chữ `Ink #1D1D1F`, đạt `minHeight="48dp"`).
  - Triển khai **4-Tab Bottom Navigation** (`Trang chủ`, `Lịch trình`, `AI Chat`, `Hồ sơ`) & giao diện **Lịch trình chuyến đi** theo bản thiết kế Stitch + Apple Style Reference:
    - Cập nhật `MainActivity` & `activity_main.xml` với top bar `#FAFAFC` (`1dp` hairline `#E6E6E8`), `BottomNavigationView` 4 tab và bộ icon vector Material (`ic_home`, `ic_calendar`, `ic_sparkles`, `ic_person`, `ic_search`, `ic_add`).
    - Xây dựng 4 Fragment: `HomeFragment` (danh sách chuyến đi Room, tìm kiếm, CTA `+ Tạo lịch trình AI`, tham gia bằng mã mời), `ItineraryFragment` (3 sub-tab pill `Lịch` | `Bản đồ` | `Chi phí & Đồ`; tab `Lịch` chia 3 band Gallery White / Studio Mist / Gallery White với day pills `#1D1D1F`, card `28dp`, nút `Chỉ đường ›`, tóm tắt lộ trình và đồng bộ STOMP real-time), `AiChatFragment` (chat theo ngữ cảnh chuyến đi + nút chuyển nhanh sang tạo lịch trình AI), `ProfileFragment` (thông tin cá nhân/sở thích, trạng thái Offline cache, đăng xuất).
    - Kiểm tra build: `gradle assembleDebug` thành công (`BUILD SUCCESSFUL`).
  - Hoàn thiện đồng bộ toàn bộ **8 màn hình Stitch + Apple Style Reference + Chuyển động (`MotionHelper`)**:
    - `LoginActivity` / `RegisterActivity`: pill inputs, ẩn/hiện mật khẩu, morphing Đăng nhập ↔ Tạo tài khoản bằng `TransitionManager`, ambient float, stagger entrance và shake khi lỗi.
    - `HomeFragment` + `MainActivity`: thanh tìm kiếm mở rộng dạng pill trên Top Bar, Hero `Gợi ý thông minh`, carousel ngang card `28dp` và mục `Khám phá theo nhịp`.
    - `AiPlannerActivity`: lưới lịch chọn khoảng ngày 14 ngày, thanh trượt `SeekBar` ngân sách, 6 pill sở thích chọn nhiều và sticky footer ước tính.
    - `ItineraryFragment` (`Lịch` | `Bản đồ` | `Chi phí & Đồ`): thanh 7 ngày + lịch tháng mở rộng, timeline phân nhóm `Sáng / Trưa / Chiều / Tối`, nút nổi `+ Thêm hoạt động`, segmented pill switch `Ngân sách` | `Hành lý` kèm thanh tiến độ `8dp` và chia tiền nhóm.
    - `TripMapActivity`: MapLibre full-bleed với thanh lọc ngày nổi phía trên và capsule nổi thời tiết + địa điểm phía dưới.
    - `AiChatFragment`: bong bóng hội thoại đối xứng (`#0071E3` / `#FFFFFF`), nút `Đổi chuyến`, chip gợi ý nhanh.
    - `ProfileFragment`: avatar initials căn giữa, thẻ cài đặt `28dp` với pill sở thích chọn chạm, trạng thái Room cache và đăng xuất.
    - Kiểm tra build cuối cùng: `gradle assembleDebug` thành công (`BUILD SUCCESSFUL in 6s`).
