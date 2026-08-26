package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A lightweight {id, name} pair for populating a party picker (customer,
 * supplier, ...) in a report filter.
 *
 * <p>Deliberately not the full {@code User}: these lists are built by DISTINCT
 * queries over the transaction tables (a "customer" is whoever appears as
 * {@code Sale.customer}, a "supplier" whoever appears as {@code Purchase.supplier}),
 * so the picker only ever offers parties that actually have something to report
 * on, and no user classification / role is relied upon. Returning the whole
 * eager-loaded User entity here would drag its roles, warehouses and outlets
 * along for a dropdown that needs only an id and a display name.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartyOptionDto {

    private String id;
    private String name;
}
