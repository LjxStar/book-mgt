package com.bookmgt.common;

import java.util.List;

public record PageResult<T>(List<T> records, long total, long page, long size) {
    public List<T> getRecords() { return records; }
    public long getTotal() { return total; }
    public long getPage() { return page; }
    public long getSize() { return size; }
    public long getPages() { return total == 0 ? 0 : 1 + (total - 1) / size; }
    public long pages() { return getPages(); }
}
