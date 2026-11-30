package com.bluemoon.hrm.service;

import com.bluemoon.hrm.dto.EmployeeCreateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EmployeeRequestValidationTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static EmployeeCreateRequest valid() {
        EmployeeCreateRequest r = new EmployeeCreateRequest();
        r.setEmployeeCode("NV-0012");
        r.setFullName("Phạm Văn Cường");
        r.setDateOfBirth(LocalDate.of(1990, 3, 12));
        r.setNationalId("001090012345");
        r.setPhone("0987654321");
        r.setEmail("cuong.pv@bluemoon.vn");
        r.setDepartmentId(1L);
        r.setJobPositionId(1L);
        return r;
    }

    private static boolean hasViolationOn(EmployeeCreateRequest r, String field) {
        return VALIDATOR.validate(r).stream().anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }

    @Test
    void validRequestHasNoViolation() {
        assertTrue(VALIDATOR.validate(valid()).isEmpty());
    }

    @Test
    void cmnd9DigitsIsValid() {
        EmployeeCreateRequest r = valid();
        r.setNationalId("123456789");
        assertTrue(VALIDATOR.validate(r).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678", "1234567890", "00109001234a", "0010900123456"})
    void nationalIdMustBe9Or12Digits(String bad) {
        EmployeeCreateRequest r = valid();
        r.setNationalId(bad);
        assertTrue(hasViolationOn(r, "nationalId"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"098765432", "09876543210", "09876-4321"})
    void phoneMustBe10Digits(String bad) {
        EmployeeCreateRequest r = valid();
        r.setPhone(bad);
        assertTrue(hasViolationOn(r, "phone"));
    }

    @Test
    void emailIsOptionalButMustBeValid() {
        EmployeeCreateRequest r = valid();
        r.setEmail(null);
        assertTrue(VALIDATOR.validate(r).isEmpty());
        r.setEmail("khong-phai-email");
        assertTrue(hasViolationOn(r, "email"));
    }

    @Test
    void birthDateNotInFuture() {
        EmployeeCreateRequest r = valid();
        r.setDateOfBirth(LocalDate.now().plusDays(1));
        assertTrue(hasViolationOn(r, "dateOfBirth"));
    }

    @Test
    void fullNameNotBlank() {
        EmployeeCreateRequest r = valid();
        r.setFullName("   ");
        assertTrue(hasViolationOn(r, "fullName"));
    }
}