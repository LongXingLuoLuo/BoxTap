package com.boxtap.app.ui.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPermissionStateTest {
    @Test fun signalsOncePerGrantAcrossCallbackAndResume() {
        val permission = NotificationPermissionState()
        assertFalse(permission.update(false))
        assertTrue(permission.update(true))
        assertFalse(permission.update(true))
        assertFalse(permission.update(false))
        assertTrue(permission.update(true))
    }

    @Test fun initiallyGrantedUsesTheNormalStartupSync() {
        assertFalse(NotificationPermissionState().update(true))
    }
}
