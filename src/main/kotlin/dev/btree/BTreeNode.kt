package dev.btree

/**
 * B-Tree 상수 정의
 *
 * DEGREE (최소 차수, t)는 B-Tree의 균형을 결정하는 핵심 파라미터다.
 * - 값이 클수록: 트리 높이는 낮아지고, 노드당 키는 증가하여 디스크 I/O에 유리
 * - 값이 작을수록: 트리 높이는 높아지고, 노드당 키는 감소하여 메모리 효율적
 *
 * ## 학습용 구현 vs 실제 DB
 *
 * 이 구현: DEGREE를 상수로 고정 (단순화)
 *
 * 실제 DB (InnoDB, PostgreSQL 등): DEGREE를 상수로 고정하지 않음.
 * 대신 **페이지 크기**를 고정하고, 차수는 동적으로 계산된다.
 *
 * ```
 * 유효 차수 = (페이지 크기 - 헤더 오버헤드) / (키 크기 + 포인터 크기)
 * ```
 *
 * 따라서 같은 DB에서도 테이블마다 유효 차수가 다르다:
 * - INT 키: 노드당 수백~천 개 키 가능
 * - VARCHAR(255) 키: 노드당 수십 개 키만 가능
 *
 * t=4는 학습용으로 디버깅하기 적절한 크기.
 */
const val DEGREE = 4

/**
 * 노드가 가질 수 있는 최대 키 개수 = 2t-1
 *
 * 이 값을 초과하면 노드 분할(split)이 발생한다.
 * 분할 시 중간 키가 부모로 올라가고, 좌우로 t-1개씩 나뉜다.
 */
const val MAX_KEYS = 2 * DEGREE - 1 // 7

/**
 * 루트를 제외한 노드의 최소 키 개수 = t-1
 *
 * 이 값 미만이 되면 형제에서 빌려오거나 병합(merge)이 발생한다.
 * 최소 보장 덕분에 트리 높이가 O(log n)으로 유지된다.
 */
const val MIN_KEYS = DEGREE - 1 // 3

/**
 * 노드가 가질 수 있는 최대 자식 개수 = 2t
 *
 * B-Tree의 핵심 속성: 자식 수 = 키 수 + 1
 * n개의 키가 n+1개의 구간을 만들고, 각 구간이 자식을 가리킨다.
 */
const val MAX_CHILDREN = 2 * DEGREE // 8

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
