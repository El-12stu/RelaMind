package io.el12stu.relamind.privacy;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class PiiEgressConfiguration {

    @Bean
    PiiRedactor piiRedactor(
            @Value("${relamind.privacy.egress.known-names:}") String knownNames) {
        return new PiiRedactor(knownNames);
    }

    @Bean
    static BeanPostProcessor piiModelGuardPostProcessor(
            ObjectProvider<PiiRedactionContext> redactionContextProvider,
            ObjectProvider<PiiRedactor> redactorProvider) {
        return new PiiModelGuardPostProcessor(
                redactionContextProvider::getObject,
                redactorProvider::getObject);
    }
}
