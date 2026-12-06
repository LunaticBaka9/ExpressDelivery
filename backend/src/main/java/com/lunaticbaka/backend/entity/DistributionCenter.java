package com.lunaticbaka.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("distribution_centers")
public class DistributionCenter implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 配送中心名称
     */
    @NotBlank(message = "配送中心名称不能为空")
    private String name;

    /**
     * 配送中心编码（如 DC-01）
     */
    private String code;

    /**
     * 详细地址
     */
    @NotBlank(message = "配送中心地址不能为空")
    private String address;

    /**
     * 模拟路网 X 坐标
     */
    private Double coordX;

    /**
     * 模拟路网 Y 坐标
     */
    private Double coordY;

    /**
     * 真实地图经度（预留扩展位，暂不落库以兼容现有表结构）
     */
    @TableField(exist = false)
    private Double longitude;

    /**
     * 真实地图纬度（预留扩展位，暂不落库以兼容现有表结构）
     */
    @TableField(exist = false)
    private Double latitude;

    /**
     * 坐标系类型（SIMULATED / WGS84 / GCJ02，预留扩展位）
     */
    @TableField(exist = false)
    private String coordType;

    /**
     * 最大仓储容量（件）
     */
    private Integer maxCapacity;

    /**
     * 可用配送车辆数
     */
    private Integer vehicleCount;

    /**
     * 单车默认最大载重（kg）
     */
    private Double defaultVehicleLoad;

    /**
     * 营业开始时间（如 08:00）
     */
    private String openTime;

    /**
     * 营业结束时间（如 22:00）
     */
    private String closeTime;

    /**
     * 负责人电话
     */
    private String contactPhone;

    /**
     * 状态（1-运营中，0-停用）
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
