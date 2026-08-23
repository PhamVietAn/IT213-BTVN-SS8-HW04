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
