package com.example.core.security

import com.example.core.common.PermissionChecker
import com.example.feature.auth.domain.AuthFormValidator
import com.example.feature.auth.domain.EmailValidationError
import com.example.feature.auth.domain.PasswordValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndPermissionTest {

    @Test
    fun `deep link validator enforces allowlist, blocks traversal and blocks cross-tenant access`() {
        val valid = DeepLinkValidator.parseAndValidate(
            rawUri = "https://app.smartcommerce.example/invoices/INV-1042?business_id=biz_1",
            activeBusinessId = "biz_1",
            allowedHosts = setOf("app.smartcommerce.example"),
        )
        assertNotNull(valid)
        assertEquals("invoices", valid?.module)
        assertEquals("INV-1042", valid?.resourceId)

        // Cross-business deep link must be rejected
        val crossTenant = DeepLinkValidator.parseAndValidate(
            rawUri = "https://app.smartcommerce.example/invoices/INV-1042?business_id=biz_2",
            activeBusinessId = "biz_1",
            allowedHosts = setOf("app.smartcommerce.example"),
        )
        assertNull(crossTenant)

        // Path traversal & unsafe schemes must be rejected
        assertNull(DeepLinkValidator.parseAndValidate("javascript:alert(1)", "biz_1"))
        assertNull(DeepLinkValidator.parseAndValidate("http://app.smartcommerce.example/pos", "biz_1"))
        assertNull(DeepLinkValidator.parseAndValidate("https://app.smartcommerce.example/invoices/../admin", "biz_1"))
        assertNull(DeepLinkValidator.parseAndValidate("https://evil.example/invoices/1", "biz_1", setOf("app.smartcommerce.example")))
    }

    @Test
    fun `file upload validator validates mime type, size bounds and filename safety`() {
        assertEquals(
            FileUploadValidator.ValidationResult.Valid,
            FileUploadValidator.validate("receipt.png", "image/png", 1024L),
        )
        assertEquals(
            FileUploadValidator.ValidationResult.Invalid(FileUploadValidator.Reason.UNSUPPORTED_MIME_TYPE),
            FileUploadValidator.validate("payload.apk", "application/vnd.android.package-archive", 1024L),
        )
        assertEquals(
            FileUploadValidator.ValidationResult.Invalid(FileUploadValidator.Reason.FILE_TOO_LARGE),
            FileUploadValidator.validate("huge.jpg", "image/jpeg", FileUploadValidator.DEFAULT_MAX_BYTES + 1),
        )
        assertEquals(
            FileUploadValidator.ValidationResult.Invalid(FileUploadValidator.Reason.INVALID_FILE_NAME),
            FileUploadValidator.validate("../secret.png", "image/png", 512L),
        )
    }

    @Test
    fun `permission checker supports exact, wildcard module and superuser grants`() {
        val managerGrants = setOf("products.*", "pos.operate")
        assertTrue(PermissionChecker.hasPermission(managerGrants, "products.view"))
        assertTrue(PermissionChecker.hasPermission(managerGrants, "products.categories"))
        assertTrue(PermissionChecker.hasPermission(managerGrants, "pos.operate"))
        assertFalse(PermissionChecker.hasPermission(managerGrants, "accounting.view"))
        assertTrue(PermissionChecker.hasPermission(setOf("*"), "payroll.approve"))
    }

    @Test
    fun `auth form validator catches empty and invalid credentials`() {
        val empty = AuthFormValidator.validate("", "")
        assertFalse(empty.isValid)
        assertEquals(EmailValidationError.REQUIRED, empty.emailError)
        assertEquals(PasswordValidationError.REQUIRED, empty.passwordError)

        val bad = AuthFormValidator.validate("not-an-email", "123")
        assertFalse(bad.isValid)
        assertEquals(EmailValidationError.INVALID_FORMAT, bad.emailError)
        assertEquals(PasswordValidationError.TOO_SHORT, bad.passwordError)

        val valid = AuthFormValidator.validate("owner@commerce.com", "strongPass123")
        assertTrue(valid.isValid)
    }
}
