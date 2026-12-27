package sk.sksv.timepassapp.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import sk.sksv.timepassapp.feature.auth.domain.validation.AuthInputValidator

class AuthInputValidatorTest {

    @Test
    fun normalizeHelpers_trimAndLowercaseWhereExpected() {
        assertEquals("user@example.com", AuthInputValidator.normalizeEmail("  User@Example.COM "))
        assertEquals("jane_doe", AuthInputValidator.normalizeUsername("  Jane_Doe "))
        assertEquals("Jane Doe", AuthInputValidator.normalizeDisplayName("  Jane Doe  "))
    }

    @Test
    fun validateUsername_rejectsInvalidFormatsAndAcceptsValid() {
        assertNotNull(AuthInputValidator.validateUsername("ab"))
        assertNotNull(AuthInputValidator.validateUsername(".jane"))
        assertNotNull(AuthInputValidator.validateUsername("jane."))
        assertNotNull(AuthInputValidator.validateUsername("jane..doe"))
        assertNotNull(AuthInputValidator.validateUsername("jane doe"))
        assertNull(AuthInputValidator.validateUsername("Jane_Doe.1"))
    }

    @Test
    fun validateEmailAndPassword_enforceBasicConstraints() {
        assertNotNull(AuthInputValidator.validateEmail("not-an-email"))
        assertNull(AuthInputValidator.validateEmail("alex@timehop.app"))
        assertNotNull(AuthInputValidator.validatePassword("12345"))
        assertNull(AuthInputValidator.validatePassword("123456"))
    }
}
