package crou.pva.ss08_hw04_phamvietan_ptithn144;

import crou.pva.ss08_hw04_phamvietan_ptithn144.controller.CrmChatController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class Ss08Hw04PhamVietAnPtitHn144ApplicationTests {

    @MockBean
    private CrmChatController crmChatController;

    @Test
    @DisplayName("Kiem tra khoi dong Spring Context")
    void contextLoads() {
        assertTrue(true);
    }

}
