package dev.btree

/**
 * B-Tree 노드 내에서 키를 이진 탐색한다.
 *
 * B-Tree의 각 노드는 정렬된 키 배열을 가지므로 이진 탐색으로 O(log n) 시간에
 * 키를 찾거나 삽입 위치를 결정할 수 있다.
 *
 * 이 함수는 두 가지 용도로 사용된다:
 * 1. search: 키가 존재하는지 확인 (found == true)
 * 2. insert: 키를 삽입할 위치 결정 (found == false일 때 index가 삽입 위치)
 *
 * 시간 복잡도: O(log keyCount)
 *
 * @param node 탐색할 B-Tree 노드
 * @param key 찾을 키
 * @return Pair(index, found)
 *         - index: 키의 위치 또는 삽입 위치
 *         - found: 키 존재 여부
 */
fun findKeyIndex(
    node: BTreeNode,
    key: Int,
): Pair<Int, Boolean> = binarySearch(node.keys, key, 0, node.keyCount - 1)

/**
 * 탐색 범위 [left, right]를 절반씩 줄여가며 키를 찾는다.
 * tailrec 키워드로 꼬리 재귀 최적화를 적용하여 스택 오버플로우를 방지한다.
 *
 * 알고리즘:
 * 1. 종료 조건 (left > right): 키가 없음 → left가 삽입 위치
 * 2. 중간 인덱스 계산: mid = (left + right) / 2
 * 3. 비교:
 *    - keys[mid] == key → 찾음
 *    - keys[mid] < key  → 오른쪽 절반 [mid+1, right] 탐색
 *    - keys[mid] > key  → 왼쪽 절반 [left, mid-1] 탐색
 *
 * @param keys 정렬된 키 배열
 * @param key 찾을 키
 * @param left 탐색 범위의 시작 인덱스
 * @param right 탐색 범위의 끝 인덱스
 * @return Pair(index, found)
 */
private tailrec fun binarySearch(
    keys: IntArray,
    key: Int,
    left: Int,
    right: Int,
): Pair<Int, Boolean> =
    when {
        // 종료 조건: 탐색 범위가 비었음 → 키 없음, left가 삽입 위치
        left > right -> Pair(left, false)
        else -> {
            val mid = (left + right) / 2
            when {
                keys[mid] == key -> Pair(mid, true)
                keys[mid] < key -> binarySearch(keys, key, mid + 1, right)
                else -> binarySearch(keys, key, left, mid - 1)
            }
        }
    }

/**
 * B-Tree에서 키를 탐색한다.
 *
 * 루트 노드부터 시작하여 리프 노드까지 하향 탐색하며 키를 찾는다.
 * B-Tree의 모든 연산(insert, delete)의 기초가 되는 핵심 함수다.
 *
 * 시간 복잡도: O(h × log t), h = 트리 높이, t = 차수
 *
 * @param nodeManager 노드 저장소
 * @param key 찾을 키
 * @return 키를 찾으면 해당 키, 없으면 null
 */
fun search(
    nodeManager: NodeManager,
    key: Int,
): Int? {
    tailrec fun searchWithNode(node: BTreeNode): Int? {
        val (index, found) = findKeyIndex(node, key)

        if (found) {
            return node.keys[index]
        }

        if (node.isLeaf) {
            return null
        }

        val childIndex = node.children[index]
        val childNode = nodeManager.readNode(childIndex) ?: return null
        return searchWithNode(childNode)
    }

    val root = nodeManager.getRoot() ?: return null
    return searchWithNode(root)
}

/**
 * 가득 찬 노드를 분할한다.
 *
 * 가득 찬 노드를 두 개의 노드로 분할하고 중간 키를 반환한다.
 * splitChild에서 자식 노드 분할 시, insert에서 루트 노드 분할 시 사용된다.
 *
 * @param nodeManager 노드 저장소
 * @param node 분할할 노드 (가득 차 있어야 함)
 * @return Triple(왼쪽노드, 중간키, 오른쪽노드)
 * @throws IllegalArgumentException 노드가 가득 차 있지 않은 경우
 */
