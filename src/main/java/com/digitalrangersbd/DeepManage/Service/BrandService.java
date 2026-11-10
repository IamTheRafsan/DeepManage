package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.BrandDto;
import com.digitalrangersbd.DeepManage.Dto.BrandUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class BrandService {

    private final BrandRepository brandRepository;
    private final RoleAuthorization roleAuthorization;
    private final ProductRepository productRepository;

    public BrandService(BrandRepository brandRepository, RoleAuthorization roleAuthorization, ProductRepository productRepository) {
        this.brandRepository = brandRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
    }

    //Add new brand
    public Brand createBrand(BrandDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateBrandPermission(userId)){
            throw new SecurityException("User does not have permission to create Brand");
        }
        else{

            if(brandRepository.existsByCode(dto.getCode())){
                throw new DuplicateResourceException("Brand code '" + dto.getCode() + "' already exists. Please use a different code.");
            } else if (brandRepository.existsByName(dto.getName())) {
                throw new DuplicateResourceException("Brand name '" + dto.getName() + "' already exists. Please use a different name.");
            }
            else {
                Brand brand = new Brand();
                brand.setCode(dto.getCode());
                brand.setName(dto.getName());

                brand.setCreated_date(LocalDate.now());
                brand.setCreated_time(LocalTime.now());
                brand.setUpdated_date(LocalDate.now());
                brand.setUpdated_time(LocalTime.now());
                brand.setCreated_by_id(userId);

                return brandRepository.save(brand);
            }

        }
    }

    //Get brand
    public List<Brand> getBrand(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewBrandPermission(userId)){
            throw new SecurityException("User does not have permission to view brand");
        }
        else {
            return brandRepository.findByDeletedFalseOrderByIdDesc();
        }
    }

    //Get brand by id
    public Optional<Brand> getBrandById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewBrandPermission(userId)){
            throw new SecurityException("User does not have permission to view Brand");
        }
        else {
            return brandRepository.findById(id);
        }
    }


    //Update Brand
    public Brand updateBrand(Long id, BrandUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateBrandPermission(userId)){
            throw new SecurityException("User does not have permission to update Brand");
        }
        else{
            return brandRepository.findById(id)
                    .map(brand -> {
                        if(dto.getCode() != null){
                            // Only check if code is actually different from current
                            if(!dto.getCode().equals(brand.getCode()) && brandRepository.existsByCode(dto.getCode())){
                                throw new DuplicateResourceException("Brand code '" + dto.getCode() + "' already exists. Please use a different code.");
                            }
                            else brand.setCode(dto.getCode());
                        }
                        if(dto.getName() != null){
                            // Only check if name is actually different from current
                            if(!dto.getName().equals(brand.getName()) && brandRepository.existsByName(dto.getName())){
                                throw new DuplicateResourceException("Brand name '" + dto.getName() + "' already exists. Please use a different name.");
                            }
                            else brand.setName(dto.getName());
                        }

                        brand.setUpdated_time(LocalTime.now());
                        brand.setUpdated_date(LocalDate.now());
                        brand.setUpdated_by_id(userId);

                        return brandRepository.save(brand);
                    })
                    .orElseThrow(() -> new RuntimeException("Brand not found with id " + id));
        }
    }

    //Delete Brand
    public Brand deleteBrand(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteBrandPermission(userId)){
            throw new SecurityException("User does not have permission to delete brand");
        }

        // Guard: prevent deletion if brand is assigned to active products
        boolean hasActiveProducts = !productRepository.findByDeletedFalseAndBrandId(id).isEmpty();
        if (hasActiveProducts) {
            throw new BusinessValidationException("Cannot delete brand because active products are assigned to it. Please reassign or delete those products first.");
        }

        return brandRepository.findById(id)
                .map(brand -> {
                    brand.setDeleted(true);
                    brand.setDeletedById(userId);
                    brand.setDeletedDate(LocalDate.now());
                    brand.setDeletedTime(LocalTime.now());

                    return brandRepository.save(brand);
                })
                .orElseThrow(() -> new RuntimeException("Brand not found with id " + id));
    }

    //Restore Brand
    public Brand restoreBrand(Long id){
        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateBrandPermission(userId)){
            throw new SecurityException("User does not have permission to restore brand");
        }
        return brandRepository.findById(id)
                .map(brand -> {
                    brand.setDeleted(false);
                    brand.setDeletedById(null);
                    brand.setDeletedDate(null);
                    brand.setDeletedTime(null);
                    brand.setUpdated_by_id(userId);
                    brand.setUpdated_date(LocalDate.now());
                    brand.setUpdated_time(LocalTime.now());
                    return brandRepository.save(brand);
                })
                .orElseThrow(() -> new RuntimeException("Brand not found with id " + id));
    }
}
