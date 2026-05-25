package com.digitalrangersbd.DeepManage.Exception;

public class ConcurrentStockUpdateException extends RuntimeException {
    public ConcurrentStockUpdateException(String message) {
        super(message);
    }
}
