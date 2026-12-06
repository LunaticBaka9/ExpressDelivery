package com.lunaticbaka.backend.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SiteNode {
    private String siteNo;
    private String siteName;
    private String siteType;
    private double coordX;
    private double coordY;
    /** 真实地图经纬度及坐标系预留扩展位 */
    private Double longitude;
    private Double latitude;
    private String coordType = "SIMULATED";
    private double demand;
    private double weight;
    private int priority;               // 1~3，数字越大优先级越高
    private int earliestMinute;         // 最早允许到达时间（分钟）
    private int latestMinute;           // 最晚允许到达时间（分钟）
    private double predictedServiceMin; // 预测配送/卸货耗时（分钟）

    public SiteNode(String siteNo, String siteName, String siteType) {
        this.siteNo = siteNo;
        this.siteName = siteName;
        this.siteType = siteType;
        this.coordType = "SIMULATED";
        this.priority = 1;
        this.earliestMinute = 0;
        this.latestMinute = 1440;
        this.predictedServiceMin = 10.0;
    }
}
