package me.zaydkassimi.rag.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import me.zaydkassimi.rag.web.ChatAnswerResponse;
import me.zaydkassimi.rag.web.ChatSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

class ChatServiceTest {

    private static final int TOP_K = 4;
    private static final double THRESHOLD = 0.5;

    private final VectorStore vectorStore = mock(VectorStore.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    private final ChatService service = new ChatService(vectorStore, chatModel, TOP_K, THRESHOLD);

    @Test
    void answersWithSourcesInRetrievalOrder() {
        String longText = "The Eiffel Tower was completed in 1889.\n"
                + "It stands on the Champ de Mars in Paris and was the tallest man-made structure "
                + "in the world until 1930. It is the most visited paid monument in the world "
                + "and is repainted every seven years.";
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                chunk("facts.txt", 0, "Paris is the capital of France."),
                chunk("geo.md", 2, longText)));
        when(chatModel.call(any(Prompt.class))).thenReturn(response("Paris is the capital of France."));

        ChatAnswerResponse answer = service.ask("What is the capital of France?");

        assertThat(answer.answer()).isEqualTo("Paris is the capital of France.");
        assertThat(answer.sources()).hasSize(2);

        ChatSource first = answer.sources().get(0);
        assertThat(first.source()).isEqualTo("facts.txt");
        assertThat(first.chunkIndex()).isEqualTo(0);
        assertThat(first.excerpt()).isEqualTo("Paris is the capital of France.");

        ChatSource second = answer.sources().get(1);
        assertThat(second.source()).isEqualTo("geo.md");
        assertThat(second.chunkIndex()).isEqualTo(2);
        assertThat(second.excerpt()).startsWith("The Eiffel Tower was completed in 1889. It stands");
        assertThat(second.excerpt()).endsWith("...");
        assertThat(second.excerpt()).doesNotContain("\n");
        assertThat(second.excerpt().length()).isLessThanOrEqualTo(203);

        ArgumentCaptor<SearchRequest> search = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(search.capture());
        assertThat(search.getValue().getQuery()).isEqualTo("What is the capital of France?");
        assertThat(search.getValue().getTopK()).isEqualTo(TOP_K);
        assertThat(search.getValue().getSimilarityThreshold()).isEqualTo(THRESHOLD);

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(prompt.capture());
        assertThat(prompt.getValue().getSystemMessage().getText())
                .contains("Never invent facts.")
                .contains("same language as the question");
        String userText = prompt.getValue().getUserMessage().getText();
        assertThat(userText)
                .contains("facts.txt")
                .contains("geo.md")
                .contains("What is the capital of France?");
    }

    @Test
    void rejectsBlankAndNullQuestion() {
        assertThatThrownBy(() -> service.ask("   "))
                .isInstanceOf(InvalidQuestionException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> service.ask(null))
                .isInstanceOf(InvalidQuestionException.class)
                .hasMessageContaining("blank");
        verifyNoInteractions(vectorStore);
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void returnsHonestNotFoundWithoutCallingModelWhenNothingRetrieved() {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        ChatAnswerResponse answer = service.ask("Who wrote Moby Dick?");

        assertThat(answer.answer()).isEqualTo("The documents do not contain that information.");
        assertThat(answer.sources()).isEmpty();
        verify(vectorStore).similaritySearch(any(SearchRequest.class));
        verify(chatModel, never()).call(any(Prompt.class));
    }

    private static Document chunk(String source, int index, String text) {
        return new Document(text, Map.of("source", source, "chunkIndex", index));
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
