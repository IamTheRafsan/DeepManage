package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TrashItemDto {
    private String id;
    private String displayName;
    private String deletedById;
    private String deletedByName;
    private LocalDate deletedDate;
    private LocalTime deletedTime;
}
