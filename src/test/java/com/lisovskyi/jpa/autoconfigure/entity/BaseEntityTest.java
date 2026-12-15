package com.lisovskyi.jpa.autoconfigure.entity;

import jakarta.persistence.Entity;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class BaseEntityTest {

    static class TestEntity extends BaseEntity {
        TestEntity() {}

        TestEntity(Long id) {
            setId(id);
        }
    }

    private static class ChildEntity extends TestEntity {
        ChildEntity(Long id) {
            super(id);
        }
    }

    @Entity
    private static class Animal extends BaseEntity {
        Animal(Long id) {
            setId(id);
        }
    }

    @Entity
    private static class Dog extends Animal {
        Dog(Long id) {
            super(id);
        }
    }

    private static class OtherEntity extends BaseEntity {
        OtherEntity(Long id) {
            setId(id);
        }
    }

    @Test
    void isEqualToItself() {
        TestEntity entity = new TestEntity(1L);

        assertThat(entity).isEqualTo(entity);
    }

    @Test
    void twoEntitiesWithTheSameIdAreEqual() {
        TestEntity first = new TestEntity(1L);
        TestEntity second = new TestEntity(1L);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void twoEntitiesWithDifferentIdsAreNotEqual() {
        TestEntity first = new TestEntity(1L);
        TestEntity second = new TestEntity(2L);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void twoTransientEntitiesAreNeverEqual() {
        TestEntity first = new TestEntity();
        TestEntity second = new TestEntity();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void isNotEqualToNull() {
        assertThat(new TestEntity(1L)).isNotEqualTo(null);
    }

    @Test
    void isNotEqualToAnUnrelatedType() {
        assertThat(new TestEntity(1L)).isNotEqualTo("not-an-entity");
    }

    @Test
    void entitiesOfUnrelatedTypesWithTheSameIdAreNotEqual() {
        // Each entity has its own sequence, so User#1 and Order#1 exist side by side.
        TestEntity entity = new TestEntity(1L);
        OtherEntity other = new OtherEntity(1L);

        assertThat(entity).isNotEqualTo(other);
    }

    @Test
    void aSubclassInstanceEqualsAProxyTypedAsItsParent() {
        // A lazy association in an inheritance hierarchy is proxied with the declared parent type.
        TestEntity proxy = mock(TestEntity.class, withSettings().extraInterfaces(HibernateProxy.class));
        LazyInitializer initializer = mock(LazyInitializer.class);
        doReturn(TestEntity.class).when(initializer).getPersistentClass();
        when(((HibernateProxy) proxy).getHibernateLazyInitializer()).thenReturn(initializer);
        when(proxy.getId()).thenReturn(1L);

        assertThat(new ChildEntity(1L)).isEqualTo(proxy);
        assertThat(new OtherEntity(1L)).isNotEqualTo(proxy);
    }

    @Test
    void equalEntitiesOfOneHierarchyShareAHashCode() {
        // equals() treats a parent-typed proxy and the child instance as equal, so their hashes must match.
        assertThat(new Dog(1L).hashCode()).isEqualTo(new Animal(1L).hashCode());
    }

    @Test
    void hashCodeIsStableAcrossTheTransientToPersistentLifecycle() {
        TestEntity entity = new TestEntity();
        int transientHash = entity.hashCode();

        entity.setId(1L);

        assertThat(entity.hashCode()).isEqualTo(transientHash);
    }

    @Test
    void hashCodeIsBasedOnTheConcreteClass() {
        TestEntity entity = new TestEntity(1L);

        assertThat(entity.hashCode()).isEqualTo(TestEntity.class.hashCode());
    }
}
