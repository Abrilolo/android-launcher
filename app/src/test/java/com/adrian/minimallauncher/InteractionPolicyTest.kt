package com.adrian.minimallauncher

import com.adrian.minimallauncher.feature.EditorExitDecision
import com.adrian.minimallauncher.feature.editorExitDecision
import org.junit.Assert.assertEquals
import org.junit.Test

class InteractionPolicyTest {
    @Test fun unchangedEditorExitsWithoutConfirmation() {
        assertEquals(EditorExitDecision.EXIT, editorExitDecision(dirty = false, saving = false))
    }
    @Test fun unsavedChangesRequireConfirmationForEveryExitPath() {
        assertEquals(EditorExitDecision.CONFIRM, editorExitDecision(dirty = true, saving = false))
    }
    @Test fun pendingSaveCannotDiscardItsDraft() {
        assertEquals(EditorExitDecision.STAY, editorExitDecision(dirty = true, saving = true))
        assertEquals(EditorExitDecision.STAY, editorExitDecision(dirty = false, saving = true))
    }
}
