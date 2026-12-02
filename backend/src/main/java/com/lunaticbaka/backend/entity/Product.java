package com.lunaticbaka.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("products")
public class Product implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属商家ID
     */
    @NotNull(message = "所属商家ID不能为空")
    private Long merchantId;

    /**
     * 商品名称
     */
    @NotBlank(message = "商品名称不能为空")
    private String name;

    /**
     * 商品分类（如生鲜、日用、数码、医药等）
     */
    private String category;

    /**
     * 商品单价
     */
    private BigDecimal price;

    /**
     * 单件重量（kg，用于车辆载重约束计算）
     */
    private Double weight;

    /**
     * 单件体积（m³，用于车辆容积约束计算）
     */
    private Double volume;

    /**
     * 库存数量
     */
    private Integer stock;

    /**
     * 默认配送优先级（1-普通，2-优先，3-加急）
     */
    private Integer priorityLevel;

    /**
     * 商品描述
     */
    private String description;

    /**
     * 状态（1-上架，0-下架）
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
