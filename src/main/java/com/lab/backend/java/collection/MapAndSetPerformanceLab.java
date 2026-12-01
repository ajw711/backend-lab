package com.lab.backend.java.collection;

import org.hibernate.sql.ast.tree.expression.Over;

import java.util.*;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class MapAndSetPerformanceLab {

    static class User {
        private int userId;
        private String name;

        public User(int userId, String name) {
            this.userId = userId;
            this.name = name;
        }

        public int getUserId() {
            return userId;
        }

        public String getName() {
            return name;
        }
    }

    static class User2 {
        private int userId;
        private String name;

        public User2(int userId, String name) {
            this.userId = userId;
            this.name = name;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }

            if (o == null || getClass() != o.getClass()) {
                return false;
            }

            User2 other = (User2) o;

            return this.userId == other.userId && Objects.equals(this.name, other.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, name);
        }

    }

    public static void main(String[] args) {
        duplicateRemove();
        sortCompare();
        compareMapLookupPerformance();
        verifyComparatorImpact();
    }

    public static void duplicateRemove() {
        Set<User> hashSet = new HashSet<>();
        hashSet.add(new User(1, "Jam"));
        hashSet.add(new User(1, "Jam"));

        // 2가 출력 될거임
        // HashSet의 중복 판단은
        // 객체의 필드 값을 자동으로 비교하는 게 아니다.
        System.out.println("크기: " + hashSet.size());

        Set<User2> hashSet2 = new HashSet<>();
        hashSet2.add(new User2(1, "Jam"));
        hashSet2.add(new User2(1, "Jam"));
        // User
        // equals/hashCode를 재정의하지 않았기 때문에
        // 같은 필드 값을 가져도 서로 다른 객체로 판단된다.
        //
        // User2
        // userId, name을 기준으로 equals/hashCode를 재정의했기 때문에
        // 같은 값을 가진 객체를 HashSet이 중복으로 판단한다.
        //
        // HashSet은 hashCode로 후보 위치를 찾고,
        // equals로 실제 동일한 객체인지 판단한다.
        System.out.println("크기2: " + hashSet2.size());

    }

    public static void sortCompare() {

        List<Integer> numbers = new ArrayList<>(
                List.of(93, 7, 42, 1001, 3, 888, 15, 67, 201, 1)
        );

        Collections.shuffle(numbers);

        // 같은 랜덤 데이터 준비
        // HashSet 삽입 시간 측정
        // TreeSet 삽입 시간 측정
        // 각각 일부 출력해서 순서 차이 확인
        Set<Integer> hashSet = new HashSet<>();
        Set<Integer> treeSet = new TreeSet<>();
        long hashSetTime = measure(() -> {
            for (Integer number : numbers) {
                hashSet.add(number);
            }
        });

        long treeSetTime = measure(() -> {
            for (Integer number : numbers) {
                treeSet.add(number);
            }
        });

        System.out.println("=== HashSet vs TreeSet Insert ===");
        System.out.println("HashSet : " + hashSetTime + " ms");
        System.out.println("TreeSet : " + treeSetTime + " ms");

        System.out.println();
        System.out.println("HashSet 일부:");
        hashSet.stream()
                .limit(20)
                .forEach(System.out::println);

        System.out.println();
        System.out.println("TreeSet 일부:");
        treeSet.stream()
                .limit(20)
                .forEach(System.out::println);

        /*
         * HashSet
         * - hash 기반
         * - 정렬을 보장하지 않음
         * - add 평균 O(1)
         *
         * TreeSet
         * - 정렬된 상태를 유지
         * - add O(log n)
         * - 정렬 유지 비용 때문에 HashSet보다 삽입 비용이 클 수 있음
         *
         * 실무:
         * - 중복 제거만 필요하면 HashSet
         * - 중복 제거 + 정렬된 상태가 계속 필요하면 TreeSet
         */
    }

    public static void compareMapLookupPerformance() {
        Map<Integer, String> hashMap = new HashMap<>();
        Map<Integer, String> treeMap = new TreeMap<>();

        for (int i = 0; i < 10_000; i++) {
            hashMap.put(i, "value" + i);
            treeMap.put(i, "value" + i);
        }

        int[] keys = {
                10,
                2_500,
                5_000,
                9_990
        };


        // 2. HashMap 조회 시간 측정
        long hashMapTime = measure(() -> {
            // keys를 반복 조회
            for (int i = 0; i < 100_000; i++) {
                for (int key : keys) {
                    hashMap.get(key);
                }
            }
        });

        // 3. TreeMap 조회 시간 측정
        long treeMapTime = measure(() -> {
            // 동일한 keys를 동일 횟수로 반복 조회
            for (int i = 0; i < 100_000; i++) {
                for (int key : keys) {
                    treeMap.get(key);
                }
            }
        });
        /*
         * HashMap
         * - hash 기반
         * - get 평균 O(1)
         * - key 정렬을 보장하지 않음
         * - 단순 조회 성능이 중요할 때 유리
         *
         * TreeMap
         * - 정렬된 트리 구조
         * - get O(log n)
         * - key가 항상 정렬된 상태로 유지됨
         * - 범위 검색, 정렬된 key 탐색이 필요할 때 유리
         *
         * 실무:
         * - 단순 key-value 조회가 목적이면 HashMap
         * - 정렬된 key, 범위 검색이 필요하면 TreeMap
         */
        System.out.println("=== HashMap vs TreeMap Lookup ===");
        System.out.println("HashMap : " + hashMapTime + " ms");
        System.out.println("TreeMap : " + treeMapTime + " ms");
    }

    public static void verifyComparatorImpact() {
        Set<User> users = new TreeSet<>(
                Comparator.comparing(User::getName)
        );

        users.add(new User(1, "Jam"));
        users.add(new User(2, "Jam"));
        users.add(new User(3, "Tom"));

        System.out.println("size: " + users.size());

        for (User user : users) {
            System.out.println(
                    "id=" + user.getUserId()
                            + ", name=" + user.getName()
            );
        }

        /*
         * Comparator가 name만 비교하도록 되어 있기 때문에
         * User(1, "Jam"), User(2, "Jam")은
         * compare 결과가 0이 된다.
         * User(2, "Jam")이 빠진 이유는 Comparator가 name만 비교해서 "Jam"과 "Jam"을 0으로 판단했기 때문
         *
         * TreeSet은 Comparator 결과가 0이면
         * 같은 원소로 판단하므로 둘 중 하나만 저장된다.
         *
         * 즉, 객체 자체는 다르더라도
         * Comparator 기준을 잘못 잡으면 데이터가 사라질 수 있다.
         */
    }
}
