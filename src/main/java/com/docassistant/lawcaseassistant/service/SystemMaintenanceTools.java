package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import com.docassistant.lawcaseassistant.repository.LawCaseRepository;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 系统维护工具类，供LLM Agent调用
 * 提供检查案例更新、获取更新详情、同步向量库的能力
 */
@Slf4j
@Component
public class SystemMaintenanceTools {

    private final LawCaseRepository lawCaseRepository;
    private final BatchVectorizationService batchVectorizationService;
    private volatile boolean toolExecuted = false;

    @Autowired
    public SystemMaintenanceTools(LawCaseRepository lawCaseRepository,
                                  BatchVectorizationService batchVectorizationService) {
        this.lawCaseRepository = lawCaseRepository;
        this.batchVectorizationService = batchVectorizationService;
    }

    public boolean isToolExecuted() {
        return toolExecuted;
    }

    public void resetToolExecuted() {
        this.toolExecuted = false;
    }

    @Tool("检查法律案例库中是否有未同步到向量库的新案例，返回未向量化的案例数量")
    public String checkCaseUpdates() {
        toolExecuted = true;
        log.info("Tool called: checkCaseUpdates");
        long count = lawCaseRepository.countByIsVectorizedFalse();
        if (count == 0) {
            return "当前没有未向量化的新案例，案例库与向量库保持一致。";
        }
        return String.format("发现 %d 条未向量化的新案例，需要同步到Chroma向量数据库。", count);
    }

    @Tool("获取未向量化案例的详细信息列表，包括案例ID、标题和更新时间，最多返回20条")
    public String getUpdateDetails() {
        toolExecuted = true;
        log.info("Tool called: getUpdateDetails");
        List<LawCaseEntity> cases = lawCaseRepository.findByIsVectorizedFalse(
                PageRequest.of(0, 20)).getContent();

        if (cases.isEmpty()) {
            return "当前没有未向量化的新案例。";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("未向量化案例列表（共").append(cases.size()).append("条）：\n");
        for (LawCaseEntity c : cases) {
            String time = c.getUpdateTime() != null
                    ? c.getUpdateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    : "未知";
            sb.append("  - ID: ").append(c.getId())
                    .append(", 标题: ").append(c.getAlTitle() != null ? c.getAlTitle() : "无")
                    .append(", 更新时间: ").append(time)
                    .append("\n");
        }
        return sb.toString();
    }

    @Tool("将未向量化的新案例同步到Chroma向量数据库，执行增量向量化")
    public String syncToChroma() {
        toolExecuted = true;
        log.info("Tool called: syncToChroma");
        long count = lawCaseRepository.countByIsVectorizedFalse();
        if (count == 0) {
            return "没有需要同步的新案例，向量库已是最新状态。";
        }

        log.info("Starting sync of {} unvectorized cases to Chroma", count);
        BatchVectorizationService.BatchVectorizationResult result =
                batchVectorizationService.batchVectorizeAllCases();

        return String.format("同步完成！总计 %d 条案例，成功 %d 条，失败 %d 条，耗时 %d 毫秒。",
                result.getTotalCases(), result.getSuccessCount(),
                result.getFailureCount(), result.getElapsedTimeMs());
    }
}
