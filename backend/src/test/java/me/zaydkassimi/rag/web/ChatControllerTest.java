package me.zaydkassimi.rag.web;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import me.zaydkassimi.rag.chat.ChatService;
import me.zaydkassimi.rag.chat.InvalidQuestionException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatService chatService;

    @Test
    void returnsAnswerWithSources() throws Exception {
        when(chatService.ask("What is the capital of France?"))
                .thenReturn(new ChatAnswerResponse("Paris is the capital of France.",
                        List.of(new ChatSource("facts.txt", 0, "Paris is the capital of France."))));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the capital of France?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Paris is the capital of France."))
                .andExpect(jsonPath("$.sources[0].source").value("facts.txt"))
                .andExpect(jsonPath("$.sources[0].chunkIndex").value(0))
                .andExpect(jsonPath("$.sources[0].excerpt").value("Paris is the capital of France."));
    }

    @Test
    void rejectsBlankQuestionWithApiError() throws Exception {
        when(chatService.ask("   "))
                .thenThrow(new InvalidQuestionException("Question must not be blank."));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Question must not be blank."));
    }

    @Test
    void rejectsMissingQuestionFieldWithApiError() throws Exception {
        when(chatService.ask(null))
                .thenThrow(new InvalidQuestionException("Question must not be blank."));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Question must not be blank."));
    }

    @Test
    void rejectsMissingBodyWithApiError() throws Exception {
        mockMvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty())
                .andExpect(jsonPath("$.*", hasSize(1)));
    }
}
