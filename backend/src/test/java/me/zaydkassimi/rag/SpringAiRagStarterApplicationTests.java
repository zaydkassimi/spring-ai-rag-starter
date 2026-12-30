package me.zaydkassimi.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

// Schema init is off so the context starts without a database.
@SpringBootTest(properties = "spring.ai.vectorstore.pgvector.initialize-schema=false")
@AutoConfigureMockMvc
class SpringAiRagStarterApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void healthEndpointReturnsUpWithProjectName() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.project").value("spring-ai-rag-starter"));
    }

    @Test
    void configurationKeysLiveUnderThePrefixesTheyAreBoundFrom() {
        // A config block moved to the wrong prefix binds to nothing: schema init
        // and retrieval tuning would silently fall back to defaults.
        assertThat(environment.getProperty("spring.ai.vectorstore.pgvector.dimensions")).isNotNull();
        assertThat(environment.getProperty("rag.chat.top-k")).isNotNull();
        assertThat(environment.getProperty("rag.chat.similarity-threshold")).isNotNull();
    }
}
