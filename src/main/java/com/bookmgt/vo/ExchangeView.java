package com.bookmgt.vo;

import com.bookmgt.entity.BookExchange;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ExchangeView extends BookExchange {
    private String applicantBookTitle;
    private String applicantBookCoverUrl;
    private String targetBookTitle;
    private String targetBookCoverUrl;
    private String applicantName;
    private String applicantPhone;
    private String ownerName;
    private String ownerPhone;
}
