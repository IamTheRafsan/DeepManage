package com.digitalrangersbd.DeepManage.Dto;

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
    private double totalAmount;

    private double averageExpense;
    private double highestExpense;
    private double lowestExpense;

    private double paidAmount;
    private double unpaidAmount;
    private double dueAmount;

    private List<Expense> expenses;

}
