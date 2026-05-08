package com.docassistant.lawcaseassistant.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 法律案例实体类
 * 对应数据库表: dwd_cpws_anli (案例主表)
 *
 * 包含案例的详细信息，如标题、案由、法院、裁判日期、裁判要旨等
 */
@Data
@Entity
@Table(name = "dwd_cpws_anli")
public class LawCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 目标标识（1-指导案例，2-参考案例等）
     */
    @Column(name = "target")
    private Integer target;

    /**
     * 案例唯一ID（加密字符串）
     */
    @Column(name = "al_id")
    private String alId;

    /**
     * 案例类型（01-民事，02-刑事，03-行政等）
     */
    @Column(name = "al_type")
    private String alType;

    /**
     * 案例状态（01-有效，02-失效等）
     */
    @Column(name = "al_status")
    private String alStatus;

    /**
     * 发布日期
     */
    @Column(name = "al_fb_date")
    private String alFbDate;

    /**
     * 案例编号（如：2011-18-2-123-001）
     */
    @Column(name = "al_no")
    private String alNo;

    /**
     * 案例标题
     */
    @Column(name = "al_title", columnDefinition = "TEXT")
    private String alTitle;

    /**
     * 案由分类ID
     */
    @Column(name = "al_case_sort_id")
    private String alCaseSortId;

    /**
     * 案由分类名称（如：中介合同纠纷）
     */
    @Column(name = "al_case_sort_name")
    private String alCaseSortName;

    /**
     * 案件分类ID
     */
    @Column(name = "al_sort_id")
    private String alSortId;

    /**
     * 案件分类名称（如：民事）
     */
    @Column(name = "al_sort_name")
    private String alSortName;

    /**
     * 审理法院ID
     */
    @Column(name = "al_slfy_id")
    private String alSlfyId;

    /**
     * 审理法院名称（如：上海市第二中级人民法院）
     */
    @Column(name = "al_slfy_name")
    private String alSlfyName;

    /**
     * 裁判日期（格式：YYYY.MM.DD）
     */
    @Column(name = "al_zs_date")
    private String alZsDate;

    /**
     * 审判年份
     */
    @Column(name = "al_spnf")
    private String alSpnf;

    /**
     * 案字号（如：(2009)沪二中民二(民)终字第1508号）
     */
    @Column(name = "al_ajzh")
    private String alAjzh;

    /**
     * 审理程序ID
     */
    @Column(name = "al_slcx_id")
    private String alSlcxId;

    /**
     * 审理程序名称（如：二审、死刑复核等）
     */
    @Column(name = "al_slcx_name")
    private String alSlcxName;

    /**
     * 裁判要旨（核心内容，用于向量化检索）
     */
    @Column(name = "al_cpyz", columnDefinition = "TEXT")
    private String alCpyz;

    /**
     * 关键词（JSON数组格式，如：["民事", "居间合同", "二手房买卖", "违约"]）
     */
    @Column(name = "al_keyword", columnDefinition = "TEXT")
    private String alKeyword;

    /**
     * 法院级别ID
     */
    @Column(name = "al_fyjb_id")
    private String alFyjbId;

    /**
     * 法院级别名称
     */
    @Column(name = "al_fyjb_name")
    private String alFyjbName;

    /**
     * 基本案情（案件事实）
     */
    @Column(name = "al_jbaq", columnDefinition = "TEXT")
    private String alJbaq;

    /**
     * 裁判结果
     */
    @Column(name = "al_cpjg", columnDefinition = "TEXT")
    private String alCpjg;

    /**
     * 裁判理由
     */
    @Column(name = "al_cply", columnDefinition = "TEXT")
    private String alCply;

    /**
     * 关联索引（相关法律法规）
     */
    @Column(name = "al_glsy", columnDefinition = "TEXT")
    private String alGlsy;

    /**
     * 案例信息（综合信息）
     */
    @Column(name = "al_infos", columnDefinition = "TEXT")
    private String alInfos;

    /**
     * 入库时间
     */
    @Column(name = "al_rk_time")
    private String alRkTime;

    /**
     * 条数ID
     */
    @Column(name = "al_ts")
    private String alTs;

    /**
     * 条数名称
     */
    @Column(name = "al_ts_name")
    private String alTsName;

    /**
     * AI评分
     */
    @Column(name = "ai_score")
    private Integer aiScore;

    /**
     * 更新时间
     */
    @Column(name = "update_time")
    private LocalDateTime updateTime;

    /**
     * 向量化状态（是否已向量化）
     */
    @Column(name = "is_vectorized")
    private Boolean isVectorized = false;

    /**
     * 创建时间
     */
    @Column(name = "create_time")
    private LocalDateTime createTime;

    /**
     * 默认构造函数（JPA要求）
     */
    public LawCaseEntity() {
    }

    /**
     * 获取用于向量化的文本内容（裁判要旨 + 基本案情）
     */
    public String getVectorizationContent() {
        StringBuilder content = new StringBuilder();
        if (alCpyz != null && !alCpyz.trim().isEmpty()) {
            content.append(alCpyz.trim()).append(" ");
        }
        if (alJbaq != null && !alJbaq.trim().isEmpty()) {
            content.append(alJbaq.trim());
        }
        return content.toString().trim();
    }

    /**
     * 获取格式化后的裁判日期
     */
    public String getFormattedJudgmentDate() {
        if (alZsDate == null || alZsDate.isEmpty()) {
            return "";
        }
        // 将 YYYY.MM.DD 格式转换为 YYYY-MM-DD
        return alZsDate.replace('.', '-');
    }

    /**
     * 获取关键词列表（解析JSON数组）
     */
    public String[] getKeywordsArray() {
        if (alKeyword == null || alKeyword.isEmpty()) {
            return new String[0];
        }
        try {
            // 简单的JSON数组解析，格式如：["民事", "居间合同"]
            String cleanStr = alKeyword.replaceAll("[\\[\\]\"]", "");
            return cleanStr.split(",");
        } catch (Exception e) {
            return new String[0];
        }
    }
}