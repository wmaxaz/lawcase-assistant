package com.docassistant.lawcaseassistant.repository;

import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 法律案例数据访问接口
 * 对应实体类: LawCaseEntity (dwd_cpws_anli表)
 *
 * 提供案例的增删改查及复杂查询功能
 */
@Repository
public interface LawCaseRepository extends JpaRepository<LawCaseEntity, Long> {

    /**
     * 根据案例唯一ID查找案例
     * @param alId 案例唯一ID（加密字符串）
     * @return 案例实体
     */
    Optional<LawCaseEntity> findByAlId(String alId);

    /**
     * 根据案例编号查找案例
     * @param alNo 案例编号（如：2011-18-2-123-001）
     * @return 案例实体
     */
    Optional<LawCaseEntity> findByAlNo(String alNo);

    /**
     * 根据案例标题关键词模糊查询（分页）
     * @param titleKeyword 标题关键词
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlTitleContainingIgnoreCase(String titleKeyword, Pageable pageable);

    /**
     * 根据案由分类ID查询案例（分页）
     * @param caseSortId 案由分类ID
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlCaseSortId(String caseSortId, Pageable pageable);

    /**
     * 根据案由分类名称查询案例（分页）
     * @param caseSortName 案由分类名称
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlCaseSortName(String caseSortName, Pageable pageable);

    /**
     * 根据审理法院名称查询案例（分页）
     * @param courtName 法院名称
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlSlfyName(String courtName, Pageable pageable);

    /**
     * 根据案例类型查询案例（分页）
     * @param alType 案例类型（01-民事，02-刑事等）
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlType(String alType, Pageable pageable);

    /**
     * 根据目标标识查询案例（分页）
     * @param target 目标标识（1-指导案例，2-参考案例等）
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByTarget(Integer target, Pageable pageable);

    /**
     * 根据裁判年份查询案例（分页）
     * @param year 裁判年份（如：2009, 2010）
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlSpnf(String year, Pageable pageable);

    /**
     * 根据审理程序查询案例（分页）
     * @param procedureName 审理程序名称（如：二审、死刑复核等）
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlSlcxName(String procedureName, Pageable pageable);

    /**
     * 根据创建时间范围查询案例（分页）
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByCreateTimeBetween(LocalDateTime startTime, LocalDateTime endTime, Pageable pageable);

    /**
     * 根据案由分类和法院名称组合查询（分页）
     * @param caseSortName 案由分类名称
     * @param courtName 法院名称
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlCaseSortNameAndAlSlfyName(String caseSortName, String courtName, Pageable pageable);

    /**
     * 根据案由分类和裁判年份组合查询（分页）
     * @param caseSortName 案由分类名称
     * @param year 裁判年份
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    Page<LawCaseEntity> findByAlCaseSortNameAndAlSpnf(String caseSortName, String year, Pageable pageable);

    /**
     * 获取所有案由分类列表（去重）
     * @return 案由分类名称列表
     */
    @Query("SELECT DISTINCT l.alCaseSortName FROM LawCaseEntity l WHERE l.alCaseSortName IS NOT NULL AND l.alCaseSortName <> '' ORDER BY l.alCaseSortName")
    List<String> findAllCaseSortNames();

    /**
     * 获取所有法院名称列表（去重）
     * @return 法院名称列表
     */
    @Query("SELECT DISTINCT l.alSlfyName FROM LawCaseEntity l WHERE l.alSlfyName IS NOT NULL AND l.alSlfyName <> '' ORDER BY l.alSlfyName")
    List<String> findAllCourtNames();

    /**
     * 获取所有裁判年份列表（去重）
     * @return 裁判年份列表
     */
    @Query("SELECT DISTINCT l.alSpnf FROM LawCaseEntity l WHERE l.alSpnf IS NOT NULL AND l.alSpnf <> '' ORDER BY l.alSpnf DESC")
    List<String> findAllJudgmentYears();

    /**
     * 获取所有审理程序列表（去重）
     * @return 审理程序列表
     */
    @Query("SELECT DISTINCT l.alSlcxName FROM LawCaseEntity l WHERE l.alSlcxName IS NOT NULL AND l.alSlcxName <> '' ORDER BY l.alSlcxName")
    List<String> findAllProcedureNames();

    /**
     * 根据关键词JSON数组查询包含特定关键词的案例（分页）
     * @param keyword 关键词
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    @Query("SELECT l FROM LawCaseEntity l WHERE l.alKeyword LIKE %:keyword%")
    Page<LawCaseEntity> findByKeywordContaining(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 获取案例数量统计
     * @return 总案例数
     */
    @Query("SELECT COUNT(l) FROM LawCaseEntity l")
    long countAllCases();

    /**
     * 按案由分类统计案例数量
     * @return 案由分类及其案例数量
     */
    @Query("SELECT l.alCaseSortName, COUNT(l) FROM LawCaseEntity l WHERE l.alCaseSortName IS NOT NULL AND l.alCaseSortName <> '' GROUP BY l.alCaseSortName ORDER BY COUNT(l) DESC")
    List<Object[]> countCasesByCaseSort();

    /**
     * 按法院统计案例数量
     * @return 法院及其案例数量
     */
    @Query("SELECT l.alSlfyName, COUNT(l) FROM LawCaseEntity l WHERE l.alSlfyName IS NOT NULL AND l.alSlfyName <> '' GROUP BY l.alSlfyName ORDER BY COUNT(l) DESC")
    List<Object[]> countCasesByCourt();

    /**
     * 按裁判年份统计案例数量
     * @return 年份及其案例数量
     */
    @Query("SELECT l.alSpnf, COUNT(l) FROM LawCaseEntity l WHERE l.alSpnf IS NOT NULL AND l.alSpnf <> '' GROUP BY l.alSpnf ORDER BY l.alSpnf DESC")
    List<Object[]> countCasesByYear();

    /**
     * 查询最近添加的案例（分页）
     * @param pageable 分页参数
     * @return 最近案例分页列表
     */
    Page<LawCaseEntity> findAllByOrderByCreateTimeDesc(Pageable pageable);

    /**
     * 查询最近更新的案例（分页）
     * @param pageable 分页参数
     * @return 最近更新案例分页列表
     */
    Page<LawCaseEntity> findAllByOrderByUpdateTimeDesc(Pageable pageable);

    /**
     * 根据裁判日期范围查询案例（分页）
     * 注意：alZsDate字段为字符串格式（YYYY.MM.DD），需要特殊处理
     * @param startDate 开始日期（格式：YYYY.MM.DD）
     * @param endDate 结束日期（格式：YYYY.MM.DD）
     * @param pageable 分页参数
     * @return 案例分页列表
     */
    @Query("SELECT l FROM LawCaseEntity l WHERE l.alZsDate >= :startDate AND l.alZsDate <= :endDate")
    Page<LawCaseEntity> findByJudgmentDateBetween(@Param("startDate") String startDate, @Param("endDate") String endDate, Pageable pageable);

    /**
     * 根据AI评分查询高质量案例（分页）
     * @param minScore 最低AI评分
     * @param pageable 分页参数
     * @return 高质量案例分页列表
     */
    Page<LawCaseEntity> findByAiScoreGreaterThanEqual(Integer minScore, Pageable pageable);

    /**
     * 查询未向量化的案例（分页）
     * @param pageable 分页参数
     * @return 未向量化案例分页列表
     */
    Page<LawCaseEntity> findByIsVectorizedFalse(Pageable pageable);

    /**
     * 统计未向量化的案例数量
     * @return 未向量化案例数量
     */
    long countByIsVectorizedFalse();
}