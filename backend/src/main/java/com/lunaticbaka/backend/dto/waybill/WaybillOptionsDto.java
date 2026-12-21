package com.lunaticbaka.backend.dto.waybill;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** 内部页面所需的轻量选项，不包含密码、Token、手机号或地址。 */
public record WaybillOptionsDto(
        List<StationDto> stations,
        List<UserOptionDto> customers,
        List<UserOptionDto> couriers,
        List<MerchantOptionDto> merchants
) {
    public record StationDto(String id, String name, String type, Long referenceId) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record UserOptionDto(Long id, String username, Long merchantId) {
    }

    public record MerchantOptionDto(Long id, String name) {
    }
}
