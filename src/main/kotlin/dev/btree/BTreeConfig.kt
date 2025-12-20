package dev.btree

/**
 * B-Tree 설정
 *
 * degree (최소 차수, t)는 B-Tree의 균형을 결정하는 핵심 파라미터다.
 * - 값이 클수록: 트리 높이는 낮아지고, 노드당 키는 증가하여 디스크 I/O에 유리
 * - 값이 작을수록: 트리 높이는 높아지고, 노드당 키는 감소하여 메모리 효율적
 *
 * ## 학습용 구현 vs 실제 DB
 *
 * 학습용: degree를 설정으로 받아 동적 계산
 *
 * 실제 DB (InnoDB, PostgreSQL 등): degree를 상수로 고정하지 않음.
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
 * @property degree 최소 차수 (t). 최소값은 2.
 * @property maxKeys 노드가 가질 수 있는 최대 키 개수 = 2t-1.
 *   이 값을 초과하면 노드 분할(split)이 발생한다.
 * @property minKeys 루트를 제외한 노드의 최소 키 개수 = t-1.
 *   이 값 미만이 되면 형제에서 빌려오거나 병합(merge)이 발생한다.
 * @property maxChildren 노드가 가질 수 있는 최대 자식 개수 = 2t.
 *   B-Tree의 핵심 속성: 자식 수 = 키 수 + 1
 */
data class BTreeConfig(
    val degree: Int,
) {
    init {
        require(degree >= 2) { "B-Tree degree must be at least 2" }
    }

    val maxKeys: Int get() = 2 * degree - 1
    val minKeys: Int get() = degree - 1
    val maxChildren: Int get() = 2 * degree
    val medianIndex: Int get() = degree - 1

    companion object {
        /**
         * 기본 설정 (degree = 4)
         *
         * t=4는 학습용으로 디버깅하기 적절한 크기.
         */
        val DEFAULT = BTreeConfig(degree = 4)
    }
}
