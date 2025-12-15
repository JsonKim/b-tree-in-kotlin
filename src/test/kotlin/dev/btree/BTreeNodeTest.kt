package dev.btree

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BTreeNodeTest {
    private val config = BTreeConfig.DEFAULT

    private fun createNode(
        id: Int = 1,
        isLeaf: Boolean = true,
        keyCount: Int = 0,
        keys: IntArray = IntArray(config.maxKeys),
        children: IntArray = IntArray(config.maxChildren),
    ): BTreeNode = BTreeNode(id, isLeaf, keyCount, keys, children)

    @Test
    fun `기본 설정의 degree는 4이다`() {
        assertEquals(4, config.degree)
    }

    @Test
    fun `maxKeys는 2t-1 공식으로 계산된다`() {
        assertEquals(2 * config.degree - 1, config.maxKeys)
        assertEquals(7, config.maxKeys)
    }

    @Test
    fun `minKeys는 t-1 공식으로 계산된다`() {
        assertEquals(config.degree - 1, config.minKeys)
        assertEquals(3, config.minKeys)
    }

    @Test
    fun `maxChildren은 2t 공식으로 계산된다`() {
        assertEquals(2 * config.degree, config.maxChildren)
        assertEquals(8, config.maxChildren)
    }

    @Test
    fun `degree가 다른 설정을 생성할 수 있다`() {
        val customConfig = BTreeConfig(degree = 3)
        assertEquals(5, customConfig.maxKeys)
        assertEquals(2, customConfig.minKeys)
        assertEquals(6, customConfig.maxChildren)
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
    fun `BTreeNode의 keys 배열은 maxKeys 크기를 갖는다`() {
        val node = createNode()
        assertEquals(config.maxKeys, node.keys.size)
    }

    @Test
    fun `BTreeNode의 children 배열은 maxChildren 크기를 갖는다`() {
        val node = createNode(isLeaf = false)
        assertEquals(config.maxChildren, node.children.size)
    }

    @Test
    fun `BTreeNode는 keys를 저장한다`() {
        val keys = IntArray(config.maxKeys)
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
        val children = IntArray(config.maxChildren)
        children[0] = 2
        children[1] = 3
        children[2] = 4

        val node = createNode(id = 1, isLeaf = false, keyCount = 2, children = children)

        assertEquals(2, node.children[0])
        assertEquals(3, node.children[1])
        assertEquals(4, node.children[2])
    }
}
