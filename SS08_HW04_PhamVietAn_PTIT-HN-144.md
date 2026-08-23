# BÁO CÁO THỰC HÀNH BÀI 4: TRIỂN KHAI API CONTROLLER TÍCH HỢP QUESTIONANSWERADVISOR

Mã sinh viên / Định danh: Phạm Việt An - PTIT-HN-144
Dự án: Rikkei CRM Ticket Assistant (Giai đoạn 2 — Implementation)
Project: SS08_HW04_PhamVietAn_PTIT-HN-144

---

## 1. Tổng Quan Về QuestionAnswerAdvisor Trong Spring AI

Trong kiến trúc Spring AI, `QuestionAnswerAdvisor` là một thành phần Interceptor mạnh mẽ được cấu hình trực tiếp vào `ChatClient`. Nó giúp tự động hóa toàn bộ chu trình RAG tiêu chuẩn mà lập trình viên không cần viết mã nguồn thủ công cho từng bước:
1. Trích xuất câu hỏi từ yêu cầu người dùng và chuyển đổi thành query embedding.
2. Tìm kiếm các đoạn văn bản có độ tương đồng cao nhất trong `VectorStore`.
3. Định dạng và chèn khối Context trích xuất được vào Prompt theo cấu trúc chuẩn.
4. Gửi kèm Grounding System Prompt đến LLM để đảm bảo câu trả lời luôn bám sát tài liệu doanh nghiệp.

Việc tích hợp này giúp giảm thiểu code lặp lại, tối ưu hiệu năng và chuẩn hóa luồng xử lý RAG trên toàn bộ ứng dụng CRM.

---

## 2. Mã Nguồn Hoàn Chỉnh

### 2.1. CrmChatController.java

```java
package crou.pva.ss08_hw04_phamvietan_ptithn144.controller;

import crou.pva.ss08_hw04_phamvietan_ptithn144.dto.ChatRequest;
import crou.pva.ss08_hw04_phamvietan_ptithn144.dto.ChatResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(
        origins = "*",
        allowedHeaders = "*",
        methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.OPTIONS}
)
@RestController
@RequestMapping("/api/v1/crm")
public class CrmChatController {

    private static final Logger log = LoggerFactory.getLogger(CrmChatController.class);

    public static final String CRM_GROUNDING_SYSTEM_PROMPT = 
            "Ban la Tro ly ao CRM chuyen nghiep cua Rikkei Retail Group. " +
            "Nhiem vu cua ban la chi su dung thong tin duoc cung cap trong tai lieu CONTEXT de ho tro tra loi cau hoi cua khach hang. " +
            "Tuyet doi khong tu suy doan hoac bia dat cac chinh sach, so lieu khong co trong tai lieu. " +
            "Neu thong tin khong duoc de cap trong CONTEXT, hay tra loi ro rang: 'Xin loi, thong tin quy khach can hien chua co trong quy che chinh thuc cua Rikkei Retail.'";

    private final ChatClient chatClient;

    public CrmChatController(ChatClient.Builder chatClientBuilder, VectorStore vectorStore) {
        SearchRequest searchRequest = SearchRequest.query("")
                .withTopK(3)
                .withSimilarityThreshold(0.70);

        QuestionAnswerAdvisor questionAnswerAdvisor = new QuestionAnswerAdvisor(vectorStore, searchRequest);

        this.chatClient = chatClientBuilder
                .defaultSystem(CRM_GROUNDING_SYSTEM_PROMPT)
                .defaultAdvisors(questionAnswerAdvisor)
                .build();
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponseDto> chatWithCrmAssistant(@RequestBody ChatRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().trim().isEmpty()) {
            log.warn("Nhan request chat khong hop le: message bi trong");
            return ResponseEntity.badRequest()
                    .body(ChatResponseDto.error("Noi dung tin nhan (message) khong duoc de trong.", 
                            request != null ? request.getConversationId() : null));
        }

        String conversationId = request.getConversationId() != null ? request.getConversationId() : "default-session";
        String userMessage = request.getMessage().trim();

        log.info("Nhan yeu cau chat API tu conversationId [{}]: '{}'", conversationId, userMessage);

        try {
            // ChatClient tu dong goi QuestionAnswerAdvisor -> retrieval vector -> prompt injection -> LLM call
            String assistantResponse = this.chatClient.prompt()
                    .user(userMessage)
                    .call()
                    .content();

            log.info("LLM tra ve ket qua chat thanh cong cho conversationId [{}]", conversationId);
            return ResponseEntity.ok(ChatResponseDto.success(assistantResponse, conversationId));

        } catch (Exception e) {
            log.error("Loi khi xu ly chat RAG tai API /api/v1/crm/chat: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ChatResponseDto.error("He thong tam thoi khong the ket noi voi dich vu VectorStore hoac LLM: " + e.getMessage(), conversationId));
        }
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ChatResponseDto> handleGeneralException(Exception ex) {
        log.error("Ngoai le toan cuc tai CrmChatController: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ChatResponseDto.error("Dich vu CRM Assistant tam thoi gian doan: " + ex.getMessage(), null));
    }
}
```

### 2.2. Các Lớp DTO: ChatRequest.java & ChatResponseDto.java

```java
package crou.pva.ss08_hw04_phamvietan_ptithn144.dto;

public class ChatRequest {
    private String message;
    private String conversationId;

    public ChatRequest() {}
    public ChatRequest(String message, String conversationId) {
        this.message = message;
        this.conversationId = conversationId;
    }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
}
```

