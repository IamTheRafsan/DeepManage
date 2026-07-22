package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.StockLedgerResponseDto;
import com.digitalrangersbd.DeepManage.Service.StockLedgerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/stock-ledger")
public class StockLedgerController {

    private final StockLedgerService stockLedgerService;

    @Autowired
    public StockLedgerController(StockLedgerService stockLedgerService) {
        this.stockLedgerService = stockLedgerService;
    }

    @GetMapping("/view")
    public Page<StockLedgerResponseDto> getLedger(
            @RequestParam(required=false) Long productId,
            @RequestParam(required=false) Long warehouseId,
            @RequestParam(required=false) Long outletId,
            @RequestParam(required=false) String transactionType,
            @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required=false) String sourceReference,
            @PageableDefault(size = 20) Pageable pageable) {
        return stockLedgerService.getLedger(productId, warehouseId, outletId, transactionType, fromDate, toDate, sourceReference, pageable);
    }

    @GetMapping("/view/{id}")
    public StockLedgerResponseDto getById(@PathVariable Long id) {
        return stockLedgerService.getLedgerById(id);
    }
}
