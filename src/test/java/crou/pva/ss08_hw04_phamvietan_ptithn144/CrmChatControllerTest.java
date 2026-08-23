package crou.pva.ss08_hw04_phamvietan_ptithn144;

import com.fasterxml.jackson.databind.ObjectMapper;
import crou.pva.ss08_hw04_phamvietan_ptithn144.controller.CrmChatController;
import crou.pva.ss08_hw04_phamvietan_ptithn144.dto.ChatRequest;
import crou.pva.ss08_hw04_phamvietan_ptithn144.dto.ChatResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmChatControllerTest {

    private static final Logger log = LoggerFactory.getLogger(CrmChatControllerTest.class);

    @Mock
    private VectorStore vectorStore;

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec responseSpec;

    private CrmChatController chatController;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.defaultSystem(anyString())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.defaultAdvisors(any(org.springframework.ai.chat.client.advisor.api.Advisor.class))).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);

        chatController = new CrmChatController(chatClientBuilder, vectorStore);
    }

    @Test
    @DisplayName("Kiem thu API POST /api/v1/crm/chat thanh cong voi QuestionAnswerAdvisor va Grounding Prompt")
    void testChatSuccess() {
        log.info("================================================================================");
        log.info("TEST CASE 1: Goi API chat hop le - QuestionAnswerAdvisor nhung Context tu dong");
        log.info("================================================================================");

        ChatRequest request = new ChatRequest("Quy trinh hoan tien don hang bi tre?", "session-abc-123");
        String mockAnswer = "Doi voi don hang bi tre qua 3 ngay, quy khach se duoc tinh toan muc boi thuong theo chinh sach CS-04 va hoan tien trong vong 24 gio sau khi duoc phe duyet.";

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.content()).thenReturn(mockAnswer);

        ResponseEntity<ChatResponseDto> responseEntity = chatController.chatWithCrmAssistant(request);

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertTrue(responseEntity.getBody().isSuccess());
        assertEquals("session-abc-123", responseEntity.getBody().getConversationId());
        assertEquals(mockAnswer, responseEntity.getBody().getReply());

        log.info("Request body: {}", request.getMessage());
        log.info("Response body: {}", responseEntity.getBody().getReply());
        log.info("Xac thuc API thanh cong 200 OK voi response day du tu QuestionAnswerAdvisor.");
    }

    @Test
    @DisplayName("Kiem thu API chat voi body rong - Tra ve 400 Bad Request")
    void testChatEmptyMessage() {
        log.info("================================================================================");
        log.info("TEST CASE 2: Goi API voi message rong -> Tra ve 400 Bad Request");
        log.info("================================================================================");

        ChatRequest request = new ChatRequest("   ", "session-empty");

        ResponseEntity<ChatResponseDto> responseEntity = chatController.chatWithCrmAssistant(request);

        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());
        assertFalse(responseEntity.getBody().isSuccess());
        assertTrue(responseEntity.getBody().getErrorMessage().contains("khong duoc de trong"));

        log.info("Ket qua: Bat loi 400 Bad Request chinh xac: {}", responseEntity.getBody().getErrorMessage());
    }

    @Test
    @DisplayName("Kiem thu xu ly ngoai le khi VectorStore hoac LLM bi ngat ket noi")
    void testChatServiceFailure() {
        log.info("================================================================================");
        log.info("TEST CASE 3: Gia lap gian doan ket noi VectorStore/LLM -> Tra ve 500 Error Response");
        log.info("================================================================================");

        ChatRequest request = new ChatRequest("Kiem tra hoa don", "session-fail");

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenThrow(new RuntimeException("Connection timeout to Ollama LLM endpoint"));

        ResponseEntity<ChatResponseDto> responseEntity = chatController.chatWithCrmAssistant(request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, responseEntity.getStatusCode());
        assertFalse(responseEntity.getBody().isSuccess());
        assertTrue(responseEntity.getBody().getErrorMessage().contains("khong the ket noi"));

        log.info("Ket qua: Bat ngoai le thanh cong voi ma loi 500: {}", responseEntity.getBody().getErrorMessage());
    }
}
