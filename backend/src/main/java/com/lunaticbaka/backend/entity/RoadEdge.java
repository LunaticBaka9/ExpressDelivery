package com.lunaticbaka.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 双向无向道路实体：用于持久化配送中心与配送点之间的路网连线及通车状态。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("road_edges")
public class RoadEdge implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属配送中心ID
     */
    private Long centerId;

    /**
     * 端点 A 站点编号（如 DC-01 / M1）
     */
    @NotBlank(message = "起点站点编号不能为空")
    private String fromSiteNo;

    /**
     * 端点 B 站点编号
     */
    @NotBlank(message = "终点站点编号不能为空")
    private String toSiteNo;

    /**
     * 路段距离（km）
     */
    @NotNull(message = "路段距离不能为空")
    @Positive(message = "路段距离必须大于 0")
    private Double distance;

    /**
     * 基准通行耗时（分钟）
     */
    private Double baseTimeMin;

    /**
     * 通车状态（1-通车，0-封路/不可通行）
     */
    private Integer status;

    /**
     * 道路等级（预留真实道路扩展位：HIGHWAY/ARTERIAL/SECONDARY/LOCAL/NORMAL）
     */
    private String roadLevel;

    /**
     * 路段拥堵系数（预留真实路况扩展位，默认 1.0）
     */
    private Double trafficFactor;

    /**
     * 路线几何折线点串 JSON（预留真实地图轨迹扩展位，如 [[x1,y1],[x2,y2]]）
     */
    private String geometryJson;

    /**
     * 备注
     */
    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
