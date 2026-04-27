package com.digitalrangersbd.DeepManage.Dto;

import java.time.LocalDate;
import java.util.List;

public class PurchaseReportPurchaseDto {

    private Long id;
    private String reference;
    private LocalDate purchaseDate;

    private String supplierId;
    private String supplierName;

    private String purchasedById;
    private String purchasedByName;

    private Long warehouseId;
    private String warehouseName;

    private Long paymentTypeId;
    private String paymentTypeName;

    private Double totalQuantity;
    private Double totalCost;

    private List<PurchaseReportItemDto> items;

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public String getSupplierId() {
        return supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public String getPurchasedById() {
        return purchasedById;
    }

    public String getPurchasedByName() {
        return purchasedByName;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public String getWarehouseName() {
        return warehouseName;
    }

    public Long getPaymentTypeId() {
        return paymentTypeId;
    }

    public String getPaymentTypeName() {
        return paymentTypeName;
    }

    public Double getTotalQuantity() {
        return totalQuantity;
    }

    public Double getTotalCost() {
        return totalCost;
    }

    public List<PurchaseReportItemDto> getItems() {
        return items;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public void setPurchaseDate(LocalDate purchaseDate) {
        this.purchaseDate = purchaseDate;
    }

    public void setSupplierId(String supplierId) {
        this.supplierId = supplierId;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public void setPurchasedById(String purchasedById) {
        this.purchasedById = purchasedById;
    }

    public void setPurchasedByName(String purchasedByName) {
        this.purchasedByName = purchasedByName;
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId;
    }

    public void setWarehouseName(String warehouseName) {
        this.warehouseName = warehouseName;
    }

    public void setPaymentTypeId(Long paymentTypeId) {
        this.paymentTypeId = paymentTypeId;
    }

    public void setPaymentTypeName(String paymentTypeName) {
        this.paymentTypeName = paymentTypeName;
    }

    public void setTotalQuantity(Double totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public void setTotalCost(Double totalCost) {
        this.totalCost = totalCost;
    }

    public void setItems(List<PurchaseReportItemDto> items) {
        this.items = items;
    }
}