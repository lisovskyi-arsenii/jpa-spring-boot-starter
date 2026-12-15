package com.lisovskyi.jpa.autoconfigure.generator;

import org.hibernate.generator.EventType;
import org.hibernate.generator.GeneratorCreationContext;
import org.hibernate.id.PersistentIdentifierGenerator;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.tools.ToolProvider;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

class EntitySequenceGeneratorTest {

    private final EntitySequenceGenerator generator = new EntitySequenceGenerator();

    @ParameterizedTest
    @CsvSource({
        "UserEntity, user_entity_seq_gen",
        "ProductOrder, product_order_seq_gen",
        "Invoice, invoice_seq_gen",
        "Tag, tag_seq_gen"
    })
    void convertsCamelCaseClassNameToSnakeCaseSequenceName(String simpleClassName, String expectedSequenceName)
            throws Exception {
        Method toSequenceName = EntitySequenceGenerator.class.getDeclaredMethod("toSequenceName", String.class);
        toSequenceName.setAccessible(true);

        String sequenceName = (String) toSequenceName.invoke(generator, simpleClassName);

        assertThat(sequenceName).isEqualTo(expectedSequenceName);
    }

    @Test
    void extractsSimpleNameFromFullyQualifiedClassName() throws Exception {
        Method extractSimpleName = EntitySequenceGenerator.class.getDeclaredMethod("extractSimpleName", String.class);
        extractSimpleName.setAccessible(true);

        String simpleName = (String) extractSimpleName.invoke(generator, "com.example.UserEntity");

        assertThat(simpleName).isEqualTo("UserEntity");
    }

    @Test
    void extractSimpleNameReturnsInputWhenThereIsNoPackage() throws Exception {
        Method extractSimpleName = EntitySequenceGenerator.class.getDeclaredMethod("extractSimpleName", String.class);
        extractSimpleName.setAccessible(true);

        String simpleName = (String) extractSimpleName.invoke(generator, "UserEntity");

        assertThat(simpleName).isEqualTo("UserEntity");
    }

    @Test
    void generateReturnsExistingNonZeroIdWithoutCallingTheSequence() {
        // currentValue is non-null and non-zero, so generate() must return it directly
        // without touching the session — passing null for session/owner is therefore safe.
        Object generated = generator.generate(null, new Object(), 5L, EventType.INSERT);

        assertThat(generated).isEqualTo(5L);
    }

    @Test
    void honoursSequenceSizeOfAnEntityVisibleOnlyToTheContextClassLoader(@TempDir Path directory) throws Exception {
        // Spring DevTools (and other layered loaders) load entities where the starter's own loader cannot see them.
        Path source = Files.writeString(directory.resolve("DynamicEntity.java"), """
                @com.lisovskyi.jpa.autoconfigure.generator.SequenceSize(size = 7)
                public class DynamicEntity {}
                """);
        int result = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-classpath", System.getProperty("java.class.path"), "-d", directory.toString(), source.toString());
        assertThat(result).isZero();

        ClassLoader original = Thread.currentThread().getContextClassLoader();
        Properties parameters = new Properties();
        parameters.setProperty(PersistentIdentifierGenerator.ENTITY_NAME, "DynamicEntity");
        try (URLClassLoader loader = new URLClassLoader(new URL[]{directory.toUri().toURL()}, original)) {
            Thread.currentThread().setContextClassLoader(loader);
            // Only the parameters matter here; the Hibernate setup that follows needs a real context.
            catchThrowable(() -> generator.configure(mock(GeneratorCreationContext.class), parameters));
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }

        assertThat(parameters.getProperty(SequenceStyleGenerator.INCREMENT_PARAM)).isEqualTo("7");
    }

    @Test
    void honoursSequenceSizeWhenTheContextClassLoaderCannotSeeTheEntity() {
        ClassLoader original = Thread.currentThread().getContextClassLoader();
        Properties parameters = new Properties();
        parameters.setProperty(PersistentIdentifierGenerator.ENTITY_NAME, SizedEntity.class.getName());
        try {
            Thread.currentThread().setContextClassLoader(ClassLoader.getPlatformClassLoader());
            catchThrowable(() -> generator.configure(mock(GeneratorCreationContext.class), parameters));
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }

        assertThat(parameters.getProperty(SequenceStyleGenerator.INCREMENT_PARAM)).isEqualTo("9");
    }

    @SequenceSize(size = 9)
    static class SizedEntity {
    }
}
