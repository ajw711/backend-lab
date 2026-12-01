package com.lab.backend.spring.bean;


import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest
class BeanLabTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private SampleBean sampleBean;

    @Autowired
    private BeanConsumer beanConsumer;

    @Autowired
    private ProxySampleService proxySampleService;


    @Test
    void singletonBeanTest() {
        SampleBean bean1 = applicationContext.getBean(SampleBean.class);
        SampleBean bean2 = applicationContext.getBean(SampleBean.class);

        System.out.println(bean1 == bean2);
        System.out.println(System.identityHashCode(bean1));
        System.out.println(System.identityHashCode(bean2));
    }

    /*
     * 생성자 주입 확인
     *
     * 결과:
     * sampleBean == beanConsumer.getSampleBean() -> true
     *
     * Spring은 BeanConsumer 생성자의 파라미터 타입인
     * SampleBean을 ApplicationContext에서 찾아 자동으로 주입한다.
     *
     * SampleBean은 singleton Bean이므로
     * 직접 조회한 SampleBean과
     * BeanConsumer에 주입된 SampleBean은 동일한 인스턴스다.
     *
     * 핵심:
     * 생성자 주입은 Bean 생성 시점에 필요한 의존성을 전달한다.
     */
    @Test
    void constructorInjectionTest() {
        System.out.println(
                sampleBean == beanConsumer.getSampleBean()
        );
    }


    /*
     * Bean 생명주기 확인
     *
     * 결과:
     * 1. SampleBean constructor
     * 2. SampleBean @PostConstruct
     * 3. Test 실행
     *
     * Spring은 Bean 객체를 생성한 뒤
     * 필요한 의존성 주입을 완료하고
     * @PostConstruct 메서드를 호출한다.
     *
     * 따라서 @PostConstruct는
     * 의존성 주입이 끝난 뒤 필요한 초기화 작업을 수행할 때 사용할 수 있다.
     *
     * 핵심:
     * 생성자
     * -> 의존성 주입
     * -> @PostConstruct
     * -> Bean 사용
     */
    @Test
    void beanLifeCycleTest() {
        System.out.println("3. Test 실행");
    }

    /*
     * Spring Proxy 확인
     *
     * 결과:
     * class = ProxySampleService$$SpringCGLIB$$0
     * isAopProxy = true
     * targetClass = ProxySampleService
     *
     * @Transactional이 적용된 Bean은
     * 실제 Service 객체 자체가 아니라
     * Spring이 생성한 Proxy 객체를 통해 주입될 수 있다.
     *
     * 호출 흐름:
     * 호출자
     * -> Spring Proxy
     * -> 트랜잭션 시작 등의 부가 기능
     * -> 실제 Service 메서드
     *
     * 이번 경우에는 CGLIB 기반 Proxy가 생성되었다.
     *
     * 핵심:
     * @Transactional은 메서드 자체에 마법처럼 붙는 것이 아니라,
     * Spring Proxy가 호출을 가로채서 트랜잭션 기능을 적용한다.
     */
    @Test
    void proxyClassTest() {
        System.out.println("class = " + proxySampleService.getClass());
        System.out.println("isAopProxy = " + AopUtils.isAopProxy(proxySampleService));
        System.out.println("targetClass = " + AopUtils.getTargetClass(proxySampleService));
    }

    @Test
    void externalCallTransactionTest() {
        proxySampleService.transactionalMethod();
    }

    @Test
    void selfInvocationTest() {
        proxySampleService.outer();
    }
}