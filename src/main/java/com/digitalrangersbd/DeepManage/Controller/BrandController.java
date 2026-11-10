package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.BrandDto;
import com.digitalrangersbd.DeepManage.Dto.BrandUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse;
import com.digitalrangersbd.DeepManage.Service.BrandService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/brand")
public class BrandController {

    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    //Create new brand
    @PostMapping("/add")
    public ResponseEntity<?> createBrand(@Valid @RequestBody BrandDto dto){

        try{
            Brand createdBrand = brandService.createBrand(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdBrand);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (DuplicateResourceException | BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }


    //View all brand
    @GetMapping("/view")
    public ResponseEntity<List<Brand>> getBrand(){

        try{
            return ResponseEntity.ok(brandService.getBrand());
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    //View brand by id
    @GetMapping("/view/{id}")
    public ResponseEntity<Brand> getBrandById(@PathVariable Long id){

        try{
            return ResponseEntity.of(brandService.getBrandById(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update brand
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateBrand(@PathVariable Long id, @Valid @RequestBody BrandUpdateDto dto){

        try{
            Brand updatedBrand = brandService.updateBrand(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updatedBrand);
        } catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (DuplicateResourceException | BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Delete Brand
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deleteBrand(@PathVariable Long id){
        try{
            Brand deletedBrand = brandService.deleteBrand(id);

            if(deletedBrand != null){
                return ResponseEntity.noContent().build();
            }
            else {
                return ResponseEntity.notFound().build();
            }
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Restore Brand
    @PutMapping("/restore/{id}")
    public ResponseEntity<?> restoreBrand(@PathVariable Long id){
        try{
            Brand restoredBrand = brandService.restoreBrand(id);
            return ResponseEntity.ok(restoredBrand);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }
}