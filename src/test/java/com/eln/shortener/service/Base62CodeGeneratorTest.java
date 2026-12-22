package com.eln.shortener.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class Base62CodeGeneratorTest {

    private final Base62CodeGenerator generator = new Base62CodeGenerator();

    @Test
    void generatedCodesAreSevenBase62Chars() {
        for (int i = 0; i < 200; i++) {
            String code = generator.generate();
            assertEquals(7, code.length());
            assertTrue(code.chars().allMatch(c -> Base62CodeGenerator.ALPHABET.indexOf(c) >= 0),
                    "non-base62 char in " + code);
        }
    }

    @Test
    void generatedCodesAreEffectivelyUnique() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            codes.add(generator.generate());
        }
        assertEquals(1000, codes.size());
    }

    @Test
    void customLengthIsRespected() {
        assertEquals(4, generator.generate(4).length());
        assertEquals(12, generator.generate(12).length());
    }

    @Test
    void aliasPatternAcceptsLettersDigitsDashUnderscore() {
        assertTrue(Base62CodeGenerator.isValidAlias("my-link_1"));
        assertTrue(Base62CodeGenerator.isValidAlias("abc"));
        assertFalse(Base62CodeGenerator.isValidAlias("ab"));
        assertFalse(Base62CodeGenerator.isValidAlias("has space"));
        assertFalse(Base62CodeGenerator.isValidAlias("dot.name"));
        assertFalse(Base62CodeGenerator.isValidAlias("a".repeat(33)));
        assertFalse(Base62CodeGenerator.isValidAlias(null));
    }

    @Test
    void reservedAliasesAreFlagged() {
        assertTrue(Base62CodeGenerator.isReserved("api"));
        assertTrue(Base62CodeGenerator.isReserved("API"));
        assertFalse(Base62CodeGenerator.isReserved("my-api"));
    }
}
