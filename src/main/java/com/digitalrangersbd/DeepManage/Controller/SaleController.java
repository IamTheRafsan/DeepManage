package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.SaleDto;
import com.digitalrangersbd.DeepManage.Dto.SaleUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Service.SaleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import lombok.extern.slf4j.Slf4j;
import com.digitalrangersbd.DeepManage.Service.CsvExportService;

@Slf4j
@RestController
@RequestMapping("/sale")
public class SaleController {

    private final SaleService saleService;
    private final CsvExportService csvExportService;
    private final com.digitalrangersbd.DeepManage.Service.PdfReceiptService pdfReceiptService;

    public SaleController(SaleService saleService, CsvExportService csvExportService, com.digitalrangersbd.DeepManage.Service.PdfReceiptService pdfReceiptService) {
        this.saleService = saleService;
        this.csvExportService = csvExportService;
        this.pdfReceiptService = pdfReceiptService;
    }

    //Create new Sale
    @PostMapping("/add")
    public ResponseEntity<?> createSale(@Valid @RequestBody SaleDto dto){
        try{
            Sale sale = saleService.createSale(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(sale);
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            log.error("Failed to create sale: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Collections.singletonMap("message", e.getMessage()));
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //View all Sale (Paginated)
    @GetMapping("/view")
    public ResponseEntity<Page<Sale>> getAllSale(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size){
        try {
            Pageable pageable = PageRequest.of(page, size);
            return ResponseEntity.ok(saleService.getAllSale(pageable));
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.ok(Page.empty());
        }
    }

    @GetMapping("/due-sales")
    public ResponseEntity<List<Sale>> getDueSales() {
        try {
            return ResponseEntity.ok(saleService.getDueSales());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Generate Invoice JSON (Deprecated in favor of PDF but keeping for backwards compat)
    @GetMapping("/view/{id}/invoice")
    public ResponseEntity<Sale> getSaleInvoice(@PathVariable Long id){
        try{
            return ResponseEntity.of(saleService.getSaleById(id));
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Generate PDF Receipt
    @GetMapping("/view/{id}/pdf")
    public ResponseEntity<byte[]> getSaleReceiptPdf(@PathVariable Long id) {
        try {
            Sale sale = saleService.getSaleById(id).orElseThrow(() -> new RuntimeException("Sale not found"));
            byte[] pdfBytes = pdfReceiptService.generateSaleReceiptPdf(sale);
            
            return ResponseEntity.ok()
                    .header("Content-Disposition", "attachment; filename=\"receipt_" + sale.getReference() + ".pdf\"")
                    .header("Content-Type", "application/pdf")
                    .body(pdfBytes);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //View sale by id
    @GetMapping("/view/{id}")
    public ResponseEntity<Sale> getSaleById(@PathVariable Long id){
        try{
            return ResponseEntity.of(saleService.getSaleById(id));
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update Sale
    @PutMapping("/update/{id}")
    public ResponseEntity<Sale> updateSale(@PathVariable Long id, @Valid @RequestBody SaleUpdateDto dto){
        try{
            Sale updatedSale = saleService.updateSale(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updatedSale);
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Delete Sale
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Boolean> deleteSale(@PathVariable Long id){
        try{
            Sale deletedSale = saleService.deleteSale(id);

            if(deletedSale != null){
                return ResponseEntity.noContent().build();
            }else{
                return ResponseEntity.notFound().build();
            }
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Export Sales CSV
    @GetMapping("/export")
    public ResponseEntity<String> exportSalesCsv(){
        try{
            // Note: In a real app we'd get all non-paginated or filtered list. 
            // Using a stub for getting all just for the export.
            List<Sale> allSales = saleService.getAllSale(Pageable.unpaged()).getContent();
            String csvContent = csvExportService.generateSalesCsv(allSales);
            return ResponseEntity.ok()
                    .header("Content-Disposition", "attachment; filename=\"sales.csv\"")
                    .body(csvContent);
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

}
