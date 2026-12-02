package com.proyecto.servicios.model.banco;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DomicilioDtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void acceptsInternationalPostalCodesAndCountryNames() {
        var domicilio = DomicilioDto.builder()
                .calle("Baker Street")
                .numeroExterior("221B")
                .colonia("Marylebone")
                .municipio("London")
                .estado("Greater London")
                .codigoPostal("NW1 6XE")
                .pais("Côte d'Ivoire")
                .build();

        assertTrue(validator.validate(domicilio).isEmpty());
    }

    @Test
    void rejectsUnsupportedPostalCodeCharacters() {
        var domicilio = DomicilioDto.builder()
                .calle("Baker Street")
                .numeroExterior("221B")
                .colonia("Marylebone")
                .municipio("London")
                .estado("Greater London")
                .codigoPostal("NW1#$XE")
                .pais("United Kingdom")
                .build();

        assertTrue(validator.validate(domicilio).stream()
                .anyMatch(violation -> "codigoPostal".equals(violation.getPropertyPath().toString())));
    }

    @Test
    void acceptsColoniaWith625Characters() {
        var domicilio = DomicilioDto.builder()
                .calle("Baker Street")
                .numeroExterior("221B")
                .colonia("C".repeat(625))
                .municipio("London")
                .estado("Greater London")
                .codigoPostal("NW1 6XE")
                .pais("United Kingdom")
                .build();

        assertTrue(validator.validate(domicilio).isEmpty());
    }

    @Test
    void rejectsColoniaWithMoreThan2000Characters() {
        var domicilio = DomicilioDto.builder()
                .calle("Baker Street")
                .numeroExterior("221B")
                .colonia("C".repeat(2001))
                .municipio("London")
                .estado("Greater London")
                .codigoPostal("NW1 6XE")
                .pais("United Kingdom")
                .build();

        assertTrue(validator.validate(domicilio).stream()
                .anyMatch(violation -> "colonia".equals(violation.getPropertyPath().toString())));
    }
}
