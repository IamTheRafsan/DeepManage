package com.digitalrangersbd.DeepManage.Dto;

import java.util.List;

public class PurchaseReportResponseDto {

    private Long totalPurchases;
    private Double totalCost;
    private Double totalQuantity;
    private List<PurchaseReportPurchaseDto> purchases;

    public Long getTotalPurchases() {
        return totalPurchases;
    }

    public void setTotalPurchases(Long totalPurchases) {
        this.totalPurchases = totalPurchases;
    }

    public Double getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(Double totalCost) {
        this.totalCost = totalCost;
    }

    public Double getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(Double totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public List<PurchaseReportPurchaseDto> getPurchases() {
        return purchases;
    }

    public void setPurchases(List<PurchaseReportPurchaseDto> purchases) {
        this.purchases = purchases;
    }
}