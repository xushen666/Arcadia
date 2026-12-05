package com.arcadia.catalog.entity;
import com.baomidou.mybatisplus.annotation.*;
import java.time.*;
import java.math.BigDecimal;
// AI 辅助生成（S4.2）：对应冻结数据字典；不直接作为 HTTP 响应。
@TableName("games")
public class Game {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String shortDescription;
    private String description;
    private String developer;
    private String publisher;
    private LocalDate releaseDate;
    private BigDecimal originalPrice;
    private String platforms;
    private String languages;
    private String minimumRequirements;
    private String recommendedRequirements;
    private Integer featuredSort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDeveloper() { return developer; }
    public void setDeveloper(String developer) { this.developer = developer; }
    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }
    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }
    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }
    public String getPlatforms() { return platforms; }
    public void setPlatforms(String platforms) { this.platforms = platforms; }
    public String getLanguages() { return languages; }
    public void setLanguages(String languages) { this.languages = languages; }
    public String getMinimumRequirements() { return minimumRequirements; }
    public void setMinimumRequirements(String minimumRequirements) { this.minimumRequirements = minimumRequirements; }
    public String getRecommendedRequirements() { return recommendedRequirements; }
    public void setRecommendedRequirements(String recommendedRequirements) { this.recommendedRequirements = recommendedRequirements; }
    public Integer getFeaturedSort() { return featuredSort; }
    public void setFeaturedSort(Integer featuredSort) { this.featuredSort = featuredSort; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
