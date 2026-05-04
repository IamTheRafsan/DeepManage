package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.SaleReturnDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReturnResponseDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReturnUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.SaleReturn;
import com.digitalrangersbd.DeepManage.Service.SaleReturnService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/sale-return")
public class SaleReturnController {

    private final SaleReturnService saleReturnService;

    public SaleReturnController(SaleReturnService saleReturnService) {
        this.saleReturnService = saleReturnService;
    }

    @PostMapping("/add")
    public SaleReturnResponseDto createSaleReturn(@RequestBody SaleReturnDto dto) {
        return saleReturnService.createSaleReturn(dto);
    }

    @GetMapping("/view")
    public List<SaleReturnResponseDto> getAllSaleReturns() {
        return saleReturnService.getAllSaleReturns();
    }

    @GetMapping("/view/{id}")
    public SaleReturnResponseDto getSaleReturnById(@PathVariable Long id) {
        return saleReturnService.getSaleReturnById(id);
    }

    @PutMapping("/update/{id}")
    public SaleReturnResponseDto updateSaleReturn(
            @PathVariable Long id,
            @RequestBody SaleReturnUpdateDto dto
    ) {
        return saleReturnService.updateSaleReturn(id, dto);
    }

    @DeleteMapping("/delete/{id}")
    public SaleReturn deleteSaleReturn(@PathVariable Long id) {
        return saleReturnService.deleteSaleReturn(id);
    }
}