package com.bookmgt.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BookForm {
    @NotBlank(message = "请填写书名")
    @Size(max = 100, message = "书名不能超过 100 字")
    private String title;

    @Size(max = 100, message = "作者不能超过 100 字")
    private String author;

    @NotNull(message = "请选择分类")
    private Long categoryId;

    @NotNull(message = "请选择成色")
    @Min(value = 1, message = "请选择正确的成色")
    @Max(value = 5, message = "请选择正确的成色")
    private Integer conditionLevel;

    @Size(max = 1000, message = "简介不能超过 1000 字")
    private String description;
}
