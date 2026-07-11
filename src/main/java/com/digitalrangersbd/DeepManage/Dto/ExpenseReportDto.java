package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Entity.Expense;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseReportDto {

    private long totalExpenses;
    private BigDecimal totalAmount;

    private double averageExpense;
    private double highestExpense;
    private double lowestExpense;

    private BigDecimal paidAmount;
    private double unpaidAmount;
    private BigDecimal dueAmount;

    private List<Expense> expenses;

}
