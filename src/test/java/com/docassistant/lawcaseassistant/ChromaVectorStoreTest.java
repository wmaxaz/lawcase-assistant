package com.docassistant.lawcaseassistant;

import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import com.docassistant.lawcaseassistant.repository.LawCaseRepository;
import com.docassistant.lawcaseassistant.service.VectorizationService;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
@Disabled
public class ChromaVectorStoreTest {

    // 关键：指定使用 JDK 的 HTTP 客户端，解决冲突
    static {
        System.setProperty("langchain4j.http.clientBuilderFactory",
                "dev.langchain4j.http.client.jdk.JdkHttpClientBuilderFactory");
    }

    private VectorizationService vectorizationService;

    @Autowired
    private LawCaseRepository lawCaseRepository;

    @BeforeEach
    void setUp() {
        System.out.println("🔧 初始化 Embedding 模型...");

        EmbeddingModel embeddingModel = OpenAiEmbeddingModel.builder()
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .apiKey("sk-b8d38f061041471e87feac324b69d5f8")
                .modelName("text-embedding-v4")
                .dimensions(1024)  // ← 添加这一行，强制输出 1024 维
                .logRequests(true)
                .logResponses(true)
                .build();

        this.vectorizationService = new VectorizationService(embeddingModel);

        System.out.println("✅ Embedding 模型初始化完成");
    }

    @Test
    public void testVectorizeAndStoreToChroma() {
        System.out.println("🔌 连接 Chroma...");

        ChromaEmbeddingStore chromaStore = ChromaEmbeddingStore.builder()
                .apiVersion(ChromaApiVersion.V2)
                .baseUrl("http://localhost:8000")
                .collectionName("law_cases")
                .build();
        System.out.println("✅ 连接成功");

        List<LawCaseEntity> cases = lawCaseRepository.findAll().stream()
                .limit(3)
                .toList();

        if (cases.isEmpty()) {
            System.out.println("❌ 数据库没有数据");
            return;
        }

        System.out.println("📚 找到 " + cases.size() + " 条案例");

        int successCount = 0;

        for (LawCaseEntity lawCase : cases) {
            try {
                System.out.println("\n--- 处理案例 ID: " + lawCase.getId() + " ---");
                System.out.println("标题: " + lawCase.getAlTitle());

                String content = lawCase.getVectorizationContent();
                if (content == null || content.isEmpty()) {
                    System.out.println("⚠️ 内容为空");
                    continue;
                }
                System.out.println("内容长度: " + content.length() + " 字符");

                float[] vector = this.vectorizationService.vectorizeCase(lawCase);
                if (vector == null) {
                    System.out.println("❌ 向量化失败");
                    continue;
                }
                System.out.println("✅ 向量化成功，维度: " + vector.length);

                Metadata metadata = Metadata.from("id", String.valueOf(lawCase.getId()));
                metadata.put("title", lawCase.getAlTitle());
                metadata.put("court", lawCase.getAlSlfyName() != null ? lawCase.getAlSlfyName() : "");
                metadata.put("causeOfAction", lawCase.getAlCaseSortName() != null ? lawCase.getAlCaseSortName() : "");

                TextSegment textSegment = TextSegment.from(content, metadata);
                Embedding embedding = Embedding.from(vector);

                chromaStore.add(embedding, textSegment);

                System.out.println("✅ 存入 Chroma 成功");
                successCount++;

            } catch (Exception e) {
                System.out.println("❌ 失败: " + e.getMessage());
                e.printStackTrace();
            }
        }

        System.out.println("\n完成: " + successCount + "/" + cases.size());
    }

    @Test
    public void testSearchFromChroma() {
        System.out.println("🔍 测试检索...");

        ChromaEmbeddingStore chromaStore = ChromaEmbeddingStore.builder()
                .apiVersion(ChromaApiVersion.V2)
                .baseUrl("http://localhost:8000")
                .collectionName("law_cases")
                .build();

        String queryText = "租客擅自转租，房东怎么维权";
        System.out.println("📝 查询: " + queryText);

        float[] queryVector = this.vectorizationService.vectorizeText(queryText);

        if (queryVector == null) {
            System.out.println("❌ 查询向量化失败");
            return;
        }

        Embedding queryEmbedding = Embedding.from(queryVector);

        EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(3)
                .build();

        EmbeddingSearchResult<TextSegment> searchResult = chromaStore.search(searchRequest);
        List<EmbeddingMatch<TextSegment>> results = searchResult.matches();

        System.out.println("📊 找到 " + results.size() + " 条:");
        for (EmbeddingMatch<TextSegment> result : results) {
            System.out.println("  相似度: " + result.score());
            String text = result.embedded().text();
            System.out.println("  内容: " + (text.length() > 100 ? text.substring(0, 100) : text));
        }
    }
}