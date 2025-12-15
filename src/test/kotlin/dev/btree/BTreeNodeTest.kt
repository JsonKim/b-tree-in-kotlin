package dev.btree

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BTreeNodeTest {
    private fun createNode(
        id: Int = 1,
        isLeaf: Boolean = true,
        keyCount: Int = 0,
        keys: IntArray = IntArray(MAX_KEYS),
        children: IntArray = IntArray(MAX_CHILDREN),
    ): BTreeNode = BTreeNode(id, isLeaf, keyCount, keys, children)

    @Test
    fun `DEGREE는 4이다`() {
        assertEquals(4, DEGREE)
    }

    @Test
    fun `MAX_KEYS는 2t-1 = 7이다`() {
        assertEquals(7, MAX_KEYS)
    }

    @Test
    fun `MIN_KEYS는 t-1 = 3이다`() {
        assertEquals(3, MIN_KEYS)
    }

    @Test
    fun `MAX_CHILDREN은 2t = 8이다`() {
        assertEquals(8, MAX_CHILDREN)
    }

    @Test
    fun `BTreeNode는 id를 저장한다`() {
        val node = createNode(id = 1)
        assertEquals(1, node.id)
    }

    @Test
    fun `BTreeNode는 isLeaf를 저장한다`() {
        val leafNode = createNode(id = 1, isLeaf = true)
        assertTrue(leafNode.isLeaf)

        val internalNode = createNode(id = 2, isLeaf = false)
        assertFalse(internalNode.isLeaf)
    }

    @Test
    fun `BTreeNode는 keyCount를 저장한다`() {
        val node = createNode(keyCount = 3)
        assertEquals(3, node.keyCount)
    }

    @Test
    fun `BTreeNode의 keys 배열은 MAX_KEYS 크기를 갖는다`() {
        val node = createNode()
        assertEquals(MAX_KEYS, node.keys.size)
    }

    @Test
    fun `BTreeNode의 children 배열은 MAX_CHILDREN 크기를 갖는다`() {
        val node = createNode(isLeaf = false)
        assertEquals(MAX_CHILDREN, node.children.size)
    }

    @Test
    fun `BTreeNode는 keys를 저장한다`() {
        val keys = IntArray(MAX_KEYS)
        keys[0] = 10
        keys[1] = 20
        keys[2] = 30

        val node = createNode(keyCount = 3, keys = keys)

        assertEquals(10, node.keys[0])
        assertEquals(20, node.keys[1])
        assertEquals(30, node.keys[2])
    }

    @Test
    fun `BTreeNode는 children id를 저장한다`() {
        val children = IntArray(MAX_CHILDREN)
        children[0] = 2
        children[1] = 3
        children[2] = 4

        val node = createNode(id = 1, isLeaf = false, keyCount = 2, children = children)

        assertEquals(2, node.children[0])
        assertEquals(3, node.children[1])
        assertEquals(4, node.children[2])
    }
}
