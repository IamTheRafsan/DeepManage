package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.StockTransferDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferResponseDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.StockTransfer;
import com.digitalrangersbd.DeepManage.Service.StockTransferService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/stock-transfer")
public class StockTransferController {

    private final StockTransferService stockTransferService;

    @Autowired
    public StockTransferController(StockTransferService stockTransferService) {
        this.stockTransferService = stockTransferService;
    }

    @PostMapping("/add")
    public StockTransferResponseDto create(@RequestBody StockTransferDto dto) {
        return stockTransferService.createStockTransfer(dto);
    }

    @GetMapping("/view")
    public List<StockTransferResponseDto> getAll() {
        return stockTransferService.getAllStockTransfers();
    }

    @GetMapping("/view/{id}")
    public StockTransferResponseDto getById(@PathVariable Long id) {
        return stockTransferService.getStockTransferById(id);
    }

    @PutMapping("/update/{id}")
    public StockTransferResponseDto update(@PathVariable Long id, @RequestBody StockTransferUpdateDto dto) {
        return stockTransferService.updateStockTransfer(id, dto);
    }

    @DeleteMapping("/delete/{id}")
    public StockTransfer delete(@PathVariable Long id) {
        return stockTransferService.deleteStockTransfer(id);
    }
}
