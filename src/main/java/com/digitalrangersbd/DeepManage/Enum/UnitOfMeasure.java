package com.digitalrangersbd.DeepManage.Enum;

public enum UnitOfMeasure {
    PIECE,
    KG,
    GRAM,
    LITER,
    ML,
    BOX,
    PACK,
    DOZEN,
    METER,

    // Added in V20. Only units that are bought and sold as the same thing —
    // weight multiples like ton or maund are entered as KG instead.
    BAG,
    CARTON,
    CYLINDER,
    JAR,
    BOTTLE,
    ROLL,
    PAIR,
    SET,
    FEET
}
