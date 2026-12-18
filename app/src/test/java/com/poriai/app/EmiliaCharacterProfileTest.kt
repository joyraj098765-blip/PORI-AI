package com.poriai.app

import org.junit.Assert.assertTrue
import org.junit.Test

class EmiliaCharacterProfileTest {
    @Test
    fun canonicalReferenceIsTheApprovedSeatedAnimeDesign() {
        assertTrue(EmiliaCharacterProfile.canonicalReference.contains("seated 2D anime Emilia"))
        assertTrue(EmiliaCharacterProfile.identitySummary.contains("violet eyes"))
        assertTrue(EmiliaCharacterProfile.identitySummary.contains("white/lilac outfit"))
    }

    @Test
    fun everyImplementedAvatarStateHasAUserFacingDescription() {
        PoriAvatarState.values().forEach { state ->
            assertTrue(EmiliaCharacterProfile.stateDescription(state).isNotBlank())
        }
    }
}
