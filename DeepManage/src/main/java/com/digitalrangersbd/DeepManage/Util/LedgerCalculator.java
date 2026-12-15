package com.digitalrangersbd.DeepManage.Util;

import com.digitalrangersbd.DeepManage.Dto.LedgerEntryDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerInvoiceDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a customer or supplier statement from their invoices (sales or
 * purchases) and the payments made on those invoices later.
 *
 * <p>Each invoice's {@code paid} amount already includes later payments, so the
 * part paid when the invoice was saved is {@code paid - later payments}. An
 * invoice paid more than its total (e.g. cash tendered recorded as paid)
 * counts as exactly paid — the same rule {@link PaymentStatusResolver#dueAmount}
 * uses — so the statement's closing balance equals the party's total due.
 */
public final class LedgerCalculator {

    private LedgerCalculator() {}

    public record Invoice(Long id, String reference, LocalDate date, BigDecimal total, BigDecimal paid) {}

    public record Payment(Long id, Long invoiceId, String reference, LocalDate date,
                          BigDecimal amount, String paymentTypeName) {}

    private static final Map<String, Integer> TYPE_ORDER = Map.of(
            LedgerEntryDto.INVOICE, 0,
            LedgerEntryDto.PAID_ON_INVOICE, 1,
            LedgerEntryDto.PAYMENT, 2);

    public static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** What is counted as paid on an invoice: never more than its total. */
    public static BigDecimal effectivePaid(BigDecimal total, BigDecimal paid) {
        BigDecimal t = nz(total);
        BigDecimal p = nz(paid);
        return p.compareTo(t) > 0 ? t : p;
    }

    public static BigDecimal due(BigDecimal total, BigDecimal paid) {
        return PaymentStatusResolver.dueAmount(total, paid);
    }

    /** Totals for one party, from their invoices. */
    public static LedgerPartyDto party(String id, String name, String mobile,
                                       List<Invoice> invoices, LocalDate lastPaymentDate) {
        LedgerPartyDto dto = new LedgerPartyDto();
        dto.setPartyId(id);
        dto.setName(name);
        dto.setMobile(mobile);
        dto.setLastPaymentDate(lastPaymentDate);

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal due = BigDecimal.ZERO;
        long dueCount = 0;
        LocalDate last = null;
        for (Invoice inv : invoices) {
            total = total.add(nz(inv.total()));
            paid = paid.add(nz(inv.paid()));
            BigDecimal d = due(inv.total(), inv.paid());
            if (d.signum() > 0) {
                due = due.add(d);
                dueCount++;
            }
            if (inv.date() != null && (last == null || inv.date().isAfter(last))) last = inv.date();
        }
        dto.setTotalAmount(total);
        dto.setTotalPaid(paid);
        dto.setTotalDue(due);
        dto.setDueInvoiceCount(dueCount);
        dto.setInvoiceCount(invoices.size());
        dto.setLastInvoiceDate(last);
        return dto;
    }

    /** Party totals from a repository aggregate row (see {@code customerBalances()}). */
    public static LedgerPartyDto partyFromRow(Object[] row, Map<String, LocalDate> lastPayments) {
        LedgerPartyDto dto = new LedgerPartyDto();
        String id = (String) row[0];
        dto.setPartyId(id);
        dto.setName(fullName((String) row[1], (String) row[2]));
        dto.setMobile((String) row[3]);
        dto.setTotalAmount(toDecimal(row[4]));
        dto.setTotalPaid(toDecimal(row[5]));
        dto.setTotalDue(toDecimal(row[6]));
        dto.setDueInvoiceCount(toLong(row[7]));
        dto.setInvoiceCount(toLong(row[8]));
        dto.setLastInvoiceDate((LocalDate) row[9]);
        dto.setLastPaymentDate(lastPayments.get(id));
        return dto;
    }

    public static Map<String, LocalDate> toDateMap(List<Object[]> rows) {
        Map<String, LocalDate> map = new HashMap<>();
        for (Object[] r : rows) {
            if (r[0] != null) map.put((String) r[0], (LocalDate) r[1]);
        }
        return map;
    }

    public static String fullName(String first, String last) {
        String f = first == null ? "" : first.trim();
        String l = last == null ? "" : last.trim();
        return (f + " " + l).trim();
    }

    /**
     * The statement for [{@code from}, {@code to}] (either may be null).
     * Lines before {@code from} roll into the opening balance; lines after
     * {@code to} are left out.
     */
    public static LedgerStatementDto statement(LedgerPartyDto party, List<Invoice> invoices,
                                               List<Payment> payments, LocalDate from, LocalDate to) {
        Map<Long, BigDecimal> laterPaid = new HashMap<>();
        Map<Long, Invoice> byId = new HashMap<>();
        for (Invoice inv : invoices) byId.put(inv.id(), inv);
        for (Payment p : payments) {
            if (!byId.containsKey(p.invoiceId())) continue;
            laterPaid.merge(p.invoiceId(), nz(p.amount()), BigDecimal::add);
        }

        List<LedgerEntryDto> all = new ArrayList<>();
        List<LedgerInvoiceDto> dueInvoices = new ArrayList<>();
        for (Invoice inv : invoices) {
            BigDecimal total = nz(inv.total());
            all.add(entry(LedgerEntryDto.INVOICE, inv.date(), inv.reference(), inv, null, null, total, BigDecimal.ZERO));

            BigDecimal atInvoice = effectivePaid(inv.total(), inv.paid())
                    .subtract(laterPaid.getOrDefault(inv.id(), BigDecimal.ZERO));
            if (atInvoice.signum() > 0) {
                all.add(entry(LedgerEntryDto.PAID_ON_INVOICE, inv.date(), inv.reference(), inv, null, null,
                        BigDecimal.ZERO, atInvoice));
            }

            BigDecimal d = due(inv.total(), inv.paid());
            if (d.signum() > 0) {
                dueInvoices.add(new LedgerInvoiceDto(inv.id(), inv.reference(), inv.date(), total, nz(inv.paid()), d));
            }
        }
        for (Payment p : payments) {
            Invoice inv = byId.get(p.invoiceId());
            if (inv == null) continue;
            all.add(entry(LedgerEntryDto.PAYMENT, p.date(), p.reference(), inv, p.id(), p.paymentTypeName(),
                    BigDecimal.ZERO, nz(p.amount())));
        }

        all.sort(Comparator
                .comparing((LedgerEntryDto e) -> e.getDate() == null ? LocalDate.MIN : e.getDate())
                .thenComparing(e -> TYPE_ORDER.getOrDefault(e.getType(), 9))
                .thenComparing(e -> e.getInvoiceId() == null ? 0L : e.getInvoiceId())
                .thenComparing(e -> e.getPaymentId() == null ? 0L : e.getPaymentId()));

        LedgerStatementDto st = new LedgerStatementDto();
        st.setParty(party);
        st.setFrom(from);
        st.setTo(to);
        st.setDueInvoices(dueInvoices);

        BigDecimal opening = BigDecimal.ZERO;
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        List<LedgerEntryDto> shown = new ArrayList<>();
        for (LedgerEntryDto e : all) {
            LocalDate d = e.getDate();
            if (from != null && d != null && d.isBefore(from)) {
                opening = opening.add(e.getDebit()).subtract(e.getCredit());
                continue;
            }
            if (to != null && d != null && d.isAfter(to)) continue;
            shown.add(e);
            debit = debit.add(e.getDebit());
            credit = credit.add(e.getCredit());
        }

        BigDecimal running = opening;
        for (LedgerEntryDto e : shown) {
            running = running.add(e.getDebit()).subtract(e.getCredit());
            e.setBalance(running);
        }

        st.setOpeningBalance(opening);
        st.setTotalDebit(debit);
        st.setTotalCredit(credit);
        st.setClosingBalance(running);
        st.setEntries(shown);
        return st;
    }

    private static LedgerEntryDto entry(String type, LocalDate date, String reference, Invoice inv,
                                        Long paymentId, String paymentTypeName,
                                        BigDecimal debit, BigDecimal credit) {
        LedgerEntryDto e = new LedgerEntryDto();
        e.setType(type);
        e.setDate(date);
        e.setReference(reference);
        e.setInvoiceId(inv.id());
        e.setInvoiceReference(inv.reference());
        e.setPaymentId(paymentId);
        e.setPaymentTypeName(paymentTypeName);
        e.setDebit(debit);
        e.setCredit(credit);
        return e;
    }

    private static BigDecimal toDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal b) return b;
        if (o instanceof Number n) return new BigDecimal(n.toString());
        return new BigDecimal(o.toString());
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }
}
