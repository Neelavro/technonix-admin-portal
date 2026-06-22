package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.CredentialRequest;
import com.example.platform_admin.entity.SchoolCredential;
import com.example.platform_admin.repository.SchoolCredentialRepository;
import com.example.platform_admin.util.AesEncryptionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CredentialVaultService {

    private final SchoolCredentialRepository credentialRepository;
    private final AesEncryptionUtil aesEncryptionUtil;
    private final AuditLogService auditLogService;

    public SchoolCredential storeCredential(Long schoolId, CredentialRequest request, String adminUsername) {
        SchoolCredential credential = new SchoolCredential();
        credential.setSchoolId(schoolId);
        credential.setService(request.getService());
        credential.setUsername(request.getUsername());
        credential.setEncryptedPassword(aesEncryptionUtil.encrypt(request.getPassword()));
        credential.setAccessReason(request.getAccessReason());
        credential.setLastAccessedBy(adminUsername);
        credential.setLastAccessedAt(LocalDateTime.now());
        return credentialRepository.save(credential);
    }

    public String getCredential(Long schoolId, String service, String accessReason,
                                 String adminUsername, Long adminId, String ipAddress) {
        SchoolCredential credential = credentialRepository.findBySchoolIdAndService(schoolId, service)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Credential not found for school " + schoolId + " service " + service));

        credential.setLastAccessedBy(adminUsername);
        credential.setLastAccessedAt(LocalDateTime.now());
        credential.setAccessReason(accessReason);
        credentialRepository.save(credential);

        auditLogService.log(adminId, adminUsername, "REVEAL_CREDENTIAL",
                "SchoolCredential", credential.getId().toString(),
                ipAddress, "Service: " + service + " | Reason: " + accessReason);

        return aesEncryptionUtil.decrypt(credential.getEncryptedPassword());
    }

    public List<SchoolCredential> listCredentials(Long schoolId) {
        List<SchoolCredential> credentials = credentialRepository.findBySchoolId(schoolId);
        // Strip encrypted password before returning
        credentials.forEach(c -> c.setEncryptedPassword(null));
        return credentials;
    }

    public void deleteCredential(Long id) {
        SchoolCredential credential = credentialRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("SchoolCredential", id));
        credentialRepository.delete(credential);
    }
}
