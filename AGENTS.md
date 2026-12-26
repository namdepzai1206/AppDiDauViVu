# Đi Đâu Vi Vu — Project Rules & Skill Routing

## 1. Project Context & Hard Constraints
- **Architecture:** Client–Server tách biệt:
  - **Mobile Client:** Android (Java, XML), **MVVM + Repository Pattern**, Retrofit2 + OkHttp (JWT Interceptor), **Room Database** + LiveData + ExecutorService (Offline-first Single Source of Truth), WebSocket (STOMP), Google Maps SDK + FusedLocationProvider.
  - **Backend Server:** **Java Spring Boot** Monolith phân tầng (`Controller` → `Service` → `Repository`, `DTO`, `Entity`, `Config`, `Security`, `Exception`), Spring Security + JWT, Spring WebSocket (STOMP broker).
  - **Database:** PostgreSQL (hoặc MySQL).
  - **Third-Party APIs:** Google Gemini API & OpenWeatherMap API.
- **Hard Rules:**
  1. **API Gateway / Proxy Rule:** Android **KHÔNG BAO GIỜ** gọi trực tiếp Google Gemini API hay OpenWeatherMap API. Mọi lời gọi third-party đều đi qua Spring Boot để giấu API key, kiểm soát System Prompt, cache (Weather), và validate JSON.
  2. **Code Clarity (Bảo vệ đồ án):** Ưu tiên code sạch, rõ ràng, đúng chuẩn phân tầng, dễ đọc và dễ giải thích khi vấn đáp.
  3. **Untrusted External Data:** Mọi JSON trả về từ Gemini API hoặc OpenWeatherMap phải được validate schema/kiểu dữ liệu ở Spring Boot trước khi lưu DB hoặc trả về Android.

---

## 2. Vòng lặp Chuẩn Kỹ sư Phần mềm (SDLC Engineering Loop — `superpowers` + Core Skills)

Mỗi tính năng / Phase mới **bắt buộc** đi qua vòng lặp 6 bước dưới đây, sử dụng `superpowers` (`.agents/skills/superpowers/skills/using-superpowers/SKILL.md`) làm bộ khung điều phối quy trình:

| Giai đoạn SDLC | Mục tiêu & Đầu ra | Skills bắt buộc kích hoạt |
| :--- | :--- | :--- |
| **1. Discovery & Spec** *(Xác định & "Tra khảo" yêu cầu)* | Làm rõ nghiệp vụ, edge case, chốt spec trước khi thiết kế/code. | `auto-skill` (đọc kinh nghiệm cũ) → `superpowers/brainstorming` + `mattpocock/grilling` (`grill-me`, `domain-modeling`, `to-spec`). |
| **2. Design & Planning** *(Thiết kế Kiến trúc & Giao diện)* | Chốt DB schema, REST/STOMP contract, bảo mật, UI/UX và plan từng lát cắt. | `superpowers/writing-plans` + `api-and-interface-design` + `supabase-postgres-best-practices` + `security-review` + `ui-ux-pro-max`. |
| **3. Build & Test** *(Triển khai theo từng lát cắt)* | Code từng slice nhỏ (Backend → Test → Android), gọn sạch, không over-engineering. | `superpowers/executing-plans` (hoặc `subagent-driven-development`) + `superpowers/test-driven-development` + `ponytail` (`full`) + `springboot-patterns` / `gemini-api-dev`. |
| **4. Review & QA** *(Review & Kiểm định chất lượng)* | Debug có hệ thống, rà soát bảo mật, chạy build/test thực tế trước khi báo xong. | `superpowers/systematic-debugging` (khi có lỗi) + `superpowers/requesting-code-review` + `mattpocock/code-review` + `security-review` + `superpowers/verification-before-completion`. |
| **5. Ship & Measure** *(Triển khai & Thu thập phản hồi)* | Cập nhật tiến độ, nghiệm thu lát cắt, ghi nhận phản hồi người dùng. | Cập nhật `process.md` + `superpowers/finishing-a-development-branch` (nếu dùng branch/worktree). |
| **6. Iterate** *(Lặp lại & Tối ưu)* | Rút kinh nghiệm, tinh chỉnh/refactor an toàn cho vòng lặp tiếp theo. | `auto-skill` (ghi bài học vào `experience/` hoặc `knowledge-base/`) + `ponytail` / `caveman` (`safe-refactor`, `surgical-patch`). |

