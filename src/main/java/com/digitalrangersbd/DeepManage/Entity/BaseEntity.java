package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity {

    @Column(updatable = false)
    private LocalDate created_date;

    @Column(updatable = false)
    private LocalTime created_time;

    @Column(updatable = false)
    private String created_by_id;

    private String created_by_name;

    private LocalDate updated_date;

    private LocalTime updated_time;

    private String updated_by_id;

    private String updated_by_name;

    private boolean deleted = false;

    private String deletedById;

    private String deletedByName;

    private LocalDate deletedDate;

    private LocalTime deletedTime;
}
