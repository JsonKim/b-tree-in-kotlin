package dev.btree

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryNodeManagerTest {
    private lateinit var manager: InMemoryNodeManager
    private val config = BTreeConfig.DEFAULT

    @BeforeEach
    fun setUp() {
        manager = InMemoryNodeManager()
    }

    @Test
    fun `allocateNode는 isLeaf가 true일 때 리프 노드를 생성한다`() {
        val node = manager.allocateNode(isLeaf = true)

        assertTrue(node.isLeaf)
    }

    @Test
    fun `allocateNode는 isLeaf가 false일 때 내부 노드를 생성한다`() {
        val node = manager.allocateNode(isLeaf = false)

        assertFalse(node.isLeaf)
    }

    @Test
    fun `allocateNode는 keyCount가 0인 노드를 생성한다`() {
        val node = manager.allocateNode(isLeaf = true)

        assertEquals(0, node.keyCount)
    }

    @Test
    fun `allocateNode는 고유한 ID를 할당한다`() {
        val node1 = manager.allocateNode(isLeaf = true)
        val node2 = manager.allocateNode(isLeaf = true)
        val node3 = manager.allocateNode(isLeaf = false)

        val ids = setOf(node1.id, node2.id, node3.id)
        assertEquals(3, ids.size)
    }

    @Test
    fun `allocateNode는 연속 호출 시 증가하는 ID를 할당한다`() {
        val node1 = manager.allocateNode(isLeaf = true)
        val node2 = manager.allocateNode(isLeaf = true)

        assertTrue(node2.id > node1.id)
    }

    @Test
    fun `allocateNode는 노드를 저장소에 자동 저장한다`() {
        val node = manager.allocateNode(isLeaf = true)

        val read = manager.readNode(node.id)
        assertNotNull(read)
        assertEquals(node.id, read.id)
    }

    @Test
    fun `readNode는 존재하는 노드를 반환한다`() {
        val created = manager.allocateNode(isLeaf = true)

        val read = manager.readNode(created.id)

        assertNotNull(read)
        assertEquals(created, read)
    }

    @Test
    fun `readNode는 존재하지 않는 ID에 null을 반환한다`() {
        val result = manager.readNode(999)

        assertNull(result)
    }

    @Test
    fun `updateNode는 기존 노드를 업데이트한다`() {
        val original = manager.allocateNode(isLeaf = true)

        val updatedKeys = IntArray(config.maxKeys)
        updatedKeys[0] = 10
        updatedKeys[1] = 20
        val updated = original.copy(keyCount = 2, keys = updatedKeys)
        manager.updateNode(updated)

        val read = manager.readNode(original.id)
        assertNotNull(read)
        assertEquals(2, read.keyCount)
        assertEquals(10, read.keys[0])
        assertEquals(20, read.keys[1])
    }

    @Test
    fun `updateNode는 존재하지 않는 노드에 대해 예외를 발생시킨다`() {
        val nonExistentNode =
            BTreeNode(
                id = 999,
                isLeaf = true,
                keyCount = 0,
                keys = IntArray(config.maxKeys),
                children = IntArray(config.maxChildren),
            )

        val exception =
            org.junit.jupiter.api.assertThrows<IllegalArgumentException> {
                manager.updateNode(nonExistentNode)
            }
        assertEquals("Node 999 does not exist", exception.message)
    }

    @Test
    fun `deleteNode는 노드를 삭제한다`() {
        val node = manager.allocateNode(isLeaf = true)
        val nodeId = node.id

        manager.deleteNode(nodeId)

        assertNull(manager.readNode(nodeId))
    }

    @Test
    fun `deleteNode는 존재하지 않는 ID를 삭제해도 예외가 발생하지 않는다`() {
        manager.deleteNode(999)
    }

    @Test
    fun `getRoot는 초기 상태에서 null을 반환한다`() {
        assertNull(manager.getRoot())
    }

    @Test
    fun `setRoot는 루트 노드를 설정한다`() {
        val root = manager.allocateNode(isLeaf = true)

        manager.setRoot(root)

        val retrievedRoot = manager.getRoot()
        assertNotNull(retrievedRoot)
        assertEquals(root.id, retrievedRoot.id)
    }

    @Test
    fun `setRoot에 null을 전달하면 루트를 해제한다`() {
        val root = manager.allocateNode(isLeaf = true)
        manager.setRoot(root)

        manager.setRoot(null)

        assertNull(manager.getRoot())
    }

    @Test
    fun `setRoot 후 해당 노드를 업데이트하면 getRoot도 업데이트된 노드를 반환한다`() {
        val root = manager.allocateNode(isLeaf = true)
        manager.setRoot(root)

        val updatedKeys = IntArray(config.maxKeys)
        updatedKeys[0] = 100
        val updated = root.copy(keyCount = 1, keys = updatedKeys)
        manager.updateNode(updated)

        val retrievedRoot = manager.getRoot()
        assertNotNull(retrievedRoot)
        assertEquals(1, retrievedRoot.keyCount)
        assertEquals(100, retrievedRoot.keys[0])
    }
}
