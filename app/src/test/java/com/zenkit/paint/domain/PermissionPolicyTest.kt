package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionPolicyTest {

    @Test
    fun legacyWritePermissionNeededOnlyUpToApi28() {
        assertTrue(PermissionPolicy.needsLegacyWritePermission(26))
        assertTrue(PermissionPolicy.needsLegacyWritePermission(28))
        assertFalse(PermissionPolicy.needsLegacyWritePermission(29))
        assertFalse(PermissionPolicy.needsLegacyWritePermission(36))
    }

    @Test
    fun requestedPermissionsDependOnSdk() {
        assertEquals(emptyList(), PermissionPolicy.requested(29))
        assertEquals(emptyList(), PermissionPolicy.requested(36))
        assertEquals(listOf(PermissionPolicy.WRITE_EXTERNAL_STORAGE), PermissionPolicy.requested(28))
        assertEquals(listOf(PermissionPolicy.WRITE_EXTERNAL_STORAGE), PermissionPolicy.requested(26))
    }

    @Test
    fun savingIsAllowedWithoutGrantOnScopedStorage() {
        assertTrue(PermissionPolicy.canSaveToGallery(29, emptySet()))
        assertTrue(PermissionPolicy.canSaveToGallery(36, emptySet()))
    }

    @Test
    fun savingRequiresLegacyGrantOnOlderSystems() {
        assertFalse(PermissionPolicy.canSaveToGallery(28, emptySet()))
        assertTrue(PermissionPolicy.canSaveToGallery(28, setOf(PermissionPolicy.WRITE_EXTERNAL_STORAGE)))
    }
}
