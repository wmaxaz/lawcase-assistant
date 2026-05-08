package com.docassistant.lawcaseassistant.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 检索到的案例信息DTO
 * 用于在RAG响应中返回检索到的相似案例详情
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedCaseDto {

    /**
     * 案例ID（数据库主键）
     */
    private Long id;

    /**
     * 案例标题
     */
    private String title;

    /**
     * 审理法院
     */
    private String court;

    /**
     * 案由（案件类型）
     */
    private String causeOfAction;

    /**
     * 裁判日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime judgmentDate;

    /**
     * 向量相似度得分（0.0-1.0）
     */
    private Double similarityScore;

    /**
     * 案例摘要（裁判要旨）
     */
    private String summary;

    /**
     * 关键法律点（从案例中提取）
     */
    private List<String> keyPoints;

    /**
     * 基本案情
     */
    private String basicFacts;

    /**
     * 裁判结果
     */
    private String judgmentResult;

    /**
     * 法律依据
     */
    private String legalBasis;
}