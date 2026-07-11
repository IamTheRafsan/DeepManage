package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class SaleReturnService {

    private final SaleReturnRepository saleReturnRepository;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final RoleAuthorization roleAuthorization;

    public SaleReturnService(SaleReturnRepository saleReturnRepository,
                             SaleRepository saleRepository,
                             ProductRepository productRepository,
                             RoleAuthorization roleAuthorization) {
        this.saleReturnRepository = saleReturnRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.roleAuthorization = roleAuthorization;
    }

    public SaleReturnResponseDto createSaleReturn(SaleReturnDto dto) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasCreateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to create sale return.");
        }

        if (saleReturnRepository.existsByReference(dto.getReference())) {
            throw new RuntimeException("Sale return reference already exists.");
        }

        Sale sale = saleRepository.findById(dto.getSaleId())
                .orElseThrow(() -> new RuntimeException("Sale not found with id " + dto.getSaleId()));

        if (sale.isDeleted()) {
            throw new RuntimeException("Cannot return a deleted sale.");
        }

        SaleReturn saleReturn = new SaleReturn();
        saleReturn.setReference(dto.getReference());
        saleReturn.setSale(sale);
        saleReturn.setReturnDate(dto.getReturnDate() != null ? dto.getReturnDate() : LocalDate.now());
        saleReturn.setReason(dto.getReason());

        saleReturn.setCreated_date(LocalDate.now());
        saleReturn.setCreated_time(LocalTime.now());
        saleReturn.setUpdated_date(LocalDate.now());
        saleReturn.setUpdated_time(LocalTime.now());
        saleReturn.setCreated_by_id(userId);

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new RuntimeException("Sale return items are required.");
        }

        for (SaleReturnItemDto itemDto : dto.getItems()) {

            SaleItem saleItem = sale.getSaleItem()
                    .stream()
                    .filter(item -> item.getId().equals(itemDto.getSaleItemId()))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException(
                            "Sale item not found in this sale. SaleItem id: " + itemDto.getSaleItemId()
                    ));

            if (itemDto.getQuantity() <= 0) {
                throw new RuntimeException("Return quantity must be greater than 0.");
            }

            if (itemDto.getQuantity() > saleItem.getQuantity()) {
                throw new RuntimeException("Return quantity cannot be greater than sold quantity.");
            }

            Product product = saleItem.getProduct();

            SaleReturnItem returnItem = new SaleReturnItem();
            returnItem.setSaleReturn(saleReturn);
            returnItem.setSaleItem(saleItem);
            returnItem.setProduct(product);
            returnItem.setPrice(saleItem.getPrice());
            returnItem.setQuantity(itemDto.getQuantity());

            saleReturn.getSaleReturnItems().add(returnItem);

            if (product != null) {
                Float currentStock = product.getStock() != null ? product.getStock() : 0f;
                product.setStock(currentStock + itemDto.getQuantity());
                productRepository.save(product);
            }
        }

        SaleReturn savedSaleReturn = saleReturnRepository.save(saleReturn);

        return mapToResponseDto(savedSaleReturn);
    }

    public List<SaleReturnResponseDto> getAllSaleReturns() {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view sale returns.");
        }

        List<SaleReturn> saleReturns = saleReturnRepository.findByDeletedFalse();
        List<SaleReturnResponseDto> response = new ArrayList<>();

        for (SaleReturn saleReturn : saleReturns) {
            response.add(mapToResponseDto(saleReturn));
        }

        return response;
    }

    public SaleReturnResponseDto getSaleReturnById(Long id) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view sale return.");
        }

        SaleReturn saleReturn = saleReturnRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));

        return mapToResponseDto(saleReturn);
    }

    public SaleReturnResponseDto updateSaleReturn(Long id, SaleReturnUpdateDto dto) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasUpdateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to update sale return.");
        }

        SaleReturn saleReturn = saleReturnRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));

        if (saleReturn.isDeleted()) {
            throw new RuntimeException("Cannot update a deleted sale return.");
        }

        if (saleReturnRepository.existsByReferenceAndIdNot(
                dto.getReference(),
                id
        )) {
            throw new RuntimeException("Sale return reference already exists.");
        }

        if (dto.getReturnDate() != null) {
            saleReturn.setReturnDate(dto.getReturnDate());
        }

        if (dto.getReason() != null) {
            saleReturn.setReason(dto.getReason());
        }

        saleReturn.setUpdated_date(LocalDate.now());
        saleReturn.setUpdated_time(LocalTime.now());
        saleReturn.setUpdated_by_id(userId);

        if (dto.getItems() != null) {

            // First reverse old returned stock
            for (SaleReturnItem oldItem : saleReturn.getSaleReturnItems()) {
                Product oldProduct = oldItem.getProduct();

                if (oldProduct != null) {
                    float currentStock = oldProduct.getStock() != null ? oldProduct.getStock() : 0f;
                    oldProduct.setStock(currentStock - oldItem.getQuantity());
                    productRepository.save(oldProduct);
                }
            }

            saleReturn.getSaleReturnItems().clear();

            if (dto.getItems().isEmpty()) {
                throw new RuntimeException("Sale return items cannot be empty.");
            }

            Sale sale = saleReturn.getSale();

            for (SaleReturnItemDto itemDto : dto.getItems()) {

                SaleItem saleItem = sale.getSaleItem()
                        .stream()
                        .filter(item -> item.getId().equals(itemDto.getSaleItemId()))
                        .findFirst()
                        .orElseThrow(() -> new RuntimeException(
                                "Sale item not found in this sale. SaleItem id: " + itemDto.getSaleItemId()
                        ));

                if (itemDto.getQuantity() <= 0) {
                    throw new RuntimeException("Return quantity must be greater than 0.");
                }

                if (itemDto.getQuantity() > saleItem.getQuantity()) {
                    throw new RuntimeException("Return quantity cannot be greater than sold quantity.");
                }

                Product product = saleItem.getProduct();

                SaleReturnItem returnItem = new SaleReturnItem();
                returnItem.setSaleReturn(saleReturn);
                returnItem.setSaleItem(saleItem);
                returnItem.setProduct(product);
                returnItem.setPrice(saleItem.getPrice());
                returnItem.setQuantity(itemDto.getQuantity());

                saleReturn.getSaleReturnItems().add(returnItem);

                if (product != null) {
                    float currentStock = product.getStock() != null ? product.getStock() : 0f;
                    product.setStock(currentStock + itemDto.getQuantity());
                    productRepository.save(product);
                }
            }
        }

        SaleReturn savedSaleReturn = saleReturnRepository.save(saleReturn);

        return mapToResponseDto(savedSaleReturn);
    }

    public SaleReturn deleteSaleReturn(Long id) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasDeleteSalePermission(userId)) {
            throw new SecurityException("User does not have permission to delete sale return.");
        }

        return saleReturnRepository.findById(id)
                .map(saleReturn -> {
                    saleReturn.setDeleted(true);
                    saleReturn.setDeletedById(userId);
                    saleReturn.setDeletedDate(LocalDate.now());
                    saleReturn.setDeletedTime(LocalTime.now());

                    return saleReturnRepository.save(saleReturn);
                })
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));
    }

    private SaleReturnResponseDto mapToResponseDto(SaleReturn saleReturn) {

        SaleReturnResponseDto dto = new SaleReturnResponseDto();

        dto.setId(saleReturn.getId());
        dto.setReference(saleReturn.getReference());
        dto.setReturnDate(saleReturn.getReturnDate());
        dto.setReason(saleReturn.getReason());

        if (saleReturn.getSale() != null) {
            dto.setSaleId(saleReturn.getSale().getId());
            dto.setSaleReference(saleReturn.getSale().getReference());
        }

        List<SaleReturnItemResponseDto> itemDtos = new ArrayList<>();

        BigDecimal totalAmount = BigDecimal.ZERO;
        float totalQuantity = 0;

        if (saleReturn.getSaleReturnItems() != null) {
            for (SaleReturnItem item : saleReturn.getSaleReturnItems()) {

                SaleReturnItemResponseDto itemDto = new SaleReturnItemResponseDto();

                itemDto.setId(item.getId());

                if (item.getSaleItem() != null) {
                    itemDto.setSaleItemId(item.getSaleItem().getId());
                }

                if (item.getProduct() != null) {
                    itemDto.setProductId(item.getProduct().getId());
                    itemDto.setProductName(item.getProduct().getName());
                    itemDto.setProductCode(item.getProduct().getCode());
                }

                itemDto.setPrice(item.getPrice());
                itemDto.setQuantity(item.getQuantity());
                itemDto.setTotal(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));

                totalAmount = totalAmount.add(itemDto.getTotal());
                totalQuantity += itemDto.getQuantity();

                itemDtos.add(itemDto);
            }
        }

        dto.setItems(itemDtos);
        dto.setTotalReturnAmount(totalAmount);
        dto.setTotalReturnQuantity(totalQuantity);

        return dto;
    }
}