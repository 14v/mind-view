package com.example.mindview.ui.mindmap

import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.model.NodeAddress
import com.example.mindview.domain.repository.MindMapRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MindMapViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeMindMapRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the map opens on the root with the root selected`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("Root", "A", "B"), state.rows.map { it.node.text })
        assertEquals(ROOT.key, state.selectedKey)
        assertEquals(MindMapViewMode.TREE, state.viewMode)
    }

    @Test
    fun `a node selected in text mode is still selected back in tree mode`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onViewModeSelected(MindMapViewMode.TEXT)
        advanceUntilIdle()
        val branch = viewModel.uiState.value.rows.single { it.node.text == "B" }
        viewModel.onNodeSelected(branch.node)
        advanceUntilIdle()

        viewModel.onViewModeSelected(MindMapViewMode.TREE)
        advanceUntilIdle()
        val state = viewModel.uiState.value

        assertEquals(MindMapViewMode.TREE, state.viewMode)
        assertEquals(branch.node.key, state.selectedKey)
        // The tree can find the row to centre on.
        assertEquals(2, state.selectedIndex)
    }

    @Test
    fun `folding a branch keeps the selection and hides the descendants`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        val a = viewModel.uiState.value.rows.single { it.node.text == "A" }
        viewModel.onNodeToggled(a.node)
        advanceUntilIdle()
        assertEquals(listOf("Root", "A", "A1", "B"), viewModel.uiState.value.rows.map { it.node.text })

        viewModel.onNodeSelected(a.node)
        viewModel.onNodeToggled(a.node)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("Root", "A", "B"), state.rows.map { it.node.text })
        assertEquals(a.node.key, state.selectedKey)
    }

    @Test
    fun `reopening a branch does not read it again`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val a = viewModel.uiState.value.rows.single { it.node.text == "A" }

        repeat(3) {
            viewModel.onNodeToggled(a.node)
            advanceUntilIdle()
        }

        assertTrue("reads=${repository.reads}", repository.reads.count { it == a.node.key } == 1)
    }

    /**
     * The ui state only runs while it has a subscriber, so the test keeps one for its lifetime —
     * without it every read would return the initial state.
     */
    private fun TestScope.viewModel(): MindMapViewModel {
        val viewModel = MindMapViewModel(
            document = DocumentRef("content://doc", "Roadmap.mm", 128, 0L),
            mindMapRepository = repository,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    private class FakeMindMapRepository : MindMapRepository {
        val reads = mutableListOf<Long>()

        override suspend fun openRoot(uri: String): MindMapNode = ROOT

        override suspend fun readChildren(node: MindMapNode): List<MindMapNode> {
            reads += node.key
            return CHILDREN[node.key].orEmpty()
        }
    }

    private companion object {
        fun node(text: String, hasChildren: Boolean, offset: Long) = MindMapNode(
            id = "ID_$offset",
            text = text,
            hasChildren = hasChildren,
            isFolded = false,
            link = null,
            address = NodeAddress("content://doc", offset, offset + 50),
        )

        val ROOT = node("Root", true, 1)
        val A = node("A", true, 2)
        val B = node("B", false, 3)
        val A1 = node("A1", false, 4)

        val CHILDREN = mapOf(ROOT.key to listOf(A, B), A.key to listOf(A1))
    }
}