---

## 3. Skill Routing Rules (Bắt buộc đọc `SKILL.md` trước khi thực hiện)

Trước khi bắt đầu bất kỳ nhiệm vụ nào, kiểm tra bảng dưới đây và đọc file `SKILL.md` tương ứng:

| Nhiệm vụ / Phạm vi công việc | Skill bắt buộc | Đường dẫn | Hướng dẫn áp dụng |
| :--- | :--- | :--- | :--- |
| **Mọi nhiệm vụ mới** (khởi đầu & kết thúc) | `auto-skill` | `C:\Users\Admin\.gemini\config\skills\auto-skill\SKILL.md` | Đọc đầu task; sau khi xong/lỗi, tự động ghi bài học & quyết định kiến trúc vào `experience/` hoặc `knowledge-base/`. |
| **Hiểu rõ ngữ cảnh & hỏi làm rõ yêu cầu** (trước khi thiết kế/code) | `mattpocock` (`grilling`, `grill-me`, `domain-modeling`) | `.agents/skills/mattpocock/skills/grilling/SKILL.md` | Phỏng vấn theo **design tree** từng vòng (câu hỏi `Q1, Q2...` kèm đáp án gợi ý `➡️`) để chốt đúng ý người dùng, không tự suy diễn trước khi code. Dùng thêm `domain-modeling` / `to-spec` / `diagnosing-bugs` khi cần. |
| **Giải quyết vấn đề & viết/sửa code tối giản** (tránh over-engineering) | `ponytail` | `.agents/skills/ponytail/skills/ponytail/SKILL.md` | Áp dụng *Lazy senior dev mode* (`full` mặc định): giải pháp nhỏ nhất nhưng trọn vẹn, tái sử dụng pattern sẵn có, không thêm abstraction/boilerplate thừa, giữ nguyên validation & bảo mật, cuối reply nêu rõ điểm đã bỏ qua/rủi ro (1–2 dòng). |
| **Code Backend Spring Boot** (Controller, Service, Repository, DTO, Cache, Exception, Async) | `springboot-patterns` | `.agents/skills/springboot-patterns/SKILL.md` | Áp dụng phân tầng chuẩn, `@Validated`, `@ControllerAdvice` (`GlobalExceptionHandler`), `@Cacheable` cho OpenWeatherMap, `@Transactional` ở Service. |
| **Thiết kế REST API, WebSocket STOMP contract, DTO Client–Server** | `api-and-interface-design` | `.agents/skills/api-and-interface-design/SKILL.md` | Thiết kế Contract-first, chuẩn hóa HTTP status & `ApiError` body thống nhất, validate tại boundary (user input & third-party JSON). |
| **Thiết kế/chỉnh sửa Database PostgreSQL** (Entity/Schema, Migration, Index, Query) | `supabase-postgres-best-practices` | `.agents/skills/supabase-postgres-best-practices/SKILL.md` | Đọc trước khi tạo/sửa bảng, chọn kiểu dữ liệu, đặt index cho truy vấn lịch trình/chi tiêu/nhóm, tối ưu connection & query. |
| **Bảo mật, Auth (JWT), Secrets, Validation, Proxy API** | `security-review` | `.agents/skills/security-review/SKILL.md` | Kiểm tra không hardcode API key/JWT secret, dùng biến môi trường, chống SQL Injection (parameterized/JPA), phân quyền nhóm (invite code/ownership). |
| **Tích hợp Google Gemini API** (AI Trip Planner JSON & Chatbot) | `gemini-api-dev` | `C:\Users\Admin\.gemini\config\plugins\gemini-api\skills\gemini-api-dev\SKILL.md` | Dùng model hiện hành (như `gemini-4-hydrogen`, tránh model deprecated `1.5`/`2.0`/`2.5`), cấu hình structured JSON output & system instruction. Tra cứu thêm qua MCP `gemini-api-docs`. |
| **Thiết kế giao diện Android XML / UX** | `ui-ux-pro-max` | `.agents/skills/ui-ux-promax/skills/ui-ux-pro-max/SKILL.md` | Tham khảo khi thiết kế layout, hierarchy, màu sắc, trải nghiệm người dùng cho các màn hình (Trip Planner, Map, Itinerary, Checklist, Budget). |
| **Tìm kiếm skill mới** (khi thiếu hướng dẫn chuyên biệt) | `find-skills` | `C:\Users\Admin\.agents\skills\find-skills\SKILL.md` | Dùng khi cần bổ sung skill cho các phần chưa có (ví dụ: Android Room/Retrofit/STOMP patterns). |

