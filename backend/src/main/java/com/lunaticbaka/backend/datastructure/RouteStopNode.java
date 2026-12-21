package com.lunaticbaka.backend.datastructure;

import com.lunaticbaka.backend.dto.plan.RouteStopNodeDto;

import java.util.ArrayList;
import java.util.List;

/**
 * 双向链表停靠节点（RouteStopNode）
 *
 * <p>显式维护前驱指针 {@code prev} 与后继指针 {@code next}，同时承载配送站点属性及沿链路动态累加的
 * 里程、耗时、到达时间与载重变化，支持与外部传输对象 {@link RouteStopNodeDto} 双向转换。
 */
public class RouteStopNode {

    private final String siteNo;
    private String siteName;
    private String siteType;
    private double weight;
    private int priority;
    private int earliestMinute;
    private int latestMinute;
    private double serviceMin;

    // 沿链表评估产生的动态路段与累计指标
    private double legDistance;
    private double legTimeMin;
    private double cumulativeDistance;
    private double cumulativeLoad;
    private double arrivalTimeMin;
    private double departureTimeMin;
    private List<String> legPath = new ArrayList<>();

    // 显式双向链表指针（同包内由 DeliveryRouteLinkedList 维护，外部只读）
    RouteStopNode prev;
    RouteStopNode next;

    public RouteStopNode(String siteNo, String siteName, String siteType) {
        if (siteNo == null || siteNo.isBlank()) {
            throw new IllegalArgumentException("站点编号不能为空");
        }
        this.siteNo = siteNo.trim();
        this.siteName = (siteName == null || siteName.isBlank()) ? this.siteNo : siteName.trim();
        this.siteType = (siteType == null || siteType.isBlank()) ? "DELIVERY_POINT" : siteType.trim();
        this.priority = 1;
        this.earliestMinute = 0;
        this.latestMinute = 1440;
        this.serviceMin = 10.0;
    }

    public static RouteStopNode fromDto(RouteStopNodeDto dto) {
        if (dto == null) {
            throw new IllegalArgumentException("RouteStopNodeDto 不能为空");
        }
        RouteStopNode node = new RouteStopNode(dto.getSiteNo(), dto.getSiteName(), dto.getSiteType());
        node.setWeight(dto.getWeight() != null ? dto.getWeight() : 0.0);
        node.setPriority(dto.getPriority() != null ? dto.getPriority() : 1);
        node.setLegDistance(dto.getLegDistance() != null ? dto.getLegDistance() : 0.0);
        node.setLegTimeMin(dto.getLegTimeMin() != null ? dto.getLegTimeMin() : 0.0);
        node.setCumulativeDistance(dto.getCumulativeDistance() != null ? dto.getCumulativeDistance() : 0.0);
        node.setCumulativeLoad(dto.getCumulativeLoad() != null ? dto.getCumulativeLoad() : 0.0);
        node.setArrivalTimeMin(dto.getArrivalTimeMin() != null ? dto.getArrivalTimeMin() : 0.0);
        node.setDepartureTimeMin(dto.getDepartureTimeMin() != null ? dto.getDepartureTimeMin() : 0.0);
        if (dto.getLegPath() != null) {
            node.setLegPath(new ArrayList<>(dto.getLegPath()));
        }
        return node;
    }

    public RouteStopNodeDto toDto(int orderIndex) {
        RouteStopNodeDto dto = new RouteStopNodeDto();
        dto.setOrderIndex(orderIndex);
        dto.setSiteNo(this.siteNo);
        dto.setSiteName(this.siteName);
        dto.setSiteType(this.siteType);
        dto.setPrevSiteNo(this.prev != null ? this.prev.siteNo : null);
        dto.setNextSiteNo(this.next != null ? this.next.siteNo : null);
        dto.setWeight(this.weight);
        dto.setPriority(this.priority);
        dto.setLegDistance(this.legDistance);
        dto.setLegTimeMin(this.legTimeMin);
        dto.setCumulativeDistance(this.cumulativeDistance);
        dto.setCumulativeLoad(this.cumulativeLoad);
        dto.setArrivalTimeMin(this.arrivalTimeMin);
        dto.setDepartureTimeMin(this.departureTimeMin);
        dto.setLegPath(new ArrayList<>(this.legPath));
        return dto;
    }

    public String getSiteNo() {
        return siteNo;
    }

    public String getSiteName() {
        return siteName;
    }

    public void setSiteName(String siteName) {
        this.siteName = siteName;
    }

    public String getSiteType() {
        return siteType;
    }

    public void setSiteType(String siteType) {
        this.siteType = siteType;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public int getEarliestMinute() {
        return earliestMinute;
    }

    public void setEarliestMinute(int earliestMinute) {
        this.earliestMinute = earliestMinute;
    }

    public int getLatestMinute() {
        return latestMinute;
    }

    public void setLatestMinute(int latestMinute) {
        this.latestMinute = latestMinute;
    }

    public double getServiceMin() {
        return serviceMin;
    }

    public void setServiceMin(double serviceMin) {
        this.serviceMin = serviceMin;
    }

    public double getLegDistance() {
        return legDistance;
    }

    public void setLegDistance(double legDistance) {
        this.legDistance = legDistance;
    }

    public double getLegTimeMin() {
        return legTimeMin;
    }

    public void setLegTimeMin(double legTimeMin) {
        this.legTimeMin = legTimeMin;
    }

    public double getCumulativeDistance() {
        return cumulativeDistance;
    }

    public void setCumulativeDistance(double cumulativeDistance) {
        this.cumulativeDistance = cumulativeDistance;
    }

    public double getCumulativeLoad() {
        return cumulativeLoad;
    }

    public void setCumulativeLoad(double cumulativeLoad) {
        this.cumulativeLoad = cumulativeLoad;
    }

    public double getArrivalTimeMin() {
        return arrivalTimeMin;
    }

    public void setArrivalTimeMin(double arrivalTimeMin) {
        this.arrivalTimeMin = arrivalTimeMin;
    }

    public double getDepartureTimeMin() {
        return departureTimeMin;
    }

    public void setDepartureTimeMin(double departureTimeMin) {
        this.departureTimeMin = departureTimeMin;
    }

    public List<String> getLegPath() {
        return legPath;
    }

    public void setLegPath(List<String> legPath) {
        this.legPath = legPath == null ? new ArrayList<>() : legPath;
    }

    public RouteStopNode getPrev() {
        return prev;
    }

    public RouteStopNode getNext() {
        return next;
    }
}
