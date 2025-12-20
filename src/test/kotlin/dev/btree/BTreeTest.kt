package dev.btree

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

@DslMarker
annotation class BTreeNodeDsl

@DisplayName("BTree")
class BTreeTest {
    private val config = BTreeConfig.DEFAULT

    // === 공통 DSL 기반 노드 빌더 ===

    @BTreeNodeDsl
    inner class NodeBuilder(
        private val nodeManager: InMemoryNodeManager,
        private val isLeaf: Boolean,
    ) {
        private var keys: List<Int> = emptyList()
        private var children: List<BTreeNode> = emptyList()

        /**
         * 노드의 키를 설정한다.
         *
         * 사용 예:
         * ```
         * keys(10, 20, 30)  // 3개의 키를 가진 노드
         * keys()             // 빈 노드 (keyCount = 0)
         * ```
         */
        fun keys(vararg values: Int) {
            this.keys = values.toList()
        }

        /**
         * 내부 노드의 자식들을 설정한다.
         *
         * 사용 예:
         * ```
         * children(leftChild, rightChild)
         * ```
         */
        fun children(vararg nodes: BTreeNode) {
            require(!isLeaf) { "리프 노드는 자식을 가질 수 없습니다" }
            this.children = nodes.toList()
        }

        internal fun build(): BTreeNode {
            require(keys.size <= config.maxKeys) {
                "키 개수(${keys.size})가 최대치(${config.maxKeys})를 초과합니다"
            }
            if (!isLeaf && keys.isNotEmpty()) {
                require(children.size == keys.size + 1) {
                    "내부 노드의 자식 수(${children.size})는 키 수(${keys.size}) + 1이어야 합니다"
                }
            }

            val node = nodeManager.allocateNode(isLeaf)
            val keysArray = keys.toIntArray().copyOf(config.maxKeys)
            val childrenArray =
                if (isLeaf) {
                    IntArray(config.maxChildren)
                } else {
                    children.map { it.id }.toIntArray().copyOf(config.maxChildren)
                }

            val updatedNode =
                node.copy(
                    keyCount = keys.size,
                    keys = keysArray,
                    children = childrenArray,
                )
            nodeManager.updateNode(updatedNode)
            return updatedNode
        }
    }

    /**
     * 리프 노드를 생성한다.
     *
     * 사용 예:
     * ```
     * // 키가 3개인 리프 노드
     * val node = leaf(nodeManager) {
     *     keys(10, 20, 30)
     * }
     * ```
     */
    private fun leaf(
        nodeManager: InMemoryNodeManager,
        block: NodeBuilder.() -> Unit,
    ): BTreeNode {
        val builder = NodeBuilder(nodeManager, isLeaf = true)
        builder.block()
        return builder.build()
    }

    /**
     * 내부 노드를 생성한다.
     *
     * 사용 예:
     * ```
     * // 2층 트리:
     * //        [30]
     * //       /    \
     * //   [10,20]  [40,50]
     *
     * val left = leaf(nodeManager) { keys(10, 20) }
     * val right = leaf(nodeManager) { keys(40, 50) }
     * val root = internal(nodeManager) {
     *     keys(30)
     *     children(left, right)
     * }
     * ```
     */
    private fun internal(
        nodeManager: InMemoryNodeManager,
        block: NodeBuilder.() -> Unit,
    ): BTreeNode {
        val builder = NodeBuilder(nodeManager, isLeaf = false)
        builder.block()
        return builder.build()
    }

    /**
     * 가득 찬 리프 노드를 생성한다.
     * 키 개수가 maxKeys와 일치하는지 검증한다.
     */
    private fun fullLeaf(
        nodeManager: InMemoryNodeManager,
        vararg keys: Int,
    ): BTreeNode {
        require(keys.size == config.maxKeys) {
            "가득 찬 리프는 ${config.maxKeys}개의 키가 필요합니다 (제공됨: ${keys.size})"
        }
        return leaf(nodeManager) { keys(*keys) }
    }

    /**
     * 가득 찬 내부 노드를 생성한다.
     * 키 개수가 maxKeys, 자식 개수가 maxChildren과 일치하는지 검증한다.
     */
    private fun fullInternal(
        nodeManager: InMemoryNodeManager,
        nodeKeys: IntArray,
        nodeChildren: List<BTreeNode>,
    ): BTreeNode {
        require(nodeKeys.size == config.maxKeys) {
            "가득 찬 내부 노드는 ${config.maxKeys}개의 키가 필요합니다"
        }
        require(nodeChildren.size == config.maxChildren) {
            "가득 찬 내부 노드는 ${config.maxChildren}개의 자식이 필요합니다"
        }
        return internal(nodeManager) {
            keys(*nodeKeys)
            children(*nodeChildren.toTypedArray())
        }
    }

