package com.lisovskyi.jpa.autoconfigure;

import com.lisovskyi.jpa.autoconfigure.entity.AuditableEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Data gives the auditing handler its {@code AuditorAware} by autowiring by type, which code
 * generated ahead of time (a native image) does not keep. These tests take the autowiring away.
 */
class AuditorWithoutAutowiringTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    DataSourceAutoConfiguration.class,
                    HibernateJpaAutoConfiguration.class,
                    JpaAutoConfiguration.class))
            .withUserConfiguration(EntityConfig.class)
            .withBean("noAutowiring", BeanFactoryPostProcessor.class, () -> beanFactory ->
                    ((AbstractBeanDefinition) beanFactory.getBeanDefinition("jpaAuditingHandler"))
                            .setAutowireMode(AbstractBeanDefinition.AUTOWIRE_NO))
            .withPropertyValues("spring.jpa.hibernate.ddl-auto=create-drop");

    @Test
    void theStarterAuditorStillFillsCreatedBy() {
        contextRunner.run(context -> assertThat(saveNote(context.getBean(EntityManagerFactory.class)))
                .isEqualTo("SYSTEM"));
    }

    @Test
    void anAuditorOfTheApplicationStillFillsCreatedBy() {
        contextRunner
                .withBean("myAuditor", AuditorAware.class, () -> () -> Optional.of("importer"))
                .run(context -> assertThat(saveNote(context.getBean(EntityManagerFactory.class)))
                        .isEqualTo("importer"));
    }

    private static String saveNote(EntityManagerFactory factory) {
        try (var entityManager = factory.createEntityManager()) {
            entityManager.getTransaction().begin();
            Note note = new Note();
            entityManager.persist(note);
            entityManager.getTransaction().commit();
            return note.getCreatedBy();
        }
    }

    @Entity
    @Table(name = "note")
    static class Note extends AuditableEntity {
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = Note.class)
    static class EntityConfig {
    }
}
