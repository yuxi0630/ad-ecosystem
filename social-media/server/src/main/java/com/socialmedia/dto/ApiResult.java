package com.socialmedia.dto;

public record ApiResult<T>(String code, String message, T data) {
    public static <T> ApiResult<T> success(T data) {
        return new ApiResult<>("SUCCESS", "操作成功", data);
    }
}

