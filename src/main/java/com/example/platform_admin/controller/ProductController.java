package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.entity.Product;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.ProductService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse> getAllProducts() {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved", productService.getAllProducts()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createProduct(
            @RequestBody Product product,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var created = productService.createProduct(product);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "CREATE", "Product",
                created.getId().toString(), ip, "Created product: " + created.getName());
        return ResponseEntity.ok(ApiResponse.success("Product created", created));
    }

    @PostMapping("/schools/{schoolId}/activate/{productId}")
    public ResponseEntity<ApiResponse> activateProduct(
            @PathVariable Long schoolId,
            @PathVariable Long productId,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var sp = productService.activateProduct(schoolId, productId);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "ACTIVATE_PRODUCT", "SchoolProduct",
                sp.getId().toString(), ip, "Activated product " + productId + " for school " + schoolId);
        return ResponseEntity.ok(ApiResponse.success("Product activated", sp));
    }

    @PostMapping("/schools/{schoolId}/deactivate/{productId}")
    public ResponseEntity<ApiResponse> deactivateProduct(
            @PathVariable Long schoolId,
            @PathVariable Long productId,
            Authentication auth,
            HttpServletRequest httpRequest) {
        productService.deactivateProduct(schoolId, productId);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "DEACTIVATE_PRODUCT", "SchoolProduct",
                productId.toString(), ip, "Deactivated product " + productId + " for school " + schoolId);
        return ResponseEntity.ok(ApiResponse.success("Product deactivated"));
    }

    private Long getAdminId(Authentication auth) {
        if (auth.getDetails() instanceof java.util.Map<?, ?> details) {
            Object adminId = details.get("adminId");
            if (adminId instanceof Number n) return n.longValue();
        }
        return null;
    }
}
