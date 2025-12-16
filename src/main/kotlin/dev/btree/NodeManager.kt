package dev.btree

/**
 * B-Tree 노드의 생성, 읽기, 쓰기, 삭제 및 루트 관리를 위한 인터페이스
 *
 * 이 인터페이스를 통해 다양한 저장소 구현이 가능하다:
 * - InMemoryNodeManager: 메모리 기반 (테스트/개발용)
 * - DiskNodeManager: 디스크 기반 (영속성 지원)
 */
interface NodeManager {
    /**
     * B-Tree 설정 정보
     */
    val config: BTreeConfig

    /**
     * 새로운 노드를 할당한다.
     *
     * @param isLeaf 리프 노드 여부
     * @return 고유 ID가 할당된 새 노드
     */
    fun allocateNode(isLeaf: Boolean): BTreeNode

    /**
     * ID로 노드를 조회한다.
     *
     * @param id 노드 ID
     * @return 노드 (존재하지 않으면 null)
     */
    fun readNode(id: Int): BTreeNode?

    /**
     * 기존 노드를 업데이트한다.
     * 존재하지 않는 노드는 업데이트할 수 없다.
     *
     * @param node 업데이트할 노드 (allocateNode로 생성된 노드여야 함)
     * @throws IllegalArgumentException 노드가 존재하지 않는 경우
     */
    fun updateNode(node: BTreeNode)

    /**
     * 노드를 삭제한다.
     *
     * @param id 삭제할 노드의 ID
     */
    fun deleteNode(id: Int)

    /**
     * 루트 노드를 조회한다.
     *
     * @return 루트 노드 (빈 트리이면 null)
     */
    fun getRoot(): BTreeNode?

    /**
     * 루트 노드를 설정한다.
     *
     * @param node 루트로 설정할 노드 (null이면 빈 트리)
     */
    fun setRoot(node: BTreeNode?)
}
