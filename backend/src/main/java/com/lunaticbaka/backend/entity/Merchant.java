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
@TableName("merchants")
public class Merchant implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联配送中心ID
     */
    private Long centerId;

    /**
     * 商家名称
     */
    @NotBlank(message = "商家名称不能为空")
    private String name;

    /**
     * 联系人姓名
     */
    private String contactName;

    /**
     * 联系电话
     */
    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    /**
     * 商家地址
     */
    @NotBlank(message = "商家地址不能为空")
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
     * 商家优先级（1-普通，2-重点，3-VIP）
     */
    private Integer priorityLevel;

    /**
     * 营业时间段（如 08:00-21:00）
     */
    private String businessHours;

    /**
     * 状态（1-正常营业，0-休息/停用）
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
