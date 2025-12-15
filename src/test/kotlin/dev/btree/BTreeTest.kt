package dev.btree

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@DisplayName("BTree")
class BTreeTest {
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

        private fun createNodeWithKeys(vararg keys: Int): BTreeNode {
            val keysArray = IntArray(config.maxKeys)
            keys.forEachIndexed { index, key -> keysArray[index] = key }

            return BTreeNode(
                id = 0,
                isLeaf = true,
                keyCount = keys.size,
                keys = keysArray,
                children = IntArray(config.maxChildren),
            )
        }
    }
}
