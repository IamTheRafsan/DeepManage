package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductBulkImportResultDto {
    private String tenantId;
    private String tenantName;
    private int totalRows;
    private int successCount;
    private int skippedCount;
    private List<String> errors = new ArrayList<>();
    private List<String> importedProductNames = new ArrayList<>();
}

