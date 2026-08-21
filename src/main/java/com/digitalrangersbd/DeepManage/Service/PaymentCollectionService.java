package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.PaymentCollectionDto;
import com.digitalrangersbd.DeepManage.Dto.PaymentCollectionRequestDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PaymentCollectionService {

    private final PaymentCollectionRepository paymentCollectionRepository;
    private final SaleRepository saleRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final UserRepository userRepository;

    public PaymentCollectionService(
            PaymentCollectionRepository paymentCollectionRepository,
            SaleRepository saleRepository,
            PaymentTypeRepository paymentTypeRepository,
            UserRepository userRepository) {
        this.paymentCollectionRepository = paymentCollectionRepository;
        this.saleRepository = saleRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.userRepository = userRepository;
    }

    public List<PaymentCollectionDto> getAllPaymentCollections() {
        return paymentCollectionRepository.findByDeletedFalse().stream()
                .map(this::mapToDto)
                .toList();
    }

    public List<PaymentCollectionDto> getCollectionsBySaleId(Long saleId) {
        return paymentCollectionRepository.findBySaleIdAndDeletedFalse(saleId).stream()
                .map(this::mapToDto)
                .toList();
    }

    public PaymentCollectionDto createPaymentCollection(PaymentCollectionRequestDto dto) {
        if (dto.getSaleId() == null) {
            throw new IllegalArgumentException("Sale ID is required.");
        }
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }

        Sale sale = saleRepository.findById(dto.getSaleId())
                .orElseThrow(() -> new IllegalArgumentException("Sale not found with ID " + dto.getSaleId()));

        if (sale.isDeleted()) {
            throw new IllegalArgumentException("Cannot record payment for a deleted sale.");
        }

        BigDecimal totalAmount = sale.getTotalAmount() != null ? sale.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal currentPaid = sale.getPaidAmount() != null ? sale.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal dueAmount = totalAmount.subtract(currentPaid);

        if (dueAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("This sale is already fully paid.");
        }

        if (dto.getAmount().compareTo(dueAmount) > 0) {
            throw new IllegalArgumentException(String.format("Payment amount (%.2f) exceeds remaining due amount (%.2f).", dto.getAmount(), dueAmount));
        }

        PaymentType paymentType = null;
        if (dto.getPaymentTypeId() != null) {
            paymentType = paymentTypeRepository.findById(dto.getPaymentTypeId())
                    .orElseThrow(() -> new IllegalArgumentException("Payment type not found"));
        }

        String userId = UserContext.getUserId();
        User collector = userRepository.findById(userId).orElse(null);

        PaymentCollection collection = new PaymentCollection();
        collection.setSale(sale);
        collection.setAmount(dto.getAmount());
        collection.setPaymentType(paymentType);
        collection.setUser(collector);
        collection.setCollectionDate(dto.getCollectionDate() != null ? dto.getCollectionDate() : LocalDate.now());
        
        String ref = dto.getReference();
        if (ref == null || ref.trim().isEmpty()) {
            ref = "PAY-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        }
        collection.setReference(ref);
        collection.setCreated_date(LocalDate.now());
        collection.setCreated_time(LocalTime.now());
        collection.setCreated_by_id(userId);

        PaymentCollection savedCollection = paymentCollectionRepository.save(collection);

        // Update Sale paid amount & status
        BigDecimal newPaidAmount = currentPaid.add(dto.getAmount());
        sale.setPaidAmount(newPaidAmount);

        if (newPaidAmount.compareTo(totalAmount) >= 0) {
            sale.setPaymentStatus(PaymentStatus.PAID);
        } else {
            sale.setPaymentStatus(PaymentStatus.PARTIAL);
        }

        sale.setUpdated_date(LocalDate.now());
        sale.setUpdated_time(LocalTime.now());
        sale.setUpdated_by_id(userId);
        saleRepository.save(sale);

        return mapToDto(savedCollection);
    }

    public PaymentCollectionDto deletePaymentCollection(Long id) {
        String userId = UserContext.getUserId();
        PaymentCollection collection = paymentCollectionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Payment collection not found"));

        if (collection.isDeleted()) {
            throw new RuntimeException("Payment collection is already deleted");
        }

        Sale sale = collection.getSale();
        if (sale != null) {
            BigDecimal currentPaid = sale.getPaidAmount() != null ? sale.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal newPaid = currentPaid.subtract(collection.getAmount());
            if (newPaid.compareTo(BigDecimal.ZERO) < 0) {
                newPaid = BigDecimal.ZERO;
            }
            sale.setPaidAmount(newPaid);

            BigDecimal totalAmount = sale.getTotalAmount() != null ? sale.getTotalAmount() : BigDecimal.ZERO;
            if (newPaid.compareTo(BigDecimal.ZERO) == 0) {
                sale.setPaymentStatus(PaymentStatus.UNPAID);
            } else if (newPaid.compareTo(totalAmount) >= 0) {
                sale.setPaymentStatus(PaymentStatus.PAID);
            } else {
                sale.setPaymentStatus(PaymentStatus.PARTIAL);
            }
            sale.setUpdated_date(LocalDate.now());
            sale.setUpdated_time(LocalTime.now());
            sale.setUpdated_by_id(userId);
            saleRepository.save(sale);
        }

        collection.setDeleted(true);
        collection.setDeletedById(userId);
        collection.setDeletedDate(LocalDate.now());
        collection.setDeletedTime(LocalTime.now());
        return mapToDto(paymentCollectionRepository.save(collection));
    }

    private PaymentCollectionDto mapToDto(PaymentCollection c) {
        PaymentCollectionDto dto = new PaymentCollectionDto();
        dto.setId(c.getId());
        dto.setReference(c.getReference());
        dto.setCollectionDate(c.getCollectionDate());
        dto.setAmount(c.getAmount());

        if (c.getSale() != null) {
            dto.setSaleId(c.getSale().getId());
            dto.setSaleReference(c.getSale().getReference());
            BigDecimal total = c.getSale().getTotalAmount() != null ? c.getSale().getTotalAmount() : BigDecimal.ZERO;
            BigDecimal paid = c.getSale().getPaidAmount() != null ? c.getSale().getPaidAmount() : BigDecimal.ZERO;
            dto.setSaleTotalAmount(total);
            dto.setSalePaidAmount(paid);
            dto.setSaleDueAmount(total.subtract(paid));
        }

        if (c.getPaymentType() != null) {
            dto.setPaymentTypeId(c.getPaymentType().getId());
            dto.setPaymentTypeName(c.getPaymentType().getName());
        }

        if (c.getUser() != null) {
            dto.setUserId(c.getUser().getUser_id());
            String name = ((c.getUser().getFirstName() != null ? c.getUser().getFirstName() : "") + " " +
                    (c.getUser().getLastName() != null ? c.getUser().getLastName() : "")).trim();
            dto.setUserName(name);
        }

        if (c.getCreated_date() != null) dto.setCreated_date(c.getCreated_date().toString());
        if (c.getCreated_time() != null) dto.setCreated_time(c.getCreated_time().toString());

        return dto;
    }
}