---

## 4. Quy trình thực hiện chuẩn cho từng nhóm tính năng

1. **Auth & Profile (JWT):**
   - Đọc `security-review` + `springboot-patterns` + `api-and-interface-design`.
   - Spring Boot: `SecurityConfig`, `JwtFilter`, `AuthController`, `UserEntity`. Android: OkHttp `AuthInterceptor` gắn `Authorization: Bearer <token>`.
2. **AI Trip Planner & Chatbot (Gemini Proxy):**
   - Đọc `gemini-api-dev` + `api-and-interface-design` + `security-review`.
   - Spring Boot gọi Gemini REST API bằng `GEMINI_API_KEY` từ env, ép schema JSON, parse & validate trước khi lưu PostgreSQL và trả DTO cho Android.
3. **Itinerary, Real-time Collab (STOMP) & Offline-first (Room):**
   - Đọc `api-and-interface-design` + `supabase-postgres-best-practices` + `springboot-patterns`.
   - Đảm bảo Room DB là Single Source of Truth trên Android; WebSocket STOMP chỉ broadcast delta/event hợp lệ sau khi Spring Boot đã xác thực quyền thành viên nhóm và lưu DB.
4. **Map, Weather Cache, Budget & Checklist:**
   - Đọc `springboot-patterns` (`@Cacheable` cho OpenWeatherMap theo tọa độ/thành phố + TTL) và `supabase-postgres-best-practices` cho bảng chi tiêu/checklist.
5. **Quy trình Làm rõ yêu cầu & Code tối giản (`mattpocock` + `ponytail`):**
   - **Trước khi làm:** Nếu yêu cầu còn mơ hồ hoặc có nhiều hướng thiết kế, dùng `mattpocock/grilling` hỏi theo từng vòng (`Q1, Q2...` + gợi ý `➡️`) để chốt đúng ý đồ người dùng.
   - **Khi giải quyết vấn đề / code:** Luôn bật tư duy `ponytail` (`full`) — chọn giải pháp đơn giản, ngắn gọn, dễ giải thích khi bảo vệ đồ án; không cắt bỏ validation boundary hay security; luôn có test/self-check nhỏ cho logic không tầm thường.

---

## 5. Extended & Situational Skills (Dùng khi có nhu cầu đặc thù / mở rộng)

Các skill dưới đây có sẵn trong workspace hoặc hệ thống; chỉ kích hoạt khi ngữ cảnh khớp:

