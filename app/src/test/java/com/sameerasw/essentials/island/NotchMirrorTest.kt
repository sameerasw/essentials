package com.sameerasw.essentials.island

import com.sameerasw.essentials.domain.diy.Action
import com.sameerasw.essentials.domain.diy.ActionGsonAdapter
import com.sameerasw.essentials.island.model.NotchMirrorShape
import org.junit.Assert.assertEquals
import org.junit.Test

class NotchMirrorTest {
    @Test
    fun shapeFromKeyMapsAllShapesAndDefaultsToSquircle() {
        assertEquals(NotchMirrorShape.SQUIRCLE, NotchMirrorShape.fromKey("squircle"))
        assertEquals(NotchMirrorShape.PORTRAIT_OVAL, NotchMirrorShape.fromKey("portrait_oval"))
        assertEquals(NotchMirrorShape.CIRCLE, NotchMirrorShape.fromKey("circle"))
        assertEquals(NotchMirrorShape.WIDE_PILL, NotchMirrorShape.fromKey("wide_pill"))
        assertEquals(NotchMirrorShape.SQUIRCLE, NotchMirrorShape.fromKey(null))
        assertEquals(NotchMirrorShape.SQUIRCLE, NotchMirrorShape.fromKey("unknown"))
    }

    @Test
    fun openNotchMirrorActionRoundTripsThroughJson() {
        val json = ActionGsonAdapter.toJson(Action.OpenNotchMirror)
        assertEquals(Action.OpenNotchMirror, ActionGsonAdapter.fromJson(json))
    }
}
