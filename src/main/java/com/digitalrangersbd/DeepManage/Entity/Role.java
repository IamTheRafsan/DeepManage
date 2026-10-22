package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.type.descriptor.jdbc.VarcharJdbcType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "role")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Role extends BaseEntity {

    @Id
    @GeneratedValue(generator = "role_id_generator")
    @GenericGenerator(name= "role_id_generator", strategy = "com.digitalrangersbd.DeepManage.CustomFields.CustomRoleID")
    private String role_id;

    @Column(nullable = false)
    private String name;

    /**
     * True for roles that are auto-provisioned during business registration
     * (Owner, Customer, Supplier). These roles cannot be renamed or deleted
     * through the normal role-management API.
     */
    @Column(nullable = false)
    private boolean systemRole = false;

    

    

    

    

    @JsonIgnore
    @ManyToMany(mappedBy = "role", fetch = FetchType.LAZY)
    private List<User> user = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "role_permission",
            joinColumns = @JoinColumn(name = "role_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", length = 255)
    private Set<Permission> permission = new HashSet<>();

    

    

    

    

    

    

    

    

    


    private void addPermission(Permission permission){
        this.permission.add(permission);
    }

    private void removePermission(Permission permission){
        this.permission.remove(permission);
    }

    private boolean hasPermission(Permission permission){
        return this.permission.contains(permission);
    }



}