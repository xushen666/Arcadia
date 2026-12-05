package com.arcadia.catalog.dto;
import com.arcadia.catalog.enums.*;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.HashSet;
import java.util.Set;
// AI 辅助生成（S4.2）：区分缺失字段与显式 null；不绑定持久化实体。
public class CreateGameDTO {
    private final Set<String> present = new HashSet<>();
    public boolean has(String field) { return present.contains(field); }
    public boolean empty() { return present.isEmpty(); }
    private String name;
    public String getName() { return name; }
    @JsonSetter("name") public void setName(String value) { name=value; present.add("name"); }
    private String shortDescription;
    public String getShortDescription() { return shortDescription; }
    @JsonSetter("shortDescription") public void setShortDescription(String value) { shortDescription=value; present.add("shortDescription"); }
    private String description;
    public String getDescription() { return description; }
    @JsonSetter("description") public void setDescription(String value) { description=value; present.add("description"); }
    private String developer;
    public String getDeveloper() { return developer; }
    @JsonSetter("developer") public void setDeveloper(String value) { developer=value; present.add("developer"); }
    private String publisher;
    public String getPublisher() { return publisher; }
    @JsonSetter("publisher") public void setPublisher(String value) { publisher=value; present.add("publisher"); }
    private String releaseDate;
    public String getReleaseDate() { return releaseDate; }
    @JsonSetter("releaseDate") public void setReleaseDate(String value) { releaseDate=value; present.add("releaseDate"); }
    private String originalPrice;
    public String getOriginalPrice() { return originalPrice; }
    @JsonSetter("originalPrice") public void setOriginalPrice(String value) { originalPrice=value; present.add("originalPrice"); }
    private String platforms;
    public String getPlatforms() { return platforms; }
    @JsonSetter("platforms") public void setPlatforms(String value) { platforms=value; present.add("platforms"); }
    private String languages;
    public String getLanguages() { return languages; }
    @JsonSetter("languages") public void setLanguages(String value) { languages=value; present.add("languages"); }
    private String minimumRequirements;
    public String getMinimumRequirements() { return minimumRequirements; }
    @JsonSetter("minimumRequirements") public void setMinimumRequirements(String value) { minimumRequirements=value; present.add("minimumRequirements"); }
    private String recommendedRequirements;
    public String getRecommendedRequirements() { return recommendedRequirements; }
    @JsonSetter("recommendedRequirements") public void setRecommendedRequirements(String value) { recommendedRequirements=value; present.add("recommendedRequirements"); }
    private Integer featuredSort;
    public Integer getFeaturedSort() { return featuredSort; }
    @JsonSetter("featuredSort") public void setFeaturedSort(Integer value) { featuredSort=value; present.add("featuredSort"); }
}