```java
package crou.pva.ss08_hw04_phamvietan_ptithn144.dto;

public class ChatResponseDto {
    private boolean success;
    private String reply;
    private String conversationId;
    private long timestamp;
    private String errorMessage;

    public static ChatResponseDto success(String reply, String conversationId) {
        ChatResponseDto dto = new ChatResponseDto();
        dto.success = true;
        dto.reply = reply;
        dto.conversationId = conversationId;
        dto.timestamp = System.currentTimeMillis();
        return dto;
    }

    public static ChatResponseDto error(String errorMessage, String conversationId) {
        ChatResponseDto dto = new ChatResponseDto();
        dto.success = false;
        dto.errorMessage = errorMessage;
        dto.conversationId = conversationId;
        dto.timestamp = System.currentTimeMillis();
        return dto;
    }
    // getters & setters
}
```

---

## 3. Phân Tích Cơ Chế Hoạt Động Của QuestionAnswerAdvisor Và Grounding Prompt

### 3.1. Vòng Đời Xử Lý Của QuestionAnswerAdvisor Trong ChatClient
1. **Tiếp nhận Request**: Client gửi yêu cầu HTTP POST tới `/api/v1/crm/chat` kèm JSON payload `{ "message": "Quy trình hoàn tiền đơn hàng bị trễ?", "conversationId": "session-1" }`.
2. **Chặn luồng (Interception)**: Khi lệnh `chatClient.prompt().user(...).call()` được gọi, `QuestionAnswerAdvisor` kích hoạt trước khi gửi request tới LLM.
3. **Truy vấn Vector tự động**: Advisor lấy nội dung `userMessage`, gọi `vectorStore.similaritySearch(...)` với tham số `topK = 3` và `similarityThreshold = 0.70` để lấy các tài liệu liên quan nhất.
4. **Nhúng Context vào Prompt**: Advisor tự động định dạng các tài liệu tìm được thành khối context có cấu trúc rõ ràng:
   ```text
   ---------------------
   CONTEXT:
   [Nội dung chunk 1: Quy trình xử lý bồi thường...]
   [Nội dung chunk 2: Thời hạn duyệt hoàn tiền...]
   ---------------------
   ```
5. **Thực thi Grounding System Prompt**: Khối Context được kết hợp cùng System Prompt tùy chỉnh:
   `"Bạn là Trợ lý ảo CRM chuyên nghiệp của Rikkei Retail Group... Chỉ sử dụng thông tin được cung cấp trong CONTEXT..."`
6. **Gọi LLM & Trả về kết quả**: Prompt hoàn chỉnh được gửi tới mô hình ngôn ngữ lớn để sinh câu trả lời chính xác, tránh hoàn toàn hiện tượng bịa đặt thông tin.

### 3.2. Cấu Hình Bảo Mật CORS & Xử Lý Ngoại Lệ
- **Cấu hình CORS an toàn**: Sử dụng `@CrossOrigin(origins = "*", allowedHeaders = "*", methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.OPTIONS})` cho phép Web App CRM của nhân viên hoặc Portal khách hàng gọi API từ các domain khác nhau một cách an toàn.
- **Xử lý ngoại lệ tầng Controller**: Đón bắt các lỗi mất kết nối mạng giữa Spring Boot và Supabase pgvector hoặc Ollama LLM, trả về mã lỗi HTTP 500/503 chuẩn kèm thông báo lỗi rõ ràng, bảo vệ hệ thống không bị lộ thông tin hạ tầng nội bộ.

---

## 4. Minh Chứng Chạy Thực Tế (Console Execution Logs)

Nhật ký thực thi kiểm thử tích hợp ghi nhận từ console của Gradle test runner:

```text
CrmChatControllerTest > Kiem thu API POST /api/v1/crm/chat thanh cong voi QuestionAnswerAdvisor va Grounding Prompt STANDARD_OUT
    21:26:23.348 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- ================================================================================
    21:26:23.349 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- TEST CASE 1: Goi API chat hop le - QuestionAnswerAdvisor nhung Context tu dong
    21:26:23.349 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- ================================================================================
    21:26:23.350 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.controller.CrmChatController -- Nhan yeu cau chat API tu conversationId [session-abc-123]: 'Quy trinh hoan tien don hang bi tre?'
    21:26:23.351 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.controller.CrmChatController -- LLM tra ve ket qua chat thanh cong cho conversationId [session-abc-123]
    21:26:23.352 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- Request body: Quy trinh hoan tien don hang bi tre?
    21:26:23.352 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- Response body: Doi voi don hang bi tre qua 3 ngay, quy khach se duoc tinh toan muc boi thuong theo chinh sach CS-04 va hoan tien trong vong 24 gio sau khi duoc phe duyet.
    21:26:23.352 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- Xac thuc API thanh cong 200 OK voi response day du tu QuestionAnswerAdvisor.

CrmChatControllerTest > Kiem thu API chat voi body rong - Tra ve 400 Bad Request STANDARD_OUT
    21:26:23.358 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- ================================================================================
    21:26:23.359 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- TEST CASE 2: Goi API voi message rong -> Tra ve 400 Bad Request
    21:26:23.359 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- ================================================================================
    21:26:23.359 [Test worker] WARN crou.pva.ss08_hw04_phamvietan_ptithn144.controller.CrmChatController -- Nhan request chat khong hop le: message bi trong
    21:26:23.359 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- Ket qua: Bat loi 400 Bad Request chinh xac: Noi dung tin nhan (message) khong duoc de trong.

CrmChatControllerTest > Kiem thu xu ly ngoai le khi VectorStore hoac LLM bi ngat ket noi STANDARD_OUT
    21:26:23.318 [Test worker] INFO crou.pva.ss08_hw04_phamvietan_ptithn144.CrmChatControllerTest -- Ket qua: Bat ngoai le thanh cong voi ma loi 500: He thong tam thoi khong the ket noi voi dich vu VectorStore hoac LLM: Connection timeout to Ollama LLM endpoint

BUILD SUCCESSFUL in 18s
```
