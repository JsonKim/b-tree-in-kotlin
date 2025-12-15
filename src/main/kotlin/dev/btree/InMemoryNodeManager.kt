package dev.btree

/**
 * 메모리 기반 NodeManager 구현체
 *
 * HashMap을 사용하여 노드를 저장한다.
 * 테스트 및 개발 용도로 사용되며, 프로세스 종료 시 데이터가 소멸된다.
 */
class InMemoryNodeManager : NodeManager {
    private val nodes = mutableMapOf<Int, BTreeNode>()
    private var nextId = 0
    private var rootId: Int? = null

    override fun allocateNode(isLeaf: Boolean): BTreeNode {
        val node =
            BTreeNode(
                id = nextId++,
                isLeaf = isLeaf,
                keyCount = 0,
                keys = IntArray(MAX_KEYS),
                children = IntArray(MAX_CHILDREN),
            )
        nodes[node.id] = node
        return node
    }

    override fun readNode(id: Int): BTreeNode? = nodes[id]

    override fun writeNode(node: BTreeNode) {
        nodes[node.id] = node
    }

    override fun deleteNode(id: Int) {
        nodes.remove(id)
    }

    override fun getRoot(): BTreeNode? = rootId?.let { nodes[it] }

    override fun setRoot(node: BTreeNode?) {
        rootId = node?.id
    }
}
