package dev.btree

/**
 * B-Tree 노드
 *
 * B-Tree는 원래 디스크 기반 자료구조로 설계되었다.
 * 이 구현은 학습 목적이지만, 실제 B-Tree의 설계 철학을 반영한다.
 *
 * @property id 노드 고유 식별자.
 *   메모리 참조(포인터) 대신 ID를 사용하는 이유:
 *   - 직렬화/역직렬화가 용이 (디스크 저장 시 필수)
 *   - 노드를 독립적으로 저장/로드 가능
 *   - 실제 DB 엔진에서 페이지 번호로 사용됨
 *
 * @property isLeaf 리프 노드 여부.
 *   탐색 알고리즘의 종료 조건으로 사용된다.
 *   리프가 아니면 자식으로 내려가고, 리프면 탐색 종료.
 *
 * @property keyCount 현재 저장된 키 개수.
 *   배열은 MAX_KEYS 크기로 고정되어 있지만, 실제 유효한 키는
 *   0..keyCount-1 인덱스에만 존재한다. 고정 크기 배열을 쓰는 이유:
 *   - 디스크 블록 크기에 맞춘 고정 레이아웃 (실제 DB)
 *   - 동적 배열 재할당 오버헤드 제거
 *
 * @property keys 키 배열 (크기: MAX_KEYS).
 *   정렬된 상태 유지. 이진 탐색으로 O(log t) 검색 가능.
 *
 * @property children 자식 노드 ID 배열 (크기: MAX_CHILDREN).
 *   children[i]는 keys[i-1]보다 크고 keys[i]보다 작은 값들을 포함.
 *   즉, keys가 구간을 나누고 children이 각 구간을 가리킨다.
 *
 * ## IntArray 사용 이유
 * B-Tree 연산은 배열 인덱스 접근이 빈번하다:
 * - 검색: 이진 탐색 시 mid 인덱스 계산 및 접근
 * - 삽입: 키/자식 배열 요소 이동 (shift)
 * - 삭제: 병합/빌려오기 시 요소 이동
 *
 * List의 get()은 내부적으로 범위 검사를 수행하지만,
 * IntArray는 직접 메모리 접근으로 더 빠르다.
 */
data class BTreeNode(
    val id: Int,
    val isLeaf: Boolean,
    val keyCount: Int,
    val keys: IntArray,
    val children: IntArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BTreeNode) return false

        return id == other.id &&
            isLeaf == other.isLeaf &&
            keyCount == other.keyCount &&
            keys.contentEquals(other.keys) &&
            children.contentEquals(other.children)
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + isLeaf.hashCode()
        result = 31 * result + keyCount
        result = 31 * result + keys.contentHashCode()
        result = 31 * result + children.contentHashCode()
        return result
    }
}
