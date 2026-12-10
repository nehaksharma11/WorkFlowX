package com.workflowx.department;

import com.workflowx.common.exception.DuplicateResourceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@DirtiesContext
class DepartmentServiceTest {
    @Autowired
    private DepartmentService departmentService;

    @Test
    void createsAndRejectsDuplicateDepartmentNames() {
        DepartmentResponse created =
                departmentService.create(new DepartmentRequest("Engineering"));

        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Engineering");
        assertThatThrownBy(() ->
                departmentService.create(new DepartmentRequest("engineering")))
                .isInstanceOf(DuplicateResourceException.class);
    }
}
