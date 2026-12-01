package com.lab.backend.spring.bean;

import org.springframework.stereotype.Component;

@Component
public class BeanConsumer {

    private SampleBean sampleBean;

    public BeanConsumer(SampleBean sampleBean) {
        this.sampleBean = sampleBean;
    }

    public SampleBean getSampleBean() {
        return sampleBean;
    }
}
