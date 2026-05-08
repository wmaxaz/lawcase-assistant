package com.docassistant.lawcaseassistant.config;

import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary; // 需要导入这个
@Configuration
public class EmbeddingModelConfig {

    @Bean
    @Primary
    public EmbeddingModel embeddingModel() {
        return OpenAiEmbeddingModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .apiKey("sk-b8d38f061041471e87feac324b69d5f8")
                .modelName("text-embedding-v4")
                .dimensions(1024)  // 关键：指定 1024 维
                .logRequests(true)
                .logResponses(true)
                .build();
    }
}