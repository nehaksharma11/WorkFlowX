package com.workflowx.audit;

import com.workflowx.auth.RoleName;
import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.common.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class AuditLogService {
    private final AuditLogRepository auditLogs;
    private final UserAccountRepository users;

    public AuditLogService(AuditLogRepository auditLogs, UserAccountRepository users) {
        this.auditLogs = auditLogs;
        this.users = users;
    }

    @Transactional
    public void record(UserAccount actor, String action, String entityType,
                       Long entityId, String details) {
        auditLogs.save(new AuditLog(actor, action, entityType, entityId, details));
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> find(String email, String action, String entityType,
                                       Long entityId, Long actorId, Pageable pageable) {
        UserAccount requester = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        boolean admin = requester.getRoles().stream()
                .anyMatch(role -> role.getName() == RoleName.ADMIN);
        if (!admin) {
            throw new AccessDeniedException("Only administrators can view audit logs");
        }

        Specification<AuditLog> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (action != null && !action.isBlank()) {
                predicates.add(builder.equal(root.get("action"), action));
            }
            if (entityType != null && !entityType.isBlank()) {
                predicates.add(builder.equal(root.get("entityType"), entityType));
            }
            if (entityId != null) {
                predicates.add(builder.equal(root.get("entityId"), entityId));
            }
            if (actorId != null) {
                predicates.add(builder.equal(root.get("actor").get("id"), actorId));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return auditLogs.findAll(specification, pageable).map(AuditLogResponse::from);
    }
}
