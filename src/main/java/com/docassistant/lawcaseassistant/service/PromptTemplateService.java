package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.dto.RetrievedCaseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 提示词模板服务
 * 负责构建用于LLM生成的提示词模板
 */
@Slf4j
@Service
public class PromptTemplateService {

    /**
     * 构建法律查询提示词
     *
     * @param query 用户查询
     * @param retrievedCases 检索到的案例列表
     * @return 完整的提示词
     */
    public String buildLegalQueryPrompt(String query, List<RetrievedCaseDto> retrievedCases) {
        log.debug("Building legal query prompt for {} cases", retrievedCases.size());

        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个专业的法律AI助手，基于以下检索到的相关法律案例，回答用户的法律问题。\n\n");
        prompt.append("用户问题：").append(query).append("\n\n");

        if (retrievedCases.isEmpty()) {
            prompt.append("未找到相关法律案例。\n\n");
        } else {
            prompt.append("相关法律案例（按相关性排序）：\n");
            for (int i = 0; i < retrievedCases.size(); i++) {
                RetrievedCaseDto caseDto = retrievedCases.get(i);
                prompt.append("\n案例 ").append(i + 1).append(":\n");
                appendCaseDetails(prompt, caseDto);
            }
            prompt.append("\n");
        }

        prompt.append("请基于以上案例，回答用户的问题。要求：\n");
        prompt.append("1. 引用相关案例的裁判要旨\n");
        prompt.append("2. 分析法律适用\n");
        prompt.append("3. 提供具体的法律建议\n");
        prompt.append("4. 语言专业、准确、简洁\n\n");
        prompt.append("回答：");

        return prompt.toString();
    }