| Skill / Nhóm Skill | Đường dẫn chính | Khi nào dùng & Cách áp dụng |
| :--- | :--- | :--- |
| **`superpowers`** (`brainstorming`, `writing-plans`, `executing-plans`, `systematic-debugging`, `test-driven-development`, `verification-before-completion`, `requesting-code-review`, `using-git-worktrees`, `dispatching-parallel-agents`) | `.agents/skills/superpowers/skills/using-superpowers/SKILL.md` | Dùng cho tác vụ lớn/phức tạp cần quy trình chặt chẽ: `brainstorming` trước khi lên plan, `systematic-debugging` khi truy vết lỗi khó, `test-driven-development` cho logic nghiệp vụ quan trọng, `verification-before-completion` để chạy kiểm tra thực tế trước khi báo xong. |
| **`caveman`** (`caveman`, `ultracave`, `megacave`, `surgical-patch`, `safe-refactor`, `investigate-first`, `caveman-review`, `caveman-commit`, `caveman-compress`) | `.agents/skills/caveman/skills/caveman/SKILL.md` | Bật khi người dùng yêu cầu trả lời cực ngắn gọn tiết kiệm token (`/caveman`, `"be brief"`). Các sub-skill như `surgical-patch`, `safe-refactor`, `investigate-first` hỗ trợ sửa lỗi/refactor khoanh vùng an toàn. |
| **`taste-skill`** (`design-taste-frontend`) | `.agents/skills/taste-skill/skills/taste-skill/SKILL.md` | Dùng **chỉ khi** xây dựng web frontend/landing page giới thiệu app hoặc web admin dashboard (HTML/CSS, React, Tailwind) với chuẩn thẩm mỹ cao, tránh giao diện chung chung. |
| **`gsap-skills`** (`gsap-core`, `gsap-timeline`, `gsap-scrolltrigger`, `gsap-react`, `gsap-plugins`, `gsap-performance`) | `.agents/skills/gsap-skills/skills/gsap-core/SKILL.md` | Dùng **chỉ khi** làm web frontend/landing page cần animation GSAP (timeline, scroll-triggered, SVG/DOM tween). Không dùng cho Android native. |
| **`playwright`** (`playwright-cli`, `playwright-trace`, `playwright-component-testing`) | `.agents/skills/playwright/packages/playwright-core/src/tools/skills/playwright-cli/SKILL.md` | Dùng **chỉ khi** cần tự động hóa trình duyệt hoặc viết/debug E2E test cho web admin/Swagger UI/web frontend. |
| **`figma-*`** (`figma-design-to-code`, `figma-use`, `figma-generate-design`, `figma-generate-diagram`, `figma-implement-motion`) | `C:\Users\Admin\.gemini\config\plugins\figma\skills\figma-design-to-code\SKILL.md` | Dùng khi làm việc với file Figma: vẽ sơ đồ kiến trúc/flow trên FigJam (`figma-generate-diagram`), dựng mockup màn hình (`figma-generate-design`), hoặc đọc thiết kế Figma sang code (`figma-design-to-code`). |
| **`chrome-devtools` & Web Perf/A11y** (`chrome-devtools`, `a11y-debugging`, `debug-optimize-lcp`, `cookie-debugging`, `memory-leak-debugging`) | `C:\Users\Admin\.gemini\config\plugins\chrome-devtools-plugin\skills\chrome-devtools\SKILL.md` | Dùng khi cần inspect/debug trang web, hiệu năng LCP, cookie/session hoặc memory leak trên trình duyệt. |
| **`generative_ui`** | `C:\Users\Admin\.gemini\antigravity\builtin\skills\generative_ui\SKILL.md` | Dùng khi cần render sơ đồ tương tác, trực quan hóa dữ liệu hoặc walkthrough HTML ngay trong khung chat để giải thích kiến trúc/luồng dữ liệu cho đồ án. |
| **`agy-customizations`, `automation`, `run-workflow`** | `C:\Users\Admin\.gemini\antigravity\builtin\skills\agy-customizations\SKILL.md` | Dùng khi chỉnh sửa rules/skills/plugins, thiết lập lịch chạy tự động (`automation`), hoặc chạy workflow Python điều phối nhiều subagent (`run-workflow`). |

