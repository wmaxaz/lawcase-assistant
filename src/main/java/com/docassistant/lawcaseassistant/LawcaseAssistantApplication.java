package com.docassistant.lawcaseassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class LawcaseAssistantApplication {

    static {
        // 解决 LangChain4j HTTP 客户端冲突
        System.setProperty("langchain4j.http.clientBuilderFactory",
                "dev.langchain4j.http.client.jdk.JdkHttpClientBuilderFactory");
    }

    public static void main(String[] args) {
        SpringApplication.run(LawcaseAssistantApplication.class, args);
    }

}
