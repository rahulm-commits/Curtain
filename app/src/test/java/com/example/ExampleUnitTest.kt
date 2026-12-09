package com.example

import androidx.compose.ui.geometry.Offset
import com.example.domain.curtain.CurtainType
import com.example.ui.visualiser.VisualiserViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun all_nine_curtain_types_are_present() {
        assertEquals(9, CurtainType.entries.size)
        assertEquals(3, CurtainType.entries.count { it.isDouble })
        assertEquals(3, CurtainType.entries.count { it.isInsideWindow })
    }

    @Test
    fun mask_undo_redo_and_polygon_adjustment_work() {
        val vm = VisualiserViewModel()

        vm.commitStroke(listOf(Offset(0.1f, 0.1f), Offset(0.5f, 0.5f)), isEraser = false)
        assertTrue(vm.uiState.value.maskState.hasSelection)
        assertTrue(vm.uiState.value.maskState.canUndo)

        vm.undoMask()
        assertFalse(vm.uiState.value.maskState.hasSelection)
        assertTrue(vm.uiState.value.maskState.canRedo)

        vm.redoMask()
        assertTrue(vm.uiState.value.maskState.hasSelection)

        vm.addPolygonVertex(Offset(0.2f, 0.2f))
        vm.addPolygonVertex(Offset(0.8f, 0.2f))
        vm.addPolygonVertex(Offset(0.8f, 0.8f))
        vm.closeActivePolygon()
        assertEquals(1, vm.uiState.value.maskState.polygons.size)

        vm.movePolygonVertex(
            polygonIndex = 0,
            vertexIndex = 1,
            newNormalized = Offset(0.9f, 0.25f),
            isActivePolygon = false
        )
        assertEquals(Offset(0.9f, 0.25f), vm.uiState.value.maskState.polygons[0].vertices[1])

        vm.clearMaskSelection()
        assertFalse(vm.uiState.value.maskState.hasSelection)
    }
}