    /**
     * 构建案例摘要提示词
     *
     * @param caseDto 案例DTO
     * @return 案例摘要提示词
     */
    public String buildCaseSummaryPrompt(RetrievedCaseDto caseDto) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请总结以下法律案例：\n\n");
        appendCaseDetails(prompt, caseDto);
        prompt.append("\n请提供：\n");
        prompt.append("1. 核心争议焦点\n");
        prompt.append("2. 主要法律适用\n");
        prompt.append("3. 裁判要旨摘要\n");
        prompt.append("4. 对类似案件的启示\n");
        return prompt.toString();
    }

    /**
     * 构建比较分析提示词
     *
     * @param cases 案例列表
     * @return 比较分析提示词
     */
    public String buildComparativeAnalysisPrompt(List<RetrievedCaseDto> cases) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请比较以下法律案例的异同点：\n\n");

        for (int i = 0; i < cases.size(); i++) {
            prompt.append("案例 ").append(i + 1).append(":\n");
            appendCaseDetails(prompt, cases.get(i));
            prompt.append("\n");
        }

        prompt.append("分析要点：\n");
        prompt.append("1. 事实相似性\n");
        prompt.append("2. 法律适用差异\n");
        prompt.append("3. 裁判结果比较\n");
        prompt.append("4. 对当前问题的启示\n");
        return prompt.toString();
    }

    /**
     * 构建包含历史对话的法律查询提示词
     *
     * @param query 当前查询
     * @param retrievedCases 检索到的案例列表
     * @param historyMessages 历史对话消息
     * @return 包含历史上下文的完整提示词
     */
    public String buildLegalQueryPromptWithHistory(String query,
                                                  List<RetrievedCaseDto> retrievedCases,
                                                  List<dev.langchain4j.data.message.ChatMessage> historyMessages) {
        log.debug("Building legal query prompt with {} history messages",
                 historyMessages != null ? historyMessages.size() : 0);

        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个专业的法律AI助手，基于以下检索到的相关法律案例和历史对话，回答用户的法律问题。\n\n");

        // 添加历史对话上下文（如果存在）
        if (historyMessages != null && !historyMessages.isEmpty()) {
            prompt.append("历史对话上下文：\n");
            for (dev.langchain4j.data.message.ChatMessage message : historyMessages) {
                String role = getMessageRole(message);
                String content = getMessageContent(message);
                prompt.append(role).append(": ").append(content).append("\n");
            }
            prompt.append("\n");
        }

        prompt.append("当前用户问题：").append(query).append("\n\n");

        if (retrievedCases.isEmpty()) {
            prompt.append("未找到相关法律案例。\n\n");
        } else {
            prompt.append("相关法律案例（按相关性排序）：\n");
            for (int i = 0; i < retrievedCases.size(); i++) {
                RetrievedCaseDto caseDto = retrievedCases.get(i);
                prompt.append("\n案例 ").append(i + 1).append(":\n");
                appendCaseDetails(prompt, caseDto);
            }
            prompt.append("\n");
        }

        prompt.append("请基于以上历史对话和案例，回答用户的当前问题。要求：\n");
        prompt.append("1. 理解历史对话的上下文\n");
        prompt.append("2. 引用相关案例的裁判要旨\n");
        prompt.append("3. 分析法律适用，考虑历史对话中已讨论的内容\n");
        prompt.append("4. 提供具体的法律建议\n");
        prompt.append("5. 语言专业、准确、简洁\n\n");
        prompt.append("回答：");

        return prompt.toString();
    }

    /**
     * 获取消息角色（用户、助手、系统）
     */
    private String getMessageRole(dev.langchain4j.data.message.ChatMessage message) {
        if (message instanceof dev.langchain4j.data.message.UserMessage) {
            return "用户";
        } else if (message instanceof dev.langchain4j.data.message.AiMessage) {
            return "助手";
        } else if (message instanceof dev.langchain4j.data.message.SystemMessage) {
            return "系统";
        } else {
            return "未知";
        }
    }

    /**
     * 获取消息内容
     */
    private String getMessageContent(dev.langchain4j.data.message.ChatMessage message) {
        // 临时使用toString()，后续修复API兼容性
        return message.toString();
    }

    /**
     * 向提示词中添加案例详情
     */
    private void appendCaseDetails(StringBuilder prompt, RetrievedCaseDto caseDto) {
        prompt.append("标题：").append(caseDto.getTitle()).append("\n");
        prompt.append("审理法院：").append(caseDto.getCourt()).append("\n");
        prompt.append("案由：").append(caseDto.getCauseOfAction()).append("\n");

        if (caseDto.getJudgmentDate() != null) {
            prompt.append("裁判日期：").append(caseDto.getJudgmentDate().toLocalDate()).append("\n");
        }

        if (caseDto.getSimilarityScore() != null) {
            prompt.append("相似度：").append(String.format("%.2f", caseDto.getSimilarityScore())).append("\n");
        }

        if (caseDto.getSummary() != null && !caseDto.getSummary().isEmpty()) {
            prompt.append("裁判要旨：").append(caseDto.getSummary()).append("\n");
        }

        if (caseDto.getBasicFacts() != null && !caseDto.getBasicFacts().isEmpty()) {
            String abbreviatedFacts = abbreviateText(caseDto.getBasicFacts(), 300);
            prompt.append("基本案情：").append(abbreviatedFacts).append("\n");
        }

        if (caseDto.getKeyPoints() != null && !caseDto.getKeyPoints().isEmpty()) {
            prompt.append("关键点：").append(String.join("；", caseDto.getKeyPoints())).append("\n");
        }

        if (caseDto.getJudgmentResult() != null && !caseDto.getJudgmentResult().isEmpty()) {
            prompt.append("裁判结果：").append(caseDto.getJudgmentResult()).append("\n");
        }

        if (caseDto.getLegalBasis() != null && !caseDto.getLegalBasis().isEmpty()) {
            prompt.append("法律依据：").append(caseDto.getLegalBasis()).append("\n");
        }
    }

    /**
     * 缩写文本，避免提示词过长
     */
    private String abbreviateText(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "... [内容截断]";
    }
}