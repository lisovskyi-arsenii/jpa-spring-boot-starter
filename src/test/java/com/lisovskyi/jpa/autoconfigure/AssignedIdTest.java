package com.lisovskyi.jpa.autoconfigure;

import com.lisovskyi.jpa.autoconfigure.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/** The generator promises that a caller may choose the id, e.g. for a data migration. */
class AssignedIdTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class))
            .withUserConfiguration(EntityConfig.class)
            .withPropertyValues("spring.jpa.hibernate.ddl-auto=create-drop");

    @Test
    void persistKeepsAnIdGivenByTheCaller() {
        inTransaction(entityManager -> {
            Imported imported = new Imported();
            imported.setId(5_000L);
            entityManager.persist(imported);
            entityManager.flush();
            entityManager.clear();

            assertThat(entityManager.find(Imported.class, 5_000L)).isNotNull();
        });
    }

    /** What {@code JpaRepository.save} does for an entity that already has an id. */
    @Test
    void mergeInsertsAnEntityWithAnIdGivenByTheCaller() {
        inTransaction(entityManager -> {
            Imported imported = new Imported();
            imported.setId(6_000L);

            assertThat(entityManager.merge(imported).getId()).isEqualTo(6_000L);
            entityManager.flush();
            entityManager.clear();
            assertThat(entityManager.find(Imported.class, 6_000L)).isNotNull();
        });
    }

    @Test
    void anEntityWithoutAnIdStillGetsOneFromTheSequence() {
        inTransaction(entityManager -> {
            Imported imported = new Imported();
            entityManager.persist(imported);

            assertThat(imported.getId()).isPositive();
        });
    }

    private void inTransaction(Consumer<EntityManager> work) {
        contextRunner.run(context -> {
            try (var entityManager = context.getBean(EntityManagerFactory.class).createEntityManager()) {
                entityManager.getTransaction().begin();
                work.accept(entityManager);
                entityManager.getTransaction().commit();
            }
        });
    }

    @Entity
    @Table(name = "imported")
    static class Imported extends BaseEntity {
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = Imported.class)
    static class EntityConfig {
    }
}
