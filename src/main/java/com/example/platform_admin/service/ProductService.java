package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.entity.Product;
import com.example.platform_admin.entity.SchoolProduct;
import com.example.platform_admin.repository.ProductRepository;
import com.example.platform_admin.repository.SchoolProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final SchoolProductRepository schoolProductRepository;

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product createProduct(Product product) {
        return productRepository.save(product);
    }

    public SchoolProduct activateProduct(Long schoolId, Long productId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product", productId));

        SchoolProduct sp = new SchoolProduct();
        sp.setSchoolId(schoolId);
        sp.setProductId(productId);
        sp.setActivatedAt(LocalDateTime.now());
        sp.setIsActive(true);
        return schoolProductRepository.save(sp);
    }

    public void deactivateProduct(Long schoolId, Long productId) {
        List<SchoolProduct> links = schoolProductRepository.findBySchoolIdAndIsActive(schoolId, true);
        links.stream()
                .filter(sp -> sp.getProductId().equals(productId))
                .forEach(sp -> {
                    sp.setIsActive(false);
                    sp.setDeactivatedAt(LocalDateTime.now());
                    schoolProductRepository.save(sp);
                });
    }
}
