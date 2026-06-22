package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.SchoolRequest;
import com.example.platform_admin.dto.SchoolResponse;
import com.example.platform_admin.entity.*;
import com.example.platform_admin.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SchoolService {

    private final SchoolRepository schoolRepository;
    private final SchoolIpRepository schoolIpRepository;
    private final SchoolProductRepository schoolProductRepository;
    private final ProductRepository productRepository;

    @CacheEvict(value = "schoolList", allEntries = true)
    public SchoolResponse createSchool(SchoolRequest request) {
        School school = new School();
        mapRequestToSchool(request, school);
        school.setStatus(SchoolStatus.ACTIVE);
        school.setOnboardedAt(LocalDateTime.now());
        school = schoolRepository.save(school);
        return SchoolResponse.from(school, List.of());
    }

    @CacheEvict(value = "schoolList", allEntries = true)
    public SchoolResponse updateSchool(Long id, SchoolRequest request) {
        School school = getSchoolEntity(id);
        mapRequestToSchool(request, school);
        school = schoolRepository.save(school);
        return buildResponse(school);
    }

    public SchoolResponse getSchool(Long id) {
        School school = getSchoolEntity(id);
        return buildResponse(school);
    }

    @Cacheable("schoolList")
    public List<SchoolResponse> getAllSchools(SchoolStatus status) {
        List<School> schools = (status != null)
                ? schoolRepository.findByStatus(status)
                : schoolRepository.findAll();
        return schools.stream().map(this::buildResponse).collect(Collectors.toList());
    }

    @CacheEvict(value = "schoolList", allEntries = true)
    public void deleteSchool(Long id) {
        School school = getSchoolEntity(id);
        schoolRepository.delete(school);
    }

    public SchoolIp addIp(Long schoolId, String ipAddress, String label) {
        getSchoolEntity(schoolId); // validate exists
        SchoolIp ip = new SchoolIp();
        ip.setSchoolId(schoolId);
        ip.setIpAddress(ipAddress);
        ip.setLabel(label);
        return schoolIpRepository.save(ip);
    }

    public void removeIp(Long ipId) {
        SchoolIp ip = schoolIpRepository.findById(ipId)
                .orElseThrow(() -> new EntityNotFoundException("IP entry", ipId));
        schoolIpRepository.delete(ip);
    }

    public List<SchoolIp> getIps(Long schoolId) {
        return schoolIpRepository.findBySchoolId(schoolId);
    }

    public List<Product> getActiveProducts(Long schoolId) {
        List<SchoolProduct> activeLinks = schoolProductRepository.findBySchoolIdAndIsActive(schoolId, true);
        return activeLinks.stream()
                .map(sp -> productRepository.findById(sp.getProductId()).orElse(null))
                .filter(p -> p != null)
                .collect(Collectors.toList());
    }

    private School getSchoolEntity(Long id) {
        return schoolRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("School", id));
    }

    private SchoolResponse buildResponse(School school) {
        List<Product> activeProducts = getActiveProducts(school.getId());
        return SchoolResponse.from(school, activeProducts);
    }

    private void mapRequestToSchool(SchoolRequest request, School school) {
        school.setName(request.getName());
        school.setContactEmail(request.getContactEmail());
        school.setContactPhone(request.getContactPhone());
        school.setAddress(request.getAddress());
        school.setCountry(request.getCountry());
        school.setTimezone(request.getTimezone());
        school.setPlan(request.getPlan());
        school.setNotes(request.getNotes());
        if (request.getMetricsEndpoint() != null) {
            school.setMetricsEndpoint(request.getMetricsEndpoint().trim().isEmpty()
                    ? null : request.getMetricsEndpoint().trim());
        }
        // Only update the secret if a non-blank value was sent — empty input leaves
        // the existing secret in place (so editing a school doesn't accidentally wipe it).
        if (request.getMetricsSecret() != null && !request.getMetricsSecret().isBlank()) {
            school.setMetricsSecret(request.getMetricsSecret().trim());
        }
    }
}
