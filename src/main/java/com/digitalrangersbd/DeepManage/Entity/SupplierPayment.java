package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Money paid to a supplier against a purchase after the purchase was saved.
 *
 * <p>The purchase-side twin of {@link PaymentCollection}: saving one raises
 * {@code purchase.paidAmount}, deleting one lowers it again.
 */
@Entity
@Table(name = "supplier_payment")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SupplierPayment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String reference;

    private LocalDate paymentDate;

    private BigDecimal amount;

    private String note;

    @ManyToOne
    @JoinColumn(name = "payment_type_id")
    private PaymentType paymentType;

    /** Who recorded the payment. */
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne
    @JoinColumn(name = "purchase_id")
    private Purchase purchase;
}
