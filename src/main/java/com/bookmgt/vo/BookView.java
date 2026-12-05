package com.bookmgt.vo;

import com.bookmgt.entity.Book;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class BookView extends Book {
    private String categoryName;
    private String ownerName;
    private long pendingCount;
}
