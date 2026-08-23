package crou.pva.ss08_hw04_phamvietan_ptithn144.dto;

public class ChatResponseDto {
    private boolean success;
    private String reply;
    private String conversationId;
    private long timestamp;
    private String errorMessage;

    public ChatResponseDto() {
    }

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

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