    @Nested
    @DisplayName("findKeyIndex")
    inner class FindKeyIndexTest {
        @Test
        fun `빈 노드에서 탐색하면 인덱스 0과 false를 반환한다`() {
            val node = createNodeWithKeys()

            val (index, found) = findKeyIndex(node, 10)

            assertEquals(0, index)
            assertEquals(false, found)
        }

        @Test
        fun `단일 키 노드에서 존재하는 키를 탐색하면 해당 인덱스와 true를 반환한다`() {
            val node = createNodeWithKeys(10)

            val (index, found) = findKeyIndex(node, 10)

            assertEquals(0, index)
            assertEquals(true, found)
        }

        @Test
        fun `단일 키 노드에서 더 작은 키를 탐색하면 인덱스 0과 false를 반환한다`() {
            val node = createNodeWithKeys(10)

            val (index, found) = findKeyIndex(node, 5)

            assertEquals(0, index)
            assertEquals(false, found)
        }

        @Test
        fun `단일 키 노드에서 더 큰 키를 탐색하면 인덱스 1과 false를 반환한다`() {
            val node = createNodeWithKeys(10)

            val (index, found) = findKeyIndex(node, 15)

            assertEquals(1, index)
            assertEquals(false, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 첫 번째 키를 찾으면 인덱스 0과 true를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 10)

            assertEquals(0, index)
            assertEquals(true, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 중간 키를 찾으면 해당 인덱스와 true를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 30)

            assertEquals(2, index)
            assertEquals(true, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 마지막 키를 찾으면 해당 인덱스와 true를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 50)

            assertEquals(4, index)
            assertEquals(true, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 가장 작은 값보다 작은 키를 탐색하면 인덱스 0과 false를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 5)

            assertEquals(0, index)
            assertEquals(false, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 가장 큰 값보다 큰 키를 탐색하면 마지막 인덱스 다음과 false를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 55)

            assertEquals(5, index)
            assertEquals(false, found)
        }

        @Test
        fun `여러 키가 있는 노드에서 중간에 없는 키를 탐색하면 삽입 위치와 false를 반환한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50)

            val (index, found) = findKeyIndex(node, 25)

            assertEquals(2, index)
            assertEquals(false, found)
        }

        @Test
        fun `최대 키 개수만큼 채워진 노드에서 탐색이 정상 동작한다`() {
            val node = createNodeWithKeys(10, 20, 30, 40, 50, 60, 70)

            val (index, found) = findKeyIndex(node, 40)

            assertEquals(3, index)
            assertEquals(true, found)
        }

        private val config = BTreeConfig.DEFAULT

        private fun createNodeWithKeys(vararg keys: Int): BTreeNode =
            BTreeNode(
                id = 0,
                isLeaf = true,
                keyCount = keys.size,
                keys = keys.copyOf(config.maxKeys),
                children = IntArray(config.maxChildren),
            )
    }

    @Nested
    @DisplayName("search")
    inner class SearchTest {
        private val config = BTreeConfig.DEFAULT
        private lateinit var nodeManager: InMemoryNodeManager

        @BeforeEach
        fun setUp() {
            nodeManager = InMemoryNodeManager(config)
        }

        @Test
        fun `빈 트리에서 탐색하면 null을 반환한다`() {
            val result = search(nodeManager, 10)

            assertNull(result)
        }

        @Test
        fun `단일 리프 노드에서 존재하는 키를 탐색하면 해당 키를 반환한다`() {
            val leaf = createLeafWithKeys(10, 20, 30)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 20)

            assertEquals(20, result)
        }

        @Test
        fun `단일 리프 노드에서 존재하지 않는 키를 탐색하면 null을 반환한다`() {
            val leaf = createLeafWithKeys(10, 20, 30)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 15)

            assertNull(result)
        }

        @Test
        fun `리프 노드의 첫 번째 키를 탐색할 수 있다`() {
            val leaf = createLeafWithKeys(10, 20, 30, 40, 50)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 10)

            assertEquals(10, result)
        }

        @Test
        fun `리프 노드의 마지막 키를 탐색할 수 있다`() {
            val leaf = createLeafWithKeys(10, 20, 30, 40, 50)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 50)

            assertEquals(50, result)
        }

        @Test
        fun `리프 노드에서 가장 작은 키보다 작은 값을 탐색하면 null을 반환한다`() {
            val leaf = createLeafWithKeys(10, 20, 30)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 5)

            assertNull(result)
        }

        @Test
        fun `리프 노드에서 가장 큰 키보다 큰 값을 탐색하면 null을 반환한다`() {
            val leaf = createLeafWithKeys(10, 20, 30)
            nodeManager.setRoot(leaf)

            val result = search(nodeManager, 35)

            assertNull(result)
        }

        @Test
        fun `2층 트리에서 내부 노드의 키를 탐색할 수 있다`() {
            // Given: 2층 트리 구성
            //        [30]
            //       /    \
            //   [10,20]  [40,50]
            val leftChild = createLeafWithKeys(10, 20)
            val rightChild = createLeafWithKeys(40, 50)
            val root = createInternalNode(intArrayOf(30), listOf(leftChild, rightChild))
            nodeManager.setRoot(root)

            val result = search(nodeManager, 30)

            assertEquals(30, result)
        }

        @Test
        fun `2층 트리에서 왼쪽 자식의 키를 탐색할 수 있다`() {
            val leftChild = createLeafWithKeys(10, 20)
            val rightChild = createLeafWithKeys(40, 50)
            val root = createInternalNode(intArrayOf(30), listOf(leftChild, rightChild))
            nodeManager.setRoot(root)

            val result = search(nodeManager, 10)

            assertEquals(10, result)
        }

        @Test
        fun `2층 트리에서 오른쪽 자식의 키를 탐색할 수 있다`() {
            val leftChild = createLeafWithKeys(10, 20)
            val rightChild = createLeafWithKeys(40, 50)
            val root = createInternalNode(intArrayOf(30), listOf(leftChild, rightChild))
            nodeManager.setRoot(root)

            val result = search(nodeManager, 50)

            assertEquals(50, result)
        }

        @Test
        fun `2층 트리에서 존재하지 않는 키를 탐색하면 null을 반환한다`() {
            val leftChild = createLeafWithKeys(10, 20)
            val rightChild = createLeafWithKeys(40, 50)
            val root = createInternalNode(intArrayOf(30), listOf(leftChild, rightChild))
            nodeManager.setRoot(root)

            val result = search(nodeManager, 25)

            assertNull(result)
        }

        private fun createLeafWithKeys(vararg keys: Int): BTreeNode {
            val node = nodeManager.allocateNode(isLeaf = true)
            val updatedNode = node.copy(keyCount = keys.size, keys = keys.copyOf(node.keys.size))
            nodeManager.updateNode(updatedNode)
            return updatedNode
        }

        private fun createInternalNode(
            keys: IntArray,
            children: List<BTreeNode>,
        ): BTreeNode {
            val node = nodeManager.allocateNode(isLeaf = false)
            val updatedNode =
                node.copy(
                    keyCount = keys.size,
                    keys = keys.copyOf(node.keys.size),
                    children = children.map { it.id }.toIntArray().copyOf(node.children.size),
                )
            nodeManager.updateNode(updatedNode)
            return updatedNode
        }
    }

    @Nested
    @DisplayName("splitChild")
    inner class SplitChildTest {
        private lateinit var nodeManager: InMemoryNodeManager

        @BeforeEach
        fun setUp() {
            nodeManager = InMemoryNodeManager(config)
        }

        // === 리프 노드 분할 테스트 ===

        @Test
        fun `가득 찬 리프 자식을 분할하면 왼쪽 노드에 t-1개의 키가 남는다`() {
            // Given: 부모 노드와 가득 찬 리프 자식
            //   parent: [ ]
            //            |
            //   child: [10, 20, 30, 40, 50, 60, 70]
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When: 분할 실행
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 왼쪽 노드(원래 자식)에 t-1개 키가 남음
            val leftChild = nodeManager.readNode(updatedParent.children[0])!!
            assertEquals(config.degree - 1, leftChild.keyCount)
            assertEquals(10, leftChild.keys[0])
            assertEquals(20, leftChild.keys[1])
            assertEquals(30, leftChild.keys[2])
        }

        @Test
        fun `가득 찬 리프 자식을 분할하면 새로운 오른쪽 노드에 t-1개의 키가 생긴다`() {
            // Given
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 오른쪽 노드에 t-1개 키
            val rightChild = nodeManager.readNode(updatedParent.children[1])!!
            assertEquals(config.degree - 1, rightChild.keyCount)
            assertEquals(50, rightChild.keys[0])
            assertEquals(60, rightChild.keys[1])
            assertEquals(70, rightChild.keys[2])
        }

        @Test
        fun `가득 찬 리프 자식을 분할하면 중간 키가 부모로 승격된다`() {
            // Given
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 중간 키(40)가 부모로 승격
            assertEquals(1, updatedParent.keyCount)
            assertEquals(40, updatedParent.keys[0])
        }

        @Test
        fun `분할된 자식 노드들은 리프 속성을 유지한다`() {
            // Given
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 양쪽 자식 모두 리프
            val leftChild = nodeManager.readNode(updatedParent.children[0])!!
            val rightChild = nodeManager.readNode(updatedParent.children[1])!!
            assertEquals(true, leftChild.isLeaf)
            assertEquals(true, rightChild.isLeaf)
        }

        // === 내부 노드 분할 테스트 ===

        @Test
        fun `가득 찬 내부 노드 자식을 분할하면 자식 포인터도 분배된다`() {
            // Given: 8개의 손자 노드를 가진 가득 찬 내부 노드
            //   parent: [ ]
            //            |
            //   child: [10, 20, 30, 40, 50, 60, 70]
            //          /  |   |   |   |   |   |   \
            //        gc0 gc1 gc2 gc3 gc4 gc5 gc6 gc7
            val grandChildren = (0..7).map { leaf { keys(it * 10) } }
            val fullInternalChild =
                fullInternal(
                    nodeKeys = intArrayOf(10, 20, 30, 40, 50, 60, 70),
                    nodeChildren = grandChildren,
                )
            val parent =
                internal {
                    keys()
                    children(fullInternalChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 왼쪽 4개, 오른쪽 4개 자식 포인터
            val leftChild = nodeManager.readNode(updatedParent.children[0])!!
            val rightChild = nodeManager.readNode(updatedParent.children[1])!!

            // 왼쪽: 3개 키 + 4개 자식
            assertEquals(config.degree - 1, leftChild.keyCount)
            // 오른쪽: 3개 키 + 4개 자식
            assertEquals(config.degree - 1, rightChild.keyCount)

            // 자식 포인터 검증: 왼쪽은 처음 4개 손자
            assertEquals(grandChildren[0].id, leftChild.children[0])
            assertEquals(grandChildren[3].id, leftChild.children[3])

            // 오른쪽은 나머지 4개 손자
            assertEquals(grandChildren[4].id, rightChild.children[0])
            assertEquals(grandChildren[7].id, rightChild.children[3])
        }

        @Test
        fun `분할된 내부 노드들은 내부 노드 속성을 유지한다`() {
            // Given
            val grandChildren = (0..7).map { leaf { keys(it * 10) } }
            val fullInternalChild =
                fullInternal(
                    nodeKeys = intArrayOf(10, 20, 30, 40, 50, 60, 70),
                    nodeChildren = grandChildren,
                )
            val parent =
                internal {
                    keys()
                    children(fullInternalChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 양쪽 자식 모두 내부 노드
            val leftChild = nodeManager.readNode(updatedParent.children[0])!!
            val rightChild = nodeManager.readNode(updatedParent.children[1])!!
            assertEquals(false, leftChild.isLeaf)
            assertEquals(false, rightChild.isLeaf)
        }

        @Test
        fun `내부 노드를 분할하면 자식 노드들이 올바르게 분배된다`() {
            // Given: 의미 있는 키 범위를 가진 3층 트리
            //
            // Before split:
            //   parent: [ ]
            //            |
            //   child: [20, 40, 60, 80, 100, 120, 140]  (가득 찬 내부 노드)
            //         /   |    |    |    |     |     |    \
            //      gc0  gc1  gc2  gc3  gc4   gc5   gc6   gc7
            //     [5]  [25]  [45] [65] [85] [105] [125] [145]
            //
            // After split:
            //   parent: [80]
            //          /     \
            //    left         right
            //   [20,40,60]   [100,120,140]
            //   / |  |  \    /   |    |   \
            // gc0 gc1 gc2 gc3  gc4  gc5  gc6  gc7
            //
            // - 왼쪽 노드: 키 [20, 40, 60], 자식 [gc0, gc1, gc2, gc3]
            // - 오른쪽 노드: 키 [100, 120, 140], 자식 [gc4, gc5, gc6, gc7]
            // - 중간 키 80이 부모로 승격

            val gc0 = leaf { keys(5) }
            val gc1 = leaf { keys(25) }
            val gc2 = leaf { keys(45) }
            val gc3 = leaf { keys(65) }
            val gc4 = leaf { keys(85) }
            val gc5 = leaf { keys(105) }
            val gc6 = leaf { keys(125) }
            val gc7 = leaf { keys(145) }
            val grandChildren = listOf(gc0, gc1, gc2, gc3, gc4, gc5, gc6, gc7)

            val fullInternalChild =
                fullInternal(
                    nodeKeys = intArrayOf(20, 40, 60, 80, 100, 120, 140),
                    nodeChildren = grandChildren,
                )
            val parent =
                internal {
                    keys()
                    children(fullInternalChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 중간 키 80이 부모로 승격
            assertEquals(1, updatedParent.keyCount)
            assertEquals(80, updatedParent.keys[0])

            // Then: 왼쪽 노드 검증 - 키 [20, 40, 60], 자식 [gc0, gc1, gc2, gc3]
            val leftChild = nodeManager.readNode(updatedParent.children[0])!!
            assertEquals(3, leftChild.keyCount)
            assertEquals(20, leftChild.keys[0])
            assertEquals(40, leftChild.keys[1])
            assertEquals(60, leftChild.keys[2])
            assertEquals(gc0.id, leftChild.children[0])
            assertEquals(gc1.id, leftChild.children[1])
            assertEquals(gc2.id, leftChild.children[2])
            assertEquals(gc3.id, leftChild.children[3])

            // Then: 오른쪽 노드 검증 - 키 [100, 120, 140], 자식 [gc4, gc5, gc6, gc7]
            val rightChild = nodeManager.readNode(updatedParent.children[1])!!
            assertEquals(3, rightChild.keyCount)
            assertEquals(100, rightChild.keys[0])
            assertEquals(120, rightChild.keys[1])
            assertEquals(140, rightChild.keys[2])
            assertEquals(gc4.id, rightChild.children[0])
            assertEquals(gc5.id, rightChild.children[1])
            assertEquals(gc6.id, rightChild.children[2])
            assertEquals(gc7.id, rightChild.children[3])
        }

        // === 부모 노드 업데이트 테스트 ===

        @Test
        fun `분할 후 부모의 keyCount가 1 증가한다`() {
            // Given: 이미 키가 있는 부모
            //   parent: [80]
            //          /    \
            //   [10..70]   [100,110]
            //    (full)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val otherChild = leaf { keys(100, 110) }
            val parent =
                internal {
                    keys(80)
                    children(fullChild, otherChild)
                }
            val originalKeyCount = parent.keyCount

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then
            assertEquals(originalKeyCount + 1, updatedParent.keyCount)
        }

        @Test
        fun `분할 후 새 자식이 부모의 올바른 위치에 연결된다`() {
            // Given: 키 80을 가진 부모와 두 자식
            //   parent: [80]
            //          /    \
            //   [10..70]   [100,110]
            //    (full)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val otherChild = leaf { keys(100, 110) }
            val parent =
                internal {
                    keys(80)
                    children(fullChild, otherChild)
                }

            // When: 첫 번째 자식(fullChild) 분할
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 부모는 이제 3개의 자식을 가짐
            // children[0] = leftChild (10,20,30)
            // children[1] = rightChild (50,60,70) - 새로 생성
            // children[2] = otherChild (100,110) - 기존 자식
            assertEquals(2, updatedParent.keyCount) // 40, 80
            assertEquals(40, updatedParent.keys[0])
            assertEquals(80, updatedParent.keys[1])

            val rightChild = nodeManager.readNode(updatedParent.children[1])!!
            assertEquals(50, rightChild.keys[0])

            val movedOtherChild = nodeManager.readNode(updatedParent.children[2])!!
            assertEquals(100, movedOtherChild.keys[0])
        }

        // === 분할 위치별 테스트 ===

        @Test
        fun `부모의 첫 번째 자식을 분할할 수 있다`() {
            // Given
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When
            val updatedParent = splitChild(nodeManager, parent, 0)

            // Then: 정상 분할
            assertEquals(1, updatedParent.keyCount)
            assertEquals(40, updatedParent.keys[0])
        }

        @Test
        fun `부모의 마지막 자식을 분할할 수 있다`() {
            // Given: 3개의 자식을 가진 부모, 마지막 자식이 가득 참
            //   parent: [30, 60]
            //          /    |    \
            //   [10,20] [40,50] [70..130]
            //                    (full)
            val child1 = leaf { keys(10, 20) }
            val child2 = leaf { keys(40, 50) }
            val fullChild = fullLeaf(70, 80, 90, 100, 110, 120, 130)
            val parent =
                internal {
                    keys(30, 60)
                    children(child1, child2, fullChild)
                }

            // When: 마지막 자식(index=2) 분할
            val updatedParent = splitChild(nodeManager, parent, 2)

            // Then
            assertEquals(3, updatedParent.keyCount) // 30, 60, 100
            assertEquals(100, updatedParent.keys[2])

            // 기존 자식들은 그대로
            assertEquals(child1.id, updatedParent.children[0])
            assertEquals(child2.id, updatedParent.children[1])
        }

        @Test
        fun `부모의 중간 자식을 분할하면 기존 키와 자식이 오른쪽으로 시프트된다`() {
            // Given: 3개의 자식, 중간 자식이 가득 참
            //   parent: [30, 110]
            //          /    |     \
            //   [10,20] [40..100] [120,130]
            //            (full)
            val child1 = leaf { keys(10, 20) }
            val fullChild = fullLeaf(40, 50, 60, 70, 80, 90, 100)
            val child3 = leaf { keys(120, 130) }
            val parent =
                internal {
                    keys(30, 110)
                    children(child1, fullChild, child3)
                }

            // When: 중간 자식(index=1) 분할
            val updatedParent = splitChild(nodeManager, parent, 1)

            // Then: 키 배열 = [30, 70, 110]
            assertEquals(3, updatedParent.keyCount)
            assertEquals(30, updatedParent.keys[0])
            assertEquals(70, updatedParent.keys[1]) // 승격된 키
            assertEquals(110, updatedParent.keys[2]) // 시프트된 키

            // 자식 배열: child1, leftChild, rightChild, child3
            assertEquals(child1.id, updatedParent.children[0])
            assertEquals(child3.id, updatedParent.children[3])
        }

        // === 예외 상황 테스트 ===

        @Test
        fun `자식 노드가 존재하지 않으면 예외가 발생한다`() {
            // Given: 부모 노드가 존재하지 않는 자식 ID를 참조
            val parent = nodeManager.allocateNode(isLeaf = false)
            val invalidChildId = 9999
            val childrenArray = parent.children.copyOf()
            childrenArray[0] = invalidChildId
            val parentWithInvalidChild = parent.copy(children = childrenArray)
            nodeManager.updateNode(parentWithInvalidChild)

            // When & Then: 분할 시도 시 IllegalStateException 발생
            assertThrows<IllegalStateException> {
                splitChild(nodeManager, parentWithInvalidChild, 0)
            }
        }

        @Test
        fun `자식 노드가 가득 차지 않으면 예외가 발생한다`() {
            // Given: 가득 차지 않은 자식 노드
            val notFullChild = leaf { keys(10, 20, 30) }
            val parent =
                internal {
                    keys()
                    children(notFullChild)
                }

            // When & Then: 분할 시도 시 IllegalArgumentException 발생
            assertThrows<IllegalArgumentException> {
                splitChild(nodeManager, parent, 0)
            }
        }

        @Test
        fun `부모 노드가 가득 찼으면 예외가 발생한다`() {
            // Given: 가득 찬 자식과 가득 찬 부모
            //   fullParent: [100, 200, 300, 400, 500, 600, 700]  (7개 키 - 가득 참)
            //               |
            //   fullChild: [10, 20, 30, 40, 50, 60, 70]  (가득 참)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val fullParentKeys = (1..config.maxKeys).map { it * 100 }.toIntArray()
            val fullParent =
                internal {
                    keys(*fullParentKeys)
                    children(fullChild, *(1..config.maxKeys).map { leaf { keys(it * 1000) } }.toTypedArray())
                }

            // When & Then: 분할 시도 시 IllegalArgumentException 발생
            assertThrows<IllegalArgumentException> {
                splitChild(nodeManager, fullParent, 0)
            }
        }

        // === DSL 래퍼 함수 ===

        private fun leaf(block: NodeBuilder.() -> Unit) = this@BTreeTest.leaf(nodeManager, block)

        private fun internal(block: NodeBuilder.() -> Unit) = this@BTreeTest.internal(nodeManager, block)

        private fun fullLeaf(vararg keys: Int) = this@BTreeTest.fullLeaf(nodeManager, *keys)

        private fun fullInternal(
            nodeKeys: IntArray,
            nodeChildren: List<BTreeNode>,
        ) = this@BTreeTest.fullInternal(nodeManager, nodeKeys, nodeChildren)
    }

    @Nested
    @DisplayName("insertNonFull")
    inner class InsertNonFullTest {
        private lateinit var nodeManager: InMemoryNodeManager

        @BeforeEach
        fun setUp() {
            nodeManager = InMemoryNodeManager(config)
        }

        // === 리프 노드 삽입 테스트 ===

        @Test
        fun `빈 리프 노드에 키를 삽입하면 keyCount가 1이 된다`() {
            // Given: 빈 리프 노드
            val emptyLeaf = leaf { keys() }

            // When: 키 삽입
            val result = insertNonFull(nodeManager, emptyLeaf, 10)

            // Then: keyCount가 1이 되고, 키가 올바르게 저장됨
            assertEquals(1, result.keyCount)
            assertEquals(10, result.keys[0])
        }

        @Test
        fun `단일 키가 있는 리프에 더 작은 키를 삽입하면 앞에 위치한다`() {
            // Given: 키 20이 있는 리프 노드
            val leaf = leaf { keys(20) }

            // When: 더 작은 키 10 삽입
            val result = insertNonFull(nodeManager, leaf, 10)

            // Then: 10이 앞에, 20이 뒤에 위치
            assertEquals(2, result.keyCount)
            assertEquals(10, result.keys[0])
            assertEquals(20, result.keys[1])
        }

        @Test
        fun `단일 키가 있는 리프에 더 큰 키를 삽입하면 뒤에 위치한다`() {
            // Given: 키 20이 있는 리프 노드
            val leaf = leaf { keys(20) }

            // When: 더 큰 키 30 삽입
            val result = insertNonFull(nodeManager, leaf, 30)

            // Then: 20이 앞에, 30이 뒤에 위치
            assertEquals(2, result.keyCount)
            assertEquals(20, result.keys[0])
            assertEquals(30, result.keys[1])
        }

        @Test
        fun `여러 키가 있는 리프의 중간에 키를 삽입하면 정렬 상태를 유지한다`() {
            // Given: 키 10, 30, 50이 있는 리프 노드
            val leaf = leaf { keys(10, 30, 50) }

            // When: 중간 값 25 삽입
            val result = insertNonFull(nodeManager, leaf, 25)

            // Then: 키가 정렬된 상태로 유지됨
            assertEquals(4, result.keyCount)
            assertEquals(10, result.keys[0])
            assertEquals(25, result.keys[1])
            assertEquals(30, result.keys[2])
            assertEquals(50, result.keys[3])
        }

        @Test
        fun `리프에 키 삽입 후 노드가 NodeManager에 저장된다`() {
            // Given: 리프 노드
            val leaf = leaf { keys(10, 30) }

            // When: 키 20 삽입
            insertNonFull(nodeManager, leaf, 20)

            // Then: NodeManager에서 읽은 노드도 업데이트됨
            val storedNode = nodeManager.readNode(leaf.id)!!
            assertEquals(3, storedNode.keyCount)
            assertEquals(10, storedNode.keys[0])
            assertEquals(20, storedNode.keys[1])
            assertEquals(30, storedNode.keys[2])
        }

        // === 내부 노드 삽입 테스트 (재귀) ===

        @Test
        fun `2층 트리에서 왼쪽 자식 범위의 키를 삽입하면 왼쪽 리프에 삽입된다`() {
            // Given: 2층 트리
            //        [50]
            //       /    \
            //   [10,20]  [60,70]
            val leftChild = leaf { keys(10, 20) }
            val rightChild = leaf { keys(60, 70) }
            val root =
                internal {
                    keys(50)
                    children(leftChild, rightChild)
                }

            // When: 50보다 작은 키 30 삽입
            insertNonFull(nodeManager, root, 30)

            // Then: 왼쪽 자식에 삽입됨
            val updatedLeftChild = nodeManager.readNode(leftChild.id)!!
            assertEquals(3, updatedLeftChild.keyCount)
            assertEquals(30, updatedLeftChild.keys[2])
        }

        @Test
        fun `2층 트리에서 오른쪽 자식 범위의 키를 삽입하면 오른쪽 리프에 삽입된다`() {
            // Given: 2층 트리
            //        [50]
            //       /    \
            //   [10,20]  [60,70]
            val leftChild = leaf { keys(10, 20) }
            val rightChild = leaf { keys(60, 70) }
            val root =
                internal {
                    keys(50)
                    children(leftChild, rightChild)
                }

            // When: 50보다 큰 키 65 삽입
            insertNonFull(nodeManager, root, 65)

            // Then: 오른쪽 자식에 삽입됨
            val updatedRightChild = nodeManager.readNode(rightChild.id)!!
            assertEquals(3, updatedRightChild.keyCount)
            assertEquals(60, updatedRightChild.keys[0])
            assertEquals(65, updatedRightChild.keys[1])
            assertEquals(70, updatedRightChild.keys[2])
        }

        @Test
        fun `3층 트리에서 올바른 리프까지 도달하여 삽입한다`() {
            // Given: 3층 트리
            //              [50]
            //            /      \
            //        [20]        [70]
            //       /    \      /    \
            //    [10]  [30]  [60]   [80]
            val gc1 = leaf { keys(10) }
            val gc2 = leaf { keys(30) }
            val gc3 = leaf { keys(60) }
            val gc4 = leaf { keys(80) }
            val leftInternal =
                internal {
                    keys(20)
                    children(gc1, gc2)
                }
            val rightInternal =
                internal {
                    keys(70)
                    children(gc3, gc4)
                }
            val root =
                internal {
                    keys(50)
                    children(leftInternal, rightInternal)
                }

            // When: 키 35 삽입 (gc2에 들어가야 함)
            insertNonFull(nodeManager, root, 35)

            // Then: gc2에 삽입됨
            val updatedGc2 = nodeManager.readNode(gc2.id)!!
            assertEquals(2, updatedGc2.keyCount)
            assertEquals(30, updatedGc2.keys[0])
            assertEquals(35, updatedGc2.keys[1])
        }

        // === 선제적 분할 테스트 ===

        @Test
        fun `가득 찬 자식에 삽입 시 먼저 분할 후 삽입한다`() {
            // Given: 부모 노드와 가득 찬 리프 자식
            //   parent: [100]
            //          /     \
            //   [10,20,30,40,50,60,70]  [110,120]
            //         (full)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val otherChild = leaf { keys(110, 120) }
            val parent =
                internal {
                    keys(100)
                    children(fullChild, otherChild)
                }

            // When: fullChild 범위에 키 25 삽입
            val result = insertNonFull(nodeManager, parent, 25)

            // Then: 분할이 발생하고 키가 삽입됨
            // 분할 후 부모 키: [40, 100]
            assertEquals(2, result.keyCount)
            assertEquals(40, result.keys[0])
            assertEquals(100, result.keys[1])

            // 왼쪽 자식에 25가 삽입됨: [10, 20, 25, 30]
            val leftChild = nodeManager.readNode(result.children[0])!!
            assertEquals(4, leftChild.keyCount)
            assertEquals(25, leftChild.keys[2])
        }

        @Test
        fun `분할 후 승격된 키보다 작은 값은 왼쪽 자식에 삽입된다`() {
            // Given: 가득 찬 자식 [10,20,30,40,50,60,70] (중간 키=40)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When: 40보다 작은 키 35 삽입
            val result = insertNonFull(nodeManager, parent, 35)

            // Then: 왼쪽 자식(분할 후 [10,20,30])에 35가 삽입됨 -> [10,20,30,35]
            val leftChild = nodeManager.readNode(result.children[0])!!
            assertEquals(4, leftChild.keyCount)
            assertEquals(35, leftChild.keys[3])
        }

        @Test
        fun `분할 후 승격된 키보다 큰 값은 오른쪽 자식에 삽입된다`() {
            // Given: 가득 찬 자식 [10,20,30,40,50,60,70] (중간 키=40)
            val fullChild = fullLeaf(10, 20, 30, 40, 50, 60, 70)
            val parent =
                internal {
                    keys()
                    children(fullChild)
                }

            // When: 40보다 큰 키 55 삽입
            val result = insertNonFull(nodeManager, parent, 55)

            // Then: 오른쪽 자식(분할 후 [50,60,70])에 55가 삽입됨 -> [50,55,60,70]
            val rightChild = nodeManager.readNode(result.children[1])!!
            assertEquals(4, rightChild.keyCount)
            assertEquals(50, rightChild.keys[0])
            assertEquals(55, rightChild.keys[1])
            assertEquals(60, rightChild.keys[2])
            assertEquals(70, rightChild.keys[3])
        }

        // === 전제조건 테스트 ===

        @Test
        fun `가득 찬 노드에 insertNonFull을 호출하면 예외가 발생한다`() {
            // Given: 가득 찬 리프 노드
            val fullNode = fullLeaf(10, 20, 30, 40, 50, 60, 70)

            // When & Then: 예외 발생
            assertThrows<IllegalArgumentException> {
                insertNonFull(nodeManager, fullNode, 100)
            }
        }

        @Test
        fun `이미 존재하는 키를 삽입하면 예외가 발생한다`() {
            // Given: 키 10, 20, 30이 있는 리프 노드
            val leaf = leaf { keys(10, 20, 30) }

            // When & Then: 중복 키 삽입 시 예외 발생
            assertThrows<IllegalArgumentException> {
                insertNonFull(nodeManager, leaf, 20)
            }
        }

        // === DSL 래퍼 함수 ===

        private fun leaf(block: NodeBuilder.() -> Unit) = this@BTreeTest.leaf(nodeManager, block)

        private fun internal(block: NodeBuilder.() -> Unit) = this@BTreeTest.internal(nodeManager, block)

        private fun fullLeaf(vararg keys: Int) = this@BTreeTest.fullLeaf(nodeManager, *keys)
    }

    @Nested
    @DisplayName("insert")
    inner class InsertTest {
        private lateinit var nodeManager: InMemoryNodeManager

        @BeforeEach
        fun setUp() {
            nodeManager = InMemoryNodeManager(config)
        }

        // === 빈 트리 삽입 테스트 ===

        @Test
        fun `빈 트리에 키를 삽입하면 루트가 생성된다`() {
            // When
            insert(nodeManager, 10)

            // Then
            val root = nodeManager.getRoot()
            assertEquals(true, root != null)
            assertEquals(true, root!!.isLeaf)
            assertEquals(1, root.keyCount)
            assertEquals(10, root.keys[0])
        }

        @Test
        fun `빈 트리에 키를 삽입하면 해당 키를 search로 찾을 수 있다`() {
            // When
            insert(nodeManager, 42)

            // Then
            val result = search(nodeManager, 42)
            assertEquals(42, result)
        }

        @Test
        fun `빈 트리에 여러 키를 순차 삽입하면 정렬 순서가 유지된다`() {
            // When
            insert(nodeManager, 30)
            insert(nodeManager, 10)
            insert(nodeManager, 20)

            // Then
            val root = nodeManager.getRoot()!!
            assertEquals(3, root.keyCount)
            assertEquals(10, root.keys[0])
            assertEquals(20, root.keys[1])
            assertEquals(30, root.keys[2])
        }

        // === 리프 노드 삽입 테스트 ===

        @Test
        fun `리프 루트에 키를 삽입하면 keyCount가 증가한다`() {
            // Given
            insert(nodeManager, 10)
            val originalKeyCount = nodeManager.getRoot()!!.keyCount

            // When
            insert(nodeManager, 20)

            // Then
            val root = nodeManager.getRoot()!!
            assertEquals(originalKeyCount + 1, root.keyCount)
        }

        @Test
        fun `리프 루트의 앞에 키를 삽입하면 정렬 순서가 유지된다`() {
            // Given
            insert(nodeManager, 20)
            insert(nodeManager, 30)

            // When
            insert(nodeManager, 10)

            // Then
            val root = nodeManager.getRoot()!!
            assertEquals(10, root.keys[0])
            assertEquals(20, root.keys[1])
            assertEquals(30, root.keys[2])
        }

        @Test
        fun `리프 루트의 중간에 키를 삽입하면 정렬 순서가 유지된다`() {
            // Given
            insert(nodeManager, 10)
            insert(nodeManager, 30)

            // When
            insert(nodeManager, 20)

            // Then
            val root = nodeManager.getRoot()!!
            assertEquals(10, root.keys[0])
            assertEquals(20, root.keys[1])
            assertEquals(30, root.keys[2])
        }

        @Test
        fun `리프 루트의 뒤에 키를 삽입하면 정렬 순서가 유지된다`() {
            // Given
            insert(nodeManager, 10)
            insert(nodeManager, 20)

            // When
            insert(nodeManager, 30)

            // Then
            val root = nodeManager.getRoot()!!
            assertEquals(10, root.keys[0])
            assertEquals(20, root.keys[1])
            assertEquals(30, root.keys[2])
        }

        // === 루트 분할 테스트 ===

        @Test
        fun `가득 찬 리프 루트에 키를 삽입하면 루트 분할이 발생한다`() {
            // Given: 가득 찬 리프 루트 (7개 키)
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }
            val fullRoot = nodeManager.getRoot()!!
            assertEquals(config.maxKeys, fullRoot.keyCount)

            // When: 추가 키 삽입
            insert(nodeManager, 35)

            // Then: 루트가 변경됨 (분할 발생)
            val newRoot = nodeManager.getRoot()!!
            assertEquals(false, newRoot.isLeaf)
        }

        @Test
        fun `루트 분할 후 새 루트는 내부 노드다`() {
            // Given
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then
            val newRoot = nodeManager.getRoot()!!
            assertEquals(false, newRoot.isLeaf)
        }

        @Test
        fun `루트 분할 후 새 루트의 keyCount는 1이다`() {
            // Given
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then
            val newRoot = nodeManager.getRoot()!!
            assertEquals(1, newRoot.keyCount)
        }

        @Test
        fun `루트 분할 후 중간 키가 새 루트로 승격된다`() {
            // Given: [10, 20, 30, 40, 50, 60, 70] - 중간 키는 40
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then: 중간 키 40이 새 루트에 있음
            val newRoot = nodeManager.getRoot()!!
            assertEquals(40, newRoot.keys[0])
        }

        @Test
        fun `루트 분할 후 왼쪽 자식에 작은 키들이 있다`() {
            // Given
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then
            val newRoot = nodeManager.getRoot()!!
            val leftChild = nodeManager.readNode(newRoot.children[0])!!
            assertEquals(true, leftChild.isLeaf)
            assertEquals(3, leftChild.keyCount)
            assertEquals(10, leftChild.keys[0])
            assertEquals(20, leftChild.keys[1])
            assertEquals(30, leftChild.keys[2])
        }

        @Test
        fun `루트 분할 후 오른쪽 자식에 큰 키들이 있다`() {
            // Given
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then
            val newRoot = nodeManager.getRoot()!!
            val rightChild = nodeManager.readNode(newRoot.children[1])!!
            assertEquals(true, rightChild.isLeaf)
            assertEquals(4, rightChild.keyCount) // 50, 60, 70, 80
            assertEquals(50, rightChild.keys[0])
            assertEquals(60, rightChild.keys[1])
            assertEquals(70, rightChild.keys[2])
            assertEquals(80, rightChild.keys[3])
        }

        @Test
        fun `루트 분할 후 모든 키가 search로 검색 가능하다`() {
            // Given
            val keys = listOf(10, 20, 30, 40, 50, 60, 70)
            keys.forEach { insert(nodeManager, it) }

            // When
            insert(nodeManager, 80)

            // Then: 모든 키 검색 가능
            (keys + 80).forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }
        }

        // === 자식 리프 분할 테스트 ===

        @Test
        fun `2층 트리에서 가득 찬 자식 리프에 삽입하면 자식 분할이 발생한다`() {
            // Given: 2층 트리 생성 - 루트 분할 후 오른쪽 자식을 가득 채움
            //        [40]
            //       /    \
            //   [10,20,30]  [50,60,70]
            listOf(10, 20, 30, 40, 50, 60, 70).forEach { insert(nodeManager, it) }

            // 오른쪽 자식을 가득 채움: [50,60,70,75,80,85,90]
            listOf(75, 80, 85, 90).forEach { insert(nodeManager, it) }

            // When: 오른쪽 자식 범위에 키 삽입 (분할 유발)
            insert(nodeManager, 77)

            // Then: 모든 키가 검색 가능하고 트리 구조가 올바름
            listOf(10, 20, 30, 40, 50, 60, 70, 75, 77, 80, 85, 90).forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }

            // 루트의 keyCount가 증가함 (자식 분할로 키가 승격됨)
            val root = nodeManager.getRoot()!!
            assertEquals(2, root.keyCount)
        }

        // === 다단계 삽입 테스트 ===

        @Test
        fun `연속 삽입으로 2층 트리가 형성된다`() {
            // Given & When: maxKeys + 1 개 키 삽입
            (1..config.maxKeys + 1).forEach { insert(nodeManager, it * 10) }

            // Then: 2층 트리
            val root = nodeManager.getRoot()!!
            assertEquals(false, root.isLeaf)

            val leftChild = nodeManager.readNode(root.children[0])!!
            assertEquals(true, leftChild.isLeaf)
        }

        @Test
        fun `내부 루트가 가득 찬 상태에서 삽입하면 루트 분할이 발생한다`() {
            // Given: 내부 루트가 가득 찰 때까지 삽입
            // t=4일 때, 충분히 많은 키를 삽입하여 루트가 가득 차게 함
            // 리프 분할이 여러 번 발생하여 내부 루트가 가득 차야 함
            val keysToInsert = (1..50).map { it * 10 }
            keysToInsert.forEach { insert(nodeManager, it) }

            // When: 추가 삽입 (루트 분할이 발생할 수 있음)
            insert(nodeManager, 505)

            // Then: 모든 키가 검색 가능
            (keysToInsert + 505).forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }
        }

        // === 중복 키 처리 테스트 ===

        @Test
        fun `이미 존재하는 키를 삽입하면 예외가 발생한다`() {
            // Given
            insert(nodeManager, 10)
            insert(nodeManager, 20)

            // When & Then
            assertThrows<IllegalArgumentException> {
                insert(nodeManager, 10)
            }
        }

        @Test
        fun `루트 분할 후 중복 키를 삽입하면 예외가 발생한다`() {
            // Given
            listOf(10, 20, 30, 40, 50, 60, 70, 80).forEach { insert(nodeManager, it) }

            // When & Then
            assertThrows<IllegalArgumentException> {
                insert(nodeManager, 40)
            }
        }

        // === 대규모 테스트 ===

        @Test
        fun `1000개 키를 순차 삽입 후 모두 검색 가능하다`() {
            // Given & When
            val keys = (1..1000).toList()
            keys.forEach { insert(nodeManager, it) }

            // Then
            keys.forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }
        }

        @Test
        fun `1000개 키를 역순 삽입 후 모두 검색 가능하다`() {
            // Given & When
            val keys = (1000 downTo 1).toList()
            keys.forEach { insert(nodeManager, it) }

            // Then
            keys.forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }
        }

        @Test
        fun `1000개 키를 랜덤 삽입 후 모두 검색 가능하다`() {
            // Given & When
            val keys = (1..1000).shuffled(java.util.Random(42))
            keys.forEach { insert(nodeManager, it) }

            // Then
            keys.forEach { key ->
                assertEquals(key, search(nodeManager, key))
            }
        }
    }
}
