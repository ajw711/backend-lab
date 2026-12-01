package com.lab.backend.spring.bean;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.boot.SpringApplication;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class BeanLab {

    /*
     * Spring Bean Singleton 확인
     *
     * 결과:
     * bean1 == bean2 -> true
     * identityHashCode도 동일
     *
     * Spring Bean의 기본 scope는 singleton이다.
     *
     * 따라서 같은 ApplicationContext에서
     * 같은 타입의 Bean을 여러 번 조회해도
     * 동일한 Bean 인스턴스를 반환한다.
     *
     * 주의:
     * Spring singleton은 JVM 전체에서 단 하나라는 뜻이 아니라,
     * ApplicationContext당 하나의 Bean 인스턴스를 관리한다는 의미다.
     */
//    public static void main(String[] args) {
//        ConfigurableApplicationContext applicationContext =
//                SpringApplication.run(com.lab.backend.BackendApplication.class, args);
//
//        SampleBean bean1 = applicationContext.getBean(SampleBean.class);
//        SampleBean bean2 = applicationContext.getBean(SampleBean.class);
//
//        System.out.println(bean1 == bean2);
//        System.out.println(System.identityHashCode(bean1));
//        System.out.println(System.identityHashCode(bean2));
//
//        applicationContext.close();
//    }

    /*
     * Singleton Bean의 mutable field 동시성 문제 확인
     *
     * 결과:
     * expected: 1000000
     * actual  : 381666
     *
     * SampleBean은 Spring의 기본 singleton Bean이므로
     * 여러 Thread가 같은 Bean 인스턴스를 공유한다.
     *
     * counter 필드도 하나만 존재하며,
     * 여러 Thread가 동시에 counter++를 수행했다.
     *
     * counter++는 read -> modify -> write 과정으로 이루어진
     * non-atomic 연산이므로 race condition이 발생했고,
     * 일부 증가 연산이 유실되었다.
     *
     * 핵심:
     * @Component, @Service 같은 singleton Bean에
     * 요청별로 변하는 mutable state를 필드로 저장하면 위험하다.
     *
     * 일반적인 Service Bean은 가능한 stateless하게 유지하는 것이 좋다.
     */
    public static void main(String[] args) throws InterruptedException {
        ConfigurableApplicationContext applicationContext = SpringApplication.run(com.lab.backend.BackendApplication.class, args);
        SampleBean bean = applicationContext.getBean(SampleBean.class);

        int threadCount = 10;
        int incrementCount = 100_000;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                for (int j = 0; j < incrementCount; j++) {
                    bean.increment();
                }
            });
        }

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        System.out.println("expected: " + threadCount * incrementCount);
        System.out.println("actual  : " + bean.getCounter());
    }
}