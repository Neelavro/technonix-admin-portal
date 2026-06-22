package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.BillingRateRequest;
import com.example.platform_admin.dto.BillingRateResponse;
import com.example.platform_admin.entity.SchoolBillingRate;
import com.example.platform_admin.repository.SchoolBillingRateRepository;
import com.example.platform_admin.repository.SchoolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * CRUD for per-school billing rates. Used by the platform admin to configure
 * "School X pays 10 BDT × active enrollments / month" etc.
 */
@Service
@RequiredArgsConstructor
public class BillingRateService {

    private final SchoolBillingRateRepository rateRepo;
    private final SchoolRepository schoolRepo;

    public List<BillingRateResponse> list(Long schoolId) {
        ensureSchool(schoolId);
        return rateRepo.findBySchoolIdOrderByCodeAsc(schoolId).stream()
                .map(BillingRateResponse::from)
                .toList();
    }

    @Transactional
    public BillingRateResponse create(Long schoolId, BillingRateRequest req) {
        ensureSchool(schoolId);
        String code = req.getCode().trim().toUpperCase();
        if (rateRepo.existsBySchoolIdAndCode(schoolId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "code '" + code + "' already exists for this school");
        }
        SchoolBillingRate r = new SchoolBillingRate();
        r.setSchoolId(schoolId);
        r.setCode(code);
        r.setName(req.getName().trim());
        r.setRateType(req.getRateType());
        r.setAmount(req.getAmount());
        r.setDescription(req.getDescription());
        r.setIsActive(req.getIsActive() == null ? true : req.getIsActive());
        return BillingRateResponse.from(rateRepo.save(r));
    }

    @Transactional
    public BillingRateResponse update(Long schoolId, Long rateId, BillingRateRequest req) {
        SchoolBillingRate r = rateRepo.findById(rateId).orElseThrow(() ->
                new EntityNotFoundException("BillingRate", rateId));
        if (!r.getSchoolId().equals(schoolId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rate not found for this school");
        }
        String code = req.getCode().trim().toUpperCase();
        if (!code.equals(r.getCode()) && rateRepo.existsBySchoolIdAndCode(schoolId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "code '" + code + "' already exists for this school");
        }
        r.setCode(code);
        r.setName(req.getName().trim());
        r.setRateType(req.getRateType());
        r.setAmount(req.getAmount());
        r.setDescription(req.getDescription());
        if (req.getIsActive() != null) r.setIsActive(req.getIsActive());
        return BillingRateResponse.from(rateRepo.save(r));
    }

    @Transactional
    public void delete(Long schoolId, Long rateId) {
        SchoolBillingRate r = rateRepo.findById(rateId).orElseThrow(() ->
                new EntityNotFoundException("BillingRate", rateId));
        if (!r.getSchoolId().equals(schoolId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rate not found for this school");
        }
        rateRepo.delete(r);
    }

    private void ensureSchool(Long schoolId) {
        if (!schoolRepo.existsById(schoolId)) {
            throw new EntityNotFoundException("School", schoolId);
        }
    }
}
