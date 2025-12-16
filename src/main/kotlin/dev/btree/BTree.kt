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
