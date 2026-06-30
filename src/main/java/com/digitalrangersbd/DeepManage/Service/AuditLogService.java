// service/AuditLogService.java
package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.StockMovementRequest;
import com.digitalrangersbd.DeepManage.Entity.AuditLog;
import com.digitalrangersbd.DeepManage.Entity.ProductStock;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void logStockChange(StockMovementRequest request, ProductStock previousState, BigDecimal newBalance) {
        try {
            Map<String, Object> changes = new HashMap<>();
            changes.put("quantityIn", request.getQuantityIn());
            changes.put("quantityOut", request.getQuantityOut());
            changes.put("sourceReference", request.getSourceReference());
            changes.put("reason", request.getReason());
            changes.put("previousStock", previousState.getCurrentStock());
            changes.put("newStock", newBalance);
            changes.put("transactionType", request.getTransactionType().name());

            AuditLog log = new AuditLog();
            log.setEntityType("PRODUCT_STOCK");
            log.setEntityId(previousState.getId());
            log.setAction(request.getTransactionType().name());
            log.setOldValue(previousState.getCurrentStock().toString());
            log.setNewValue(newBalance.toString());
            log.setChanges(objectMapper.writeValueAsString(changes));
            log.setUserId(UserContext.getUserId());
            log.setCreated_date(LocalDate.now());
            log.setCreated_time(LocalTime.now());

            auditLogRepository.save(log);
        } catch (Exception e) {
            log.error("Failed to create audit log", e);
        }
    }
}