fun splitNode(
    nodeManager: NodeManager,
    node: BTreeNode,
): Triple<BTreeNode, Int, BTreeNode> {
    val config = nodeManager.config

    require(node.keyCount == config.maxKeys) {
        "분할할 노드가 가득 차 있어야 합니다: keyCount=${node.keyCount}, maxKeys=${config.maxKeys}"
    }

    val medianIndex = config.medianIndex
    val keyOfMedian = node.keys[medianIndex]

    // 왼쪽 노드: 원본 노드에 앞쪽 절반만 남김
    val leftChildren =
        if (node.isLeaf) {
            node.children
        } else {
            // 전체 크기 배열 유지 (내부 노드가 나중에 부모가 될 수 있음)
            val arr = IntArray(config.maxChildren)
            node.children.copyInto(arr, 0, 0, config.degree + 1)
            arr
        }

    // 오른쪽 노드: 새 노드에 뒤쪽 절반 복사
    val rightNode = nodeManager.allocateNode(isLeaf = node.isLeaf)
    val rightKeys =
        node.keys
            .sliceArray(medianIndex + 1..<node.keyCount)
            .copyOf(config.maxKeys)
    val rightChildren =
        if (node.isLeaf) {
            rightNode.children
        } else {
            // 전체 크기 배열 유지
            val arr = IntArray(config.maxChildren)
            node.children.copyInto(arr, 0, config.degree, config.maxChildren)
            arr
        }

    return Triple(
        node.copy(
            keyCount = config.minKeys,
            children = leftChildren,
        ),
        keyOfMedian,
        rightNode.copy(
            keys = rightKeys,
            keyCount = config.minKeys,
            children = rightChildren,
        ),
    )
}

/**
 * 가득 찬 자식 노드를 분할한다.
*
 * B-Tree에서 노드가 가득 차면(keyCount == maxKeys) 삽입 전에 분할이 필요하다.
 * 분할은 가득 찬 자식을 두 개의 노드로 나누고, 중간 키를 부모로 승격시킨다.
 *
 * ## 분할 과정 (t=4, maxKeys=7 예시)
 *
 * ```
 * Before:
 *     parent: [... key_i ...]
 *             children[childIndex] -> fullChild[k0,k1,k2,k3,k4,k5,k6]
*
 * After:
 *     parent: [... key_i, k3, ...]
 *             children[childIndex]   -> leftChild[k0,k1,k2]
 *             children[childIndex+1] -> rightChild[k4,k5,k6]
 * ```
*
 * - 중간 키(k3)가 부모로 승격
 * - 왼쪽 노드: 처음 t-1개 키 (인덱스 0..t-2)
 * - 오른쪽 노드: 마지막 t-1개 키 (인덱스 t..2t-2)
 * - 내부 노드인 경우 자식 포인터도 분배: 왼쪽 t개, 오른쪽 t개
 *
 * @param nodeManager 노드 저장소
 * @param parent 부모 노드 (여유 공간 필요)
 * @param childIndex 분할할 자식의 인덱스
 * @return 업데이트된 부모 노드
 */
fun splitChild(
    nodeManager: NodeManager,
    parent: BTreeNode,
    childIndex: Int,
): BTreeNode {
    val config = nodeManager.config

    require(parent.keyCount < config.maxKeys) {
        "부모 노드에 여유 공간이 있어야 합니다: keyCount=${parent.keyCount}, maxKeys=${config.maxKeys}"
    }

    val fullChild =
        checkNotNull(nodeManager.readNode(parent.children[childIndex])) {
            "자식 노드를 찾을 수 없습니다: id=${parent.children[childIndex]}"
        }

    require(fullChild.keyCount == config.maxKeys) {
        "분할할 노드가 가득 차 있어야 합니다: keyCount=${fullChild.keyCount}, maxKeys=${config.maxKeys}"
    }

    val (leftNode, keyOfMedian, rightNode) = splitNode(nodeManager, fullChild)
    nodeManager.updateNode(leftNode)
    nodeManager.updateNode(rightNode)

    // 부모의 키 배열: 중간 키 삽입을 위해 오른쪽으로 shift
    // - keys[i]는 children[i]와 children[i+1] 사이의 구분자
    // - 중간 키가 keys[childIndex]에 삽입되므로 기존 keys[childIndex..]를 shift
    val newKeys = parent.keys.copyOf()
    newKeys.copyInto(
        destination = newKeys,
        destinationOffset = childIndex + 1,
        startIndex = childIndex,
        endIndex = parent.keyCount,
    )
    newKeys[childIndex] = keyOfMedian

    // 부모의 children 배열: 새 오른쪽 노드 삽입을 위해 오른쪽으로 shift
    // - children[childIndex]는 기존 왼쪽 노드를 그대로 가리킴
    // - 새 오른쪽 노드가 children[childIndex+1]에 삽입되므로 기존 children[childIndex+1..]를 shift
    val newChildren = parent.children.copyOf()
    newChildren.copyInto(
        destination = newChildren,
        destinationOffset = childIndex + 2,
        startIndex = childIndex + 1,
        endIndex = config.maxChildren - 1,
    )
    newChildren[childIndex + 1] = rightNode.id

    val updatedParent =
        parent.copy(
            keys = newKeys,
            keyCount = parent.keyCount + 1,
            children = newChildren,
        )
    nodeManager.updateNode(updatedParent)

    return updatedParent
}

