package com.lunaticbaka.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@TableName("users")
public class User implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 用户名
     */
    @NotBlank(message = "用户名不能为空")   
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 手机号
     */
    @NotBlank(message = "手机号不能为空")
    private String phone;

    /**
     * 角色（ADMIN / CUSTOMER / COURIER / MERCHANT）
     */
    private String role;

    /**
     * 商家账号显式关联的商家 ID，仅 MERCHANT 使用；不能通过用户名或商家名称猜测关联。
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long merchantId;

    /**
     * 默认收货地址
     */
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
     * 头像
     */
    private String avatar;

    /**
     * 个性签名
     */
    private String signature;

    /**
     * 状态（1-正常，0-禁用）
     */
    private Integer status;

    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;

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
