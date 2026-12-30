package me.zaydkassimi.rag.chat;

import java.util.List;

import me.zaydkassimi.rag.web.ChatAnswerResponse;
import me.zaydkassimi.rag.web.ChatSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    // Returned without calling the model when no chunk passes the similarity threshold.
    static final String NO_CONTEXT_ANSWER = "The documents do not contain that information.";

    private static final int EXCERPT_LENGTH = 200;

    private static final String SYSTEM_PROMPT = """
            You answer questions using only the context provided in the user message.

            Rules:
            - Answer only from the context. Never invent facts.
            - If the context does not contain the answer, say clearly that the documents do not contain that information.
            - Answer in the same language as the question.
            - Keep the answer concise.
            """;

    private final VectorStore vectorStore;
    private final ChatClient chatClient;
    private final int topK;
    private final double similarityThreshold;

    public ChatService(VectorStore vectorStore, ChatModel chatModel,
            @Value("${rag.chat.top-k}") int topK,
            @Value("${rag.chat.similarity-threshold}") double similarityThreshold) {
        this.vectorStore = vectorStore;
        this.chatClient = ChatClient.create(chatModel);
        this.topK = topK;
        this.similarityThreshold = similarityThreshold;
    }

    public ChatAnswerResponse ask(String question) {
        if (question == null || question.isBlank()) {
            throw new InvalidQuestionException("Question must not be blank.");
        }

        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build());
        if (chunks.isEmpty()) {
            return new ChatAnswerResponse(NO_CONTEXT_ANSWER, List.of());
        }

        String answer = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(userMessage(question, chunks))
                .call()
                .content();
        return new ChatAnswerResponse(answer, sources(chunks));
    }

    private static String userMessage(String question, List<Document> chunks) {
        StringBuilder message = new StringBuilder("Context:");
        for (Document chunk : chunks) {
            message.append("\n\nSource: ").append(chunk.getMetadata().get("source"))
                    .append(" (chunk ").append(chunk.getMetadata().get("chunkIndex")).append(")\n")
                    .append(chunk.getText());
        }
        return message.append("\n\nQuestion: ").append(question).toString();
    }

    private static List<ChatSource> sources(List<Document> chunks) {
        return chunks.stream()
                .map(chunk -> new ChatSource(
                        (String) chunk.getMetadata().get("source"),
                        ((Number) chunk.getMetadata().get("chunkIndex")).intValue(),
                        excerpt(chunk.getText())))
                .toList();
    }

    private static String excerpt(String text) {
        String oneLine = text.replaceAll("\\s+", " ").strip();
        if (oneLine.length() <= EXCERPT_LENGTH) {
            return oneLine;
        }
        int cut = oneLine.lastIndexOf(' ', EXCERPT_LENGTH);
        return oneLine.substring(0, cut > 0 ? cut : EXCERPT_LENGTH) + "...";
    }
}