/**
 * non-full 노드에 키를 삽입한다.
 *
 * 이 함수는 주어진 노드가 가득 차지 않았음을 전제로 한다.
 * 가득 찬 노드에 대해서는 호출 전에 splitChild로 분할해야 한다.
 *
 * ## 동작 방식
 *
 * ### 리프 노드
 * 키를 직접 삽입한다. 정렬 순서를 유지하기 위해 기존 키들을 오른쪽으로 시프트한다.
 *
 * ### 내부 노드
 * 1. 키가 삽입될 자식을 찾는다 (findKeyIndex 사용)
 * 2. 해당 자식이 가득 찼으면 먼저 분할 (선제적 분할)
 * 3. 적절한 자식에 재귀적으로 삽입
 *
 * ## 선제적 분할 (Proactive Split)
 * 자식으로 내려가기 전에 분할하면, 분할로 인해 부모가 수정되어도
 * 이미 부모에 여유 공간이 있으므로 추가 분할이 필요 없다.
 *
 * @param nodeManager 노드 저장소
 * @param node 삽입할 노드 (가득 차지 않아야 함)
 * @param key 삽입할 키
 * @return 업데이트된 노드
 * @throws IllegalArgumentException 노드가 가득 찬 경우
 */
fun insertNonFull(
    nodeManager: NodeManager,
    node: BTreeNode,
    key: Int,
): BTreeNode {
    val config = nodeManager.config

    tailrec fun go(node: BTreeNode) {
        val (index, found) = findKeyIndex(node, key)

        if (found) {
            throw IllegalArgumentException("중복 키: $key")
        }

        if (node.isLeaf) {
            if (node.keyCount == config.maxKeys) {
                throw IllegalArgumentException("가득 찬 노드")
            }

            val newKeys = node.keys.copyOf()
            newKeys.copyInto(newKeys, index + 1, index, node.keyCount)
            newKeys[index] = key

            nodeManager.updateNode(
                node.copy(
                    keys = newKeys,
                    keyCount = node.keyCount + 1,
                ),
            )
            return
        }

        val child = checkNotNull(nodeManager.readNode(node.children[index]))

        if (child.keyCount != config.maxKeys) {
            return go(child)
        }

        val splitNode = splitChild(nodeManager, node, index)
        val medianKey = splitNode.keys[index] // 승격된 키

        // 승격된 키와 비교하여 적절한 자식으로 이동
        val targetIndex = if (key < medianKey) index else index + 1
        val targetChild = nodeManager.readNode(splitNode.children[targetIndex])
        checkNotNull(targetChild)
        return go(targetChild)
    }

    go(node)
    val updatedNode = checkNotNull(nodeManager.readNode(node.id))
    return updatedNode
}

/**
 * B-Tree에 키를 삽입한다.
 *
 * @param nodeManager 노드 저장소
 * @param key 삽입할 키
 */
fun insert(
    nodeManager: NodeManager,
    key: Int,
) {
    val config = nodeManager.config

    val rootNode = nodeManager.getRoot() ?: nodeManager.allocateNode(isLeaf = true)

    val node =
        if (rootNode.keyCount == config.maxKeys) {
            val (leftNode, keyOfMedian, rightNode) = splitNode(nodeManager, rootNode)

            val newRootNode = nodeManager.allocateNode(isLeaf = false)

            val rootKeys = leftNode.keys.copyOf()
            rootKeys[0] = keyOfMedian

            val rootChildren = IntArray(config.maxChildren)
            rootChildren[0] = leftNode.id
            rootChildren[1] = rightNode.id

            val updatedNewRoot =
                newRootNode.copy(
                    keys = rootKeys,
                    keyCount = 1,
                    children = rootChildren,
                )
            nodeManager.updateNode(updatedNewRoot)
            nodeManager.updateNode(leftNode)
            nodeManager.updateNode(rightNode)

            updatedNewRoot
        } else {
            rootNode
        }

    nodeManager.setRoot(node)

    insertNonFull(nodeManager, node, key)
}
